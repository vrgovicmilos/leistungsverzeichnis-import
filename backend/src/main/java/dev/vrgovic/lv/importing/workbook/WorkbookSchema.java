package dev.vrgovic.lv.importing.workbook;

import static dev.vrgovic.lv.importing.workbook.FieldType.BOOLEAN;
import static dev.vrgovic.lv.importing.workbook.FieldType.INTEGER;
import static dev.vrgovic.lv.importing.workbook.FieldType.POSITIVE_INTEGER;
import static dev.vrgovic.lv.importing.workbook.FieldType.SCHEDULE;
import static dev.vrgovic.lv.importing.workbook.FieldType.TEXT;

import java.util.List;

/**
 * The workbook contract: three sheets, header in row 1, columns named like the task's fields. Every
 * column must be present (the file is a snapshot, so a missing column would clear a field). Lengths
 * match the catalog schema (VARCHAR(255) names, VARCHAR(50) codes).
 */
public final class WorkbookSchema {

  public static final int MAX_DATA_ROWS = 10_000;
  public static final int NAME_MAX_LENGTH = 255;
  public static final int CODE_MAX_LENGTH = 50;

  public static final String NAME = "name";
  public static final String CODE = "code";
  public static final String SORT_ORDER = "sort_order";
  public static final String CLEANING_AREA_TYPE = "cleaning_area_type";
  public static final String CLEANING_CATEGORY = "cleaning_category";
  public static final String CLEANING_SCHEDULE = "cleaning_schedule";
  public static final String ACTIVE = "active";
  public static final String ESTIMATED_DURATION_MINUTES = "estimated_duration_minutes";

  private static final ColumnSpec NAME_COLUMN = new ColumnSpec(NAME, TEXT, true, NAME_MAX_LENGTH);

  public static final SheetSpec AREA_TYPES = new SheetSpec("AreaTypes", List.of(NAME_COLUMN));

  public static final SheetSpec CATEGORIES =
      new SheetSpec(
          "Categories",
          List.of(
              NAME_COLUMN,
              new ColumnSpec(CODE, TEXT, false, CODE_MAX_LENGTH),
              new ColumnSpec(SORT_ORDER, INTEGER, false, null),
              new ColumnSpec(CLEANING_AREA_TYPE, TEXT, true, null)));

  public static final SheetSpec PERFORMANCE_TYPES =
      new SheetSpec(
          "PerformanceTypes",
          List.of(
              NAME_COLUMN,
              new ColumnSpec(CLEANING_CATEGORY, TEXT, true, null),
              new ColumnSpec(CLEANING_SCHEDULE, SCHEDULE, false, null),
              new ColumnSpec(ACTIVE, BOOLEAN, false, null),
              new ColumnSpec(ESTIMATED_DURATION_MINUTES, POSITIVE_INTEGER, false, null)));

  /** The sheets in the order they are read and issues are sorted. */
  public static final List<SheetSpec> SHEETS = List.of(AREA_TYPES, CATEGORIES, PERFORMANCE_TYPES);

  private WorkbookSchema() {}

  /** Position of a sheet in {@link #SHEETS}, or -1 for {@code null} (file-level issues). */
  public static int sheetIndex(String sheetName) {
    for (int i = 0; i < SHEETS.size(); i++) {
      if (SHEETS.get(i).name().equals(sheetName)) {
        return i;
      }
    }
    return -1;
  }
}
