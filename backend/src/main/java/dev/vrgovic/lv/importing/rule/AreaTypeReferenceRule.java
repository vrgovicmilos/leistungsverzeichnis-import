package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_AREA_TYPE;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/** A category's area type must exist in the same file. */
public class AreaTypeReferenceRule implements CrossRowRule {

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    return References.unresolved(
        workbook,
        workbook.categories(),
        CLEANING_AREA_TYPE,
        workbook.areaTypes(),
        IssueCode.AREA_TYPE_NOT_FOUND);
  }
}
