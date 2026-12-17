package dev.vrgovic.lv.catalog;

import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.PerformanceTypeView;
import java.util.List;

/**
 * Everything one commit writes to a tenant's catalog. Existing records are addressed by their name
 * exactly as stored (as {@link CatalogService#read} returned it); references in the new values name
 * the referenced record by its name after the commit.
 */
public record CatalogChanges(
    Changes<AreaTypeView> areaTypes,
    Changes<CategoryView> categories,
    Changes<PerformanceTypeView> performanceTypes) {

  /** The changes of one entity type. */
  public record Changes<T>(List<T> created, List<Update<T>> updated, List<String> removed) {

    public Changes {
      created = List.copyOf(created);
      updated = List.copyOf(updated);
      removed = List.copyOf(removed);
    }

    public static <T> Changes<T> none() {
      return new Changes<>(List.of(), List.of(), List.of());
    }

    public int removals() {
      return removed.size();
    }
  }

  /** The record stored as {@code currentName} gets all fields of {@code values}. */
  public record Update<T>(String currentName, T values) {}

  public int removals() {
    return areaTypes.removals() + categories.removals() + performanceTypes.removals();
  }
}
