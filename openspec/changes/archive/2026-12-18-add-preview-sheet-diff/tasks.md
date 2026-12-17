# Tasks

Tests live in `frontend/src/import/PreviewSheetDiff.test.tsx` (file built with `frontend/src/test/xlsx.ts`) unless noted. Before marking a task done: `cd frontend && npm run format:check && npm run build && npm test`.

## 1. Data

- [x] 1.1 Add the reusable `preview/SheetTable.tsx` (column letters, row labels, bold header, optional row/cell marks; D5) and render `IssuePreviewPanel`'s window through it; verified by the existing `IssuePreview.test.tsx` staying green.
- [x] 1.2 Add `preview/nameKey.ts` (collator + sorted lookup, D3) and `preview/sheetDiff.ts` with `buildSheetDiff` (D4): file-order rows, field-to-column map, removed rows from catalog records, old values like the file (D7), 200-row cap; tests "More than 200 changes are capped" and "Rows keep file order with removed rows last" in `preview/sheetDiff.test.ts`.

## 2. View

- [x] 2.1 Add DE and EN messages: legend (new / changed / removed), "Show N unchanged rows", "Hide unchanged rows", "… and N more", loading text; verified by `npm run build` (typed message records) and `i18n.test.ts`.
- [x] 2.2 Add `SheetDiffTable` and the legend, render new rows green with their Excel row number; test "New row shown green with its Excel row number".
- [x] 2.3 Render changed rows once with old value struck through in red and new value in green in the changed cells only; test "Changed cell shows old struck through and new value" (includes the case-only rename "Büro" → "büro").
- [x] 2.4 Load `GET /api/catalog` in the Preview step and render removed rows struck through on red with "—" at the end of their sheet; test "Removed row struck through at the end".
- [x] 2.5 Hide unchanged rows behind the per-sheet toggle and render the cap's "… and N more" row (D4); test "Unchanged rows hidden until toggled".

## 3. Wiring and fallback

- [x] 3.1 Pass the uploaded `File` from `ImportFlow` to `PreviewStep`; show the sheet view below the counts and the list view when the file can't be read, is missing or the catalog request fails (D6); test "Unreadable file falls back to the list view" (added to `ImportFlow.test.tsx`); existing preview tests stay green.
- [x] 3.2 Manual check in the browser, DE and EN: `valid.xlsx` committed, then `valid-changed.xlsx` (new, changed, rename, removed category, moved performance type); then `large.xlsx` as a first import on tenant 2, time to render noted in PRESENTATION_NOTES.md.

## Workflow follow-up

- Archive the change, sync the `import-ui` spec, commit and push, check CI.
