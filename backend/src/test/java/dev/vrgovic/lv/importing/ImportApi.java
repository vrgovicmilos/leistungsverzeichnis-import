package dev.vrgovic.lv.importing;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import dev.vrgovic.lv.catalog.CatalogTestData;
import java.io.IOException;
import java.nio.file.Files;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Calls the import endpoints with MockMvc for the import API tests. */
final class ImportApi {

  private final MockMvc mvc;
  private final JsonMapper json;

  ImportApi(MockMvc mvc, JsonMapper json) {
    this.mvc = mvc;
    this.json = json;
  }

  /** Deletes every import job, catalog record and catalog version. */
  static void deleteAll(JdbcTemplate jdbc) {
    jdbc.update("DELETE FROM import_job");
    CatalogTestData.deleteAll(jdbc);
  }

  static MockMultipartHttpServletRequestBuilder uploadRequest(String sample, long tenant)
      throws IOException {
    byte[] bytes = Files.readAllBytes(SampleWorkbookGenerator.SAMPLES.resolve(sample));
    return uploadRequest(sample, bytes, tenant);
  }

  static MockMultipartHttpServletRequestBuilder uploadRequest(
      String fileName, byte[] bytes, long tenant) {
    return multipart("/api/imports")
        .file(new MockMultipartFile("file", fileName, "application/octet-stream", bytes))
        .header("X-Tenant-Id", Long.toString(tenant));
  }

  /** Uploads a sample, expects 201 and returns the job. */
  JsonNode upload(String sample, long tenant) throws Exception {
    return upload(uploadRequest(sample, tenant));
  }

  JsonNode upload(RequestBuilder request) throws Exception {
    MvcResult result = mvc.perform(request).andReturn();
    if (result.getResponse().getStatus() != 201) {
      throw new AssertionError("Upload failed: " + result.getResponse().getContentAsString());
    }
    return read(result);
  }

  JsonNode job(String id, long tenant) throws Exception {
    return read(
        mvc.perform(get("/api/imports/" + id).header("X-Tenant-Id", Long.toString(tenant)))
            .andReturn());
  }

  JsonNode issues(JsonNode job, long tenant, String query) throws Exception {
    return read(
        mvc.perform(
                get("/api/imports/" + job.get("id").asString() + "/issues?" + query)
                    .header("X-Tenant-Id", Long.toString(tenant)))
            .andReturn());
  }

  /** Commits and returns the response: status and body. */
  MvcResult commit(JsonNode job, long tenant, boolean confirmRemovals) throws Exception {
    return mvc.perform(
            post("/api/imports/" + job.get("id").asString() + "/commit")
                .header("X-Tenant-Id", Long.toString(tenant))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmRemovals\": " + confirmRemovals + "}"))
        .andReturn();
  }

  JsonNode read(MvcResult result) throws Exception {
    return json.readTree(result.getResponse().getContentAsString());
  }
}
