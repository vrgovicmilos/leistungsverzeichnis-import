package dev.vrgovic.lv.importing.rule;

import com.ibm.icu.text.CollationKey;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import dev.vrgovic.lv.importing.workbook.WorkbookSchema;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reports references that name no row of the target sheet. */
final class References {

  private References() {}

  static List<ValidationIssue> unresolved(
      ParsedWorkbook workbook,
      List<ParsedRow> rows,
      String column,
      List<ParsedRow> targets,
      IssueCode code) {
    Map<CollationKey, ParsedRow> byName = workbook.firstRowsBy(targets, WorkbookSchema.NAME);
    List<ValidationIssue> issues = new ArrayList<>();
    for (ParsedRow row : rows) {
      String reference = row.text(column);
      if (reference != null && !byName.containsKey(workbook.keys().key(reference))) {
        issues.add(row.issue(code, column, Map.of("name", reference)));
      }
    }
    return issues;
  }
}
