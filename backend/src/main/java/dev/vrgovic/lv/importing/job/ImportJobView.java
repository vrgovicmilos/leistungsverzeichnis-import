package dev.vrgovic.lv.importing.job;

import dev.vrgovic.lv.importing.preview.ImportPreview;
import java.time.Instant;
import java.util.UUID;

/**
 * An import job as the API returns it. {@code counts} is null when the file could not be read;
 * {@code preview} is null unless the file was valid.
 */
public record ImportJobView(
    UUID id,
    ImportStatus status,
    String fileName,
    String fileSha256,
    Instant createdAt,
    Instant committedAt,
    EntityCounts counts,
    IssueSummary issueSummary,
    ImportPreview preview) {

  public record EntityCounts(int areaTypes, int categories, int performanceTypes) {}
}
