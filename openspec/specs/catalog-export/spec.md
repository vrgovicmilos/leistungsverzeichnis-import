# catalog-export Specification

## Purpose

Lets a tenant download its catalog, or a blank template, as an .xlsx workbook in the import contract, so "download, edit, upload" works without any manual reformatting.

## Requirements

### Requirement: Export the current tenant's catalog in the import contract
`GET /api/catalog/export.xlsx` SHALL return status 200 and an .xlsx workbook with the sheets `AreaTypes`, `Categories` and `PerformanceTypes`, each with the import contract's header row in the contract's column order and one row per record of the current tenant. Uploading the exported file unchanged SHALL validate without issues and preview every record as unchanged.

#### Scenario: Round trip of the valid sample
- **GIVEN** `samples/valid.xlsx` was uploaded and committed for tenant 1
- **WHEN** `GET /api/catalog/export.xlsx` is requested for tenant 1 and the returned file is uploaded for tenant 1 without edits
- **THEN** the upload has no issues, and the preview has empty `created`, `updated` and `removed` lists, `unchanged` 5, 7 and 12, and `hasRemovals` false

#### Scenario: Another tenant's data is not exported
- **GIVEN** tenant 1 has area type "Büro" and tenant 2 has area type "Lager"
- **WHEN** `GET /api/catalog/export.xlsx` is requested for tenant 2
- **THEN** the `AreaTypes` sheet has exactly one data row, "Lager"

### Requirement: Export rows follow the catalog read order
Each sheet's data rows SHALL be in the order in which `GET /api/catalog` returns the records of that type.

#### Scenario: Exported rows are in catalog order
- **GIVEN** `samples/valid.xlsx` was committed for tenant 1
- **WHEN** the catalog is exported for tenant 1
- **THEN** the names in each sheet, top to bottom, equal the names of the matching list of `GET /api/catalog` for tenant 1

### Requirement: Empty catalog exports the blank template
For a tenant without catalog records the export SHALL contain the three sheets with header rows only.

#### Scenario: Empty catalog gives the blank template
- **GIVEN** tenant 3 has no catalog records
- **WHEN** `GET /api/catalog/export.xlsx` is requested for tenant 3 and the file is validated
- **THEN** the only issue is `FILE_NO_DATA`

### Requirement: Values are written as typed cells
Integers SHALL be numeric cells, `active` SHALL be a boolean cell, and all other values SHALL be text cells. An empty optional field SHALL be an empty cell. No cell SHALL contain a formula; text starting with `=`, `+`, `-` or `@` SHALL stay text.

#### Scenario: Numbers and booleans are typed cells
- **GIVEN** tenant 1 has category "Bodenflächen reinigen" with code "BODEN", sort order 10 and area type "Büro", and performance type "Abfall leeren" with schedule DAILY, active true and duration 5
- **WHEN** the catalog is exported for tenant 1
- **THEN** `sort_order` 10 and `estimated_duration_minutes` 5 are numeric cells, `active` is the boolean cell TRUE, and `code` "BODEN" and `cleaning_schedule` "DAILY" are text cells

#### Scenario: Text starting with "=" stays text
- **GIVEN** tenant 1 has an area type named "=1+1"
- **WHEN** the catalog is exported for tenant 1
- **THEN** the cell is a text cell with the value "=1+1" and no formula, and uploading the file reports no `FORMULA_NOT_ALLOWED` issue

### Requirement: Dropdowns for fixed values and references
The export SHALL offer dropdown lists (data validation) on the data rows up to the import's row limit: `cleaning_schedule` with DAILY, WEEKLY, BIWEEKLY, MONTHLY; `active` with TRUE, FALSE; `cleaning_area_type` with the names on the `AreaTypes` sheet; `cleaning_category` with the names on the `Categories` sheet.

#### Scenario: Dropdowns on the template
- **GIVEN** tenant 3 has no catalog records
- **WHEN** the catalog is exported for tenant 3
- **THEN** the `PerformanceTypes` sheet has list validations on the `cleaning_schedule`, `active` and `cleaning_category` columns and the `Categories` sheet one on the `cleaning_area_type` column, with the values or source ranges given above

### Requirement: Export is downloaded as a dated .xlsx attachment
The response SHALL have the content type `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` and `Content-Disposition: attachment` with the file name `leistungsverzeichnis-<yyyy-MM-dd>.xlsx` for the server's current date.

#### Scenario: Response headers of the export
- **WHEN** `GET /api/catalog/export.xlsx` is requested for tenant 1
- **THEN** the content type is the .xlsx type and the `Content-Disposition` is an attachment named like `leistungsverzeichnis-2026-12-17.xlsx`
