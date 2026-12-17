package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import dev.vrgovic.lv.importing.workbook.Text;
import java.util.Map;

/** Text with an optional maximum length, counted in Unicode characters like MySQL does. */
public class TextRule implements FieldRule {

  private final Integer maxLength;

  public TextRule(Integer maxLength) {
    this.maxLength = maxLength;
  }

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    String text = cell.text();
    int length = Text.length(text);
    if (maxLength != null && length > maxLength) {
      return FieldOutcome.invalid(
          IssueCode.VALUE_TOO_LONG, Map.of("maxLength", maxLength, "length", length));
    }
    return FieldOutcome.next(text);
  }
}
