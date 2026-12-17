package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import java.util.Map;

/** The result of one field rule. */
public sealed interface FieldOutcome {

  /** The value is fine so far; the next rule in the chain runs with it. */
  record Next(Object value) implements FieldOutcome {}

  /** The value is final (e.g. a blank optional field); later rules are skipped. */
  record Done(Object value) implements FieldOutcome {}

  /** The value is invalid; later rules are skipped and the parsed value is {@code null}. */
  record Invalid(IssueCode code, Map<String, Object> params) implements FieldOutcome {}

  static FieldOutcome next(Object value) {
    return new Next(value);
  }

  static FieldOutcome invalid(IssueCode code, Map<String, Object> params) {
    return new Invalid(code, params);
  }
}
