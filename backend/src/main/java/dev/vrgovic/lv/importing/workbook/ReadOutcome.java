package dev.vrgovic.lv.importing.workbook;

import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;
import java.util.Optional;

/**
 * What the reader found: FILE issues, and the sheets' rows unless a FILE error stops validation.
 */
public record ReadOutcome(List<ValidationIssue> issues, Optional<List<SheetData>> sheets) {

  public ReadOutcome {
    issues = List.copyOf(issues);
  }
}
