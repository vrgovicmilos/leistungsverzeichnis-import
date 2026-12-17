package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import java.util.Map;

/** An integer parsed by {@link IntegerRule} must be greater than 0. */
public class PositiveRule implements FieldRule {

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    if ((Integer) value <= 0) {
      return FieldOutcome.invalid(IssueCode.VALUE_NOT_POSITIVE, Map.of("min", 1));
    }
    return FieldOutcome.next(value);
  }
}
