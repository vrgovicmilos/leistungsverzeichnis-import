package dev.vrgovic.lv.importing.workbook;

import java.util.Map;

/** A non-blank data row: its Excel row number and one cell per contract column. */
public record RawRow(int rowNumber, Map<String, RawCell> cells) {

  public RawRow {
    cells = Map.copyOf(cells);
  }
}
