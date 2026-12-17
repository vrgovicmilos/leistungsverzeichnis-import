package dev.vrgovic.lv.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.vrgovic.lv.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Verifies the database constraints of the catalog tables (spec: catalog). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CatalogConstraintsTest {

  private static final long TENANT_1 = 1L;
  private static final long TENANT_2 = 2L;

  @Autowired JdbcTemplate jdbc;
  @Autowired CleaningAreaTypeRepository areaTypes;
  @Autowired CleaningCategoryRepository categories;
  @Autowired CleaningPerformanceTypeRepository performanceTypes;

  @BeforeEach
  void deleteCatalog() {
    CatalogTestData.deleteAll(jdbc);
  }

  enum EntityType {
    AREA_TYPE("cleaning_area_type"),
    CATEGORY("cleaning_category"),
    PERFORMANCE_TYPE("cleaning_performance_type");

    final String table;

    EntityType(String table) {
      this.table = table;
    }
  }

  @ParameterizedTest
  @EnumSource(EntityType.class)
  void duplicateNameIsRejectedForEachEntityType(EntityType type) {
    CleaningAreaType parentAreaType =
        areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Sanitär"));
    CleaningCategory parentCategory =
        categories.saveAndFlush(
            new CleaningCategory(TENANT_1, "Sanitär reinigen", null, null, parentAreaType));
    store(type, "Büro", parentAreaType, parentCategory);

    assertThatThrownBy(() -> store(type, "büro", parentAreaType, parentCategory))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uk_" + type.table + "_tenant_name");
    assertThat(
            jdbc.queryForList(
                "SELECT name FROM " + type.table + " WHERE tenant_id = ? AND name = ?",
                String.class,
                TENANT_1,
                "Büro"))
        .containsExactly("Büro");
  }

  private void store(
      EntityType type, String name, CleaningAreaType areaType, CleaningCategory category) {
    switch (type) {
      case AREA_TYPE -> areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, name));
      case CATEGORY ->
          categories.saveAndFlush(new CleaningCategory(TENANT_1, name, null, null, areaType));
      case PERFORMANCE_TYPE ->
          performanceTypes.saveAndFlush(
              new CleaningPerformanceType(TENANT_1, name, category, null, null, null));
    }
  }

  @Test
  void performanceTypeWithOnlyRequiredFields() {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    CleaningCategory boden =
        categories.saveAndFlush(
            new CleaningCategory(TENANT_1, "Bodenflächen reinigen", null, null, buero));

    CleaningPerformanceType saved =
        performanceTypes.saveAndFlush(
            new CleaningPerformanceType(TENANT_1, "Abfall leeren", boden, null, null, null));

    CleaningPerformanceType reloaded = performanceTypes.findById(saved.getId()).orElseThrow();
    assertThat(reloaded.getName()).isEqualTo("Abfall leeren");
    assertThat(reloaded.getCleaningSchedule()).isNull();
    assertThat(reloaded.getActive()).isNull();
    assertThat(reloaded.getEstimatedDurationMinutes()).isNull();
  }

  @Test
  void performanceTypeWithoutCategoryIsRejected() {
    assertThatThrownBy(() ->
            performanceTypes.saveAndFlush(
                new CleaningPerformanceType(TENANT_1, "Abfall leeren", null, null, null, null)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(performanceTypes.count()).isZero();
  }

  @Test
  void sameNameInTwoTenants() {
    areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    areaTypes.saveAndFlush(new CleaningAreaType(TENANT_2, "Büro"));

    assertThat(areaTypes.findAll())
        .extracting(CleaningAreaType::getTenantId, CleaningAreaType::getName)
        .containsExactlyInAnyOrder(tuple(TENANT_1, "Büro"), tuple(TENANT_2, "Büro"));
  }

  @Test
  void namesDifferingOnlyByAccentAreDistinct() {
    areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Buro"));

    assertThat(areaTypes.findAll())
        .extracting(CleaningAreaType::getName)
        .containsExactlyInAnyOrder("Büro", "Buro");
  }

  @Test
  void categoryWithOnlyRequiredFields() {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));

    CleaningCategory saved =
        categories.saveAndFlush(
            new CleaningCategory(TENANT_1, "Bodenflächen reinigen", null, null, buero));

    CleaningCategory reloaded = categories.findById(saved.getId()).orElseThrow();
    assertThat(reloaded.getName()).isEqualTo("Bodenflächen reinigen");
    assertThat(reloaded.getCode()).isNull();
    assertThat(reloaded.getSortOrder()).isNull();
  }

  @Test
  void categoryWithoutAreaTypeIsRejected() {
    assertThatThrownBy(() ->
            categories.saveAndFlush(
                new CleaningCategory(TENANT_1, "Bodenflächen reinigen", null, null, null)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(categories.count()).isZero();
  }

  @Test
  void categoryReferencingAnotherTenantsAreaTypeIsRejected() {
    CleaningAreaType bueroOfTenant2 =
        areaTypes.saveAndFlush(new CleaningAreaType(TENANT_2, "Büro"));

    assertThatThrownBy(() ->
            categories.saveAndFlush(
                new CleaningCategory(
                    TENANT_1, "Bodenflächen reinigen", null, null, bueroOfTenant2)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("fk_cleaning_category_area_type");
    assertThat(categories.count()).isZero();
  }

  @Test
  void duplicateCodeIsRejected() {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    categories.saveAndFlush(
        new CleaningCategory(TENANT_1, "Bodenflächen reinigen", "BODEN", null, buero));

    assertThatThrownBy(() ->
            categories.saveAndFlush(
                new CleaningCategory(TENANT_1, "Böden pflegen", "boden", null, buero)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("uk_cleaning_category_tenant_code");
  }

  @Test
  void severalCategoriesWithoutCode() {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    categories.saveAndFlush(
        new CleaningCategory(TENANT_1, "Bodenflächen reinigen", null, null, buero));

    categories.saveAndFlush(new CleaningCategory(TENANT_1, "Fenster reinigen", null, null, buero));

    assertThat(categories.count()).isEqualTo(2);
  }

  @Test
  void removingAReferencedAreaTypeFails() {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(TENANT_1, "Büro"));
    categories.saveAndFlush(
        new CleaningCategory(TENANT_1, "Bodenflächen reinigen", null, null, buero));

    assertThatThrownBy(() -> areaTypes.deleteById(buero.getId()))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("fk_cleaning_category_area_type");
    assertThat(areaTypes.count()).isEqualTo(1);
    assertThat(categories.count()).isEqualTo(1);
  }

  @Test
  void unknownScheduleIsRejected() {
    long categoryId = insertCategory(TENANT_1, "Bodenflächen reinigen");

    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO cleaning_performance_type"
                    + " (tenant_id, name, cleaning_category_id, cleaning_schedule)"
                    + " VALUES (?, ?, ?, ?)",
                TENANT_1,
                "Abfall leeren",
                categoryId,
                "YEARLY"))
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("ck_cleaning_performance_type_schedule");
  }

  @Test
  void zeroDurationIsRejected() {
    long categoryId = insertCategory(TENANT_1, "Bodenflächen reinigen");

    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO cleaning_performance_type"
                    + " (tenant_id, name, cleaning_category_id, estimated_duration_minutes)"
                    + " VALUES (?, ?, ?, ?)",
                TENANT_1,
                "Abfall leeren",
                categoryId,
                0))
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("ck_cleaning_performance_type_duration");
  }

  private long insertCategory(long tenantId, String name) {
    jdbc.update("INSERT INTO cleaning_area_type (tenant_id, name) VALUES (?, ?)", tenantId, "Büro");
    Long areaTypeId =
        jdbc.queryForObject(
            "SELECT id FROM cleaning_area_type WHERE tenant_id = ? AND name = ?",
            Long.class,
            tenantId,
            "Büro");
    jdbc.update(
        "INSERT INTO cleaning_category (tenant_id, name, cleaning_area_type_id) VALUES (?, ?, ?)",
        tenantId,
        name,
        areaTypeId);
    return jdbc.queryForObject(
        "SELECT id FROM cleaning_category WHERE tenant_id = ? AND name = ?",
        Long.class,
        tenantId,
        name);
  }
}
