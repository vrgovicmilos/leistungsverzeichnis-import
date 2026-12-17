package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_CATEGORY;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/** Warns about categories that no performance type references. */
public class UnusedCategoryRule implements CrossRowRule {

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    return Unused.parents(
        workbook,
        workbook.categories(),
        workbook.performanceTypes(),
        CLEANING_CATEGORY,
        IssueCode.CATEGORY_WITHOUT_PERFORMANCE_TYPES);
  }
}
