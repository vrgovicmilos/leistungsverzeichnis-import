package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.workbook.RawCell;

/**
 * A cell after its field rules ran: the parsed value ({@code null} when blank or invalid) and
 * whether a field rule reported an issue.
 */
public record ParsedCell(RawCell raw, Object value, boolean invalid) {

  /** Blank and without a field issue. */
  public boolean isEmpty() {
    return value == null && !invalid;
  }
}
