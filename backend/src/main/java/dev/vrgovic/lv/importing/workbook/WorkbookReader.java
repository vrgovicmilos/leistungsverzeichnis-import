package dev.vrgovic.lv.importing.workbook;

import static dev.vrgovic.lv.importing.issue.IssueCode.COLUMN_DUPLICATE;
import static dev.vrgovic.lv.importing.issue.IssueCode.COLUMN_MISSING;
import static dev.vrgovic.lv.importing.issue.IssueCode.COLUMN_UNKNOWN;
import static dev.vrgovic.lv.importing.issue.IssueCode.FILE_NOT_XLSX;
import static dev.vrgovic.lv.importing.issue.IssueCode.FILE_NO_DATA;
import static dev.vrgovic.lv.importing.issue.IssueCode.FILE_TOO_MANY_ROWS;
import static dev.vrgovic.lv.importing.issue.IssueCode.FILE_UNREADABLE;
import static dev.vrgovic.lv.importing.issue.IssueCode.SHEET_MISSING;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.IssueColumn;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.apache.poi.openxml4j.exceptions.NotOfficeXmlFileException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.opc.PackageRelationshipCollection;
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Reads an uploaded workbook into raw rows and reports FILE issues. Accepts only OOXML .xlsx
 * workbooks (checked by file signature and workbook content type, never by file name). POI's
 * zip-bomb protection ({@code ZipSecureFile}) stays at its defaults.
 */
public class WorkbookReader {

  private static final String XLSX_WORKBOOK_CONTENT_TYPE = XSSFRelation.WORKBOOK.getContentType();

