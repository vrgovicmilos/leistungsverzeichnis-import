package dev.vrgovic.lv.importing;

import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Builds .xlsx workbooks in memory for tests. Cell values: {@link String} → text cell, {@link
 * Number} → numeric cell, {@link Boolean} → boolean cell, {@link Formula} → formula with cached
 * result, {@code null} → no cell.
 */
final class WorkbookFixtures {

  record Formula(String text) {}

  static Formula formula(String text) {
    return new Formula(text);
  }

  /** A small valid workbook: area type "Büro", one category, one performance type. */
  static Builder valid() {
    return empty()
        .row("AreaTypes", "Büro")
        .row("Categories", "Bodenflächen reinigen", "BODEN", 10, "Büro")
        .row("PerformanceTypes", "Abfall leeren", "Bodenflächen reinigen", "DAILY", true, 5);
  }

  /** The three sheets with the full header and no data rows. */
  static Builder empty() {
    return new Builder()
        .sheet("AreaTypes", "name")
        .sheet("Categories", "name", "code", "sort_order", "cleaning_area_type")
        .sheet(
            "PerformanceTypes",
            "name",
            "cleaning_category",
            "cleaning_schedule",
            "active",
            "estimated_duration_minutes");
  }

  static ValidationResult validate(byte[] bytes) {
    return new ImportValidator().validate(new ByteArrayInputStream(bytes));
  }

  static List<ValidationIssue> issues(ValidationResult result, IssueCode code) {
    return result.issues().stream().filter(issue -> issue.code() == code).toList();
  }

  static List<ValidationIssue> issues(ValidationResult result, Check check) {
    return result.issues().stream().filter(issue -> issue.check() == check).toList();
  }

  static List<ValidationIssue> issuesAtRow(ValidationResult result, String sheet, int row) {
    return result.issues().stream()
        .filter(issue -> sheet.equals(issue.sheet()) && Integer.valueOf(row).equals(issue.row()))
        .toList();
  }

  static final class Builder {

    private final Map<String, SheetDef> sheets = new LinkedHashMap<>();
    private int counter;

    /** Adds or replaces a sheet with the given header. */
    Builder sheet(String name, String... headers) {
      sheets.put(name, new SheetDef(new ArrayList<>(Arrays.asList(headers)), new ArrayList<>()));
      return this;
    }

    Builder withoutSheet(String name) {
      sheets.remove(name);
      return this;
    }

    /** Appends a row; values follow the header order. */
    Builder row(String sheet, Object... values) {
      sheets.get(sheet).rows().add(new ArrayList<>(Arrays.asList(values)));
      return this;
    }

    /** Appends a row of only spaces. */
    Builder blankRow(String sheet) {
      List<Object> values = new ArrayList<>();
      for (int i = 0; i < sheets.get(sheet).headers().size(); i++) {
        values.add("   ");
      }
      sheets.get(sheet).rows().add(values);
      return this;
    }

    Builder clearRows(String sheet) {
      sheets.get(sheet).rows().clear();
      return this;
    }

    /**
     * Appends a valid row with a unique name, with one column overridden. Categories reference
     * "Büro", performance types "Bodenflächen reinigen".
     */
    Builder rowWith(String sheet, String column, Object value) {
      counter++;
      Map<String, Object> values = new LinkedHashMap<>();
      switch (sheet) {
        case "AreaTypes" -> values.put("name", "Bereich " + counter);
        case "Categories" -> {
          values.put("name", "Kategorie " + counter);
          values.put("cleaning_area_type", "Büro");
        }
        case "PerformanceTypes" -> {
          values.put("name", "Leistung " + counter);
          values.put("cleaning_category", "Bodenflächen reinigen");
          values.put("cleaning_schedule", "WEEKLY");
          values.put("active", true);
          values.put("estimated_duration_minutes", 10);
        }
        default -> throw new IllegalArgumentException(sheet);
      }
      values.put(column, value);
      SheetDef def = sheets.get(sheet);
      List<Object> row = new ArrayList<>();
      for (String header : def.headers()) {
        row.add(values.get(header));
      }
      def.rows().add(row);
      return this;
    }

    /** Appends a column with the same value in every data row. */
    Builder addColumn(String sheet, String header, Object value) {
      SheetDef def = sheets.get(sheet);
      def.headers().add(header);
      def.rows().forEach(row -> row.add(value));
      return this;
    }

    Builder dropColumn(String sheet, String header) {
      SheetDef def = sheets.get(sheet);
      int index = def.headers().indexOf(header);
      def.headers().remove(index);
      def.rows().forEach(row -> row.remove(index));
      return this;
    }

    /** The Excel row number of the last appended row of a sheet. */
    int lastRow(String sheet) {
      return sheets.get(sheet).rows().size() + 1;
    }

    ValidationResult validate() {
      return WorkbookFixtures.validate(bytes());
    }

    byte[] bytes() {
      try (Workbook workbook = new XSSFWorkbook();
          ByteArrayOutputStream out = new ByteArrayOutputStream()) {
        write(workbook);
        workbook.write(out);
        return out.toByteArray();
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }

    void write(Workbook workbook) {
      for (Map.Entry<String, SheetDef> entry : sheets.entrySet()) {
        Sheet sheet = workbook.createSheet(entry.getKey());
        writeRow(sheet.createRow(0), new ArrayList<>(entry.getValue().headers()));
        List<List<Object>> rows = entry.getValue().rows();
        for (int i = 0; i < rows.size(); i++) {
          writeRow(sheet.createRow(i + 1), rows.get(i));
        }
      }
      workbook.getCreationHelper().createFormulaEvaluator().evaluateAll();
    }

    private static void writeRow(Row row, List<?> values) {
      for (int i = 0; i < values.size(); i++) {
        Object value = values.get(i);
        if (value == null) {
          continue;
        }
        Cell cell = row.createCell(i);
        switch (value) {
          case String text -> cell.setCellValue(text);
          case Number number -> cell.setCellValue(number.doubleValue());
          case Boolean bool -> cell.setCellValue(bool);
          case Formula formula -> cell.setCellFormula(formula.text());
          default -> throw new IllegalArgumentException(value.toString());
        }
      }
    }
  }

  private record SheetDef(List<String> headers, List<List<Object>> rows) {}

  private WorkbookFixtures() {}
}
