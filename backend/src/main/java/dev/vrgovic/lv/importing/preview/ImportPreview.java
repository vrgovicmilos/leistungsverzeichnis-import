package dev.vrgovic.lv.importing.preview;

import java.util.List;

/**
 * What committing a file would change in a tenant's catalog, per entity type. Computed at upload,
 * stored with the import job and never recomputed on read.
 */
public record ImportPreview(
    EntityPreview areaTypes,
    EntityPreview categories,
    EntityPreview performanceTypes,
    boolean hasRemovals) {

  /**
   * {@code created} and {@code updated} in file order, {@code removed} in catalog read order;
   * unchanged records are only counted.
   */
  public record EntityPreview(
      List<String> created, List<UpdatedRecord> updated, int unchanged, List<String> removed) {

    public EntityPreview {
      created = List.copyOf(created);
      updated = List.copyOf(updated);
      removed = List.copyOf(removed);
    }
  }

  /** A matched record with at least one changed field; {@code name} is the name in the file. */
  public record UpdatedRecord(String name, List<FieldChange> changes) {

    public UpdatedRecord {
      changes = List.copyOf(changes);
    }
  }

  /** One changed field, named as in the API; empty values are {@code null}. */
  public record FieldChange(String field, Object from, Object to) {}

  public int removals() {
    return areaTypes.removed().size()
        + categories.removed().size()
        + performanceTypes.removed().size();
  }
}
