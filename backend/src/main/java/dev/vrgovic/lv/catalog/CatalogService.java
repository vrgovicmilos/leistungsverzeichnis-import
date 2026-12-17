package dev.vrgovic.lv.catalog;

import dev.vrgovic.lv.catalog.CatalogChanges.Changes;
import dev.vrgovic.lv.catalog.CatalogChanges.Update;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.PerformanceTypeView;
import dev.vrgovic.lv.tenancy.TenantId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The only public entry point to the catalog tables. */
@Service
public class CatalogService {

  private final CleaningAreaTypeRepository areaTypes;
  private final CleaningCategoryRepository categories;
  private final CleaningPerformanceTypeRepository performanceTypes;
  private final CatalogStateRepository states;

  CatalogService(
      CleaningAreaTypeRepository areaTypes,
      CleaningCategoryRepository categories,
      CleaningPerformanceTypeRepository performanceTypes,
      CatalogStateRepository states) {
    this.areaTypes = areaTypes;
    this.categories = categories;
    this.performanceTypes = performanceTypes;
    this.states = states;
  }

  /**
   * Reads the tenant's whole catalog. One read-only transaction, so the three lists come from the
   * same database snapshot.
   */
  @Transactional(readOnly = true)
  public CatalogSnapshot read(TenantId tenant) {
    long tenantId = tenant.value();
    return new CatalogSnapshot(
        areaTypes.findByTenantIdOrderByNameAsc(tenantId).stream()
            .map(a -> new AreaTypeView(a.getName()))
            .toList(),
        categories.findForReading(tenantId).stream()
            .map(c ->
                new CategoryView(
                    c.getName(), c.getCode(), c.getSortOrder(), c.getCleaningAreaType().getName()))
            .toList(),
        performanceTypes.findForReading(tenantId).stream()
            .map(p ->
                new PerformanceTypeView(
                    p.getName(),
                    p.getCleaningCategory().getName(),
                    p.getCleaningSchedule(),
                    p.getActive(),
                    p.getEstimatedDurationMinutes()))
            .toList());
  }

  /**
   * Reads the catalog and its version in one read-only transaction, so both come from the same
   * database snapshot. Before the first commit the version is 0.
   */
  @Transactional(readOnly = true)
  public VersionedCatalog readVersioned(TenantId tenant) {
    long version = states.findById(tenant.value()).map(CatalogState::getVersion).orElse(0L);
    return new VersionedCatalog(version, read(tenant));
  }

