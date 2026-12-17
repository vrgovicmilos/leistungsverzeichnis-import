package dev.vrgovic.lv.catalog;

import dev.vrgovic.lv.tenancy.TenantId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lists the current tenant's catalog. */
@RestController
@RequestMapping("/api/catalog")
class CatalogController {

  private final CatalogService catalogService;

  CatalogController(CatalogService catalogService) {
    this.catalogService = catalogService;
  }

  @GetMapping
  CatalogSnapshot read(TenantId tenant) {
    return catalogService.read(tenant);
  }
}
