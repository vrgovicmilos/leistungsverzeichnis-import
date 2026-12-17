package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.workbook.ColumnSpec;
import java.util.ArrayList;
import java.util.List;

/** Builds the rule chain of a column from its contract. A new field rule is added here. */
public final class FieldRules {

  private FieldRules() {}

  public static List<FieldRule> forColumn(ColumnSpec column) {
    List<FieldRule> rules = new ArrayList<>();
    rules.add(new NoFormulaRule());
    rules.add(new RequiredRule(column.required()));
    switch (column.type()) {
      case TEXT -> rules.add(new TextRule(column.maxLength()));
      case INTEGER -> rules.add(new IntegerRule());
      case POSITIVE_INTEGER -> {
        rules.add(new IntegerRule());
        rules.add(new PositiveRule());
      }
      case SCHEDULE -> rules.add(new ScheduleRule());
      case BOOLEAN -> rules.add(new BooleanRule());
    }
    return List.copyOf(rules);
  }
}
