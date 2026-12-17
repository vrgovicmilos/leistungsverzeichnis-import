package dev.vrgovic.lv.importing;

import dev.vrgovic.lv.catalog.CatalogService;
import dev.vrgovic.lv.importing.workbook.WorkbookWriter;
import dev.vrgovic.lv.tenancy.TenantId;
import java.time.LocalDate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Downloads the current tenant's catalog in the import contract, so it can be edited and uploaded
 * again. An empty catalog gives the blank template.
 */
@RestController
class CatalogExportController {

  static final MediaType XLSX =
      MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

  private final CatalogService catalogService;
  private final WorkbookWriter writer = new WorkbookWriter();

  CatalogExportController(CatalogService catalogService) {
    this.catalogService = catalogService;
  }

  @GetMapping("/api/catalog/export.xlsx")
  ResponseEntity<byte[]> export(TenantId tenant) {
    byte[] workbook = writer.write(catalogService.read(tenant));
    String fileName = "leistungsverzeichnis-" + LocalDate.now() + ".xlsx";
    return ResponseEntity.ok()
        .contentType(XLSX)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename(fileName).build().toString())
        .contentLength(workbook.length)
        .body(workbook);
  }
}
