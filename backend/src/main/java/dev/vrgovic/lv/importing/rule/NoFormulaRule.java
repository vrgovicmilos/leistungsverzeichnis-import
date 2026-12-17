package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.workbook.RawCell;
import java.util.Map;

/** Cells must hold plain values, not formulas. */
public class NoFormulaRule implements FieldRule {

  @Override
  public FieldOutcome apply(RawCell cell, Object value) {
    if (cell.kind() == RawCell.Kind.FORMULA) {
      return FieldOutcome.invalid(IssueCode.FORMULA_NOT_ALLOWED, Map.of("formula", cell.formula()));
    }
    return FieldOutcome.next(value);
  }
}