  /**
   * Locks the tenant's catalog for writing until the caller's transaction ends and returns its
   * current version. Call it first in the transaction: later plain reads then see the latest
   * committed catalog, and concurrent writers for the same tenant wait here.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public long lockForWrite(TenantId tenant) {
    states.createIfMissing(tenant.value());
    return lockedState(tenant).getVersion();
  }

  /**
   * Applies the changes and increments the version; requires {@link #lockForWrite} earlier in the
   * same transaction. Each phase is flushed on its own, because Hibernate runs all inserts of a
   * flush before its updates and deletes: codes that change or belong to removed categories are
   * cleared first (so codes can be swapped under the unique key), then parents before children are
   * inserted and updated, then children before parents are deleted.
   *
   * @return the new version
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public long apply(TenantId tenant, CatalogChanges changes) {
    long tenantId = tenant.value();
    Map<String, CleaningAreaType> areaTypesByName =
        byName(areaTypes.findByTenantIdOrderByNameAsc(tenantId), CleaningAreaType::getName);
    Map<String, CleaningCategory> categoriesByName =
        byName(categories.findByTenantId(tenantId), CleaningCategory::getName);
    Map<String, CleaningPerformanceType> performanceTypesByName =
        byName(performanceTypes.findByTenantId(tenantId), CleaningPerformanceType::getName);

    clearCodes(changes.categories(), categoriesByName);
    categories.flush();

    Map<String, CleaningAreaType> finalAreaTypes = new HashMap<>(areaTypesByName);
    for (AreaTypeView created : changes.areaTypes().created()) {
      finalAreaTypes.put(
          created.name(), areaTypes.save(new CleaningAreaType(tenantId, created.name())));
    }
    for (Update<AreaTypeView> update : changes.areaTypes().updated()) {
      CleaningAreaType areaType = existing(areaTypesByName, update.currentName());
      areaType.rename(update.values().name());
      finalAreaTypes.remove(update.currentName());
      finalAreaTypes.put(update.values().name(), areaType);
    }
    areaTypes.flush();

    Map<String, CleaningCategory> finalCategories = new HashMap<>(categoriesByName);
    for (CategoryView created : changes.categories().created()) {
      CleaningCategory category =
          new CleaningCategory(
              tenantId,
              created.name(),
              created.code(),
              created.sortOrder(),
              existing(finalAreaTypes, created.cleaningAreaType()));
      finalCategories.put(created.name(), categories.save(category));
    }
    for (Update<CategoryView> update : changes.categories().updated()) {
      CleaningCategory category = existing(categoriesByName, update.currentName());
      CategoryView values = update.values();
      category.update(
          values.name(),
          values.code(),
          values.sortOrder(),
          existing(finalAreaTypes, values.cleaningAreaType()));
      finalCategories.remove(update.currentName());
      finalCategories.put(values.name(), category);
    }
    categories.flush();

    for (PerformanceTypeView created : changes.performanceTypes().created()) {
      performanceTypes.save(
          new CleaningPerformanceType(
              tenantId,
              created.name(),
              existing(finalCategories, created.cleaningCategory()),
              created.cleaningSchedule(),
              created.active(),
              created.estimatedDurationMinutes()));
    }
    for (Update<PerformanceTypeView> update : changes.performanceTypes().updated()) {
      PerformanceTypeView values = update.values();
      existing(performanceTypesByName, update.currentName())
          .update(
              values.name(),
              existing(finalCategories, values.cleaningCategory()),
              values.cleaningSchedule(),
              values.active(),
              values.estimatedDurationMinutes());
    }
    performanceTypes.flush();

    for (String name : changes.performanceTypes().removed()) {
      performanceTypes.delete(existing(performanceTypesByName, name));
    }
    performanceTypes.flush();
    for (String name : changes.categories().removed()) {
      categories.delete(existing(categoriesByName, name));
    }
    categories.flush();
    for (String name : changes.areaTypes().removed()) {
      areaTypes.delete(existing(areaTypesByName, name));
    }
    areaTypes.flush();

    CatalogState state = lockedState(tenant);
    state.incrementVersion();
    return state.getVersion();
  }

  private static void clearCodes(
      Changes<CategoryView> changes, Map<String, CleaningCategory> categoriesByName) {
    Set<String> clear = new HashSet<>(changes.removed());
    for (Update<CategoryView> update : changes.updated()) {
      CleaningCategory category = existing(categoriesByName, update.currentName());
      if (!Objects.equals(category.getCode(), update.values().code())) {
        clear.add(update.currentName());
      }
    }
    for (String name : clear) {
      CleaningCategory category = existing(categoriesByName, name);
      if (category.getCode() != null) {
        category.clearCode();
      }
    }
  }

  private CatalogState lockedState(TenantId tenant) {
    return states
        .findForUpdate(tenant.value())
        .orElseThrow(() -> new IllegalStateException("catalog_state row missing for " + tenant));
  }

  private static <T> Map<String, T> byName(List<T> records, Function<T, String> name) {
    return records.stream().collect(Collectors.toMap(name, Function.identity()));
  }

  /** Changes come from a diff against this tenant's catalog; an unknown name is a bug. */
  private static <T> T existing(Map<String, T> byName, String name) {
    T record = byName.get(name);
    if (record == null) {
      throw new IllegalStateException("No catalog record named " + name);
    }
    return record;
  }
}
