package dev.vrgovic.lv.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A kind of area to be cleaned, e.g. "Büro". Package-private: use {@link CatalogService}. */
@Entity
@Table(name = "cleaning_area_type")
class CleaningAreaType {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private long tenantId;

  @Column(name = "name", nullable = false, length = 255)
  private String name;

  protected CleaningAreaType() {}

  CleaningAreaType(long tenantId, String name) {
    this.tenantId = tenantId;
    this.name = name;
  }

  Long getId() {
    return id;
  }

  long getTenantId() {
    return tenantId;
  }

  String getName() {
    return name;
  }

  void rename(String name) {
    this.name = name;
  }
}
