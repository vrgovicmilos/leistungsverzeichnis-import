package dev.vrgovic.lv.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The version of one tenant's catalog. Technical, not a domain entity: every commit locks this row
 * and increments the version, so a preview computed on an older version is detected as stale.
 */
@Entity
@Table(name = "catalog_state")
class CatalogState {

  @Id
  @Column(name = "tenant_id")
  private Long tenantId;

  @Column(name = "version", nullable = false)
  private long version;

  protected CatalogState() {}

  long getVersion() {
    return version;
  }

  void incrementVersion() {
    version++;
  }
}
