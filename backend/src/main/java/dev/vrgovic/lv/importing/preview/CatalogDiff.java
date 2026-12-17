package dev.vrgovic.lv.importing.preview;

import com.ibm.icu.text.CollationKey;
import dev.vrgovic.lv.catalog.CatalogChanges;
import dev.vrgovic.lv.catalog.CatalogChanges.Changes;
import dev.vrgovic.lv.catalog.CatalogChanges.Update;
import dev.vrgovic.lv.catalog.CatalogSnapshot;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.PerformanceTypeView;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.preview.ImportPreview.EntityPreview;
import dev.vrgovic.lv.importing.preview.ImportPreview.FieldChange;
import dev.vrgovic.lv.importing.preview.ImportPreview.UpdatedRecord;
import dev.vrgovic.lv.importing.rule.NameKeys;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Compares a valid import draft with a tenant's catalog. Records of one entity type are matched by
 * name with the validation's comparison key (ignoring case, not accents); there is no other key, so
 * a rename is one removal plus one creation. {@code name} and {@code code} compare exactly, so a
 * new spelling is an update; references compare by key, so a parent's new spelling does not change
 * its children. Pure logic; create one per comparison ({@link NameKeys} is not thread-safe).
 */
public final class CatalogDiff {

  /** The preview to show and the matching write command for the catalog. */
  public record Result(ImportPreview preview, CatalogChanges changes) {}

  private final NameKeys keys = new NameKeys();

  public Result compute(CatalogSnapshot catalog, ImportDraft draft) {
    Part<AreaTypeView> areaTypes =
        diff(
            catalog.areaTypes(),
            draft.areaTypes().stream().map(a -> new AreaTypeView(a.name())).toList(),
            AreaTypeView::name,
            (from, to) -> {
              List<FieldChange> changes = new ArrayList<>();
              exact(changes, "name", from.name(), to.name());
              return changes;
            });
    Part<CategoryView> categories =
        diff(
            catalog.categories(),
            draft.categories().stream()
                .map(c -> new CategoryView(c.name(), c.code(), c.sortOrder(), c.cleaningAreaType()))
                .toList(),
            CategoryView::name,
            (from, to) -> {
              List<FieldChange> changes = new ArrayList<>();
              exact(changes, "name", from.name(), to.name());
              exact(changes, "code", from.code(), to.code());
              exact(changes, "sortOrder", from.sortOrder(), to.sortOrder());
              reference(
                  changes, "cleaningAreaType", from.cleaningAreaType(), to.cleaningAreaType());
              return changes;
            });
    Part<PerformanceTypeView> performanceTypes =
        diff(
            catalog.performanceTypes(),
            draft.performanceTypes().stream()
                .map(p ->
                    new PerformanceTypeView(
                        p.name(),
                        p.cleaningCategory(),
                        p.cleaningSchedule(),
                        p.active(),
                        p.estimatedDurationMinutes()))
                .toList(),
            PerformanceTypeView::name,
            (from, to) -> {
              List<FieldChange> changes = new ArrayList<>();
              exact(changes, "name", from.name(), to.name());
              reference(
                  changes, "cleaningCategory", from.cleaningCategory(), to.cleaningCategory());
              exact(changes, "cleaningSchedule", from.cleaningSchedule(), to.cleaningSchedule());
              exact(changes, "active", from.active(), to.active());
              exact(
                  changes,
                  "estimatedDurationMinutes",
                  from.estimatedDurationMinutes(),
                  to.estimatedDurationMinutes());
              return changes;
            });
    boolean hasRemovals =
        !areaTypes.preview().removed().isEmpty()
            || !categories.preview().removed().isEmpty()
            || !performanceTypes.preview().removed().isEmpty();
    return new Result(
        new ImportPreview(
            areaTypes.preview(), categories.preview(), performanceTypes.preview(), hasRemovals),
        new CatalogChanges(areaTypes.changes(), categories.changes(), performanceTypes.changes()));
  }

  private record Part<V>(EntityPreview preview, Changes<V> changes) {}

  private <V> Part<V> diff(
      List<V> current,
      List<V> desired,
      Function<V, String> name,
      BiFunction<V, V, List<FieldChange>> compare) {
    Map<CollationKey, V> currentByKey = new LinkedHashMap<>();
    for (V record : current) {
      currentByKey.put(keys.key(name.apply(record)), record);
    }
    Set<CollationKey> matched = new HashSet<>();
    List<String> created = new ArrayList<>();
    List<V> createdValues = new ArrayList<>();
    List<UpdatedRecord> updated = new ArrayList<>();
    List<Update<V>> updates = new ArrayList<>();
    int unchanged = 0;
    for (V record : desired) {
      CollationKey key = keys.key(name.apply(record));
      V existing = currentByKey.get(key);
      if (existing == null) {
        created.add(name.apply(record));
        createdValues.add(record);
        continue;
      }
      matched.add(key);
      List<FieldChange> changes = compare.apply(existing, record);
      if (changes.isEmpty()) {
        unchanged++;
      } else {
        updated.add(new UpdatedRecord(name.apply(record), changes));
        updates.add(new Update<>(name.apply(existing), record));
      }
    }
    List<String> removed = new ArrayList<>();
    currentByKey.forEach((key, record) -> {
      if (!matched.contains(key)) {
        removed.add(name.apply(record));
      }
    });
    return new Part<>(
        new EntityPreview(created, updated, unchanged, removed),
        new Changes<>(createdValues, updates, removed));
  }

  private static void exact(List<FieldChange> changes, String field, Object from, Object to) {
    if (!Objects.equals(from, to)) {
      changes.add(new FieldChange(field, from, to));
    }
  }

  private void reference(List<FieldChange> changes, String field, String from, String to) {
    boolean same = from == null || to == null ? from == to : keys.key(from).equals(keys.key(to));
    if (!same) {
      changes.add(new FieldChange(field, from, to));
    }
  }
}
