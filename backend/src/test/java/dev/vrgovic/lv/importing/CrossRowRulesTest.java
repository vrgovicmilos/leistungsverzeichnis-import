package dev.vrgovic.lv.importing;

import static dev.vrgovic.lv.importing.WorkbookFixtures.issues;
import static dev.vrgovic.lv.importing.WorkbookFixtures.issuesAtRow;
import static dev.vrgovic.lv.importing.WorkbookFixtures.valid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import dev.vrgovic.lv.importing.draft.AreaTypeDraft;
import dev.vrgovic.lv.importing.draft.CategoryDraft;
import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.IssueColumn;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CrossRowRulesTest {

  @ParameterizedTest
  @ValueSource(strings = {"AreaTypes", "Categories", "PerformanceTypes"})
  void duplicateNamesAreReportedWithTheFirstRow(String sheet) {
    WorkbookFixtures.Builder workbook = valid().clearRows(sheet);
    if (sheet.equals("AreaTypes")) {
      // keep the area type the base category references
      workbook.row(sheet, "Büro").row(sheet, "Sanitär").row(sheet, "Lager").row(sheet, "büro");
    } else {
      workbook
          .rowWith(sheet, "name", "Büro")
          .rowWith(sheet, "name", "Sanitär")
          .rowWith(sheet, "name", "Bodenflächen reinigen")
          .rowWith(sheet, "name", "büro");
    }

    ValidationResult result = workbook.validate();

    assertThat(issues(result, IssueCode.NAME_DUPLICATE))
        .singleElement()
        .satisfies(issue -> {
          assertThat(issue.sheet()).isEqualTo(sheet);
          assertThat(issue.row()).isEqualTo(5);
          assertThat(issue.value()).isEqualTo("büro");
          assertThat(issue.params()).isEqualTo(Map.of("firstRow", 2));
        });
  }

  @Test
  void duplicateCategoryCodeIsReported() {
    ValidationResult result =
        valid()
            .clearRows("Categories")
            .row("Categories", "Bodenflächen reinigen", "BODEN", null, "Büro")
            .row("Categories", "Glas reinigen", "boden", null, "Büro")
            .row("Categories", "Fenster reinigen", null, null, "Büro")
            .row("Categories", "Türen reinigen", null, null, "Büro")
            .validate();

    assertThat(issues(result, Check.DUPLICATES))
        .singleElement()
        .satisfies(issue -> {
          assertThat(issue.code()).isEqualTo(IssueCode.CODE_DUPLICATE);
          assertThat(issue.row()).isEqualTo(3);
          assertThat(issue.params()).isEqualTo(Map.of("firstRow", 2));
        });
  }

  @Test
  void namesDifferingOnlyByAccentAreNotDuplicates() {
    ValidationResult result = valid().row("AreaTypes", "Buro").validate();

    assertThat(issues(result, Check.DUPLICATES)).isEmpty();
  }

  @Test
  void valuesAreTrimmedAndNormalized() {
    ValidationResult result =
        valid()
            .clearRows("AreaTypes")
            .row("AreaTypes", " Bu\u0308ro\u00A0")
            .blankRow("AreaTypes")
            .row("AreaTypes", "Büro")
            .validate();

    assertThat(result.draft().orElseThrow().areaTypes())
        .containsExactly(new AreaTypeDraft(2, "Büro"), new AreaTypeDraft(4, "Büro"));
    assertThat(result.draft().orElseThrow().areaTypes().getFirst().name()).isEqualTo("B\u00FCro");
    assertThat(issuesAtRow(result, "AreaTypes", 3)).isEmpty();
    assertThat(issues(result, IssueCode.NAME_DUPLICATE))
        .singleElement()
        .satisfies(issue -> {
          assertThat(issue.row()).isEqualTo(4);
          assertThat(issue.params()).isEqualTo(Map.of("firstRow", 2));
        });
  }

  @Test
  void unknownReferencesAreReported() {
    WorkbookFixtures.Builder workbook =
        valid()
            .rowWith("Categories", "cleaning_area_type", "Lager")
            .rowWith("PerformanceTypes", "cleaning_category", "Fenster reinigen");
    int categoryRow = workbook.lastRow("Categories");
    int performanceTypeRow = workbook.lastRow("PerformanceTypes");

    ValidationResult result = workbook.validate();

    assertThat(issues(result, Check.REFERENCES))
        .extracting(
            ValidationIssue::code,
            ValidationIssue::row,
            ValidationIssue::column,
            ValidationIssue::value)
        .containsExactly(
            tuple(
                IssueCode.AREA_TYPE_NOT_FOUND,
                categoryRow,
                new IssueColumn("cleaning_area_type", "D"),
                "Lager"),
            tuple(
                IssueCode.CATEGORY_NOT_FOUND,
                performanceTypeRow,
                new IssueColumn("cleaning_category", "B"),
                "Fenster reinigen"));
  }

  @Test
  void referencesToLaterRowsAndOtherSpellingsResolve() {
    WorkbookFixtures.Builder workbook =
        valid()
            .clearRows("AreaTypes")
            .clearRows("Categories")
            .clearRows("PerformanceTypes")
            .row("Categories", "Bodenflächen reinigen", null, null, "büro")
            .row("Categories", "Glas reinigen", null, null, "Sanitär")
            .row("PerformanceTypes", "Glas putzen", "Glas reinigen", "WEEKLY", true, 15)
            .row("PerformanceTypes", "Abfall leeren", "Bodenflächen reinigen", "DAILY", true, 5);
    for (String name :
        List.of("Sanitär", "Lager", "Küche", "Flur", "Treppenhaus", "Keller", "Aula")) {
      workbook.row("AreaTypes", name);
    }
    workbook.row("AreaTypes", "Büro");

    ValidationResult result = workbook.validate();

    assertThat(issues(result, Check.REFERENCES)).isEmpty();
    assertThat(result.draft().orElseThrow().categories().getFirst())
        .isEqualTo(new CategoryDraft(2, "Bodenflächen reinigen", null, null, "Büro"));
  }

  @Test
  void incompletePerformanceTypeWarns() {
    WorkbookFixtures.Builder workbook =
        valid()
            .row("PerformanceTypes", "Fenster putzen", "Bodenflächen reinigen", null, null, "abc");
    int row = workbook.lastRow("PerformanceTypes");

    ValidationResult result = workbook.validate();

    assertThat(issuesAtRow(result, "PerformanceTypes", row))
        .extracting(ValidationIssue::code, issue -> issue.column().name())
        .containsExactly(
            tuple(IssueCode.VALUE_RECOMMENDED, "cleaning_schedule"),
            tuple(IssueCode.VALUE_RECOMMENDED, "active"),
            tuple(IssueCode.INTEGER_INVALID, "estimated_duration_minutes"));
    assertThat(result.issues())
        .filteredOn(issue -> issue.severity() == Severity.ERROR)
        .extracting(ValidationIssue::code)
        .containsExactly(IssueCode.INTEGER_INVALID);
  }

  @Test
  void unusedAreaTypesAndCategoriesWarn() {
    ValidationResult result =
        valid().row("AreaTypes", "Lager").row("Categories", "Glas", null, null, "Büro").validate();

    assertThat(issues(result, Check.COMPLETENESS))
        .extracting(ValidationIssue::code, ValidationIssue::value)
        .containsExactly(
            tuple(IssueCode.AREA_TYPE_WITHOUT_CATEGORIES, "Lager"),
            tuple(IssueCode.CATEGORY_WITHOUT_PERFORMANCE_TYPES, "Glas"));
    assertThat(result.hasErrors()).isFalse();
  }

  @Test
  void issueCarriesLocationAndOriginalValue() {
    ValidationResult result =
        valid()
            .row("AreaTypes", "Lager")
            .withoutSheet("Categories")
            .sheet("Categories", "cleaning_area_type", "name", "sort_order", "code")
            .row("Categories", "Büro", "Bodenflächen reinigen", 10, "BODEN")
            .row("Categories", "Büro", "Glas reinigen", null, null)
            .row("Categories", "Büro", "Fenster reinigen", 3.5, null)
            .row("Categories", "Büro", " ", null, "TUER")
            .validate();

    List<ValidationIssue> issues = result.issues();
    ValidationIssue integer = issues(result, IssueCode.INTEGER_INVALID).getFirst();
    assertThat(integer)
        .isEqualTo(
            new ValidationIssue(
                IssueCode.INTEGER_INVALID,
                Severity.ERROR,
                Check.FORMAT,
                "Categories",
                4,
                new IssueColumn("sort_order", "C"),
                "3.5",
                Map.of("min", Integer.MIN_VALUE, "max", Integer.MAX_VALUE)));
    int position = issues.indexOf(integer);
    assertThat(issues.subList(0, position))
        .anyMatch(issue -> "AreaTypes".equals(issue.sheet()))
        .noneMatch(issue -> Integer.valueOf(5).equals(issue.row()));
    assertThat(issues.subList(position + 1, issues.size()))
        .noneMatch(issue -> "AreaTypes".equals(issue.sheet()))
        .anyMatch(
            issue -> "Categories".equals(issue.sheet()) && Integer.valueOf(5).equals(issue.row()));
  }
}
