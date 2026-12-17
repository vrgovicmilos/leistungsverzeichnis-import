package dev.vrgovic.lv.importing.rule;

import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;

/**
 * A rule over all rows of the file, run after every sheet is read so row and sheet order never
 * matter. A new business rule is a new implementation registered in {@code ImportValidator}.
 */
public interface CrossRowRule {

  List<ValidationIssue> check(ParsedWorkbook workbook);
}
