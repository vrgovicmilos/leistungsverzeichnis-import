## Why

The Preview step lists changed record names in collapsed lists. Users think of their catalog as their Excel file, so names force them to translate back to rows and cells. Showing their own sheets with the differences marked, like track changes, speeds up the review and keeps an edited record visibly different from a renamed one.

## What Changes

- One Excel-style table per sheet (AreaTypes, Categories, PerformanceTypes) with column letters and row numbers, plus a legend; each sheet heading holds its counts as chips, replacing the count cards.
- Rows in file order, removed rows last; rows matched to the preview like the backend compares names.
- New records: full row on green, with its real Excel row number.
- Changed records: one row in place; only the changed cells are marked, the old value struck through in red next to the new value in green.
- Removed records: full row struck through on red, row number "—", at the end of their sheet.
- Unchanged rows hidden behind a "Show N unchanged rows" toggle per sheet; at most 200 rows per sheet, then "… and N more".
- Removal confirmation, stale-preview handling and "No changes" stay.
- If the file can't be read in the tab or the catalog can't be loaded, the current list view is shown.
- German and English texts for everything new.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `import-ui`: "Preview of the changes" becomes the sheet view with counts per sheet heading, with the list view as the fallback; new requirements for new, changed, removed and unchanged rows.

## Impact

- Frontend only: `PreviewStep`, a pure sheet-diff function and a reusable sheet table in `frontend/src/import/preview/`, used by `IssuePreviewPanel` too; DE/EN messages; Vitest tests.
- Data: file rows through the existing per-file sheet cache, old values from the preview's `from`/`to`, removed rows from `GET /api/catalog`. No new dependency, no API change.

## Out of scope

- Editing in the preview: the file stays the single source; browser edits would be a catalog version the backend never validated.
- A downloadable diff file: a third file format to keep in step with the contract, next to export and issue report.
- Backend changes: all data is already in the browser or existing endpoints; storing row data in the preview would grow every job (10,000 rows on a first import).
