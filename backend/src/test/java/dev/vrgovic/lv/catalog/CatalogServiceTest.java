package dev.vrgovic.lv.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.tenancy.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Verifies {@link CatalogService#read} (spec: catalog). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CatalogServiceTest {

  private static final long TENANT_1 = 1L;
  private static final long TENANT_2 = 2L;

  @Autowired CatalogService catalog;
  @Autowired JdbcTemplate jdbc;
  @Autowired CleaningAreaTypeRepository areaTypes;
  @Autowired CleaningCategoryRepository categories;

  @BeforeEach
  void deleteCatalog() {
    CatalogTestData.deleteAll(jdbc);
  }

  @Test
  void otherTenantsRecordsAreNotReturned() {
    areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    areaTypes.saveAndFlush(new CleaningAreaType(TENANT_2, "Sanitär"));

    CatalogSnapshot snapshot = catalog.read(new TenantId(TENANT_2));

    assertThat(snapshot.areaTypes()).containsExactly(new AreaTypeView("Sanitär"));
  }

  @Test
  void categoriesOrderedBySortOrderThenName() {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    categories.saveAndFlush(new CleaningCategory(TENANT_1, "C", null, 1, buero));
    categories.saveAndFlush(new CleaningCategory(TENANT_1, "A", null, null, buero));
    categories.saveAndFlush(new CleaningCategory(TENANT_1, "B", null, 2, buero));
    categories.saveAndFlush(new CleaningCategory(TENANT_1, "D", null, 1, buero));

    CatalogSnapshot snapshot = catalog.read(new TenantId(TENANT_1));

    assertThat(snapshot.categories())
        .extracting(CategoryView::name)
        .containsExactly("C", "D", "B", "A");
  }
}
