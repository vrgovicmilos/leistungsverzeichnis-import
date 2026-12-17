package dev.vrgovic.lv.importing.rule;

import com.ibm.icu.text.CollationKey;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reports every later occurrence of a value with the Excel row of its first occurrence. */
final class DuplicateValues {

  private DuplicateValues() {}

  static List<ValidationIssue> find(
      List<ParsedRow> rows, String column, IssueCode code, NameKeys keys) {
    List<ValidationIssue> issues = new ArrayList<>();
    Map<CollationKey, Integer> firstRow = new HashMap<>();
    for (ParsedRow row : rows) {
      String value = row.text(column);
      if (value == null) {
        continue;
      }
      Integer first = firstRow.putIfAbsent(keys.key(value), row.rowNumber());
      if (first != null) {
        issues.add(row.issue(code, column, Map.of("firstRow", first)));
      }
    }
    return issues;
  }
}
