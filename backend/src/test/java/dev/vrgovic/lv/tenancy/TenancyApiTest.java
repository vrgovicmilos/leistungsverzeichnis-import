package dev.vrgovic.lv.tenancy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.catalog.CatalogTestData;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Verifies how a request's tenant is determined (spec: tenancy). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TenancyApiTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void bueroForTenant1AndSanitaerForTenant2() {
    CatalogTestData.deleteAll(jdbc);
    jdbc.update("INSERT INTO cleaning_area_type (tenant_id, name) VALUES (1, 'Büro')");
    jdbc.update("INSERT INTO cleaning_area_type (tenant_id, name) VALUES (2, 'Sanitär')");
  }

  @Test
  void headerSelectsTheTenant() throws Exception {
    mvc.perform(get("/api/catalog").header("X-Tenant-Id", "2"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.areaTypes[*].name", Matchers.contains("Sanitär")));
  }

  @Test
  void noHeaderUsesTenant1() throws Exception {
    mvc.perform(get("/api/catalog"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.areaTypes[*].name", Matchers.contains("Büro")));
  }

  @Test
  void nonNumericHeader() throws Exception {
    mvc.perform(get("/api/catalog").header("X-Tenant-Id", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("TENANT_ID_INVALID"))
        .andExpect(jsonPath("$.params.value").value("abc"));
  }

  @Test
  void zeroHeader() throws Exception {
    mvc.perform(get("/api/catalog").header("X-Tenant-Id", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("TENANT_ID_INVALID"))
        .andExpect(jsonPath("$.params.value").value("0"));
  }
}
