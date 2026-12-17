package dev.vrgovic.lv.importing.workbook;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.ACTIVE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.AREA_TYPES;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CATEGORIES;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_AREA_TYPE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_CATEGORY;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_SCHEDULE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CODE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.ESTIMATED_DURATION_MINUTES;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.MAX_DATA_ROWS;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.NAME;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.PERFORMANCE_TYPES;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.SORT_ORDER;

import dev.vrgovic.lv.catalog.CatalogSnapshot;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.PerformanceTypeView;
import dev.vrgovic.lv.catalog.CleaningSchedule;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.DataValidationConstraint;
import org.apache.poi.ss.usermodel.DataValidationHelper;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Writes a catalog as a workbook in the import contract, so the file can be edited and uploaded
 * again. Layout comes from {@link WorkbookSchema}; values are typed cells, never formulas.
 */
public class WorkbookWriter {

  private static final Map<String, Function<AreaTypeView, Object>> AREA_TYPE_VALUES =
      Map.of(NAME, AreaTypeView::name);

  private static final Map<String, Function<CategoryView, Object>> CATEGORY_VALUES =
      Map.of(
          NAME, CategoryView::name,
          CODE, CategoryView::code,
          SORT_ORDER, CategoryView::sortOrder,
          CLEANING_AREA_TYPE, CategoryView::cleaningAreaType);

  private static final Map<String, Function<PerformanceTypeView, Object>> PERFORMANCE_TYPE_VALUES =
      Map.of(
          NAME, PerformanceTypeView::name,
          CLEANING_CATEGORY, PerformanceTypeView::cleaningCategory,
          CLEANING_SCHEDULE, PerformanceTypeView::cleaningSchedule,
          ACTIVE, PerformanceTypeView::active,
          ESTIMATED_DURATION_MINUTES, PerformanceTypeView::estimatedDurationMinutes);

  /** Excel would read text starting with one of these as a formula once the cell is edited. */
  private static final String FORMULA_START = "=+-@";

