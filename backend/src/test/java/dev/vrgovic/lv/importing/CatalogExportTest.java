package dev.vrgovic.lv.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import dev.vrgovic.lv.TestcontainersConfiguration;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import dev.vrgovic.lv.importing.workbook.WorkbookSchema;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataValidation;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFDataValidation;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Verifies {@code GET /api/catalog/export.xlsx} (spec: catalog-export). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CatalogExportTest {

  private static final long TENANT = 1L;
  private static final String XLSX =
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired JsonMapper json;

  ImportApi api;

  @BeforeEach
  void setUp() {
    ImportApi.deleteAll(jdbc);
    api = new ImportApi(mvc, json);
  }

  /** Also covers "Exported rows are in catalog order" and "Response headers of the export". */
  @Test
  void roundTripOfTheValidSample() throws Exception {
    MvcResult setup = api.commit(api.upload("valid.xlsx", TENANT), TENANT, false);
    assertThat(setup.getResponse().getStatus()).as("setup commit").isEqualTo(200);

    MvcResult export = export(TENANT);

    assertThat(export.getResponse().getStatus()).isEqualTo(200);
    assertThat(export.getResponse().getContentType()).isEqualTo(XLSX);
    assertThat(export.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
        .matches("attachment; filename=\"leistungsverzeichnis-\\d{4}-\\d{2}-\\d{2}\\.xlsx\"");
    byte[] bytes = export.getResponse().getContentAsByteArray();

    JsonNode catalog =
        api.read(mvc.perform(get("/api/catalog").header("X-Tenant-Id", TENANT)).andReturn());
    try (XSSFWorkbook workbook = open(bytes)) {
      assertThat(names(workbook, WorkbookSchema.AREA_TYPES.name()))
          .isEqualTo(names(catalog.get("areaTypes")));
      assertThat(names(workbook, WorkbookSchema.CATEGORIES.name()))
          .isEqualTo(names(catalog.get("categories")));
      assertThat(names(workbook, WorkbookSchema.PERFORMANCE_TYPES.name()))
          .isEqualTo(names(catalog.get("performanceTypes")));
    }

    JsonNode job = api.upload(ImportApi.uploadRequest("export.xlsx", bytes, TENANT));
    assertThat(job.get("issueSummary").get("errors").asInt()).isZero();
    assertThat(job.get("issueSummary").get("warnings").asInt()).isZero();
    JsonNode preview = job.get("preview");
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

  @Test
  void anotherTenantsDataIsNotExported() throws Exception {
    insertAreaType(1, "Büro");
    insertAreaType(2, "Lager");

    try (XSSFWorkbook workbook = open(export(2).getResponse().getContentAsByteArray())) {
      assertThat(names(workbook, WorkbookSchema.AREA_TYPES.name())).containsExactly("Lager");
    }
  }

  @Test
  void emptyCatalogGivesTheBlankTemplate() throws Exception {
    byte[] bytes = export(3).getResponse().getContentAsByteArray();

    try (XSSFWorkbook workbook = open(bytes)) {
      for (var spec : WorkbookSchema.SHEETS) {
        Sheet sheet = workbook.getSheet(spec.name());
        assertThat(sheet.getLastRowNum()).as(spec.name()).isZero();
        List<String> headers = new ArrayList<>();
        sheet.getRow(0).forEach(cell -> headers.add(cell.getStringCellValue()));
        assertThat(headers)
            .as(spec.name())
            .isEqualTo(spec.columns().stream().map(c -> c.name()).toList());
        assertThat(
                workbook
                    .getFontAt(sheet.getRow(0).getCell(0).getCellStyle().getFontIndex())
                    .getBold())
            .isTrue();
      }
    }
    assertThat(WorkbookFixtures.validate(bytes).issues())
        .extracting(ValidationIssue::code)
        .containsExactly(IssueCode.FILE_NO_DATA);
  }

  @Test
  void numbersAndBooleansAreTypedCells() throws Exception {
    long areaType = insertAreaType(TENANT, "Büro");
    jdbc.update(
        "INSERT INTO cleaning_category (tenant_id, name, code, sort_order, cleaning_area_type_id)"
            + " VALUES (?, 'Bodenflächen reinigen', 'BODEN', 10, ?)",
        TENANT,
        areaType);
    long category =
        jdbc.queryForObject(
            "SELECT id FROM cleaning_category WHERE tenant_id = ? AND name = ?",
            Long.class,
            TENANT,
            "Bodenflächen reinigen");
    jdbc.update(
        "INSERT INTO cleaning_performance_type (tenant_id, name, cleaning_category_id,"
            + " cleaning_schedule, active, estimated_duration_minutes)"
            + " VALUES (?, 'Abfall leeren', ?, 'DAILY', TRUE, 5)",
        TENANT,
        category);

    try (XSSFWorkbook workbook = open(export(TENANT).getResponse().getContentAsByteArray())) {
      Map<String, Cell> categoryRow = dataRow(workbook, WorkbookSchema.CATEGORIES.name());
      assertThat(categoryRow.get("sort_order").getCellType()).isEqualTo(CellType.NUMERIC);
      assertThat(categoryRow.get("sort_order").getNumericCellValue()).isEqualTo(10);
      assertThat(categoryRow.get("code").getCellType()).isEqualTo(CellType.STRING);
      assertThat(categoryRow.get("code").getStringCellValue()).isEqualTo("BODEN");

      Map<String, Cell> performanceRow = dataRow(workbook, WorkbookSchema.PERFORMANCE_TYPES.name());
      assertThat(performanceRow.get("estimated_duration_minutes").getCellType())
          .isEqualTo(CellType.NUMERIC);
      assertThat(performanceRow.get("estimated_duration_minutes").getNumericCellValue())
          .isEqualTo(5);
      assertThat(performanceRow.get("active").getCellType()).isEqualTo(CellType.BOOLEAN);
      assertThat(performanceRow.get("active").getBooleanCellValue()).isTrue();
      assertThat(performanceRow.get("cleaning_schedule").getCellType()).isEqualTo(CellType.STRING);
      assertThat(performanceRow.get("cleaning_schedule").getStringCellValue()).isEqualTo("DAILY");
    }
  }

  @Test
  void textStartingWithEqualsStaysText() throws Exception {
    insertAreaType(TENANT, "=1+1");

    byte[] bytes = export(TENANT).getResponse().getContentAsByteArray();

    try (XSSFWorkbook workbook = open(bytes)) {
      Cell cell = workbook.getSheet(WorkbookSchema.AREA_TYPES.name()).getRow(1).getCell(0);
      assertThat(cell.getCellType()).isEqualTo(CellType.STRING);
      assertThat(cell.getStringCellValue()).isEqualTo("=1+1");
      assertThat(cell.getCellStyle().getQuotePrefixed()).isTrue();
    }
    assertThat(WorkbookFixtures.validate(bytes).issues())
        .extracting(ValidationIssue::code)
        .doesNotContain(IssueCode.FORMULA_NOT_ALLOWED);
  }

  @Test
  void dropdownsOnTheTemplate() throws Exception {
    try (XSSFWorkbook workbook = open(export(3).getResponse().getContentAsByteArray())) {
      Map<String, XSSFDataValidation> performanceTypes =
          validations(workbook, WorkbookSchema.PERFORMANCE_TYPES.name());
      Map<String, XSSFDataValidation> categories =
          validations(workbook, WorkbookSchema.CATEGORIES.name());

      assertThat(performanceTypes).containsOnlyKeys("C", "D", "B");
      assertThat(categories).containsOnlyKeys("D");

      XSSFDataValidation schedule = performanceTypes.get("C");
      assertThat(schedule.getValidationConstraint().getExplicitListValues())
          .containsExactly("DAILY", "WEEKLY", "BIWEEKLY", "MONTHLY");
      assertThat(schedule.getErrorStyle()).isEqualTo(DataValidation.ErrorStyle.STOP);
      assertThat(schedule.getRegions().getCellRangeAddresses()[0].formatAsString())
          .isEqualTo("C2:C10001");

      XSSFDataValidation active = performanceTypes.get("D");
      assertThat(active.getValidationConstraint().getExplicitListValues())
          .containsExactly("TRUE", "FALSE");
      assertThat(active.getErrorStyle()).isEqualTo(DataValidation.ErrorStyle.STOP);

      XSSFDataValidation category = performanceTypes.get("B");
      assertThat(category.getValidationConstraint().getFormula1())
          .isEqualTo("Categories!$A$2:$A$10001");
      assertThat(category.getErrorStyle()).isEqualTo(DataValidation.ErrorStyle.WARNING);

      XSSFDataValidation areaType = categories.get("D");
      assertThat(areaType.getValidationConstraint().getFormula1())
          .isEqualTo("AreaTypes!$A$2:$A$10001");
      assertThat(areaType.getErrorStyle()).isEqualTo(DataValidation.ErrorStyle.WARNING);
    }
  }

  private MvcResult export(long tenant) throws Exception {
    return mvc.perform(get("/api/catalog/export.xlsx").header("X-Tenant-Id", tenant)).andReturn();
  }

  private long insertAreaType(long tenant, String name) {
    jdbc.update("INSERT INTO cleaning_area_type (tenant_id, name) VALUES (?, ?)", tenant, name);
    return jdbc.queryForObject(
        "SELECT id FROM cleaning_area_type WHERE tenant_id = ? AND name = ?",
        Long.class,
        tenant,
        name);
  }

  private static XSSFWorkbook open(byte[] bytes) throws Exception {
    return new XSSFWorkbook(new ByteArrayInputStream(bytes));
  }

  /** Values of column A (name) below the header. */
  private static List<String> names(XSSFWorkbook workbook, String sheetName) {
    Sheet sheet = workbook.getSheet(sheetName);
    List<String> names = new ArrayList<>();
    for (int r = 1; r <= sheet.getLastRowNum(); r++) {
      names.add(sheet.getRow(r).getCell(0).getStringCellValue());
    }
    return names;
  }

  private static List<String> names(JsonNode records) {
    List<String> names = new ArrayList<>();
    records.forEach(record -> names.add(record.get("name").asString()));
    return names;
  }

  /** The first data row, by header name. */
  private static Map<String, Cell> dataRow(XSSFWorkbook workbook, String sheetName) {
    Sheet sheet = workbook.getSheet(sheetName);
    Row header = sheet.getRow(0);
    Row row = sheet.getRow(1);
    Map<String, Cell> cells = new java.util.HashMap<>();
    header.forEach(
        cell -> cells.put(cell.getStringCellValue(), row.getCell(cell.getColumnIndex())));
    return cells;
  }

  /** Data validations of a sheet by column letter. */
  private static Map<String, XSSFDataValidation> validations(
      XSSFWorkbook workbook, String sheetName) {
    XSSFSheet sheet = workbook.getSheet(sheetName);
    return sheet.getDataValidations().stream()
        .collect(
            Collectors.toMap(
                v ->
                    v.getRegions()
                        .getCellRangeAddresses()[0]
                        .formatAsString()
                        .replaceAll("[0-9:]", "")
                        .substring(0, 1),
                Function.identity()));
  }
}
