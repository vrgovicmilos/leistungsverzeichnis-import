# Tasks

## 1. Writer and endpoint

- [x] 1.1 Add `importing.workbook.WorkbookWriter`: iterates `WorkbookSchema.SHEETS`, bold header row, one row per snapshot record via a column-name → value map that throws for an unmapped column (design D2), typed cells and quote prefix for text starting with `= + - @` (D3), in-memory `XSSFWorkbook` to `byte[]` (D4); verify with `numbersAndBooleansAreTypedCells` and `textStartingWithEqualsStaysText`
- [x] 1.2 Add `importing.CatalogExportController` `GET /api/catalog/export.xlsx` with `TenantId`, reading `CatalogService.read`, .xlsx content type and `attachment; filename="leistungsverzeichnis-<yyyy-MM-dd>.xlsx"` (D6); verify with `roundTripOfTheValidSample` (also asserts read order and response headers) and `anotherTenantsDataIsNotExported`
- [x] 1.3 Verify the empty catalog gives the header-only template that validates as `FILE_NO_DATA` only, with `emptyCatalogGivesTheBlankTemplate`

## 2. Dropdowns

- [x] 2.1 Add list validations for `cleaning_schedule` and `active` (explicit lists, STOP) and for `cleaning_area_type` and `cleaning_category` (formula lists on the other sheets' `name` column, WARNING), rows 2 to `MAX_DATA_ROWS + 1`, column letters from `WorkbookSchema` (D5); verify with `dropdownsOnTheTemplate` and that `roundTripOfTheValidSample` still passes

## 3. Integration

- [x] 3.1 Run `./mvnw spotless:apply` and `./mvnw -B verify`; all tests green, including the existing import and catalog tests

## Workflow follow-up

- Review, then archive the change and sync `catalog-export` into `openspec/specs/`.
- Add time log, decisions and edge cases to PRESENTATION_NOTES.md.
