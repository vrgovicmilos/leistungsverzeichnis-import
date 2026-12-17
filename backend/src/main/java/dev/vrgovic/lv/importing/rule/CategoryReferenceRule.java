package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_CATEGORY;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/** A performance type's category must exist in the same file. */
public class CategoryReferenceRule implements CrossRowRule {

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    return References.unresolved(
        workbook,
        workbook.performanceTypes(),
        CLEANING_CATEGORY,
        workbook.categories(),
        IssueCode.CATEGORY_NOT_FOUND);
  }
}
