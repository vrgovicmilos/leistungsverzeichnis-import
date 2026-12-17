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
The Validation step SHALL list issues from `GET /api/imports/{id}/issues` with columns severity, sheet, row, column (name and letter), original value and localized message. Paging SHALL be done by the server. Clicking a summary card SHALL filter the grid by that check and reset to the first page; clicking it again SHALL remove the filter.

#### Scenario: Card filters the grid
- **GIVEN** the Validation step of an uploaded `samples/invalid.xlsx`
- **WHEN** the user clicks the FORMAT card
- **THEN** the issues request carries `check=FORMAT&page=0` and the grid shows only FORMAT issues with the total from the response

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

### Requirement: Preview of the changes
The Preview step SHALL show, for area types, categories and performance types, the counts of created, updated, unchanged and removed records. The lists SHALL be collapsed by default; an updated record SHALL list each changed field as field: from → to, with empty values shown as a dash; removed records SHALL be highlighted as removals. An expanded list SHALL show at most 200 names and the number of further ones.

#### Scenario: Preview of the changed sample
- **GIVEN** the job of `samples/valid-changed.xlsx` against the catalog of `samples/valid.xlsx`
- **WHEN** the Preview step is shown and the performance types' updates are expanded
- **THEN** performance types show 1 created, 2 updated, 9 unchanged, 1 removed, and "Böden saugen" lists estimated duration 15 → 20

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
