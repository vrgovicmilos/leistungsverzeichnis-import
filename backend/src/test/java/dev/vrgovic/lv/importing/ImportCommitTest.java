package dev.vrgovic.lv.importing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.catalog.CatalogService;
import dev.vrgovic.lv.catalog.CatalogSnapshot;
import dev.vrgovic.lv.catalog.CatalogSnapshot.AreaTypeView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.CategoryView;
import dev.vrgovic.lv.catalog.CatalogSnapshot.PerformanceTypeView;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.tenancy.TenantId;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Verifies preview against a filled catalog and the commit (specs: import-preview, import-commit).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ImportCommitTest {

  private static final long TENANT = 1L;

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JsonMapper json;
  @Autowired CatalogService catalog;

  ImportApi api;

  @BeforeEach
  void setUp() {
    ImportApi.deleteAll(jdbc);
    api = new ImportApi(mvc, json);
  }

  @Test
  void commitCreatesTheCatalog() throws Exception {
    JsonNode job = api.upload("valid.xlsx", TENANT);

    MvcResult result = api.commit(job, TENANT, false);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    JsonNode committed = api.read(result);
    assertThat(committed.get("status").asString()).isEqualTo("COMMITTED");
    assertThat(committed.get("committedAt").isNull()).isFalse();
    assertCatalogEqualsFile("valid.xlsx");
    assertThat(catalog.readVersioned(new TenantId(TENANT)).version()).isEqualTo(1);
  }

  @Test
  void reUploadOfTheSameFileShowsEverythingUnchanged() throws Exception {
    commitSample("valid.xlsx", false);

    JsonNode preview = api.upload("valid.xlsx", TENANT).get("preview");

    int[] unchanged = {5, 7, 12};
    String[] types = {"areaTypes", "categories", "performanceTypes"};
    for (int i = 0; i < types.length; i++) {
      JsonNode type = preview.get(types[i]);
      assertThat(type.get("created").isEmpty()).as(types[i]).isTrue();
      assertThat(type.get("updated").isEmpty()).as(types[i]).isTrue();
      assertThat(type.get("removed").isEmpty()).as(types[i]).isTrue();
      assertThat(type.get("unchanged").asInt()).as(types[i]).isEqualTo(unchanged[i]);
    }
    assertThat(preview.get("hasRemovals").asBoolean()).isFalse();
  }

  /** Also covers "Rename shows as removal plus creation". */
  @Test
  void previewOfAChangedFile() throws Exception {
    commitSample("valid.xlsx", false);

    JsonNode preview = api.upload("valid-changed.xlsx", TENANT).get("preview");

    assertThat(preview.get("areaTypes").get("unchanged").asInt()).isEqualTo(5);
    JsonNode categories = preview.get("categories");
    assertThat(categories.get("unchanged").asInt()).isEqualTo(6);
    assertThat(names(categories.get("removed"))).containsExactly("Verbrauchsmaterial auffüllen");
    JsonNode performanceTypes = preview.get("performanceTypes");
    assertThat(names(performanceTypes.get("created")))
        .containsExactly("Regale und Ablagen abstauben");
    assertThat(names(performanceTypes.get("removed"))).containsExactly("Regale abstauben");
    assertThat(performanceTypes.get("unchanged").asInt()).isEqualTo(9);
    assertThat(json.writeValueAsString(performanceTypes.get("updated")))
        .isEqualTo(
            json.writeValueAsString(
                json.readTree(
                    """
                    [
                      {"name": "Böden saugen", "changes": [
                        {"field": "estimatedDurationMinutes", "from": 15, "to": 20}]},
                      {"name": "Seife und Papier auffüllen", "changes": [
                        {"field": "cleaningCategory",
                         "from": "Verbrauchsmaterial auffüllen", "to": "Sanitärobjekte reinigen"}]}
                    ]
                    """)));
    assertThat(preview.get("hasRemovals").asBoolean()).isTrue();
  }

  @Test
  void commitWithRemovalsAndWithoutConfirmationIsRejected() throws Exception {
    commitSample("valid.xlsx", false);
    JsonNode job = api.upload("valid-changed.xlsx", TENANT);

    MvcResult result = api.commit(job, TENANT, false);

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    JsonNode problem = api.read(result);
    assertThat(problem.get("code").asString()).isEqualTo("REMOVALS_NOT_CONFIRMED");
    assertThat(problem.get("params").get("removals").asInt()).isEqualTo(2);
    assertThat(api.job(job.get("id").asString(), TENANT).get("status").asString())
        .isEqualTo("VALID");
    assertCatalogEqualsFile("valid.xlsx");
  }

  @Test
  void commitWithConfirmedRemovals() throws Exception {
    commitSample("valid.xlsx", false);
    JsonNode job = api.upload("valid-changed.xlsx", TENANT);

    MvcResult result = api.commit(job, TENANT, true);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertCatalogEqualsFile("valid-changed.xlsx");
    CatalogSnapshot current = catalog.read(new TenantId(TENANT));
    assertThat(current.categories())
        .extracting(CategoryView::name)
        .doesNotContain("Verbrauchsmaterial auffüllen");
    assertThat(current.performanceTypes())
        .extracting(PerformanceTypeView::name)
        .contains("Regale und Ablagen abstauben")
        .doesNotContain("Regale abstauben");
    assertThat(current.performanceTypes())
        .filteredOn(p -> p.name().equals("Seife und Papier auffüllen"))
        .extracting(PerformanceTypeView::cleaningCategory)
        .containsExactly("Sanitärobjekte reinigen");
  }

  @Test
  void secondOfTwoJobsOnTheSameVersionIsStale() throws Exception {
    JsonNode jobA = api.upload("valid.xlsx", TENANT);
    JsonNode jobB = api.upload("valid-changed.xlsx", TENANT);

    MvcResult first = api.commit(jobA, TENANT, false);
    MvcResult second = api.commit(jobB, TENANT, true);

    assertThat(first.getResponse().getStatus()).isEqualTo(200);
    assertThat(second.getResponse().getStatus()).isEqualTo(409);
    JsonNode problem = api.read(second);
    assertThat(problem.get("code").asString()).isEqualTo("IMPORT_STALE");
    assertThat(problem.get("params").get("baseVersion").asLong()).isZero();
    assertThat(problem.get("params").get("currentVersion").asLong()).isEqualTo(1);
    assertCatalogEqualsFile("valid.xlsx");
  }

  @Test
  void committingTwiceIsRejected() throws Exception {
    JsonNode job = api.upload("valid.xlsx", TENANT);
    api.commit(job, TENANT, false);

    MvcResult again = api.commit(job, TENANT, false);

    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    JsonNode problem = api.read(again);
    assertThat(problem.get("code").asString()).isEqualTo("IMPORT_ALREADY_COMMITTED");
    assertThat(problem.get("params").get("committedAt").asString()).isNotBlank();
    assertThat(catalog.readVersioned(new TenantId(TENANT)).version()).isEqualTo(1);
  }

  @Test
  void committingAnInvalidJobIsRejected() throws Exception {
    JsonNode job = api.upload("invalid.xlsx", TENANT);

    MvcResult result = api.commit(job, TENANT, true);

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    JsonNode problem = api.read(result);
    assertThat(problem.get("code").asString()).isEqualTo("IMPORT_INVALID");
    assertThat(problem.get("params").get("errors").asInt()).isPositive();
    CatalogSnapshot current = catalog.read(new TenantId(TENANT));
    assertThat(current.areaTypes()).isEmpty();
    assertThat(current.categories()).isEmpty();
    assertThat(current.performanceTypes()).isEmpty();
  }

  private void commitSample(String sample, boolean confirmRemovals) throws Exception {
    MvcResult result = api.commit(api.upload(sample, TENANT), TENANT, confirmRemovals);
    assertThat(result.getResponse().getStatus()).as("setup commit").isEqualTo(200);
  }

  /** The catalog holds exactly the sample's records with all their fields. */
  private void assertCatalogEqualsFile(String sample) throws IOException {
    ImportDraft draft;
    try (InputStream in = Files.newInputStream(SampleWorkbookGenerator.SAMPLES.resolve(sample))) {
      draft = new ImportValidator().validate(in).draft().orElseThrow();
    }
    CatalogSnapshot current = catalog.read(new TenantId(TENANT));
    assertThat(current.areaTypes())
        .containsExactlyInAnyOrderElementsOf(
            draft.areaTypes().stream().map(a -> new AreaTypeView(a.name())).toList());
    assertThat(current.categories())
        .containsExactlyInAnyOrderElementsOf(
            draft.categories().stream()
                .map(c -> new CategoryView(c.name(), c.code(), c.sortOrder(), c.cleaningAreaType()))
                .toList());
    assertThat(current.performanceTypes())
        .containsExactlyInAnyOrderElementsOf(
            draft.performanceTypes().stream()
                .map(p ->
                    new PerformanceTypeView(
                        p.name(),
                        p.cleaningCategory(),
                        p.cleaningSchedule(),
                        p.active(),
                        p.estimatedDurationMinutes()))
                .toList());
  }

  private static List<String> names(JsonNode array) {
    List<String> names = new ArrayList<>();
    array.forEach(node -> names.add(node.asString()));
    return names;
  }
}
