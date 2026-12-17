package dev.vrgovic.lv.importing.workbook;

import org.apache.poi.ss.util.CellReference;

/**
 * One cell of a mapped column, read without interpretation.
 *
 * @param column the contract column name
 * @param columnIndex zero-based Excel column index
 * @param kind the cell type
 * @param displayed the original content as displayed (cached result for formulas), not trimmed
 * @param text {@code displayed} trimmed and NFC-normalized
 * @param number the numeric value for NUMBER cells
 * @param bool the value for BOOLEAN cells
 * @param dateFormatted whether a NUMBER cell has a date format
 * @param formula the formula text for FORMULA cells
 */
public record RawCell(
    String column,
    int columnIndex,
    Kind kind,
    String displayed,
    String text,
    double number,
    boolean bool,
    boolean dateFormatted,
    String formula) {

  public enum Kind {
    BLANK,
    TEXT,
    NUMBER,
    BOOLEAN,
    FORMULA
  }

  public static RawCell blank(String column, int columnIndex) {
    return new RawCell(column, columnIndex, Kind.BLANK, "", "", 0, false, false, null);
  }

  /** Blank after trimming. A formula cell is never blank. */
  public boolean isBlank() {
    return kind != Kind.FORMULA && text.isEmpty();
  }

  public String letter() {
    return CellReference.convertNumToColString(columnIndex);
  }
}
