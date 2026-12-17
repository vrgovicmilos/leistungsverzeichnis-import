package dev.vrgovic.lv.catalog;

import java.util.List;

/**
 * A tenant's whole catalog at one point in time. References are given by the referenced record's
 * name; empty optional fields are {@code null}.
 */
public record CatalogSnapshot(
    List<AreaTypeView> areaTypes,
    List<CategoryView> categories,
    List<PerformanceTypeView> performanceTypes) {

  public CatalogSnapshot {
    areaTypes = List.copyOf(areaTypes);
    categories = List.copyOf(categories);
    performanceTypes = List.copyOf(performanceTypes);
  }

  public record AreaTypeView(String name) {}

  public record CategoryView(
      String name, String code, Integer sortOrder, String cleaningAreaType) {}

  public record PerformanceTypeView(
      String name,
      String cleaningCategory,
      CleaningSchedule cleaningSchedule,
      Boolean active,
      Integer estimatedDurationMinutes) {}
}
