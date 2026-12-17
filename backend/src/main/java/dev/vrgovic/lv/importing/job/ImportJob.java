package dev.vrgovic.lv.importing.job;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One uploaded file with its validation result and preview. Draft, issues and preview are JSON
 * documents, serialized by {@link ImportJobService}; they are written once and read whole.
 */
@Entity
@Table(name = "import_job")
class ImportJob {

  @Id
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(name = "id", length = 36)
  private UUID id;

  @Column(name = "tenant_id", nullable = false, updatable = false)
  private long tenantId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private ImportStatus status;

  @Column(name = "file_name", length = 255)
  private String fileName;

  @Column(name = "file_sha256", nullable = false, length = 64, columnDefinition = "char(64)")
  private String fileSha256;

  @Column(name = "base_catalog_version")
  private Long baseCatalogVersion;

  @Column(name = "draft", columnDefinition = "json")
  private String draft;

  @Column(name = "issues", nullable = false, columnDefinition = "json")
  private String issues;

  @Column(name = "preview", columnDefinition = "json")
  private String preview;

  @Column(name = "created_at", nullable = false, columnDefinition = "datetime(6)")
  private Instant createdAt;

  @Column(name = "committed_at", columnDefinition = "datetime(6)")
  private Instant committedAt;

  protected ImportJob() {}

  ImportJob(
      long tenantId,
      ImportStatus status,
      String fileName,
      String fileSha256,
      Long baseCatalogVersion,
      String draft,
      String issues,
      String preview,
      Instant createdAt) {
    this.id = UUID.randomUUID();
    this.tenantId = tenantId;
    this.status = status;
    this.fileName = fileName;
    this.fileSha256 = fileSha256;
    this.baseCatalogVersion = baseCatalogVersion;
    this.draft = draft;
    this.issues = issues;
    this.preview = preview;
    this.createdAt = createdAt;
  }

  void markCommitted(Instant at) {
    status = ImportStatus.COMMITTED;
    committedAt = at;
  }

  UUID getId() {
    return id;
  }

  ImportStatus getStatus() {
    return status;
  }

  String getFileName() {
    return fileName;
  }

  String getFileSha256() {
    return fileSha256;
  }

  Long getBaseCatalogVersion() {
    return baseCatalogVersion;
  }

  String getDraft() {
    return draft;
  }

  String getIssues() {
    return issues;
  }

  String getPreview() {
    return preview;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getCommittedAt() {
    return committedAt;
  }
}
