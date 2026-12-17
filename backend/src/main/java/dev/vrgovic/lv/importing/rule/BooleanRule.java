package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An Excel boolean, or one of true/false/ja/nein/wahr/falsch ignoring case ("wahr"/"falsch" is how
 * German Excel shows booleans). Numbers are rejected: 1 or 0 may be a value meant for another
 * column.
 */
public class BooleanRule implements FieldRule {

  private static final List<String> TRUE = List.of("true", "ja", "wahr");
  private static final List<String> FALSE = List.of("false", "nein", "falsch");
  private static final List<String> ALLOWED =
      List.of("true", "false", "ja", "nein", "wahr", "falsch");

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    if (cell.kind() == RawCell.Kind.BOOLEAN) {
      return FieldOutcome.next(cell.bool());
    }
    if (cell.kind() == RawCell.Kind.TEXT) {
      String lower = cell.text().toLowerCase(Locale.ROOT);
      if (TRUE.contains(lower)) {
        return FieldOutcome.next(true);
      }
      if (FALSE.contains(lower)) {
        return FieldOutcome.next(false);
      }
    }
    return FieldOutcome.invalid(IssueCode.BOOLEAN_INVALID, Map.of("allowed", ALLOWED));
  }
}
