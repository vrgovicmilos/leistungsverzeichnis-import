# Design

## Context

- The import contract lives in `importing.workbook.WorkbookSchema` (`SHEETS`, each a `SheetSpec` with `ColumnSpec`s in template order and a `FieldType`).
- `CatalogService.read(TenantId)` returns a `CatalogSnapshot` in one read-only transaction, already in the spec'd read order (area types and performance types by name; categories by sort order, empty last, then name). References are names, empty optional fields are `null`.
- `WorkbookReader` reads cell types as they are: NUMBER, BOOLEAN, TEXT, FORMULA. `NoFormulaRule` rejects formula cells; `BooleanRule` accepts boolean cells and the texts true/false; `IntegerRule` accepts whole numbers.
- Catalog values are stored trimmed and NFC-normalized by the import, so writing them back unchanged gives the same comparison keys.
- The catalog can never hold more than `MAX_DATA_ROWS` (10,000) rows, because it only gets data through the import.

## Goals / Non-Goals

**Goals:**
- One source of truth for the file layout: the writer iterates `WorkbookSchema`, so the export cannot drift from the import.
- A round-trip test that fails when either side changes.

**Non-Goals:**
- Streaming large exports, export of past versions, other formats (CSV), custom file names.

## Decisions

### D1 The importing module owns the workbook format in both directions
`importing.workbook.WorkbookWriter` (snapshot → bytes) sits next to `WorkbookReader`, and `importing.CatalogExportController` serves `GET /api/catalog/export.xlsx`. The controller reads the catalog through `CatalogService.read`, like the rest of `importing`. `WorkbookSchema` stays used only inside `importing` (it is Java-`public` because the `importing` subpackages already need it), and reader and writer change together.
- Alternative: a separate `exporting` package. Rejected: `WorkbookSchema` would become an API used outside `importing`, and the file format would have two owners that can drift apart.
- Alternative: put it in `catalog`. Rejected: `catalog` would depend on `importing` for the schema while `importing` already depends on `catalog`, a cycle.

### D2 The writer is driven by the schema
For each `SheetSpec` in `WorkbookSchema.SHEETS` the writer writes the header from `columns()` and, per record, looks up the value by column name in a map `column name → (record → Object)`. A column without an entry throws `IllegalStateException`, so a column added to the schema breaks every export test instead of silently writing an empty column (which, under snapshot semantics, would clear that field on re-import).
- Alternative: hard-code the column order in the writer. Rejected: a second copy of the contract that can drift.

### D3 Typed cells via POI's typed setters; text that looks like a formula gets the quote prefix
`Integer` → `setCellValue(double)`, `Boolean` → `setCellValue(boolean)`, `String` and the schedule enum name → `setCellValue(String)`, `null` → no cell. POI writes `setCellValue(String)` as a shared-string cell, never as a formula; only `setCellFormula` creates one. Text starting with `=`, `+`, `-` or `@` additionally gets a cell style with `quotePrefixed = true`, so Excel keeps it as text even after the user edits the cell (F2, Enter), which would otherwise turn "=1+1" into a formula that the import then rejects.
- Alternative: prefix such text with an apostrophe or a space. Rejected: it changes the value, so the round trip would report an update.
- Alternative: no quote prefix. Rejected: the file would be correct as downloaded but break on the first edit of that cell.

### D4 In-memory `XSSFWorkbook`, written to a byte array
At most 10,000 rows, so the workbook fits comfortably in memory. Writing into a `ByteArrayOutputStream` first means a failure becomes an error response before any byte of the file is sent (no half-written download with status 200), and the response carries a `Content-Length`. Returned as `ResponseEntity<byte[]>`.
- Alternative: `SXSSFWorkbook` streamed into the response. Rejected: needs temp files and cleanup, and a mid-stream error would send a truncated file with status 200. Worth it only above the row limit we already enforce.

### D5 Dropdowns as list validations up to the row limit
Rows 2 to `MAX_DATA_ROWS + 1` of each column, so rows the user adds get the dropdown too:
- `cleaning_schedule`: explicit list from `CleaningSchedule.values()`; `active`: explicit list `TRUE,FALSE`. Error style STOP: other values would be rejected by the import anyway.
- `cleaning_area_type`: formula list `AreaTypes!$A$2:$A$10001`; `cleaning_category`: `Categories!$A$2:$A$10001`. Error style WARNING: the import is the authority, and the user may type a name before adding it on the other sheet.
- Empty cells stay allowed (optional fields). The reader ignores data validations, so they cannot affect the import.
- The reference columns' letters come from `WorkbookSchema` (index of `name`), not hard-coded.
- Alternative: skip the reference dropdowns. Rejected: one formula-list constraint each, and they prevent the most common edit error (a typo in a reference).

### D6 File name from the server's date
`ContentDisposition.attachment().filename("leistungsverzeichnis-" + LocalDate.now() + ".xlsx")`, ISO format gives `yyyy-MM-dd`. The test checks the pattern, not today's date, so it does not need a `Clock` bean.
- Alternative: inject a `Clock`. Rejected: an extra bean only to pin a date the test can match by pattern.

### D7 Tests
`importing.CatalogExportTest` (`@SpringBootTest`, MockMvc, Testcontainers MySQL). It reuses the package-private test helper `ImportApi` and `CatalogTestData.deleteAll`; small fixtures ("=1+1", two tenants) are inserted with `JdbcTemplate`, because the catalog entities are package-private. One method per scenario; "Round trip of the valid sample" also asserts the read order and the response headers. Cells are inspected by opening the response bytes with `XSSFWorkbook`. The template is validated with `ImportValidator` directly (no job needed for FILE_NO_DATA).

## Risks / Trade-offs

- [The round trip relies on the catalog holding values the import produced (trimmed, NFC)] → true for every write path today (`CatalogService.apply` is fed only by the import); the round-trip test catches a new write path that breaks it.
- [Excel's list validation compares the boolean cell TRUE with the list entry "TRUE"] → Excel treats them as equal; if a spreadsheet program flags it, `BooleanRule` still accepts both the boolean and the text, so only the dropdown hint is affected.
- [10,000-row validation ranges on a nearly empty sheet] → data validations are stored as one range each, not per cell, so file size does not grow with the range.
- [A name of 255 characters or a cell starting with "-" used as a negative-number look-alike] → written as text with quote prefix; it stays text and round-trips unchanged.
