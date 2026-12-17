package dev.vrgovic.lv.importing.job;

import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Issue counts by severity, and per check and severity in check order (ERROR before WARNING), so
 * the UI can group issues by check.
 */
public record IssueSummary(int errors, int warnings, List<CheckCount> byCheck) {

  public record CheckCount(Check check, Severity severity, int count) {}

  public IssueSummary {
    byCheck = List.copyOf(byCheck);
  }

  static IssueSummary of(List<ValidationIssue> issues) {
    Map<Check, Map<Severity, Integer>> counts = new EnumMap<>(Check.class);
    for (ValidationIssue issue : issues) {
      counts
          .computeIfAbsent(issue.check(), check -> new EnumMap<>(Severity.class))
          .merge(issue.severity(), 1, Integer::sum);
    }
    List<CheckCount> byCheck = new ArrayList<>();
    counts.forEach((check, bySeverity) ->
        bySeverity.forEach(
            (severity, count) -> byCheck.add(new CheckCount(check, severity, count))));
    int errors = (int) issues.stream().filter(i -> i.severity() == Severity.ERROR).count();
    return new IssueSummary(errors, issues.size() - errors, byCheck);
  }
}
