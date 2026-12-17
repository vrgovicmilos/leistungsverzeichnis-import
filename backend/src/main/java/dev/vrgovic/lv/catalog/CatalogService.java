package dev.vrgovic.lv.catalog;

import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.PerformanceTypeView;
import dev.vrgovic.lv.tenancy.TenantId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The only public entry point to the catalog tables. */
@Service
public class CatalogService {

  private final CleaningAreaTypeRepository areaTypes;
  private final CleaningCategoryRepository categories;
  private final CleaningPerformanceTypeRepository performanceTypes;

  CatalogService(
      CleaningAreaTypeRepository areaTypes,
      CleaningCategoryRepository categories,
      CleaningPerformanceTypeRepository performanceTypes) {
    this.areaTypes = areaTypes;
    this.categories = categories;
    this.performanceTypes = performanceTypes;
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
}
