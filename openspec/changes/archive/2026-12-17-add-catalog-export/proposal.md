# Proposal

## Why

A tenant can import a catalog but cannot get it back out. Under snapshot semantics the natural way to change a catalog is "download, edit, upload", so the download must produce exactly the file the import accepts. It also gives new tenants a correct blank template instead of one they build by hand.

## What Changes

- New endpoint `GET /api/catalog/export.xlsx`: returns the current tenant's catalog as an .xlsx workbook in the import contract (sheets `AreaTypes`, `Categories`, `PerformanceTypes`; same headers in the same column order). Tenant from the existing `X-Tenant-Id` resolver.
- An empty catalog returns the blank template: the three sheets with header rows only.
- Values are written as typed cells: numbers as numbers, `active` as an Excel boolean, everything else as text. Text is never written as a formula, also when it starts with `=`, `+`, `-` or `@`.
- Rows in the order of `GET /api/catalog`.
- Dropdowns (data validation) for `cleaning_schedule` (DAILY, WEEKLY, BIWEEKLY, MONTHLY), `active` (TRUE/FALSE), and the reference columns `cleaning_area_type` and `cleaning_category` (lists taken from the names on the other sheets).
- Header row in bold; no other styling.
- Response: the .xlsx content type and `Content-Disposition: attachment; filename="leistungsverzeichnis-<yyyy-MM-dd>.xlsx"`.

## Capabilities

### New Capabilities
- `catalog-export`: downloading the tenant's catalog (or the blank template) as a workbook that the import accepts unchanged.

### Modified Capabilities
None. The import contract, validation and preview are used as they are.

## Out of scope

- UI (download button): comes with the frontend change.
- An error report workbook: the frontend will build it from the issue list, so the backend never produces user-facing text.
- Marking errors in the user's own uploaded file: it would require storing the upload, which the import deliberately does not do.
- Styling beyond a bold header (column widths, colours, frozen panes): not needed for a correct round trip.
- Regenerating the sample workbooks from the export: the samples stay as committed.

## Impact

- `importing` owns the workbook format in both directions: a writer next to the reader in `importing.workbook` and an export controller in `importing`, reading the catalog through `CatalogService.read`. No new dependencies (Apache POI is already used).
- New API: `GET /api/catalog/export.xlsx`. No schema change, no change to existing endpoints.
