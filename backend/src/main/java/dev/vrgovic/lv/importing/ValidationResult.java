package dev.vrgovic.lv.importing;

import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;
import java.util.Optional;

/**
 * All issues of one validation run, ordered by sheet, row and column, plus the normalized draft.
 * The draft is empty when a FILE error made the content unreadable.
 */
public record ValidationResult(List<ValidationIssue> issues, Optional<ImportDraft> draft) {

  public ValidationResult {
    issues = List.copyOf(issues);
  }

  public boolean hasErrors() {
    return issues.stream().anyMatch(issue -> issue.severity() == Severity.ERROR);
  }
}
