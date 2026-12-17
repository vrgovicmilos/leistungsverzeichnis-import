package dev.vrgovic.lv.importing;

import static dev.vrgovic.lv.importing.WorkbookFixtures.empty;
import static dev.vrgovic.lv.importing.WorkbookFixtures.issues;
import static dev.vrgovic.lv.importing.WorkbookFixtures.valid;
import static org.assertj.core.api.Assertions.assertThat;

import dev.vrgovic.lv.importing.draft.CategoryDraft;
import dev.vrgovic.lv.importing.issue.Check;
import dev.vrgovic.lv.importing.issue.IssueCode;
import dev.vrgovic.lv.importing.issue.Severity;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbookType;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ImportValidatorFileTest {

  static Stream<Arguments> notXlsxFiles() {
    return Stream.of(
        Arguments.of(
            "plain text",
            (Supplier<byte[]>) () -> "name\nBüro\n".getBytes(StandardCharsets.UTF_8),
            IssueCode.FILE_NOT_XLSX),
        Arguments.of(
            "legacy .xls",
            (Supplier<byte[]>) () -> workbook(new HSSFWorkbook()),
            IssueCode.FILE_NOT_XLSX),
        Arguments.of(
            "macro-enabled .xlsm",
            (Supplier<byte[]>) () -> workbook(new XSSFWorkbook(XSSFWorkbookType.XLSM)),
            IssueCode.FILE_NOT_XLSX),
        Arguments.of(
            "Word .docx",
            (Supplier<byte[]>) ImportValidatorFileTest::docx,
            IssueCode.FILE_NOT_XLSX),
        Arguments.of(
            "truncated .xlsx",
            (Supplier<byte[]>)
                () -> {
                  byte[] bytes = valid().bytes();
                  return Arrays.copyOf(bytes, bytes.length / 2);
                },
            IssueCode.FILE_UNREADABLE));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("notXlsxFiles")
  void fileThatIsNotAnXlsxWorkbookIsRejected(
      String description, Supplier<byte[]> file, IssueCode expected) {
    ValidationResult result = WorkbookFixtures.validate(file.get());

    assertThat(result.issues()).hasSize(1);
    assertThat(result.issues().getFirst().code()).isEqualTo(expected);
    assertThat(result.issues().getFirst().check()).isEqualTo(Check.FILE);
    assertThat(result.draft()).isEmpty();
  }

  static Stream<Arguments> structureProblems() {
    return Stream.of(
        Arguments.of(
            "missing sheet",
            valid().withoutSheet("Categories"),
            IssueCode.SHEET_MISSING,
            "Categories",
            null,
            null),
        Arguments.of(
            "missing column",
            valid().dropColumn("PerformanceTypes", "name"),
            IssueCode.COLUMN_MISSING,
            "PerformanceTypes",
            "name",
            null),
        Arguments.of(
            "duplicate column",
            valid().addColumn("AreaTypes", "name", "Büro"),
            IssueCode.COLUMN_DUPLICATE,
            "AreaTypes",
            "name",
            "B"),
        Arguments.of(
            "unknown column",
            valid().addColumn("Categories", "notes", "x"),
            IssueCode.COLUMN_UNKNOWN,
            "Categories",
            "notes",
            "E"),
        Arguments.of("only header rows", empty(), IssueCode.FILE_NO_DATA, null, null, null));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("structureProblems")
  void structureProblemsAreReported(
      String description,
      WorkbookFixtures.Builder workbook,
      IssueCode expected,
      String sheet,
      String column,
      String letter) {
    ValidationResult result = workbook.validate();

    assertThat(issues(result, Check.FILE))
        .extracting(ValidationIssue::code)
        .containsExactly(expected);
    ValidationIssue issue = issues(result, expected).getFirst();
    assertThat(issue.sheet()).isEqualTo(sheet);
    if (column != null) {
      assertThat(issue.column().name()).isEqualTo(column);
      assertThat(issue.column().letter()).isEqualTo(letter);
    }
    if (expected == IssueCode.SHEET_MISSING) {
      assertThat(issue.params()).isEqualTo(Map.of("sheet", "Categories"));
    }
    boolean warningOnly = expected.severity() == Severity.WARNING;
    assertThat(result.draft().isPresent()).isEqualTo(warningOnly);
  }

  @Test
  void columnsMatchedByHeaderNameInAnyOrder() {
    ValidationResult result =
        valid()
            .withoutSheet("Categories")
            .sheet("categories", "CLEANING_AREA_TYPE", "Sort_Order", "Name", "code")
            .row("categories", "Büro", 10, "Bodenflächen reinigen", "BODEN")
            .validate();

    assertThat(issues(result, Check.FILE)).isEmpty();
    assertThat(result.draft().orElseThrow().categories())
        .containsExactly(new CategoryDraft(2, "Bodenflächen reinigen", "BODEN", 10, "Büro"));
  }

  @Test
  void tooManyRows() {
    WorkbookFixtures.Builder workbook = valid().clearRows("AreaTypes");
    for (int i = 0; i < 10_001 - 2; i++) {
      workbook.row("AreaTypes", "Bereich " + i);
    }

    ValidationResult result = workbook.validate();

    assertThat(result.issues())
        .singleElement()
        .satisfies(issue -> {
          assertThat(issue.code()).isEqualTo(IssueCode.FILE_TOO_MANY_ROWS);
          assertThat(issue.params()).isEqualTo(Map.of("maxRows", 10_000));
        });
    assertThat(result.draft()).isEmpty();
  }

  private static byte[] workbook(Workbook workbook) {
    try (workbook;
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      workbook.createSheet("AreaTypes").createRow(0).createCell(0).setCellValue("name");
      workbook.write(out);
      return out.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private static byte[] docx() {
    try (XWPFDocument document = new XWPFDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      document.createParagraph().createRun().setText("Leistungsverzeichnis");
      document.write(out);
      return out.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
