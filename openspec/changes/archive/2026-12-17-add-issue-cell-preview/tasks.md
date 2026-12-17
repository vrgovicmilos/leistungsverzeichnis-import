# Tasks

## 1. Excel address in the grid

- [x] 1.1 Add `cellAddress(issue)` next to `columnLabel` in `frontend/src/import/issueColumn.ts` (D3) and an Address column with a copy button and "Copied" Snackbar in `IssuesGrid`; DE/EN texts. Verified by `Address is shown and copied` (Vitest, clipboard stubbed).

## 2. Row preview panel

- [x] 2.1 Add `read-excel-file@9.3.29` and `fflate` and a sheet reader module that loads them dynamically, reads the sheet names from `xl/workbook.xml` and matches case-insensitively (D4), caches bytes, names and each parsed sheet per `File` (D5) and cuts the row window. The test builds a small `.xlsx` fixture with `fflate` (`frontend/src/test/xlsx.ts`), since a formula with a stored result is needed. Verified by `Preview outlines the faulty cell` (incl. "file read only once").
- [x] 2.2 Add the lazy `IssuePreviewPanel` (Drawer, column letters, row numbers, outline by severity, clicked cell shows the issue's value, localized message, close/Escape), opened from the grid's row click; pass `state.file` from `ImportFlow` through `ValidationStep`; DE/EN texts. Verified by `Preview outlines the faulty cell`.
- [x] 2.3 Load all issue pages once per job, keep the `FORMULA_NOT_ALLOWED` ones and overlay their values on the shown cells (D2). Verified by `Formula cell shows the formula` (fixture cell with a formula and cached value `15`; the formula issue on page 2).
- [x] 2.4 One "the file can't be read here" state for a read error or an unmatched sheet name, with the address (D6); DE/EN texts. Verified by `File that can't be read shows the message`.

## 3. Checks

- [x] 3.1 `npm run format:check && npm run lint && npm test && npm run build` green; the i18n test still passes with the new keys in both languages.
- [x] 3.2 Browser check in DE and EN with `samples/invalid.xlsx` (the `=10+5` cell, address copy, a FILE issue on the header row) and a copy of `samples/large.xlsx` with two invalid durations (the sample itself has no issues).
- [x] 3.3 Record the real bundle sizes after the change in design.md, and the first and second click times on that copy in PRESENTATION_NOTES.md.

## 4. Walkthrough follow-up

- [x] 4.1 Drop the Sheet and Row columns from the issues grid, give Message the freed width and let cells wrap (D7). Verified by `Address is shown and copied` (no Sheet/Row column headers) and a browser check at laptop width in DE and EN.
- [x] 4.2 Pin header row 1 in the preview with a "…" row for skipped rows (D8). Verified by `Preview outlines the faulty cell` (rows 1–6 without "…"; row 1, "…", rows 5–8).

## Workflow follow-up

- Archive the change after review; sync the `import-ui` delta into `openspec/specs/import-ui/spec.md`.
