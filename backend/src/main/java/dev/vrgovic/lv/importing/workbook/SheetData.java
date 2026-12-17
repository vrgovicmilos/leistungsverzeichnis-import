package dev.vrgovic.lv.importing.workbook;

import java.util.List;

/** The data rows of one contract sheet, in file order. */
public record SheetData(SheetSpec spec, List<RawRow> rows) {

  public SheetData {
    rows = List.copyOf(rows);
  }
}
