package dev.vrgovic.lv.importing;

import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.importing.draft.CategoryDraft;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Validates the committed sample workbooks in {@code samples/}. */
class SampleWorkbooksTest {

  private static final Logger log = LoggerFactory.getLogger(SampleWorkbooksTest.class);

  @Test
  void validSampleWorkbook() throws IOException {
    ValidationResult result = validate("valid.xlsx");

    assertThat(result.issues()).isEmpty();
    ImportDraft draft = result.draft().orElseThrow();
    assertThat(draft.areaTypes()).hasSize(5);
    assertThat(draft.categories()).hasSize(7);
    assertThat(draft.performanceTypes()).hasSize(12);
    CategoryDraft first = draft.categories().getFirst();
    int referencedRow =
        draft.areaTypes().stream()
            .filter(areaType -> areaType.name().equals(first.cleaningAreaType()))
            .findFirst()
            .orElseThrow()
            .row();
    assertThat(referencedRow).as("area type listed further down").isGreaterThan(first.row());
  }

  /** Spec import-preview, "Changed sample is valid". */
  @Test
  void changedSampleIsValid() throws IOException {
    ValidationResult result = validate("valid-changed.xlsx");

    assertThat(result.issues()).isEmpty();
  }

  @Test
  void invalidSampleHasAnIssueForEveryCheck() throws IOException {
    ValidationResult result = validate("invalid.xlsx");

    assertThat(result.issues()).extracting(ValidationIssue::check).contains(Check.values());
    assertThat(WorkbookFixtures.issues(result, Check.FILE))
        .extracting(ValidationIssue::code)
        .containsOnly(IssueCode.COLUMN_UNKNOWN);
    assertThat(result.hasErrors()).isTrue();
  }

  @Test
  void largeFileAtTheLimit() throws IOException {
    Path file = SampleWorkbookGenerator.SAMPLES.resolve("large.xlsx");

    long start = System.nanoTime();
    ValidationResult result = validate("large.xlsx");
    Duration elapsed = Duration.ofNanos(System.nanoTime() - start);

    log.info(
        "Validated {} ({} bytes, {} data rows) in {} ms",
        file,
        Files.size(file),
        result.draft().map(ImportDraft::rowCount).orElse(0),
        elapsed.toMillis());
    assertThat(result.hasErrors()).isFalse();
    assertThat(result.draft().orElseThrow().rowCount()).isEqualTo(10_000);
    assertThat(elapsed).isLessThan(Duration.ofSeconds(10));
  }

  private static ValidationResult validate(String sample) throws IOException {
    try (InputStream in = Files.newInputStream(SampleWorkbookGenerator.SAMPLES.resolve(sample))) {
      return new ImportValidator().validate(in);
    }
  }
}
