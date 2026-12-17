package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_AREA_TYPE;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/** Warns about area types that no category references. */
public class UnusedAreaTypeRule implements CrossRowRule {

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    return Unused.parents(
        workbook,
        workbook.areaTypes(),
        workbook.categories(),
        CLEANING_AREA_TYPE,
        IssueCode.AREA_TYPE_WITHOUT_CATEGORIES);
  }
}
