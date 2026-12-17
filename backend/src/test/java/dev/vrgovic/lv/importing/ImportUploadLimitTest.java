package dev.vrgovic.lv.importing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.TestcontainersConfiguration;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Verifies the upload size limit (spec: import-jobs) on a real server: MockMvc does not parse
 * multipart requests through Tomcat, so it never applies {@code max-file-size}. Tomcat answers 413
 * and closes the connection without reading the rest of the body, so the client sends {@code
 * Expect: 100-continue} (like curl) instead of writing into a closed connection.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ImportUploadLimitTest {

  private static final int MAX_BYTES = 5 * 1024 * 1024;
  private static final String BOUNDARY = "limit-test-boundary";

  @LocalServerPort int port;
  @Autowired JdbcTemplate jdbc;
  @Autowired JsonMapper json;

  @BeforeEach
  void deleteJobs() {
    ImportApi.deleteAll(jdbc);
  }

  @Test
  void fileOverFiveMegabytesIsRejected() throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/imports"))
            .header("X-Tenant-Id", "1")
            .header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
            .expectContinue(true)
            .POST(HttpRequest.BodyPublishers.ofByteArray(multipart(new byte[MAX_BYTES + 1])))
            .build();

    HttpResponse<String> response;
    try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
      response = client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    assertThat(response.statusCode()).isEqualTo(413);
    JsonNode problem = json.readTree(response.body());
    assertThat(problem.get("code").asString()).isEqualTo("FILE_TOO_LARGE");
    assertThat(problem.get("params").get("maxBytes").asLong()).isEqualTo(MAX_BYTES);
    assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM import_job", Integer.class)).isZero();
  }

  private static byte[] multipart(byte[] file) {
    ByteArrayOutputStream body = new ByteArrayOutputStream();
    body.writeBytes(
        ("--"
                + BOUNDARY
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"big.xlsx\""
                + "\r\nContent-Type: application/octet-stream\r\n\r\n")
            .getBytes(StandardCharsets.UTF_8));
    body.writeBytes(file);
    body.writeBytes(("\r\n--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.UTF_8));
    return body.toByteArray();
  }
}
