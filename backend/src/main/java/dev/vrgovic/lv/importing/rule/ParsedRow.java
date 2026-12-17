package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.IssueColumn;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.Map;

/** A data row after field rules ran, keyed by contract column name. */
public record ParsedRow(String sheet, int rowNumber, Map<String, ParsedCell> cells) {

  public ParsedRow {
    cells = Map.copyOf(cells);
  }

  public ParsedCell cell(String column) {
    return cells.get(column);
  }

  /** The parsed text of a column, or {@code null} when blank or invalid. */
  public String text(String column) {
    return (String) cell(column).value();
  }

  /** An issue located at one cell of this row, with the cell's displayed value. */
  public ValidationIssue issue(IssueCode code, String column, Map<String, Object> params) {
    ParsedCell cell = cell(column);
    return ValidationIssue.of(
        code,
        sheet,
        rowNumber,
        new IssueColumn(column, cell.raw().letter()),
        cell.raw().displayed(),
        params);
  }
}
