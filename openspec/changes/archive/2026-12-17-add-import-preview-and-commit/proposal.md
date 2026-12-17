# Proposal

## Why

`ImportValidator` checks a workbook, but nothing reaches the catalog yet and there is no HTTP entry point. Users need to upload a file, see exactly what it would change (removals especially) and then apply it, without losing a concurrent change made by someone else in between.

## What Changes

- `POST /api/imports` (multipart `file`, max 5 MB): validates synchronously, computes the preview against the tenant's current catalog and persists an import job; returns 201 with status VALID or INVALID, entity counts, an issue summary per check and severity, and the preview (VALID only).
- `GET /api/imports/{id}` returns the stored job; `GET /api/imports/{id}/issues` pages and filters its issues (check, severity, sheet).
- Preview per entity type: created, updated (with changed fields), unchanged, removed. Records are matched by name with the validation's comparison key.
- `POST /api/imports/{id}/commit` with `{"confirmRemovals": bool}` applies the import in one transaction: locks the tenant's catalog version, rejects stale, invalid, already committed or unconfirmed jobs, writes through a new `CatalogService` write method and increments the version.
- New error codes: `FILE_REQUIRED`, `FILE_TOO_LARGE`, `REQUEST_INVALID`, `IMPORT_NOT_FOUND`, `IMPORT_INVALID`, `IMPORT_ALREADY_COMMITTED`, `IMPORT_STALE`, `REMOVALS_NOT_CONFIRMED`.
- Liquibase changelog 002: `import_job` (owned by `importing`) and `catalog_state` (owned by `catalog`, a technical version row per tenant).
- Sample `samples/valid-changed.xlsx` for the demo.

## Capabilities

### New Capabilities
- `import-jobs`: uploading a workbook, the stored import job, its issue summary and paged issues, upload limits and tenant isolation of jobs.
- `import-preview`: how an uploaded file is compared with the tenant's catalog and what the preview reports.
- `import-commit`: applying a valid job to the catalog, with stale-preview detection and confirmation of removals.

### Modified Capabilities
None. The catalog's stored data and `GET /api/catalog` keep their behavior; the write method and `catalog_state` are internal.

## Out of scope

- Frontend, template export and error-report download: the next change, built on this API.
- Async workers and job cleanup: validating 10,000 rows takes about 1.5 s; the persisted job is where a worker would plug in.
- Authentication, history tables, soft delete, outbox events: not required and outside the six-hour box.
- Rename detection: matching is by name, so a rename shows as one removal plus one creation (see design.md).

## Impact

- New: `importing` job, preview and commit classes, `ImportController`; `catalog` gets `catalog_state`, a versioned read and a write method.
- Changed: `ErrorCode`, `ApiExceptionHandler` (multipart and request errors), `db.changelog-master.yaml`.
- No new dependencies.
