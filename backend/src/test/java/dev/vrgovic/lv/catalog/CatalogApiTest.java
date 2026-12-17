package dev.vrgovic.lv.catalog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.vrgovic.lv.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** Verifies {@code GET /api/catalog} (spec: catalog). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CatalogApiTest {

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired CleaningAreaTypeRepository areaTypes;
  @Autowired CleaningCategoryRepository categories;
  @Autowired CleaningPerformanceTypeRepository performanceTypes;

  @BeforeEach
  void deleteCatalog() {
    CatalogTestData.deleteAll(jdbc);
  }

  @Test
  void catalogWithOneRecordPerType() throws Exception {
    CleaningAreaType buero = areaTypes.saveAndFlush(new CleaningAreaType(1, "Büro"));
    CleaningCategory boden =
        categories.saveAndFlush(
            new CleaningCategory(1, "Bodenflächen reinigen", "BODEN", 10, buero));
    performanceTypes.saveAndFlush(
        new CleaningPerformanceType(1, "Abfall leeren", boden, CleaningSchedule.DAILY, true, 5));

    mvc.perform(get("/api/catalog").header("X-Tenant-Id", "1"))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {
                      "areaTypes": [{"name": "Büro"}],
                      "categories": [{
                        "name": "Bodenflächen reinigen",
                        "code": "BODEN",
                        "sortOrder": 10,
                        "cleaningAreaType": "Büro"
                      }],
                      "performanceTypes": [{
                        "name": "Abfall leeren",
                        "cleaningCategory": "Bodenflächen reinigen",
                        "cleaningSchedule": "DAILY",
                        "active": true,
                        "estimatedDurationMinutes": 5
                      }]
                    }
                    """,
                    JsonCompareMode.STRICT));
  }

  @Test
  void emptyCatalog() throws Exception {
    mvc.perform(get("/api/catalog").header("X-Tenant-Id", "3"))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {"areaTypes": [], "categories": [], "performanceTypes": []}
                    """,
                    JsonCompareMode.STRICT));
  }
}
