package dev.vrgovic.lv.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A group of cleaning services within an area type, e.g. "Bodenflächen reinigen". The database
 * guarantees that the area type belongs to the same tenant (composite foreign key).
 */
@Entity
@Table(name = "cleaning_category")
class CleaningCategory {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private long tenantId;

  @Column(name = "name", nullable = false, length = 255)
  private String name;

  @Column(name = "code", length = 50)
  private String code;

  @Column(name = "sort_order")
  private Integer sortOrder;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cleaning_area_type_id", nullable = false)
  private CleaningAreaType cleaningAreaType;

  protected CleaningCategory() {}

  CleaningCategory(
      long tenantId,
      String name,
      String code,
      Integer sortOrder,
      CleaningAreaType cleaningAreaType) {
    this.tenantId = tenantId;
    this.name = name;
    this.code = code;
    this.sortOrder = sortOrder;
    this.cleaningAreaType = cleaningAreaType;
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

  String getCode() {
    return code;
  }

  Integer getSortOrder() {
    return sortOrder;
  }

  CleaningAreaType getCleaningAreaType() {
    return cleaningAreaType;
  }

  void clearCode() {
    this.code = null;
  }

  void update(String name, String code, Integer sortOrder, CleaningAreaType cleaningAreaType) {
    this.name = name;
    this.code = code;
    this.sortOrder = sortOrder;
    this.cleaningAreaType = cleaningAreaType;
  }
}
