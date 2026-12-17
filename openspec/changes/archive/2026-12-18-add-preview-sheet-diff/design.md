# Design

## Context

See proposal.md (Why). The Preview step (`frontend/src/import/PreviewStep.tsx`) renders counts and collapsed name lists from `job.preview`. The preview holds names only: `created` and `updated` names come from the file (trimmed, NFC-normalized by the reader), `removed` names come from the catalog, and an update carries `{field, from, to}` per changed field. The cell preview panel already reads a sheet of the uploaded `File` in the browser through `readFileSheet` (`frontend/src/import/preview/sheetReader.ts`), cached once per file and sheet. `ImportFlow` keeps the uploaded `File` in its state.

## Goals / Non-Goals

**Goals:** show the preview as the user's sheets without any new request except `GET /api/catalog`; stay fast for a 10,000-row first import.

**Non-Goals:** showing cell formats, formulas or extra columns' meaning; keeping the sheet view after a reload (the `File` lives only in the tab, as for the cell preview).

## Decisions

### D1 Changed records are one row with marked cells, not a removed row plus an added row
Records are matched by name (import-preview spec). A rename is therefore a removal plus a creation, and the view must show exactly that. If a change were also drawn as a struck-through row plus a new row, a change and a rename would look the same, and the user could not tell whether the record keeps its identity. Marking only the changed cells, old struck through in red next to new in green, keeps the two visibly different and points at the exact cell to check.
Alternative: Word-style "delete row + insert row" for every change. Rejected for the reason above and because it doubles the rows of a large change set.

### D2 Build the view in the browser from data already there
File rows come from `readFileSheet` (the same cache as the cell preview, so a sheet opened in the Validation step is not read again); old values come from the preview's `from`; removed rows from `GET /api/catalog`, the catalog the preview was computed against (if it changed since, the commit is rejected as stale anyway).
Alternative: add the full rows to the stored preview. Rejected: it changes the backend contract and stores 10,000 rows in the job for a view the browser can build.

### D3 Rows are matched with the backend's name key
The backend matches records by `NameKeys` (ICU root collation, secondary strength: ignores case, not accents) on the trimmed, NFC-normalized name, and all three types are unique by name per tenant only (`uk_*_tenant_name`), so the key is the name alone, not name plus parent. The browser uses the same rule: `Intl.Collator('und', { sensitivity: 'accent' })` (browsers and Node also use ICU) after `trim()` + `normalize('NFC')`. The collator has no sort keys, so the preview's names per list are sorted once with it and each file row is found by binary search: O(n log n) for 10,000 rows, never a pairwise scan. The same lookup finds removed names in the catalog response. Since `created` and `updated` names come from the same cells, an exact comparison would usually agree; the shared key makes agreement hold by construction, also if the reader's normalization grows. Checked against the backend's documented pairs ("Büro" = "büro", "Büro" ≠ "Buro", "Straße" ≠ "Strasse").
Alternative: exact string comparison, or `toLowerCase()`. Rejected: either can disagree with the database's notion of "the same name", e.g. on composed versus decomposed umlauts or special case mappings.

### D4 Classification and the cap are one pure function; rendering is separate
`buildSheetDiff(rows, entityPreview, catalogRecords, { showUnchanged, limit })` returns per sheet the header, the rows to render with their Excel row number, kind (new, changed, unchanged, removed) and changed cells, plus the number of rows cut off and of hidden unchanged rows. Order: file rows by Excel row number (new, changed and, with the toggle, unchanged ones in place), then removed rows in the preview's order. The 200-row cap is applied there, after ordering, so it is unit-tested without rendering. A field-to-column map (`estimatedDurationMinutes` → `estimated_duration_minutes`, …) finds changed cells by header name, so column order follows the file. Classification over 10,000 rows is one pass and memoized per sheet; only rendering is capped, with 200 as in the list view.
Alternatives: compute inside the component (harder to test, recomputed on every render); a virtualized table (a new dependency for rows nobody reviews one by one; the counts already summarize).

### D5 One reusable sheet table
`SheetTable` renders column letters, row labels (a number, "—" or "…"), the bold header row and cells, with optional per-row and per-cell marks (new, changed with old value, removed, outlined). The cell preview panel renders its window through it with an outline mark; the sheet diff renders through it with change marks. A later "Structure | As Excel" toggle on the Catalog tab can render the catalog in export order through the same component without marks.
Alternative: a second table next to the panel's. Rejected: two copies of the Excel look would drift.

### D6 Fallback to the list view
If the file can't be read (`SheetUnreadableError`), there is no file in state, or the catalog request fails, the existing list view is shown unchanged. The existing tests upload an unreadable file and therefore keep covering it.
Alternative: show an error. Rejected: the counts and lists still let the user decide.

### D7 Old values formatted like the file
Old values are shown as the export would write them (numbers, schedule codes, TRUE/FALSE, empty as nothing), next to the new value as typed in the file, so both sides read as cell contents.
Alternative: localized labels (Ja/Nein, Täglich). Rejected: the cells beside them show the file's raw text, and mixing both styles in one cell is confusing.

### D8 Counts in the sheet headings, not in separate cards
Each sheet heading shows its new, changed and removed counts as chips (zero counts left out) and the unchanged count in its toggle; the stepper keeps the totals. Each number then appears once, right above the table it describes. The count cards stay only in the list view, where there is no table to put them on.
Alternative: count cards above the tables. Rejected: the same numbers twice, far from the rows they count.

## Next step (not built)

- "Structure | As Excel" toggle on the Catalog tab, rendering the catalog through `SheetTable` in export order (D5).

## Risks / Trade-offs

- [A name cell normalized differently in the browser than in the backend leaves a changed row classified as unchanged] → same normalization and collation as the backend (D3); the changed-cell test includes a case-only rename ("Büro" → "büro").
- [Catalog changed since upload, a removed record is missing] → shown with its name only; the commit is rejected as stale and "Validate again" refreshes everything.
- [Reading three sheets of a 5 MB file blocks the tab briefly] → reading is lazy-loaded and cached like the cell preview; the step shows a progress bar until the tables are ready.
