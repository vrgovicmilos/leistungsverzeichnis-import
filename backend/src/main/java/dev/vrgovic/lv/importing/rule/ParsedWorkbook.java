package dev.vrgovic.lv.importing.rule;

import com.ibm.icu.text.CollationKey;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** All parsed rows of the three sheets, plus the name comparison used by cross-row rules. */
public record ParsedWorkbook(
    List<ParsedRow> areaTypes,
    List<ParsedRow> categories,
    List<ParsedRow> performanceTypes,
    NameKeys keys) {

  public ParsedWorkbook {
    areaTypes = List.copyOf(areaTypes);
    categories = List.copyOf(categories);
    performanceTypes = List.copyOf(performanceTypes);
  }

  /**
   * The first row for each distinct value of a column (blank and invalid cells skipped), keyed by
   * {@link NameKeys}. Used to resolve references and to find duplicates.
   */
  public Map<CollationKey, ParsedRow> firstRowsBy(List<ParsedRow> rows, String column) {
    Map<CollationKey, ParsedRow> first = new HashMap<>();
    for (ParsedRow row : rows) {
      String value = row.text(column);
      if (value != null) {
        first.putIfAbsent(keys.key(value), row);
      }
    }
    return first;
  }
}
