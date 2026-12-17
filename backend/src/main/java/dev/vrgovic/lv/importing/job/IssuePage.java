package dev.vrgovic.lv.importing.job;

import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/** One page of a job's issues, in validation order. */
public record IssuePage(
    List<ValidationIssue> items, int page, int size, int totalItems, int totalPages) {

  public IssuePage {
    items = List.copyOf(items);
  }
}
