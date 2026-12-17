package dev.vrgovic.lv.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A single cleaning service within a category, e.g. "Abfall leeren". The database guarantees that
 * the category belongs to the same tenant (composite foreign key).
 */
@Entity
@Table(name = "cleaning_performance_type")
class CleaningPerformanceType {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private long tenantId;

  @Column(name = "name", nullable = false, length = 255)
  private String name;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cleaning_category_id", nullable = false)
  private CleaningCategory cleaningCategory;

  @Enumerated(EnumType.STRING)
  @Column(name = "cleaning_schedule", length = 20)
  private CleaningSchedule cleaningSchedule;

  @Column(name = "active")
  private Boolean active;

  @Column(name = "estimated_duration_minutes")
  private Integer estimatedDurationMinutes;

  protected CleaningPerformanceType() {}

  CleaningPerformanceType(
      long tenantId,
      String name,
      CleaningCategory cleaningCategory,
      CleaningSchedule cleaningSchedule,
      Boolean active,
      Integer estimatedDurationMinutes) {
    this.tenantId = tenantId;
    this.name = name;
    this.cleaningCategory = cleaningCategory;
    this.cleaningSchedule = cleaningSchedule;
    this.active = active;
    this.estimatedDurationMinutes = estimatedDurationMinutes;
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

  CleaningCategory getCleaningCategory() {
    return cleaningCategory;
  }

  CleaningSchedule getCleaningSchedule() {
    return cleaningSchedule;
  }

  Boolean getActive() {
    return active;
  }

  Integer getEstimatedDurationMinutes() {
    return estimatedDurationMinutes;
  }

  void update(
      String name,
      CleaningCategory cleaningCategory,
      CleaningSchedule cleaningSchedule,
      Boolean active,
      Integer estimatedDurationMinutes) {
    this.name = name;
    this.cleaningCategory = cleaningCategory;
    this.cleaningSchedule = cleaningSchedule;
    this.active = active;
    this.estimatedDurationMinutes = estimatedDurationMinutes;
  }
}
