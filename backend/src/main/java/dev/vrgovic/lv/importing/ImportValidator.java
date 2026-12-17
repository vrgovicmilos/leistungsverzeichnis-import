package dev.vrgovic.lv.importing;

import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.ACTIVE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_AREA_TYPE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_CATEGORY;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CLEANING_SCHEDULE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.CODE;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.ESTIMATED_DURATION_MINUTES;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.NAME;
import static dev.vrgovic.lv.importing.workbook.WorkbookSchema.SORT_ORDER;

import com.ibm.icu.text.CollationKey;
import dev.vrgovic.lv.catalog.CleaningSchedule;
import dev.vrgovic.lv.importing.draft.AreaTypeDraft;
import dev.vrgovic.lv.importing.draft.CategoryDraft;
import dev.vrgovic.lv.importing.draft.ImportDraft;
import dev.vrgovic.lv.importing.draft.PerformanceTypeDraft;
import dev.vrgovic.lv.importing.issue.IssueColumn;
import dev.vrgovic.lv.importing.issue.ValidationIssue;
import dev.vrgovic.lv.importing.rule.AreaTypeReferenceRule;
import dev.vrgovic.lv.importing.rule.CategoryReferenceRule;
import dev.vrgovic.lv.importing.rule.CrossRowRule;
import dev.vrgovic.lv.importing.rule.DuplicateCodeRule;
import dev.vrgovic.lv.importing.rule.DuplicateNameRule;
import dev.vrgovic.lv.importing.rule.FieldOutcome;
import dev.vrgovic.lv.importing.rule.FieldRule;
import dev.vrgovic.lv.importing.rule.FieldRules;
import dev.vrgovic.lv.importing.rule.NameKeys;
import dev.vrgovic.lv.importing.rule.ParsedCell;
import dev.vrgovic.lv.importing.rule.ParsedRow;
import dev.vrgovic.lv.importing.rule.ParsedWorkbook;
import dev.vrgovic.lv.importing.rule.RecommendedFieldsRule;
import dev.vrgovic.lv.importing.rule.UnusedAreaTypeRule;
import dev.vrgovic.lv.importing.rule.UnusedCategoryRule;
import dev.vrgovic.lv.importing.workbook.ColumnSpec;
import dev.vrgovic.lv.importing.workbook.RawCell;
import dev.vrgovic.lv.importing.workbook.RawRow;
import dev.vrgovic.lv.importing.workbook.ReadOutcome;
import dev.vrgovic.lv.importing.workbook.SheetData;
import dev.vrgovic.lv.importing.workbook.WorkbookReader;
import dev.vrgovic.lv.importing.workbook.WorkbookSchema;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.apache.poi.ss.util.CellReference;

/**
 * Validates an uploaded workbook: reader (FILE), field rules per cell (REQUIRED, FORMAT), then
 * cross-row rules (DUPLICATES, REFERENCES, COMPLETENESS). Never stops at the first problem. Pure
 * logic without Spring or database access; safe to share between threads.
 */
public class ImportValidator {

  private static final List<CrossRowRule> CROSS_ROW_RULES =
      List.of(
          new DuplicateNameRule(),
          new DuplicateCodeRule(),
          new AreaTypeReferenceRule(),
          new CategoryReferenceRule(),
          new RecommendedFieldsRule(),
          new UnusedAreaTypeRule(),
          new UnusedCategoryRule());

  private static final Comparator<ValidationIssue> ISSUE_ORDER =
      Comparator.<ValidationIssue>comparingInt(issue -> WorkbookSchema.sheetIndex(issue.sheet()))
          .thenComparingInt(issue -> issue.row() == null ? 0 : issue.row())
          .thenComparingInt(ImportValidator::columnIndex)
          .thenComparing(ValidationIssue::code);

  private final WorkbookReader reader = new WorkbookReader();

  public ValidationResult validate(InputStream workbook) {
    ReadOutcome read = reader.read(workbook);
    List<ValidationIssue> issues = new ArrayList<>(read.issues());
    if (read.sheets().isEmpty()) {
      return result(issues, null);
    }

    Map<String, List<ParsedRow>> rowsBySheet = new HashMap<>();
    for (SheetData sheet : read.sheets().get()) {
      rowsBySheet.put(sheet.spec().name(), parseRows(sheet, issues));
    }
    ParsedWorkbook parsed =
        new ParsedWorkbook(
            rowsBySheet.get(WorkbookSchema.AREA_TYPES.name()),
            rowsBySheet.get(WorkbookSchema.CATEGORIES.name()),
            rowsBySheet.get(WorkbookSchema.PERFORMANCE_TYPES.name()),
            new NameKeys());
    for (CrossRowRule rule : CROSS_ROW_RULES) {
      issues.addAll(rule.check(parsed));
    }
    return result(issues, draft(parsed));
  }

