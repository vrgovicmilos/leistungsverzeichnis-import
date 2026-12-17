package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A whole number in the 32-bit range (the catalog's INT columns): an Excel number without fraction
 * (3.0 is fine) or text of digits. Date-formatted numbers are rejected.
 */
public class IntegerRule implements FieldRule {

  private static final Pattern DIGITS = Pattern.compile("-?\\d{1,10}");
  private static final Map<String, Object> PARAMS =
      Map.of("min", Integer.MIN_VALUE, "max", Integer.MAX_VALUE);

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    return switch (cell.kind()) {
      case NUMBER -> fromNumber(cell);
      case TEXT -> fromText(cell.text());
      default -> invalid();
    };
  }

  private static FieldOutcome fromNumber(RawCell cell) {
    double number = cell.number();
    if (cell.dateFormatted()
        || number != Math.rint(number)
        || number < Integer.MIN_VALUE
        || number > Integer.MAX_VALUE) {
      return invalid();
    }
    return FieldOutcome.next((int) number);
  }

  private static FieldOutcome fromText(String text) {
    if (!DIGITS.matcher(text).matches()) {
      return invalid();
    }
    long number = Long.parseLong(text);
    if (number < Integer.MIN_VALUE || number > Integer.MAX_VALUE) {
      return invalid();
    }
    return FieldOutcome.next((int) number);
  }

  private static FieldOutcome invalid() {
    return FieldOutcome.invalid(IssueCode.INTEGER_INVALID, PARAMS);
  }
}
