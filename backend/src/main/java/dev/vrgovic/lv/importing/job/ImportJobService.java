package dev.vrgovic.lv.importing.job;

import dev.vrgovic.lv.api.RequestInvalidException;
import dev.vrgovic.lv.catalog.CatalogService;
import dev.vrgovic.lv.catalog.VersionedCatalog;
import dev.vrgovic.lv.importing.ImportValidator;
import dev.vrgovic.lv.importing.ValidationResult;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import dev.vrgovic.lv.importing.job.ImportJobView.EntityCounts;
import dev.vrgovic.lv.importing.preview.CatalogDiff;
import dev.vrgovic.lv.importing.preview.ImportPreview;
import dev.vrgovic.lv.tenancy.TenantId;
import java.io.InputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Upload, read and commit of import jobs. Validation runs outside any transaction; the commit is
 * one transaction that starts by locking the tenant's catalog version.
 */
@Service
public class ImportJobService {

  static final int MAX_PAGE_SIZE = 500;
  private static final int MAX_FILE_NAME_LENGTH = 255;
  private static final TypeReference<List<ValidationIssue>> ISSUE_LIST = new TypeReference<>() {};

  private final ImportValidator validator = new ImportValidator();
  private final ImportJobRepository jobs;
  private final CatalogService catalog;
  private final JsonMapper json;

  ImportJobService(ImportJobRepository jobs, CatalogService catalog, JsonMapper json) {
    this.jobs = jobs;
    this.catalog = catalog;
    this.json = json;
  }

  /** Validates the file, computes the preview when it is valid and stores the job. */
  public ImportJobView upload(TenantId tenant, String originalFileName, InputStream file) {
    MessageDigest sha256 = sha256();
    ValidationResult result = validator.validate(new DigestInputStream(file, sha256));
    ImportDraft draft = result.draft().orElse(null);

    ImportStatus status = result.hasErrors() ? ImportStatus.INVALID : ImportStatus.VALID;
    Long baseVersion = null;
    ImportPreview preview = null;
    if (status == ImportStatus.VALID) {
      VersionedCatalog current = catalog.readVersioned(tenant);
      baseVersion = current.version();
      preview = new CatalogDiff().compute(current.catalog(), draft).preview();
    }
    ImportJob job =
        new ImportJob(
            tenant.value(),
            status,
            fileName(originalFileName),
            HexFormat.of().formatHex(sha256.digest()),
            baseVersion,
            draft == null ? null : json.writeValueAsString(draft),
            json.writeValueAsString(result.issues()),
            preview == null ? null : json.writeValueAsString(preview),
            Instant.now().truncatedTo(ChronoUnit.MICROS));
    return view(jobs.save(job));
  }

  @Transactional(readOnly = true)
  public ImportJobView get(TenantId tenant, String id) {
    return view(find(tenant, id));
  }

  /** Filters combine with AND; {@code sheet} ignores case. */
  @Transactional(readOnly = true)
  public IssuePage issues(
      TenantId tenant,
      String id,
      Check check,
      Severity severity,
      String sheet,
      int page,
      int size) {
    if (page < 0) {
      throw new RequestInvalidException("page", Integer.toString(page));
    }
    if (size < 1 || size > MAX_PAGE_SIZE) {
      throw new RequestInvalidException("size", Integer.toString(size));
    }
    List<ValidationIssue> matching =
        issues(find(tenant, id)).stream()
            .filter(issue -> check == null || issue.check() == check)
            .filter(issue -> severity == null || issue.severity() == severity)
            .filter(issue -> sheet == null || sheet.equalsIgnoreCase(issue.sheet()))
            .toList();
    int from = (int) Math.min((long) page * size, matching.size());
    int to = Math.min(from + size, matching.size());
    int totalPages = (matching.size() + size - 1) / size;
    return new IssuePage(matching.subList(from, to), page, size, matching.size(), totalPages);
  }

  /**
   * Applies a valid job. The catalog lock comes first, so the job and catalog reads that follow see
   * the latest committed state and concurrent commits of one tenant run one after the other. The
   * changes are recomputed from the stored draft under the lock; the version check guarantees they
   * equal the preview the user saw.
   */
  @Transactional
  public ImportJobView commit(TenantId tenant, String id, boolean confirmRemovals) {
    long currentVersion = catalog.lockForWrite(tenant);
    ImportJob job =
        jobs.findForUpdate(parseId(id), tenant.value())
            .orElseThrow(() -> ImportJobException.notFound(id));
    switch (job.getStatus()) {
      case COMMITTED -> throw ImportJobException.alreadyCommitted(job.getCommittedAt());
      case INVALID ->
          throw ImportJobException.invalid(
              (int) issues(job).stream().filter(i -> i.severity() == Severity.ERROR).count());
      case VALID -> {}
    }
    if (job.getBaseCatalogVersion() != currentVersion) {
      throw ImportJobException.stale(job.getBaseCatalogVersion(), currentVersion);
    }
    CatalogDiff.Result diff =
        new CatalogDiff()
            .compute(catalog.read(tenant), json.readValue(job.getDraft(), ImportDraft.class));
    int removals = diff.changes().removals();
    if (removals > 0 && !confirmRemovals) {
      throw ImportJobException.removalsNotConfirmed(removals);
    }
    catalog.apply(tenant, diff.changes());
    job.markCommitted(Instant.now().truncatedTo(ChronoUnit.MICROS));
    return view(job);
  }

  private ImportJob find(TenantId tenant, String id) {
    return jobs.findByIdAndTenantId(parseId(id), tenant.value())
        .orElseThrow(() -> ImportJobException.notFound(id));
  }

  /** Only the canonical UUID form; anything else cannot name a job. */
  private static UUID parseId(String id) {
    try {
      UUID uuid = UUID.fromString(id);
      if (uuid.toString().equals(id.toLowerCase(Locale.ROOT))) {
        return uuid;
      }
    } catch (IllegalArgumentException e) {
      // falls through to not found
    }
    throw ImportJobException.notFound(id);
  }

  private ImportJobView view(ImportJob job) {
    ImportDraft draft =
        job.getDraft() == null ? null : json.readValue(job.getDraft(), ImportDraft.class);
    return new ImportJobView(
        job.getId(),
        job.getStatus(),
        job.getFileName(),
        job.getFileSha256(),
        job.getCreatedAt(),
        job.getCommittedAt(),
        draft == null
            ? null
            : new EntityCounts(
                draft.areaTypes().size(),
                draft.categories().size(),
                draft.performanceTypes().size()),
        IssueSummary.of(issues(job)),
        job.getPreview() == null ? null : json.readValue(job.getPreview(), ImportPreview.class));
  }

  private List<ValidationIssue> issues(ImportJob job) {
    return json.readValue(job.getIssues(), ISSUE_LIST);
  }

  /** The client's file name without any path, at most 255 characters; null when empty. */
  static String fileName(String original) {
    if (original == null) {
      return null;
    }
    String name =
        original
            .substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1)
            .strip();
    if (name.isEmpty()) {
      return null;
    }
    if (name.codePointCount(0, name.length()) > MAX_FILE_NAME_LENGTH) {
      name = name.substring(0, name.offsetByCodePoints(0, MAX_FILE_NAME_LENGTH));
    }
    return name;
  }

  private static MessageDigest sha256() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by every JDK", e);
    }
  }
}
