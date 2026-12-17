# import-ui Specification

## Purpose

Lets a facility manager take a Leistungsverzeichnis workbook from upload through validation and a preview of the changes to a committed catalog in the browser, and look at the tenant's current catalog.

## Requirements

### Requirement: Demo tenant selection
The app bar SHALL offer tenants 1 and 2, default 1, and every API request SHALL carry the selected tenant in `X-Tenant-Id`. Switching the tenant SHALL discard the current import flow (its job belongs to the other tenant) and reload the catalog.

#### Scenario: Switching tenant restarts the flow
- **GIVEN** a validated job for tenant 1 is shown in the Validation step
- **WHEN** the user selects tenant 2
- **THEN** the Upload step is shown empty and the next catalog request carries `X-Tenant-Id: 2`

### Requirement: File is checked before upload
A chosen or dropped file SHALL be uploaded only when its name ends in `.xlsx` (ignoring case) and it is at most 5,242,880 bytes; otherwise a localized message SHALL name the problem and no request SHALL be sent. Only one file is accepted at a time.

#### Scenario: File over 5 MB is rejected in the browser
- **WHEN** the user drops `big.xlsx` of 5,242,881 bytes
- **THEN** a message says the file is larger than 5 MB and no upload request is sent

#### Scenario: Non-xlsx file is rejected in the browser
- **WHEN** the user chooses `catalog.csv`
- **THEN** a message says only .xlsx files are accepted and no upload request is sent

### Requirement: Upload shows the validation result
An accepted file SHALL be sent to `POST /api/imports` with a loading indicator, and the returned job SHALL open the Validation step. An upload error SHALL be shown as its localized message and leave the user on the Upload step.

#### Scenario: Upload opens the Validation step
- **WHEN** `samples/invalid.xlsx` is uploaded
- **THEN** the Validation step shows the job's file name and one summary card per check

### Requirement: Catalog or template download
The Upload step and the empty Catalog SHALL offer a download of `GET /api/catalog/export.xlsx` for the selected tenant, saved under the file name the server sends. With an empty catalog this is the blank template.

#### Scenario: Download uses the tenant and server file name
- **WHEN** the user clicks the download button with tenant 2 selected
- **THEN** the export request carries `X-Tenant-Id: 2` and the browser saves the file under the name from `Content-Disposition`

### Requirement: Validation summary per check
The Validation step SHALL show one card for each check in the order FILE, REQUIRED, FORMAT, DUPLICATES, REFERENCES, COMPLETENESS, with its error and warning counts from `issueSummary.byCheck`: green without issues, orange with warnings only, red with errors. The summary SHALL depend only on the job's issue summary.

#### Scenario: Card colours follow the counts
- **GIVEN** a summary with FILE 1 warning, FORMAT 3 errors and nothing else
- **WHEN** the Validation step is shown
- **THEN** FILE is orange, FORMAT is red and REQUIRED, DUPLICATES, REFERENCES and COMPLETENESS are green with 0 errors and 0 warnings

### Requirement: Issues grid with server-side paging and filtering
The Validation step SHALL list issues from `GET /api/imports/{id}/issues` with columns severity, Excel cell address, column (name and letter), original value and localized message; sheet and row have no columns of their own because the address holds them, and long messages wrap. Paging SHALL be done by the server. Clicking a summary card SHALL filter the grid by that check and reset to the first page; clicking it again SHALL remove the filter.

#### Scenario: Card filters the grid
- **GIVEN** the Validation step of an uploaded `samples/invalid.xlsx`
- **WHEN** the user clicks the FORMAT card
- **THEN** the issues request carries `check=FORMAT&page=0` and the grid shows only FORMAT issues with the total from the response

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

### Requirement: Downloadable issue report
"Download report" SHALL build an `.xlsx` in the browser with every issue of the job, fetched page by page, with columns severity, check, sheet, row, column, original value and message in the current language.

#### Scenario: Report holds every issue
- **GIVEN** a job with 120 issues
- **WHEN** the user downloads the report
- **THEN** the issues are fetched in pages until `totalPages` is reached and the workbook has a header row and 120 issue rows

### Requirement: Invalid files stop at validation
An `INVALID` job SHALL show a prompt to fix the file and upload it again and SHALL offer no way to the Preview. A `VALID` job SHALL offer to continue to the Preview, also when it has warnings.

#### Scenario: Invalid job cannot continue
- **WHEN** the Validation step shows an `INVALID` job
- **THEN** a prompt to fix the file and upload it again is shown and there is no button to continue to the Preview

### Requirement: Uploading again keeps the current result
On the Validation step, "Upload fixed file" and "Upload another file" SHALL open the file picker directly, and a file dropped on the step (with a drop highlight) SHALL be taken the same way. The current result SHALL stay visible, with a loading indicator, until the new file's validation result replaces it. A cancelled picker SHALL change nothing; a rejected file or failed upload SHALL keep the result and show the error above it.

