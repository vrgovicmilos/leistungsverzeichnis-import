package dev.vrgovic.lv.catalog;

import org.springframework.jdbc.core.JdbcTemplate;

/** Shared helpers for tests that need a known catalog state. */
public final class CatalogTestData {

  private CatalogTestData() {}

  /** Deletes every catalog row and catalog version of every tenant, children first. */
  public static void deleteAll(JdbcTemplate jdbc) {
    jdbc.update("DELETE FROM catalog_state");
    jdbc.update("DELETE FROM cleaning_performance_type");
    jdbc.update("DELETE FROM cleaning_category");
    jdbc.update("DELETE FROM cleaning_area_type");
  }
}
