## ADDED Requirements

### Requirement: Excel address per issue
Every issue in the grid SHALL show its Excel address as `Sheet!LetterRow` with the standard sheet name and the row number the grid shows. An issue with a column but no row SHALL point to the header cell in row 1 (`Categories!E1`); an issue without a column SHALL show only the sheet; an issue without a sheet SHALL show no address. A copy button SHALL put exactly that text on the clipboard and confirm it with a localized "Copied" message.

#### Scenario: Address is shown and copied
- **GIVEN** issues at `PerformanceTypes` row 4 column `E`, at `Categories` without row in column `E`, and at `Categories` without row and column
- **WHEN** the grid shows them and the user clicks the copy button of the first
- **THEN** the addresses read `PerformanceTypes!E4`, `Categories!E1` and `Categories`, the clipboard holds `PerformanceTypes!E4`, and "Copied" is shown

### Requirement: Row preview of an issue
Clicking an issue with a sheet SHALL open a side panel showing that sheet of the uploaded file like Excel: column letters, row numbers, all used columns, header row 1 pinned in bold, then the issue's row with up to two rows around it; skipped rows show as one "…" row. The issue's cell (its row without a column) SHALL be outlined red for an error, orange for a warning, show the issue's original value, with its localized message below. Each sheet SHALL be read once per file.

#### Scenario: Preview outlines the faulty cell
- **GIVEN** the uploaded file's `Categories` sheet has 8 rows, the ERROR `INTEGER_INVALID` at row 4, column `C` (`sort_order`), value `3.5`, and an issue at row 7
- **WHEN** the user clicks the row 4 issue, closes the panel and clicks the row 7 issue
- **THEN** the first panel shows rows 1 to 6 without a "…" row and the sheet's column letters, the cell in row 4 and column `C` holds `3.5` and is the only cell outlined in the error colour, and the issue's localized message is shown; the second panel shows row 1, a "…" row, then rows 5 to 8; and the file was read only once

### Requirement: Formulas are previewed as typed
Every shown cell that the validation reported with the code `FORMULA_NOT_ALLOWED` SHALL show its formula as typed (that issue's value, e.g. `=10+5`), not the result Excel stored, also when it is not the clicked issue. The formula issues SHALL be taken from all pages of the job's issues.

#### Scenario: Formula cell shows the formula
- **GIVEN** the uploaded file's `PerformanceTypes` row 4, column `E`, holds the formula `=10+5` with the stored result `15`, row 5 has a FORMAT issue in another cell, and the job's `FORMULA_NOT_ALLOWED` issue for E4 is on the second page of issues
- **WHEN** the user opens the preview of the row 5 issue
- **THEN** cell E4 shows `=10+5` and no shown cell holds `15`

### Requirement: Unreadable file in the preview
When the uploaded file cannot be read in the browser, or has no sheet whose name matches the issue's sheet ignoring case and surrounding spaces, the panel SHALL show a localized "the file can't be read here" message with the issue's address instead of failing. Nothing is sent to or stored on the server for the preview.

#### Scenario: File that can't be read shows the message
- **GIVEN** a validation step whose uploaded file is not a readable workbook
- **WHEN** the user clicks an issue
- **THEN** the panel shows the localized "the file can't be read here" message with the issue's address

## MODIFIED Requirements

### Requirement: Issues grid with server-side paging and filtering
The Validation step SHALL list issues from `GET /api/imports/{id}/issues` with columns severity, Excel cell address, column (name and letter), original value and localized message; sheet and row have no columns of their own because the address holds them, and long messages wrap. Paging SHALL be done by the server. Clicking a summary card SHALL filter the grid by that check and reset to the first page; clicking it again SHALL remove the filter.

#### Scenario: Card filters the grid
- **GIVEN** the Validation step of an uploaded `samples/invalid.xlsx`
- **WHEN** the user clicks the FORMAT card
- **THEN** the issues request carries `check=FORMAT&page=0` and the grid shows only FORMAT issues with the total from the response
