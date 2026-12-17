package dev.vrgovic.lv.importing.job;

import dev.vrgovic.lv.api.ApiException;
import dev.vrgovic.lv.api.ErrorCode;
import java.time.Instant;
import java.util.Map;

/** The coded errors of the import job endpoints. */
public final class ImportJobException extends ApiException {

  private ImportJobException(ErrorCode code, String detail, Map<String, Object> params) {
    super(code, detail, params);
  }

  public static ImportJobException fileRequired() {
    return new ImportJobException(
        ErrorCode.FILE_REQUIRED, "Multipart field 'file' is missing", Map.of());
  }

  static ImportJobException notFound(String id) {
    return new ImportJobException(
        ErrorCode.IMPORT_NOT_FOUND, "No import job " + id + " for this tenant", Map.of("id", id));
  }

  static ImportJobException alreadyCommitted(Instant committedAt) {
    return new ImportJobException(
        ErrorCode.IMPORT_ALREADY_COMMITTED,
        "Import job was committed at " + committedAt,
        Map.of("committedAt", committedAt.toString()));
  }

  static ImportJobException invalid(int errors) {
    return new ImportJobException(
        ErrorCode.IMPORT_INVALID,
        "Import job has " + errors + " errors and cannot be committed",
        Map.of("errors", errors));
  }

  static ImportJobException stale(long baseVersion, long currentVersion) {
    return new ImportJobException(
        ErrorCode.IMPORT_STALE,
        "Preview was computed on catalog version "
            + baseVersion
            + ", the catalog is now at version "
            + currentVersion,
        Map.of("baseVersion", baseVersion, "currentVersion", currentVersion));
  }

  static ImportJobException removalsNotConfirmed(int removals) {
    return new ImportJobException(
        ErrorCode.REMOVALS_NOT_CONFIRMED,
        "Commit would remove " + removals + " records; confirmRemovals must be true",
        Map.of("removals", removals));
  }
}
