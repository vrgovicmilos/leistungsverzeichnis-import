package dev.vrgovic.lv.importing.issue;

import java.util.Map;

/**
 * One finding in an uploaded workbook. Location fields that do not apply are {@code null}; {@code
 * row} is the row number as Excel shows it and {@code value} the original cell content as
 * displayed. {@code params} holds the values a localized message needs; there is no user-facing
 * text.
 */
public record ValidationIssue(
    IssueCode code,
    Severity severity,
    Check check,
    String sheet,
    Integer row,
    IssueColumn column,
    String value,
    Map<String, Object> params) {

  public ValidationIssue {
    params = Map.copyOf(params);
  }

  public static ValidationIssue of(
      IssueCode code,
      String sheet,
      Integer row,
      IssueColumn column,
      String value,
      Map<String, Object> params) {
    return new ValidationIssue(
        code, code.severity(), code.check(), sheet, row, column, value, params);
  }

  /** An issue about the file as a whole, without sheet, row or column. */
  public static ValidationIssue ofFile(IssueCode code, Map<String, Object> params) {
    return of(code, null, null, null, null, params);
  }
}
