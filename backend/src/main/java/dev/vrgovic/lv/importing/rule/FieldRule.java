package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.workbook.RawCell;

/**
 * A check on one cell. Rules of a column run as a chain; each receives the value parsed so far (the
 * normalized text for the first rule).
 */
public interface FieldRule {

  FieldOutcome apply(RawCell cell, Object value);
}
