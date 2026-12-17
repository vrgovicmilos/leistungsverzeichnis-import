package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import java.util.Map;

/** A blank required field is an error; a blank optional field ends the chain with no value. */
public class RequiredRule implements FieldRule {

  private final boolean required;

  public RequiredRule(boolean required) {
    this.required = required;
  }

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    if (!cell.isBlank()) {
      return FieldOutcome.next(value);
    }
    return required
        ? FieldOutcome.invalid(IssueCode.VALUE_REQUIRED, Map.of())
        : new FieldOutcome.Done(null);
  }
}
