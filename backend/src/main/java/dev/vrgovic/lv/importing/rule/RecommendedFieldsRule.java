package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.ACTIVE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_SCHEDULE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.ESTIMATED_DURATION_MINUTES;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Warns about blank schedule, active flag or duration of a performance type. A field with a FORMAT
 * error already has an issue and gets no warning.
 */
public class RecommendedFieldsRule implements CrossRowRule {

  private static final List<String> RECOMMENDED =
      List.of(CLEANING_SCHEDULE, ACTIVE, ESTIMATED_DURATION_MINUTES);

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    List<ValidationIssue> issues = new ArrayList<>();
    for (ParsedRow row : workbook.performanceTypes()) {
      for (String column : RECOMMENDED) {
        if (row.cell(column).isEmpty()) {
          issues.add(row.issue(IssueCode.VALUE_RECOMMENDED, column, Map.of()));
        }
      }
    }
    return issues;
  }
}
