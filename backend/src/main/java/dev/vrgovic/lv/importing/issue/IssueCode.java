package dev.vrgovic.lv.importing.issue;

import static dev.vrgovic.lv.importing.issue.Check.COMPLETENESS;
import static dev.vrgovic.lv.importing.issue.Check.DUPLICATES;
import static dev.vrgovic.lv.importing.issue.Check.FILE;
import static dev.vrgovic.lv.importing.issue.Check.FORMAT;
import static dev.vrgovic.lv.importing.issue.Check.REFERENCES;
import static dev.vrgovic.lv.importing.issue.Check.REQUIRED;
import static dev.vrgovic.lv.importing.issue.Severity.ERROR;
import static dev.vrgovic.lv.importing.issue.Severity.WARNING;

/**
 * Stable validation issue codes. Each code has a fixed severity and check; the frontend maps the
 * code to a localized message.
 */
public enum IssueCode {
  FILE_NOT_XLSX(ERROR, FILE),
  FILE_UNREADABLE(ERROR, FILE),
  SHEET_MISSING(ERROR, FILE),
  COLUMN_MISSING(ERROR, FILE),
  COLUMN_DUPLICATE(ERROR, FILE),
  COLUMN_UNKNOWN(WARNING, FILE),
  FILE_NO_DATA(ERROR, FILE),
  FILE_TOO_MANY_ROWS(ERROR, FILE),

  VALUE_REQUIRED(ERROR, REQUIRED),

  FORMULA_NOT_ALLOWED(ERROR, FORMAT),
  INTEGER_INVALID(ERROR, FORMAT),
  VALUE_NOT_POSITIVE(ERROR, FORMAT),
  SCHEDULE_INVALID(ERROR, FORMAT),
  BOOLEAN_INVALID(ERROR, FORMAT),
  VALUE_TOO_LONG(ERROR, FORMAT),

  NAME_DUPLICATE(ERROR, DUPLICATES),
  CODE_DUPLICATE(ERROR, DUPLICATES),

  AREA_TYPE_NOT_FOUND(ERROR, REFERENCES),
  CATEGORY_NOT_FOUND(ERROR, REFERENCES),

  VALUE_RECOMMENDED(WARNING, COMPLETENESS),
  CATEGORY_WITHOUT_PERFORMANCE_TYPES(WARNING, COMPLETENESS),
  AREA_TYPE_WITHOUT_CATEGORIES(WARNING, COMPLETENESS);

  private final Severity severity;
  private final Check check;

  IssueCode(Severity severity, Check check) {
    this.severity = severity;
    this.check = check;
  }

  public Severity severity() {
    return severity;
  }

  public Check check() {
    return check;
  }
}
