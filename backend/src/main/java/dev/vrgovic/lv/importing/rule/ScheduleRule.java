package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.catalog.CleaningSchedule;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One of the catalog's cleaning schedules, ignoring case. */
public class ScheduleRule implements FieldRule {

  private static final List<String> ALLOWED =
      Arrays.stream(CleaningSchedule.values()).map(Enum::name).toList();

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    String upper = cell.text().toUpperCase(Locale.ROOT);
    if (cell.kind() != RawCell.Kind.TEXT || !ALLOWED.contains(upper)) {
      return FieldOutcome.invalid(IssueCode.SCHEDULE_INVALID, Map.of("allowed", ALLOWED));
    }
    return FieldOutcome.next(CleaningSchedule.valueOf(upper));
  }
}