#### Scenario: Cancelling the picker keeps the issues
- **GIVEN** the Validation step of an `INVALID` job with issues
- **WHEN** the user clicks "Upload fixed file" and cancels the picker
- **THEN** the same issues are shown and no upload request is sent

#### Scenario: A rejected file keeps the old result and shows the error
- **GIVEN** the Validation step of an `INVALID` job with issues
- **WHEN** the user picks a file that is not `.xlsx`
- **THEN** a message says only .xlsx files are accepted, the issues stay visible and no upload request is sent

#### Scenario: A valid new file replaces the result
- **GIVEN** the Validation step of an `INVALID` job with issues
- **WHEN** the user picks a valid `.xlsx` file
- **THEN** the Validation step shows the new job's valid result and the stepper shows its summary

### Requirement: Preview of the changes
The Preview step SHALL show the changes as the file's sheets, or the list view when the sheet view is unavailable. Each sheet heading SHALL show that sheet's counts as chips, new (green), changed (blue) and removed (red), without zero counts; the unchanged count is in its toggle. There are no separate count cards.

#### Scenario: Preview of the changed sample
- **GIVEN** the job of `samples/valid-changed.xlsx` against the catalog of `samples/valid.xlsx`
- **WHEN** the Preview step is shown
- **THEN** the PerformanceTypes heading shows New 1, Changed 2 and Removed 1 with "Show 9 unchanged rows", and the row of "Böden saugen" shows estimated duration 15 struck through next to 20

### Requirement: List view when the sheet view is unavailable
When the uploaded file cannot be read in the browser or `GET /api/catalog` fails, the Preview step SHALL show the list view: a card per type with its counts; lists collapsed; an updated record lists each changed field as field: from → to, empty as a dash; removed records highlighted as removals; at most 200 names per list plus the number of further ones.

#### Scenario: Unreadable file falls back to the list view
- **GIVEN** a valid job whose uploaded file is not a readable workbook and whose preview has 1 removed performance type "Regale abstauben"
- **WHEN** the Preview step is shown
- **THEN** the counts are shown, no sheet table is shown, and the collapsed removed list of performance types names "Regale abstauben" when expanded

### Requirement: Sheet view of the preview
The sheet view SHALL show a legend (new, changed, removed), then a section per sheet headed by the sheet name, in German with the type's label in brackets ("AreaTypes (Raumarten)"). A section with changes has a table like the cell preview: column letters, row numbers, bold header, the file's columns in order. A row in `created` SHALL be shown in full on green with its Excel row number. All texts exist in German and English.

#### Scenario: New row shown green with its Excel row number
- **GIVEN** the uploaded file's `PerformanceTypes` sheet has "Regale und Ablagen abstauben" in row 9 and the preview lists it in `created`
- **WHEN** the Preview step is shown
- **THEN** the PerformanceTypes table has a green row numbered 9 holding all of that row's cells, and the legend names new, changed and removed

### Requirement: Rows matched by name and kept in file order
A file row SHALL be matched to the preview's names of its type by name, compared like the validation compares names (trimmed, ignoring case, not accents). File rows SHALL be listed by Excel row number whatever their kind, and removed rows after them.

#### Scenario: Rows keep file order with removed rows last
- **GIVEN** a `Categories` sheet whose row 2 is new, row 3 unchanged and row 4 changed, and one removed category
- **WHEN** the sheet view is built with unchanged rows shown
- **THEN** the rows are 2 (new), 3 (unchanged), 4 (changed) and "—" (removed), in this order

### Requirement: Changed cells are marked in place
A file row whose name is in the preview's `updated` list SHALL be shown once, in place, with its Excel row number. Only the cells of the changed fields SHALL be marked: the old value (from the preview's `from`) struck through in red, next to the new value as in the file in green; an empty old value shows only the new value, an empty new value only the struck-through old value. Other cells of that row SHALL be shown unmarked. A changed record SHALL never be shown as a removed row plus a new row.

#### Scenario: Changed cell shows old struck through and new value
- **GIVEN** the uploaded file's `PerformanceTypes` row 3 is "Böden saugen" with `estimated_duration_minutes` 20, its `AreaTypes` row 2 is "büro", and the preview lists "Böden saugen" in `updated` with `estimatedDurationMinutes` 15 → 20 and "Büro" in `updated` with `name` "Büro" → "büro"
- **WHEN** the Preview step is shown
- **THEN** row 3 appears once, its duration cell shows 15 struck through in red and 20 in green, its other cells are not marked; and AreaTypes row 2 appears once with "Büro" struck through and "büro" in green, and no AreaTypes row is shown as new or removed

### Requirement: Removed records at the end of their sheet
Each name in a type's `removed` list SHALL be shown after the file's rows of that sheet as a full row with its values from `GET /api/catalog`, struck through on a red background, with "—" as its row number. A removed name missing from the catalog response SHALL be shown with its name only.

