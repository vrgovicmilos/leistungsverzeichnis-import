package dev.vrgovic.lv.importing.rule;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.NAME;

import com.ibm.icu.text.CollationKey;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reports parent rows that no child row references. */
final class Unused {

  private Unused() {}

  static List<ValidationIssue> parents(
      ParsedWorkbook workbook,
      List<ParsedRow> parents,
      List<ParsedRow> children,
      String referenceColumn,
      IssueCode code) {
    Set<CollationKey> referenced = new HashSet<>();
    for (ParsedRow child : children) {
      String reference = child.text(referenceColumn);
      if (reference != null) {
        referenced.add(workbook.keys().key(reference));
      }
    }
    List<ValidationIssue> issues = new ArrayList<>();
    for (ParsedRow parent : parents) {
      String name = parent.text(NAME);
      if (name != null && !referenced.contains(workbook.keys().key(name))) {
        issues.add(parent.issue(code, NAME, Map.of()));
      }
    }
    return issues;
  }
}
