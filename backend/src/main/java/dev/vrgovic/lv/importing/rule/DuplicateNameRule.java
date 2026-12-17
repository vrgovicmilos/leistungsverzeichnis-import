package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.NAME;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.ArrayList;
import java.util.List;

/** Names are unique per sheet, compared like the database collation. */
public class DuplicateNameRule implements CrossRowRule {

  @Override
  public List<ValidationIssue> check(ParsedWorkbook workbook) {
    List<ValidationIssue> issues = new ArrayList<>();
    for (List<ParsedRow> rows :
        List.of(workbook.areaTypes(), workbook.categories(), workbook.performanceTypes())) {
      issues.addAll(DuplicateValues.find(rows, NAME, IssueCode.NAME_DUPLICATE, workbook.keys()));
    }
    return issues;
  }
}
