# Proposal

## Why

The issues grid names sheet, row and column, but the user still has to find that cell in Excel and work out what is wrong with it. A ready-to-paste cell address and a preview of the rows around the issue, laid out like Excel, cut that search to seconds.

## What Changes

- Every issue in the grid shows its Excel address (`PerformanceTypes!E4`) with a copy button. Issues without a row show the header cell (`Categories!E1`) or, without a column, only the sheet.
- Clicking an issue opens a side panel that shows its sheet like Excel: column letters, Excel row numbers, the issue's row with up to two rows above and below, all columns of the sheet. The faulty cell is outlined (red for errors, orange for warnings) with the localized message under it. The faulty cell shows the issue's original value; formulas appear as typed (`=10+5`).
- The panel reads the uploaded file that is still in the browser tab, each sheet once. If the file can't be read there, it says so instead of failing.
- The panel and the reader library are loaded only when the panel opens first.
- German and English texts for everything new.

Out of scope, and why:
- A marked copy of the uploaded file with comments on the faulty cells: needs the original stored on the server and xlsx editing that keeps the user's formatting. It is the natural next step.
- Editing cells in the browser: the file stays the source of truth; corrections happen in Excel.
- Backend changes: the issue already carries sheet, row, column letter and the formula as typed; the file is still in the tab.

## Capabilities

### New Capabilities

### Modified Capabilities
- `import-ui`: issues show their Excel address with a copy button; clicking an issue opens a row preview from the file in the tab.

## Impact

- `frontend/src/import/`: address helper, grid column, lazy-loaded preview panel and its sheet reader; new DE/EN texts.
- New dependency `read-excel-file` (MIT), loaded on demand; bundle sizes before and after in design.md.
- No backend, API or schema change; nothing is stored.
