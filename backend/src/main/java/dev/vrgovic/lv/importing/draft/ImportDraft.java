package dev.vrgovic.lv.importing.draft;

import java.util.List;

/**
 * The normalized content of a workbook, in file order. Only meaningful when the validation result
 * has no errors.
 */
public record ImportDraft(
    List<AreaTypeDraft> areaTypes,
    List<CategoryDraft> categories,
    List<PerformanceTypeDraft> performanceTypes) {

  public ImportDraft {
    areaTypes = List.copyOf(areaTypes);
    categories = List.copyOf(categories);
    performanceTypes = List.copyOf(performanceTypes);
  }

  public int rowCount() {
    return areaTypes.size() + categories.size() + performanceTypes.size();
  }
}
