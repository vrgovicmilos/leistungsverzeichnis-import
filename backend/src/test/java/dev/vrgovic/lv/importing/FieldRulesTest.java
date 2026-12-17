package dev.vrgovic.lv.importing;

import static dev.vrgovic.lv.importing.WorkbookFixtures.formula;
import static dev.vrgovic.lv.importing.WorkbookFixtures.issues;
import static dev.vrgovic.lv.importing.WorkbookFixtures.issuesAtRow;
import static dev.vrgovic.lv.importing.WorkbookFixtures.valid;
import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.catalog.CleaningSchedule;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class FieldRulesTest {

  @ParameterizedTest(name = "{0}.{1}")
  @CsvSource({
    "AreaTypes, name",
    "Categories, name",
    "Categories, cleaning_area_type",
    "PerformanceTypes, name",
    "PerformanceTypes, cleaning_category"
  })
  void requiredFieldMissing(String sheet, String column) {
    // AreaTypes has only the name column: without another value the row would be blank.
    WorkbookFixtures.Builder workbook =
        valid().rowWith(sheet, column, "  ").addColumn(sheet, "notes", "Notiz");
    int row = workbook.lastRow(sheet);

    ValidationResult result = workbook.validate();

    assertThat(issuesAtRow(result, sheet, row))
        .filteredOn(issue -> issue.check() == Check.REQUIRED)
        .singleElement()
        .satisfies(issue -> {
          assertThat(issue.code()).isEqualTo(IssueCode.VALUE_REQUIRED);
          assertThat(issue.column().name()).isEqualTo(column);
        });
  }

  @Test
  void formulaCellIsRejected() {
    ValidationResult result =
        valid().rowWith("Categories", "sort_order", formula("1+2")).validate();

    assertThat(issues(result, IssueCode.FORMULA_NOT_ALLOWED))
        .singleElement()
        .satisfies(issue -> {
          assertThat(issue.value()).isEqualTo("=1+2");
          assertThat(issue.params()).isEqualTo(Map.of("formula", "1+2"));
          assertThat(issue.column().name()).isEqualTo("sort_order");
        });
  }

  static Stream<Arguments> lengths() {
    return Stream.of(
        Arguments.of("AreaTypes", "name", "a".repeat(256), 255),
        Arguments.of("Categories", "code", "C".repeat(51), 50),
        Arguments.of("AreaTypes", "name", "😀".repeat(255), null));
  }

  @ParameterizedTest(name = "{0}.{1} max {3}")
  @MethodSource("lengths")
  void tooLongValuesAreRejected(String sheet, String column, String value, Integer maxLength) {
    WorkbookFixtures.Builder workbook = valid().rowWith(sheet, column, value);
    int row = workbook.lastRow(sheet);

    ValidationResult result = workbook.validate();

    var tooLong =
        issuesAtRow(result, sheet, row).stream()
            .filter(issue -> issue.code() == IssueCode.VALUE_TOO_LONG)
            .toList();
    if (maxLength == null) {
      assertThat(tooLong).isEmpty();
    } else {
      assertThat(tooLong)
          .singleElement()
          .satisfies(issue ->
              assertThat(issue.params())
                  .isEqualTo(Map.of("maxLength", maxLength, "length", maxLength + 1)));
    }
  }

  static Stream<Arguments> invalidValues() {
    return Stream.of(
        Arguments.of("Categories", "sort_order", 3.5, IssueCode.INTEGER_INVALID),
        Arguments.of("Categories", "sort_order", "abc", IssueCode.INTEGER_INVALID),
        Arguments.of("Categories", "sort_order", 3_000_000_000L, IssueCode.INTEGER_INVALID),
        Arguments.of(
            "PerformanceTypes", "estimated_duration_minutes", 0, IssueCode.VALUE_NOT_POSITIVE),
        Arguments.of(
            "PerformanceTypes", "estimated_duration_minutes", -5, IssueCode.VALUE_NOT_POSITIVE),
        Arguments.of("PerformanceTypes", "cleaning_schedule", "YEARLY", IssueCode.SCHEDULE_INVALID),
        Arguments.of("PerformanceTypes", "active", "vielleicht", IssueCode.BOOLEAN_INVALID),
        Arguments.of("PerformanceTypes", "active", 1, IssueCode.BOOLEAN_INVALID));
  }

  @ParameterizedTest(name = "{1} = {2}")
  @MethodSource("invalidValues")
  void invalidFieldValuesAreReported(
      String sheet, String column, Object value, IssueCode expected) {
    WorkbookFixtures.Builder workbook = valid().rowWith(sheet, column, value);
    int row = workbook.lastRow(sheet);

    ValidationResult result = workbook.validate();

    assertThat(issuesAtRow(result, sheet, row))
        .filteredOn(issue -> issue.check() == Check.FORMAT)
        .extracting(ValidationIssue::code, issue -> issue.column().name())
        .containsExactly(org.assertj.core.groups.Tuple.tuple(expected, column));
  }

  static Stream<Arguments> validValues() {
    return Stream.of(
        Arguments.of("Categories", "sort_order", 3.0, 3),
        Arguments.of("Categories", "sort_order", "12", 12),
        Arguments.of("Categories", "sort_order", -1, -1),
        Arguments.of("PerformanceTypes", "cleaning_schedule", "weekly", CleaningSchedule.WEEKLY),
        Arguments.of("PerformanceTypes", "active", true, true),
        Arguments.of("PerformanceTypes", "active", "Nein", false),
        Arguments.of("PerformanceTypes", "active", "FALSE", false),
        Arguments.of("PerformanceTypes", "active", "WAHR", true),
        Arguments.of("PerformanceTypes", "active", "falsch", false));
  }

  @ParameterizedTest(name = "{1} = {2}")
  @MethodSource("validValues")
  void validFieldValuesAreAccepted(String sheet, String column, Object value, Object expected) {
    WorkbookFixtures.Builder workbook = valid().rowWith(sheet, column, value);
    int row = workbook.lastRow(sheet);

    ValidationResult result = workbook.validate();

    assertThat(issuesAtRow(result, sheet, row))
        .filteredOn(issue -> issue.check() == Check.FORMAT)
        .isEmpty();
    assertThat(draftValue(result.draft().orElseThrow(), sheet, column, row)).isEqualTo(expected);
  }

  private static Object draftValue(ImportDraft draft, String sheet, String column, int row) {
    if (sheet.equals("Categories")) {
      return draft.categories().stream()
          .filter(category -> category.row() == row)
          .findFirst()
          .orElseThrow()
          .sortOrder();
    }
    var performanceType =
        draft.performanceTypes().stream()
            .filter(candidate -> candidate.row() == row)
            .findFirst()
            .orElseThrow();
    return column.equals("active") ? performanceType.active() : performanceType.cleaningSchedule();
  }
}