  public ReadOutcome read(InputStream input) {
    Path file = null;
    try {
      file = Files.createTempFile("lv-import-", ".xlsx");
      Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING);
      return read(file.toFile());
    } catch (IOException e) {
      throw new UncheckedIOException("Could not buffer the uploaded workbook", e);
    } finally {
      if (file != null) {
        try {
          Files.deleteIfExists(file);
        } catch (IOException ignored) {
          // the temp directory is cleaned by the OS
        }
      }
    }
  }

  private ReadOutcome read(File file) {
    if (!isOoxml(file)) {
      return fatal(FILE_NOT_XLSX);
    }
    OPCPackage pkg;
    try {
      pkg = OPCPackage.open(file, PackageAccess.READ);
    } catch (NotOfficeXmlFileException e) {
      return fatal(FILE_NOT_XLSX);
    } catch (Exception e) {
      return fatal(FILE_UNREADABLE);
    }
    try {
      IssueCode typeProblem = checkWorkbookType(pkg);
      if (typeProblem != null) {
        return fatal(typeProblem);
      }
      try (XSSFWorkbook workbook = new XSSFWorkbook(pkg)) {
        return readSheets(workbook);
      }
    } catch (Exception e) {
      return fatal(FILE_UNREADABLE);
    } finally {
      pkg.revert();
    }
  }

  private static boolean isOoxml(File file) {
    try {
      return FileMagic.valueOf(file) == FileMagic.OOXML;
    } catch (IOException | RuntimeException e) {
      return false;
    }
  }

  /** Returns null for a plain .xlsx workbook, else the FILE code to report. */
  private static IssueCode checkWorkbookType(OPCPackage pkg) {
    PackageRelationshipCollection core =
        pkg.getRelationshipsByType(PackageRelationshipTypes.CORE_DOCUMENT);
    if (core.size() == 0) {
      boolean strict =
          pkg.getRelationshipsByType(PackageRelationshipTypes.STRICT_CORE_DOCUMENT).size() > 0;
      return strict ? FILE_UNREADABLE : FILE_NOT_XLSX;
    }
    PackagePart part = pkg.getPart(core.getRelationship(0));
    if (part == null || !XLSX_WORKBOOK_CONTENT_TYPE.equals(part.getContentType())) {
      return FILE_NOT_XLSX;
    }
    return null;
  }

  private ReadOutcome readSheets(XSSFWorkbook workbook) {
    DataFormatter formatter = new DataFormatter(Locale.ROOT);
    formatter.setUseCachedValuesForFormulaCells(true);

    List<ValidationIssue> issues = new ArrayList<>();
    Map<SheetSpec, Map<String, Integer>> columnsBySheet = new LinkedHashMap<>();
    Map<SheetSpec, Sheet> sheets = new HashMap<>();
    for (SheetSpec spec : WorkbookSchema.SHEETS) {
      Sheet sheet = findSheet(workbook, spec.name());
      if (sheet == null) {
        issues.add(
            ValidationIssue.of(
                SHEET_MISSING, spec.name(), null, null, null, Map.of("sheet", spec.name())));
        continue;
      }
      sheets.put(spec, sheet);
      columnsBySheet.put(spec, mapHeader(spec, sheet.getRow(0), formatter, issues));
    }
    if (hasErrors(issues)) {
      return new ReadOutcome(issues, Optional.empty());
    }

    List<SheetData> data = new ArrayList<>();
    int dataRows = 0;
    for (SheetSpec spec : WorkbookSchema.SHEETS) {
      List<RawRow> rows = readRows(sheets.get(spec), columnsBySheet.get(spec), formatter);
      dataRows += rows.size();
      if (dataRows > WorkbookSchema.MAX_DATA_ROWS) {
        issues.add(
            ValidationIssue.ofFile(
                FILE_TOO_MANY_ROWS, Map.of("maxRows", WorkbookSchema.MAX_DATA_ROWS)));
        return new ReadOutcome(issues, Optional.empty());
      }
      data.add(new SheetData(spec, rows));
    }
    if (dataRows == 0) {
      issues.add(ValidationIssue.ofFile(FILE_NO_DATA, Map.of()));
      return new ReadOutcome(issues, Optional.empty());
    }
    return new ReadOutcome(issues, Optional.of(data));
  }

  private static Sheet findSheet(XSSFWorkbook workbook, String name) {
    for (Sheet sheet : workbook) {
      if (Text.normalize(sheet.getSheetName()).equalsIgnoreCase(name)) {
        return sheet;
      }
    }
    return null;
  }

  /** Maps contract column name to column index and reports header problems. */
  private static Map<String, Integer> mapHeader(
      SheetSpec spec, Row header, DataFormatter formatter, List<ValidationIssue> issues) {
    Map<String, Integer> columns = new LinkedHashMap<>();
    if (header != null) {
      for (Cell cell : header) {
        String displayed = formatter.formatCellValue(cell);
        String text = Text.normalize(displayed);
        if (text.isEmpty()) {
          continue;
        }
        int index = cell.getColumnIndex();
        IssueColumn location = new IssueColumn(text, letter(index));
        Optional<ColumnSpec> column = spec.column(text);
        if (column.isEmpty()) {
          issues.add(
              ValidationIssue.of(
                  COLUMN_UNKNOWN, spec.name(), 1, location, displayed, Map.of("column", text)));
        } else if (columns.containsKey(column.get().name())) {
          issues.add(
              ValidationIssue.of(
                  COLUMN_DUPLICATE,
                  spec.name(),
                  1,
                  new IssueColumn(column.get().name(), letter(index)),
                  displayed,
                  Map.of(
                      "column",
                      column.get().name(),
                      "firstLetter",
                      letter(columns.get(column.get().name())))));
        } else {
          columns.put(column.get().name(), index);
        }
      }
    }
    for (ColumnSpec column : spec.columns()) {
      if (!columns.containsKey(column.name())) {
        issues.add(
            ValidationIssue.of(
                COLUMN_MISSING,
                spec.name(),
                null,
                new IssueColumn(column.name(), null),
                null,
                Map.of("column", column.name())));
      }
    }
    return columns;
  }

  private static List<RawRow> readRows(
      Sheet sheet, Map<String, Integer> columns, DataFormatter formatter) {
    List<RawRow> rows = new ArrayList<>();
    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
      Row row = sheet.getRow(r);
      if (row == null) {
        continue;
      }
      if (isBlank(row, formatter)) {
        continue;
      }
      Map<String, RawCell> cells = new HashMap<>();
      for (Map.Entry<String, Integer> column : columns.entrySet()) {
        cells.put(column.getKey(), readCell(column.getKey(), column.getValue(), row, formatter));
      }
      rows.add(new RawRow(r + 1, cells));
    }
    return rows;
  }

  /**
   * A row is blank when every cell, in any column, is blank after trimming. Cells of unknown
   * columns count, so a row with only a note but no name is reported instead of silently skipped.
   */
  private static boolean isBlank(Row row, DataFormatter formatter) {
    for (Cell cell : row) {
      if (cell.getCellType() == CellType.FORMULA
          || !Text.normalize(formatter.formatCellValue(cell)).isEmpty()) {
        return false;
      }
    }
    return true;
  }

  private static RawCell readCell(String column, int index, Row row, DataFormatter formatter) {
    Cell cell = row.getCell(index);
    if (cell == null) {
      return RawCell.blank(column, index);
    }
    String displayed = formatter.formatCellValue(cell);
    String text = Text.normalize(displayed);
    CellType type = cell.getCellType();
    if (type == CellType.FORMULA) {
      return new RawCell(
          column,
          index,
          RawCell.Kind.FORMULA,
          displayed,
          text,
          0,
          false,
          false,
          cell.getCellFormula());
    }
    return switch (type) {
      case NUMERIC ->
          new RawCell(
              column,
              index,
              RawCell.Kind.NUMBER,
              displayed,
              text,
              cell.getNumericCellValue(),
              false,
              DateUtil.isCellDateFormatted(cell),
              null);
      case BOOLEAN ->
          new RawCell(
              column,
              index,
              RawCell.Kind.BOOLEAN,
              displayed,
              text,
              0,
              cell.getBooleanCellValue(),
              false,
              null);
      case BLANK, _NONE -> RawCell.blank(column, index);
      default ->
          new RawCell(column, index, RawCell.Kind.TEXT, displayed, text, 0, false, false, null);
    };
  }

  private static String letter(int index) {
    return org.apache.poi.ss.util.CellReference.convertNumToColString(index);
  }

  private static boolean hasErrors(List<ValidationIssue> issues) {
    return issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR);
  }

  private static ReadOutcome fatal(IssueCode code) {
    return new ReadOutcome(List.of(ValidationIssue.ofFile(code, Map.of())), Optional.empty());
  }
}