  public byte[] write(CatalogSnapshot catalog) {
    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Styles styles = new Styles(workbook);
      for (SheetSpec spec : WorkbookSchema.SHEETS) {
        Sheet sheet = workbook.createSheet(spec.name());
        writeHeader(sheet, spec, styles);
        if (spec == AREA_TYPES) {
          writeRows(sheet, spec, catalog.areaTypes(), AREA_TYPE_VALUES, styles);
        } else if (spec == CATEGORIES) {
          writeRows(sheet, spec, catalog.categories(), CATEGORY_VALUES, styles);
        } else if (spec == PERFORMANCE_TYPES) {
          writeRows(sheet, spec, catalog.performanceTypes(), PERFORMANCE_TYPE_VALUES, styles);
        } else {
          throw new IllegalStateException("No export values for sheet " + spec.name());
        }
      }
      addDropdowns(workbook);
      workbook.write(out);
      return out.toByteArray();
    } catch (IOException e) {
      throw new UncheckedIOException("Could not write the catalog workbook", e);
    }
  }

  private static void writeHeader(Sheet sheet, SheetSpec spec, Styles styles) {
    Row header = sheet.createRow(0);
    for (int c = 0; c < spec.columns().size(); c++) {
      var cell = header.createCell(c);
      cell.setCellValue(spec.columns().get(c).name());
      cell.setCellStyle(styles.header);
    }
  }

  private static <R> void writeRows(
      Sheet sheet,
      SheetSpec spec,
      List<R> records,
      Map<String, Function<R, Object>> values,
      Styles styles) {
    List<Function<R, Object>> columns =
        spec.columns().stream()
            .map(column -> {
              Function<R, Object> value = values.get(column.name());
              if (value == null) {
                throw new IllegalStateException(
                    "No export value for column " + spec.name() + "." + column.name());
              }
              return value;
            })
            .toList();
    for (int r = 0; r < records.size(); r++) {
      Row row = sheet.createRow(r + 1);
      for (int c = 0; c < columns.size(); c++) {
        writeCell(row, c, columns.get(c).apply(records.get(r)), styles);
      }
    }
  }

  private static void writeCell(Row row, int column, Object value, Styles styles) {
    switch (value) {
      case null -> {}
      case Integer number -> row.createCell(column).setCellValue(number.doubleValue());
      case Boolean bool -> row.createCell(column).setCellValue(bool);
      case Enum<?> constant -> writeText(row, column, constant.name(), styles);
      case String text -> writeText(row, column, text, styles);
      default ->
          throw new IllegalStateException("Unsupported export value type " + value.getClass());
    }
  }

  /** Always a string cell; a quote prefix keeps formula-like text as text when it is edited. */
  private static void writeText(Row row, int column, String text, Styles styles) {
    var cell = row.createCell(column);
    cell.setCellValue(text);
    if (!text.isEmpty() && FORMULA_START.indexOf(text.charAt(0)) >= 0) {
      cell.setCellStyle(styles.quotePrefixed);
    }
  }

  /** Dropdowns on every data row up to the import's row limit, so added rows get them too. */
  private static void addDropdowns(XSSFWorkbook workbook) {
    Sheet categories = workbook.getSheet(CATEGORIES.name());
    Sheet performanceTypes = workbook.getSheet(PERFORMANCE_TYPES.name());
    String[] schedules =
        Arrays.stream(CleaningSchedule.values()).map(Enum::name).toArray(String[]::new);

    addList(performanceTypes, PERFORMANCE_TYPES, CLEANING_SCHEDULE, schedules);
    addList(performanceTypes, PERFORMANCE_TYPES, ACTIVE, new String[] {"TRUE", "FALSE"});
    addReference(categories, CATEGORIES, CLEANING_AREA_TYPE, AREA_TYPES);
    addReference(performanceTypes, PERFORMANCE_TYPES, CLEANING_CATEGORY, CATEGORIES);
  }

  /** Fixed values: anything else is rejected by the import anyway, so Excel blocks it. */
  private static void addList(Sheet sheet, SheetSpec spec, String column, String[] allowed) {
    DataValidationHelper helper = sheet.getDataValidationHelper();
    add(sheet, spec, column, helper.createExplicitListConstraint(allowed), true);
  }

  /** Names from the referenced sheet; only a warning, the import's reference check decides. */
  private static void addReference(Sheet sheet, SheetSpec spec, String column, SheetSpec target) {
    String letter = CellReference.convertNumToColString(index(target, NAME));
    String source = "%s!$%s$2:$%s$%d".formatted(target.name(), letter, letter, MAX_DATA_ROWS + 1);
    DataValidationHelper helper = sheet.getDataValidationHelper();
    add(sheet, spec, column, helper.createFormulaListConstraint(source), false);
  }

  private static void add(
      Sheet sheet,
      SheetSpec spec,
      String column,
      DataValidationConstraint constraint,
      boolean blocking) {
    int index = index(spec, column);
    CellRangeAddressList rows = new CellRangeAddressList(1, MAX_DATA_ROWS, index, index);
    DataValidation validation = sheet.getDataValidationHelper().createValidation(constraint, rows);
    validation.setEmptyCellAllowed(true);
    validation.setShowErrorBox(true);
    validation.setErrorStyle(
        blocking ? DataValidation.ErrorStyle.STOP : DataValidation.ErrorStyle.WARNING);
    sheet.addValidationData(validation);
  }

  private static int index(SheetSpec spec, String column) {
    for (int i = 0; i < spec.columns().size(); i++) {
      if (spec.columns().get(i).name().equals(column)) {
        return i;
      }
    }
    throw new IllegalStateException("No column " + column + " in sheet " + spec.name());
  }

  private static final class Styles {
    final CellStyle header;
    final CellStyle quotePrefixed;

    Styles(XSSFWorkbook workbook) {
      Font bold = workbook.createFont();
      bold.setBold(true);
      header = workbook.createCellStyle();
      header.setFont(bold);
      quotePrefixed = workbook.createCellStyle();
      quotePrefixed.setQuotePrefixed(true);
    }
  }
}