#### Scenario: Removed row struck through at the end
- **GIVEN** the preview lists category "Verbrauchsmaterial auffüllen" in `removed` and the catalog has it with code `VERBRAUCH`, sort order 6 and area type "Sanitär"
- **WHEN** the Preview step is shown
- **THEN** the last row of the Categories table is numbered "—", struck through on red, and holds "Verbrauchsmaterial auffüllen", `VERBRAUCH`, 6 and "Sanitär" in their columns

### Requirement: Unchanged rows hidden
File rows that are neither new nor changed SHALL be hidden by default, and a sheet without changes SHALL show only "No changes in this sheet" and its toggle, without a table; each sheet with such rows SHALL offer "Show N unchanged rows", which shows them in their file-order place, and then "Hide unchanged rows".

#### Scenario: Unchanged rows hidden until toggled
- **GIVEN** the uploaded file's `AreaTypes` sheet has 5 rows and the preview counts all 5 as unchanged
- **WHEN** the Preview step is shown and the user clicks "Show 5 unchanged rows"
- **THEN** before the click the AreaTypes section shows "No changes in this sheet", no count chips and no table; after it, a table with rows 2 to 6 unmarked

### Requirement: Long sheets are capped
A table SHALL render at most 200 file rows, then "… and N more", then at most 200 removed rows, then "… and N more removed", so removals that must be confirmed always show. `samples/large.xlsx` as a first import SHALL show the Preview step without a noticeable delay.

#### Scenario: More than 200 changes are capped
- **GIVEN** a `PerformanceTypes` sheet with 250 rows that are all in `created`
- **WHEN** the sheet view is built
- **THEN** it holds the first 200 rows (Excel rows 2 to 201) and "… and 50 more"

#### Scenario: Removed rows stay visible after more than 200 new rows
- **GIVEN** a `PerformanceTypes` sheet with 250 rows in `created` and 3 names in `removed`
- **WHEN** the sheet view is built
- **THEN** it holds 200 new rows, "… and 50 more", and all 3 removed rows

#### Scenario: More than 200 removed rows are capped on their own
- **GIVEN** a sheet whose type has 250 names in `removed`
- **WHEN** the sheet view is built
- **THEN** it holds the first 200 removed rows and "… and 50 more removed"

### Requirement: Nothing to import
When the preview creates, updates and removes nothing, the Preview step SHALL offer "Start a new import" in place of Import, since a commit would change nothing.

#### Scenario: Preview without changes offers a new import
- **GIVEN** a valid job whose preview has only unchanged records
- **WHEN** the Preview step is shown
- **THEN** there is no Import button and "Start a new import" returns to an empty Upload step

### Requirement: Removals must be confirmed before import
When the preview has removals, Import SHALL stay disabled until a checkbox naming the total number of records to remove is ticked, and the commit SHALL send `confirmRemovals` true. Without removals there SHALL be no checkbox and the commit SHALL send `confirmRemovals` false.

#### Scenario: Import stays disabled until removals are confirmed
- **GIVEN** a preview with 2 removals
- **WHEN** the Preview step is shown
- **THEN** Import is disabled and a checkbox names 2 records; after ticking it Import is enabled

### Requirement: Commit result
Import SHALL call `POST /api/imports/{id}/commit` with a loading indicator and a note that large imports take a few seconds. On success a toast SHALL confirm the import and offer a link to the Catalog.

#### Scenario: Successful import
- **WHEN** the commit returns 200 with status `COMMITTED`
- **THEN** a success toast is shown with a link that opens the Catalog

### Requirement: Commit errors are explained
Every commit error SHALL be shown with its localized message. For `IMPORT_STALE` the UI SHALL offer "Validate again", which uploads the same file again from memory and opens the Validation step of the new job.

#### Scenario: Stale preview offers validating again
- **GIVEN** the commit returns 409 with code `IMPORT_STALE`
- **WHEN** the user clicks "Validate again"
- **THEN** the same file is sent to `POST /api/imports` again and the new job's Validation step is shown

### Requirement: Catalog overview
The Catalog SHALL show one row per area type with its categories as chips, ordered by sort order and then name. Expanding a row SHALL show each of its categories' performance types with schedule, active and duration.

#### Scenario: Categories are grouped under their area type
- **GIVEN** a catalog with area types "Büro" and "Sanitär", categories "Boden" and "Fenster" in "Büro" and "Sanitärobjekte" in "Sanitär"
- **WHEN** the Catalog is shown
- **THEN** the "Büro" row has the chips "Boden" and "Fenster" and the "Sanitär" row has the chip "Sanitärobjekte"

### Requirement: Empty catalog
A tenant without area types SHALL see an empty state that explains that nothing is imported yet and offers the template download.

#### Scenario: Empty catalog offers the template
- **WHEN** the Catalog of a tenant with an empty catalog is shown
- **THEN** an empty-state message and a button to download the template are shown
