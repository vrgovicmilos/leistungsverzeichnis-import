# Tasks

Test methods are named after the spec scenario they verify. Unit tests build workbooks in memory with a test helper `WorkbookFixtures` (sheet name → header + rows, typed cells, formulas); only `CollationComparisonTest` needs MySQL. Every task is done when `cd backend && ./mvnw spotless:apply && ./mvnw -B verify` passes. Time box: about 1h45.

## 1. Setup

- [x] 1.1 Add `org.apache.poi:poi-ooxml` (6.0.1, the current release, pinned in `pom.xml`; ICU4J 79.1 was added in 4.2) and verify `./mvnw -B verify` still passes (`contextLoads`).

## 2. Issues and workbook reader (FILE)

- [x] 2.1 Add `issue` types (`ValidationIssue`, `IssueColumn`, `IssueCode` with severity and check per code, `Severity`, `Check`), `ValidationResult`, `WorkbookSchema` (D1, D5) and `WorkbookReader` type check and opening via temp file (D3). Verify in new `ImportValidatorFileTest`: `fileThatIsNotAnXlsxWorkbookIsRejected` (table: text, .xls, .xlsm, .docx → `FILE_NOT_XLSX`; truncated .xlsx → `FILE_UNREADABLE`).
- [x] 2.2 Map sheets and headers case-insensitively, read rows with Excel row numbers, normalize values and skip blank rows (D7, D8). Verify in `ImportValidatorFileTest`: `structureProblemsAreReported` (table over the five cases), `columnsMatchedByHeaderNameInAnyOrder`.
- [x] 2.3 Add the 10,000-data-row limit after loading (D4). Verify in `ImportValidatorFileTest`: `tooManyRows` (10,001 rows built in memory).

## 3. Field rules (REQUIRED, FORMAT)

- [x] 3.1 Add the `FieldRule` chain per column with `NoFormulaRule`, `RequiredRule`, `TextRule` (D2, D7). Verify in new `FieldRulesTest`: `requiredFieldMissing` (table over five columns), `formulaCellIsRejected`, `tooLongValuesAreRejected` (table incl. 255 emoji).
- [x] 3.2 Add `IntegerRule`, `PositiveRule`, `ScheduleRule`, `BooleanRule` (D9). Verify in `FieldRulesTest`: `invalidFieldValuesAreReported` and `validFieldValuesAreAccepted` (both tables from the spec, incl. `WAHR`/`falsch`).

## 4. Cross-row rules and result (DUPLICATES, REFERENCES, COMPLETENESS)

- [x] 4.1 Add `NameKey` (D6), the `CrossRowRule` interface, `DuplicateNameRule` and `DuplicateCodeRule`. Verify in new `CrossRowRulesTest`: `duplicateNamesAreReportedWithTheFirstRow` (table over three sheets), `duplicateCategoryCodeIsReported`, `namesDifferingOnlyByAccentAreNotDuplicates`, `valuesAreTrimmedAndNormalized`.
- [x] 4.2 Add `CollationComparisonTest` (Spring + `TestcontainersConfiguration`, `JdbcTemplate`) with `comparisonKeyAgreesWithTheDatabaseCollation` over the spec's pairs; record the per-pair result in design.md D6 (switch to ICU4J only if a pair disagrees).
- [x] 4.3 Add `AreaTypeReferenceRule` and `CategoryReferenceRule`, resolving to the referenced row's spelling. Verify in `CrossRowRulesTest`: `unknownReferencesAreReported`, `referencesToLaterRowsAndOtherSpellingsResolve`.
- [x] 4.4 Add `RecommendedFieldsRule`, `UnusedAreaTypeRule`, `UnusedCategoryRule`. Verify in `CrossRowRulesTest`: `incompletePerformanceTypeWarns`, `unusedAreaTypesAndCategoriesWarn`.
- [x] 4.5 Sort issues and build the `ImportDraft` records in `ImportValidator` (D2, D10). Verify in `CrossRowRulesTest`: `issueCarriesLocationAndOriginalValue`.

## 5. Samples and measurement

- [x] 5.1 Add `SampleWorkbookGenerator` (D11) writing `samples/valid.xlsx` (realistic German data, a category referencing an area type further down) and `samples/invalid.xlsx`; commit both. Verify in new `SampleWorkbooksTest`: `validSampleWorkbook`, `invalidSampleHasAnIssueForEveryCheck`.
- [x] 5.2 Generate and commit `samples/large.xlsx` (10,000 data rows). Verify in `SampleWorkbooksTest`: `largeFileAtTheLimit` (logs duration, asserts < 10 s); note the measured time and file size.
- [x] 5.3 Document the workbook contract, the samples and the generator command in `README.md`. Verify by running the documented generator command and seeing the three files regenerated with `SampleWorkbooksTest` still passing.

## Workflow follow-up

- Run `openspec validate add-xlsx-import-validation --strict` before archiving.
- Archive the change after review.