  private static List<ParsedRow> parseRows(SheetData sheet, List<ValidationIssue> issues) {
    Map<String, List<FieldRule>> rulesByColumn = new HashMap<>();
    for (ColumnSpec column : sheet.spec().columns()) {
      rulesByColumn.put(column.name(), FieldRules.forColumn(column));
    }
    List<ParsedRow> rows = new ArrayList<>(sheet.rows().size());
    for (RawRow row : sheet.rows()) {
      Map<String, ParsedCell> cells = new HashMap<>();
      for (ColumnSpec column : sheet.spec().columns()) {
        RawCell cell = row.cells().get(column.name());
        cells.put(
            column.name(),
            parseCell(cell, rulesByColumn.get(column.name()), sheet.spec().name(), row, issues));
      }
      rows.add(new ParsedRow(sheet.spec().name(), row.rowNumber(), cells));
    }
    return rows;
  }

  /** Runs a column's rule chain; the first invalid outcome becomes an issue at this cell. */
  private static ParsedCell parseCell(
      RawCell cell, List<FieldRule> rules, String sheet, RawRow row, List<ValidationIssue> issues) {
    Object value = cell.text();
    for (FieldRule rule : rules) {
      switch (rule.apply(cell, value)) {
        case FieldOutcome.Next next -> value = next.value();
        case FieldOutcome.Done done -> {
          return new ParsedCell(cell, done.value(), false);
        }
        case FieldOutcome.Invalid invalid -> {
          issues.add(
              ValidationIssue.of(
                  invalid.code(),
                  sheet,
                  row.rowNumber(),
                  new IssueColumn(cell.column(), cell.letter()),
                  originalValue(cell),
                  invalid.params()));
          return new ParsedCell(cell, null, true);
        }
      }
    }
    return new ParsedCell(cell, value, false);
  }

  /** The cell as the user typed it: a formula as in Excel's formula bar, else as displayed. */
  private static String originalValue(RawCell cell) {
    return cell.kind() == RawCell.Kind.FORMULA ? "=" + cell.formula() : cell.displayed();
  }

  private static ImportDraft draft(ParsedWorkbook parsed) {
    Map<CollationKey, ParsedRow> areaTypesByName = parsed.firstRowsBy(parsed.areaTypes(), NAME);
    Map<CollationKey, ParsedRow> categoriesByName = parsed.firstRowsBy(parsed.categories(), NAME);
    List<AreaTypeDraft> areaTypes =
        parsed.areaTypes().stream()
            .map(row -> new AreaTypeDraft(row.rowNumber(), row.text(NAME)))
            .toList();
    List<CategoryDraft> categories =
        parsed.categories().stream()
            .map(row ->
                new CategoryDraft(
                    row.rowNumber(),
                    row.text(NAME),
                    row.text(CODE),
                    (Integer) row.cell(SORT_ORDER).value(),
                    resolve(parsed, areaTypesByName, row.text(CLEANING_AREA_TYPE))))
            .toList();
    List<PerformanceTypeDraft> performanceTypes =
        parsed.performanceTypes().stream()
            .map(row ->
                new PerformanceTypeDraft(
                    row.rowNumber(),
                    row.text(NAME),
                    resolve(parsed, categoriesByName, row.text(CLEANING_CATEGORY)),
                    (CleaningSchedule) row.cell(CLEANING_SCHEDULE).value(),
                    (Boolean) row.cell(ACTIVE).value(),
                    (Integer) row.cell(ESTIMATED_DURATION_MINUTES).value()))
            .toList();
    return new ImportDraft(areaTypes, categories, performanceTypes);
  }

  /** The referenced row's spelling, or the reference as written when it does not resolve. */
  private static String resolve(
      ParsedWorkbook parsed, Map<CollationKey, ParsedRow> targets, String reference) {
    if (reference == null) {
      return null;
    }
    ParsedRow target = targets.get(parsed.keys().key(reference));
    return target == null ? reference : target.text(NAME);
  }

  private static ValidationResult result(List<ValidationIssue> issues, ImportDraft draft) {
    issues.sort(ISSUE_ORDER);
    return new ValidationResult(issues, Optional.ofNullable(draft));
  }

  private static int columnIndex(ValidationIssue issue) {
    if (issue.column() == null || issue.column().letter() == null) {
      return -1;
    }
    return CellReference.convertColStringToIndex(issue.column().letter());
  }
}
