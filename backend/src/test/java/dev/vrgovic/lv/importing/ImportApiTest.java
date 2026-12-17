package dev.vrgovic.lv.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.importing.issue.Check;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Verifies upload, read and issues of import jobs (spec: import-jobs). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ImportApiTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JsonMapper json;

  ImportApi api;

  @BeforeEach
  void setUp() {
    ImportApi.deleteAll(jdbc);
    api = new ImportApi(mvc, json);
  }

  @Test
  void uploadOfAValidFile() throws Exception {
    mvc.perform(ImportApi.uploadRequest("valid.xlsx", 1))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/imports/")))
        .andExpect(jsonPath("$.status").value("VALID"))
        .andExpect(jsonPath("$.fileName").value("valid.xlsx"))
        .andExpect(
            jsonPath("$.fileSha256").value(org.hamcrest.Matchers.matchesRegex("[0-9a-f]{64}")))
        .andExpect(jsonPath("$.committedAt").doesNotExist())
        .andExpect(jsonPath("$.counts.areaTypes").value(5))
        .andExpect(jsonPath("$.counts.categories").value(7))
        .andExpect(jsonPath("$.counts.performanceTypes").value(12))
        .andExpect(jsonPath("$.issueSummary.errors").value(0))
        .andExpect(jsonPath("$.preview.areaTypes.created.length()").value(5))
        .andExpect(jsonPath("$.preview.categories.created.length()").value(7))
        .andExpect(jsonPath("$.preview.performanceTypes.created.length()").value(12))
        .andExpect(jsonPath("$.preview.performanceTypes.unchanged").value(0))
        .andExpect(jsonPath("$.preview.hasRemovals").value(false));
  }

  /** Also covers "Summary of the invalid sample". */
  @Test
  void uploadOfAnInvalidFile() throws Exception {
    JsonNode job = api.upload("invalid.xlsx", 1);

    assertThat(job.get("status").asString()).isEqualTo("INVALID");
    assertThat(job.get("preview").isNull()).isTrue();
    JsonNode summary = job.get("issueSummary");
    JsonNode byCheck = summary.get("byCheck");
    assertThat(byCheck.get(0).get("check").asString()).isEqualTo("FILE");
    assertThat(byCheck.get(0).get("severity").asString()).isEqualTo("WARNING");
    List<String> checks = new ArrayList<>();
    int total = 0;
    for (JsonNode entry : byCheck) {
      checks.add(entry.get("check").asString());
      total += entry.get("count").asInt();
    }
    assertThat(checks)
        .contains("REQUIRED", "FORMAT", "DUPLICATES", "REFERENCES", "COMPLETENESS")
        .isSortedAccordingTo((a, b) -> Check.valueOf(a).compareTo(Check.valueOf(b)));
    JsonNode allIssues = api.issues(job, 1, "size=500");
    assertThat(total)
        .isEqualTo(allIssues.get("totalItems").asInt())
        .isEqualTo(summary.get("errors").asInt() + summary.get("warnings").asInt());
  }

  @Test
  void jobIsReadableAfterUpload() throws Exception {
    String uploaded =
        mvc.perform(ImportApi.uploadRequest("valid.xlsx", 1))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String id = json.readTree(uploaded).get("id").asString();

    mvc.perform(get("/api/imports/" + id).header("X-Tenant-Id", "1"))
        .andExpect(status().isOk())
        .andExpect(content().json(uploaded, JsonCompareMode.STRICT));
  }

  @Test
  void anotherTenantsJobIsNotFound() throws Exception {
    JsonNode job = api.upload("valid.xlsx", 1);
    String id = job.get("id").asString();

    for (var request :
        List.of(
            get("/api/imports/" + id),
            get("/api/imports/" + id + "/issues"),
            post("/api/imports/" + id + "/commit")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmRemovals\": true}"))) {
      mvc.perform(request.header("X-Tenant-Id", "2"))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.code").value("IMPORT_NOT_FOUND"))
          .andExpect(jsonPath("$.params.id").value(id));
    }
    mvc.perform(get("/api/catalog").header("X-Tenant-Id", "1"))
        .andExpect(jsonPath("$.areaTypes.length()").value(0));
    mvc.perform(get("/api/imports/not-a-uuid").header("X-Tenant-Id", "1"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("IMPORT_NOT_FOUND"));
  }

  @Test
  void issuesArePagedAndFilteredByCheck() throws Exception {
    JsonNode job = api.upload("invalid.xlsx", 1);
    int formatCount = 0;
    for (JsonNode entry : job.get("issueSummary").get("byCheck")) {
      if (entry.get("check").asString().equals("FORMAT")) {
        formatCount += entry.get("count").asInt();
      }
    }
    assertThat(formatCount)
        .as("invalid sample has more than one page of FORMAT issues")
        .isGreaterThan(2);

    JsonNode first = api.issues(job, 1, "check=FORMAT&size=2");
    JsonNode second = api.issues(job, 1, "check=FORMAT&size=2&page=1");
    JsonNode all = api.issues(job, 1, "check=FORMAT&size=500");

    assertThat(first.get("totalItems").asInt()).isEqualTo(formatCount);
    assertThat(first.get("totalPages").asInt()).isEqualTo((formatCount + 1) / 2);
    List<JsonNode> paged = new ArrayList<>();
    first.get("items").forEach(paged::add);
    second.get("items").forEach(paged::add);
    assertThat(paged).hasSize(4);
    for (JsonNode issue : paged) {
      assertThat(issue.get("check").asString()).isEqualTo("FORMAT");
    }
    List<JsonNode> expected = new ArrayList<>();
    all.get("items").forEach(expected::add);
    assertThat(paged).containsExactlyElementsOf(expected.subList(0, 4));
  }

  @Test
  void malformedRequests() throws Exception {
    JsonNode job = api.upload("valid.xlsx", 1);
    String id = job.get("id").asString();

    mvc.perform(multipart("/api/imports").header("X-Tenant-Id", "1"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("FILE_REQUIRED"));
    mvc.perform(get("/api/imports/" + id + "/issues?check=SPELLING").header("X-Tenant-Id", "1"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST_INVALID"))
        .andExpect(jsonPath("$.params.parameter").value("check"))
        .andExpect(jsonPath("$.params.value").value("SPELLING"));
    mvc.perform(get("/api/imports/" + id + "/issues?size=0").header("X-Tenant-Id", "1"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST_INVALID"))
        .andExpect(jsonPath("$.params.parameter").value("size"));
    mvc.perform(
            post("/api/imports/" + id + "/commit")
                .header("X-Tenant-Id", "1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REQUEST_INVALID"))
        .andExpect(jsonPath("$.params.parameter").value("body"));
    assertThat(api.job(id, 1).get("status").asString()).isEqualTo("VALID");
  }
}
