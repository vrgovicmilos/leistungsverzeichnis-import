# Design

## Context

See proposal.md for the motivation and specs/import-ui/spec.md for the behaviour.

Observed in the code:
- `ImportState.file` (`frontend/src/import/importReducer.ts`) keeps the uploaded `File` until the flow is reset; "Validate again" re-uploads it from there. The flow lives in `useReducer`, so a reload starts at an empty Upload step.
- `IssuesGrid` is already lazy-loaded from `ValidationStep`; `buildIssueReport` loads `write-excel-file/browser` on demand.
- An issue carries `sheet` (the contract name, e.g. `Categories`, while the file's tab may be spelled `categories`), `row` (Excel row), `column.letter` and, for `FORMULA_NOT_ALLOWED`, `value` = `=` + formula as POI reads it.
- Bundle before this change (`npm run build`, 2026-12-17): `index` 613.39 kB (190.17 kB gzip), `IssuesGrid` 484.04 kB (143.46 kB gzip), `write-excel-file` chunk 73.70 kB (20.54 kB gzip).

## Goals / Non-Goals

**Goals:** no change to the main chunk except a few lines; the preview never throws into the validation step.

**Non-Goals:** showing several issues of the shown rows at once (only the clicked one is outlined); cell styles, merged cells, hidden rows.

## Decisions

### D1 Reader: `read-excel-file` 9.3.29
Checked on npm on 2026-12-17: version 9.3.29 (published 2026-12-16), MIT, unpacked 2.86 MB, dependencies `fflate`, `saxen`, `unzipper-esm`, `worker-f`. The browser entry bundles to about 71 kB minified / 21 kB gzip (esbuild estimate; the real number is measured in task 3.3). `readSheet(file, sheetName)` returns rows as arrays of values, so row index + 1 is the Excel row and array index the column.
Alternatives: SheetJS (npm release stuck at 0.18.5 with known advisories, ~400 kB, rejected in add-import-ui for the same reason); unzipping with `fflate` and parsing the sheet XML ourselves (smaller, but our own xlsx reader for shared strings, inline strings and numbers: more code to own than the feature is worth); sending the cells from the backend (needs the stored file or a new API, both out of scope).

### D2 Formulas come from FORMULA_NOT_ALLOWED issues, the clicked cell from its issue
`read-excel-file` returns the cached result of a formula and never its text (README "Formulas", `parseCell.js`). The validation already reports every formula cell in a contract column as `FORMULA_NOT_ALLOWED` with the formula as typed, resolved by POI also for shared formulas. When the panel first opens for a job it loads all pages of the job's issues (page size 500, the same loop as the report) and keeps only the `FORMULA_NOT_ALLOWED` ones, keyed by sheet, row and column letter; these values replace the read cells. The clicked issue's own cell always shows the issue's `value`, the same text as the grid's "Original value", so grid and panel never disagree (e.g. trimmed spaces, displayed number formats). Formulas in columns outside the import format show their cached result: the backend ignores those columns and reports no issue for them.
Alternatives: filtering by `check=FORMAT` (would also pull every other format issue, and the API has no code filter); reading `<f>` elements from the sheet XML with `fflate`: rejected, because cells of a shared formula (Excel's fill-down) have no text of their own and would need formula translation, which POI already does on the server.

### D3 Address format
`Sheet!LetterRow`, header row 1 for issues without a row, sheet only without a column. Contract sheet names have no spaces or special characters, so no quoting (`'My Sheet'!A1`) is needed. Copy uses `navigator.clipboard.writeText` with a short Snackbar.

### D4 Sheet names first, then one sheet
`readSheetNames()` was removed in read-excel-file 9.0 (its README points to the all-sheets export instead). So the reader unzips only `xl/workbook.xml` with `fflate`'s `unzipSync` filter (fflate 0.8.4, MIT, already bundled by read-excel-file, so it adds almost nothing), takes the `<sheet name>` attributes, matches the issue's sheet trimmed and case-insensitively, as the backend does, and then reads only that sheet with `readSheet(bytes, name)`. The copied address keeps the standard sheet name.
Alternatives: reading the exact name and falling back to all sheets (parses up to three sheets for a differently spelled tab); pinning read-excel-file 8.x for `readSheetNames` (an outdated major for one helper).

### D5 Lazy loading and one parse per sheet
`IssuePreviewPanel` is a `React.lazy` chunk opened from the grid's `onRowClick`; it imports the reader module, which imports `read-excel-file/browser` and `fflate` dynamically. A module-level `WeakMap<File, Map<sheet, Promise<SheetData>>>` caches the file bytes, the sheet names and each parsed sheet, so another click on the same file never reads it again; a new upload is a new `File` and the old entry is garbage-collected. The formula issues are cached per job id the same way. The panel is an MUI `Drawer` on the right, so the grid stays visible.
Alternative: keeping the parsed sheet in React state of the panel: lost every time the panel closes.

### D6 One "can't be read here" state
A read error from the library or `fflate`, or no matching sheet name, shows one localized message with the address; the cached promise is kept, so the error is not retried on every click. The panel receives `state.file`, which the flow keeps while a job is shown.

### D7 Grid without Sheet and Row columns
The address holds sheet and row, so both columns go; Column stays because the letter alone does not say which field it is. The freed width goes to Message (flex, min 240 px), and grid cells wrap instead of being cut off. The report keeps its sheet and row columns: in Excel they are sortable and filterable.
Alternative: keeping all columns and scrolling horizontally: the message, the most important column, was the one cut off.

### D8 Header row pinned in the preview
Row 1 is always rendered first, bold on a light background like Excel's header; the window then starts at row 2 at the earliest, so nothing is repeated, and a single "…" row marks skipped rows (only when the window starts after row 2).
Alternative: a window that may or may not include row 1: without the header the user sees values but not which fields they belong to.

## Risks / Trade-offs

- [Formula in a column outside the import format shows its cached result] → acceptable; the column already has a `COLUMN_UNKNOWN` warning and is not imported.
- [Loading all issue pages for a file with thousands of issues] → one request per 500 issues, once per job, only when the panel opens.
- [A leading blank row or column could shift positions if the library drops it] → the test fixture writes data starting in A1; task 2.1 also checks a sheet whose column A is empty in the shown rows.
- [Large sheet (10,000 rows) parses in the main thread] → parsed once per sheet and only when the panel opens; measured with `samples/large.xlsx` (first and second click) in task 3.3.
- [Clipboard API needs a secure context] → localhost and HTTPS qualify; on failure the address stays selectable text.

## Open Questions

- None that change the specs.

## Measured after apply

Bundle (`npm run build`, 2026-12-17), before → after:
- `index` (main chunk): 613.39 kB / 190.17 kB gzip → 615.75 kB / 191.13 kB gzip (+2.4 kB: new texts and the lazy import).
- `IssuesGrid`: 484.04 kB / 143.46 kB gzip → 484.89 kB / 143.81 kB gzip (Address column, Sheet and Row removed).
- New lazy chunks: `IssuePreviewPanel` 12.16 kB / 4.89 kB gzip (after D8); read-excel-file 57.65 kB / 15.60 kB gzip.
- `fflate` is now its own shared chunk (17.31 kB / 8.09 kB gzip), used by read-excel-file, write-excel-file and the sheet-name reader; the write-excel-file chunk shrank from 73.70 kB to 61.62 kB / 14.89 kB gzip accordingly.
- Total loaded when the panel first opens, beyond the grid: about 87 kB / 28.5 kB gzip.

Timing, Chrome, dev server, a copy of `samples/large.xlsx` with two invalid durations in `PerformanceTypes` (8,001 rows; the sample itself has no issues, so it never shows the grid): first click 146 ms (file bytes, sheet names, sheet parse, all issue pages), second click on another issue 26 ms, third 20 ms (cache).

Implementation notes: the reader passes `trim: false`, so cells show what the file holds; `read-excel-file` keeps empty leading columns (checked in jsdom with a fixture whose column A is empty in a row).

