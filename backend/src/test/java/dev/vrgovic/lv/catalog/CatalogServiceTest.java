package dev.vrgovic.lv.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.catalog.CatalogChanges.Changes;
import dev.vrgovic.lv.catalog.CatalogChanges.Update;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.tenancy.TenantId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Verifies {@link CatalogService#read} (spec: catalog) and {@link CatalogService#apply}. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CatalogServiceTest {

  private static final long TENANT_1 = 1L;
  private static final long TENANT_2 = 2L;

  @Autowired CatalogService catalog;
  @Autowired JdbcTemplate jdbc;
  @Autowired CleaningAreaTypeRepository areaTypes;
  @Autowired CleaningCategoryRepository categories;
  @Autowired TransactionTemplate transaction;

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

  /** Spec import-commit, "Two categories swap codes", on the write path where the order lives. */
  @Test
  void twoCategoriesSwapCodes() {
    TenantId tenant = new TenantId(TENANT_1);
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    categories.saveAndFlush(new CleaningCategory(TENANT_1, "Boden", "A", null, buero));
    categories.saveAndFlush(new CleaningCategory(TENANT_1, "Fenster", "B", null, buero));
    CatalogChanges swap =
        new CatalogChanges(
            Changes.none(),
            new Changes<>(
                List.of(),
                List.of(
                    new Update<>("Boden", new CategoryView("Boden", "B", null, "Büro")),
                    new Update<>("Fenster", new CategoryView("Fenster", "A", null, "Büro"))),
                List.of()),
            Changes.none());

    long version =
        transaction.execute(status -> {
          catalog.lockForWrite(tenant);
          return catalog.apply(tenant, swap);
        });

    assertThat(version).isEqualTo(1);
    assertThat(catalog.readVersioned(tenant).version()).isEqualTo(1);
    assertThat(catalog.read(tenant).categories())
        .extracting(CategoryView::name, CategoryView::code)
        .containsExactlyInAnyOrder(tuple("Boden", "B"), tuple("Fenster", "A"));
  }
}
