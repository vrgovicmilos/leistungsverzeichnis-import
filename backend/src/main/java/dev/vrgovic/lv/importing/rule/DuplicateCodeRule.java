package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CODE;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/** Category codes are unique; blank codes do not count. */
public class DuplicateCodeRule implements CrossRowRule {

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    return DuplicateValues.find(
        workbook.categories(), CODE, IssueCode.CODE_DUPLICATE, workbook.keys());
  }
}
