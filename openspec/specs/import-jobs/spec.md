# import-jobs Specification

## Purpose

Accepts a tenant's Leistungsverzeichnis workbook over HTTP, validates it and keeps the result as an import job that can be read again, with its issues, until it is committed.

## Requirements

### Requirement: Upload creates an import job
`POST /api/imports` with a multipart field `file` SHALL validate the workbook synchronously, store an import job for the current tenant and return 201 with the job. The job status is `VALID` when no issue has severity ERROR, else `INVALID`. The job carries `id` (UUID), `status`, `fileName`, `fileSha256`, `createdAt`, `committedAt` (null), `counts` (rows per entity type, null without a draft), `issueSummary` and `preview` (only when `VALID`, else null).

#### Scenario: Upload of a valid file
- **WHEN** `samples/valid.xlsx` is uploaded for tenant 1 with an empty catalog
- **THEN** the response is 201 with status `VALID`, `fileName` `valid.xlsx`, `counts` `{"areaTypes":5,"categories":7,"performanceTypes":12}`, `issueSummary.errors` 0 and a preview listing every record as created

#### Scenario: Upload of an invalid file
- **WHEN** `samples/invalid.xlsx` is uploaded
- **THEN** the response is 201 with status `INVALID`, `preview` null, and `issueSummary.byCheck` holding one entry per check and severity that occurs, each with its count, whose counts add up to the number of issues

### Requirement: Issue summary per check and severity
`issueSummary` SHALL contain `errors` and `warnings` (counts by severity) and `byCheck`: one entry `{check, severity, count}` per combination that occurs, ordered by check (FILE, REQUIRED, FORMAT, DUPLICATES, REFERENCES, COMPLETENESS), then ERROR before WARNING.

#### Scenario: Summary of the invalid sample
- **WHEN** `samples/invalid.xlsx` is uploaded
- **THEN** `byCheck` starts with `{"check":"FILE","severity":"WARNING",...}` for `COLUMN_UNKNOWN` and contains an entry for each of REQUIRED, FORMAT, DUPLICATES, REFERENCES and COMPLETENESS (covered by the "Upload of an invalid file" test)

### Requirement: Import jobs are persistent and tenant-scoped
`GET /api/imports/{id}` SHALL return 200 with the same job as the upload returned, read from the database, so it works after a restart and on any instance. A job SHALL be visible only to the tenant that uploaded it: for any other tenant, and for an id that is not a UUID, every endpoint under `/api/imports/{id}` SHALL return 404 with code `IMPORT_NOT_FOUND` and `params.id`.

#### Scenario: Job is readable after upload
- **GIVEN** `samples/valid.xlsx` was uploaded for tenant 1
- **WHEN** `GET /api/imports/{id}` is requested for tenant 1
- **THEN** the response is 200 and equals the upload response

#### Scenario: Another tenant's job is not found
- **GIVEN** a job uploaded for tenant 1
- **WHEN** tenant 2 requests `GET /api/imports/{id}`, `GET /api/imports/{id}/issues` and `POST /api/imports/{id}/commit`
- **THEN** each response is 404 with code `IMPORT_NOT_FOUND`, and tenant 1's catalog is unchanged

### Requirement: Paged and filtered issues
`GET /api/imports/{id}/issues` SHALL return the job's issues in validation order and in the existing issue format, as `{items, page, size, totalItems, totalPages}`. Optional parameters: `check`, `severity` (exact enum values), `sheet` (ignoring case), `page` (from 0, default 0) and `size` (1 to 500, default 50). Filters combine with AND.

#### Scenario: Issues are paged and filtered by check
- **GIVEN** an uploaded `samples/invalid.xlsx`
- **WHEN** issues are requested with `check=FORMAT&size=2` and then with `check=FORMAT&size=2&page=1`
- **THEN** both pages contain only FORMAT issues, at most 2 each, in validation order without overlap, and `totalItems` equals the FORMAT count in `issueSummary`

### Requirement: Malformed requests are rejected with codes
An upload without a `file` part SHALL return 400 `FILE_REQUIRED`. An unknown `check` or `severity` value, `page` below 0, `size` outside 1 to 500 or a commit body that is not valid JSON SHALL return 400 `REQUEST_INVALID` with `params.parameter` (`body` for the body) and, for query parameters, `params.value`. Nothing is stored or changed.

#### Scenario: Malformed requests
- **WHEN** in turn an upload without file part, issues with `check=SPELLING`, issues with `size=0` and a commit with body `{` are sent
- **THEN** the codes are in turn `FILE_REQUIRED`, `REQUEST_INVALID` with `params.parameter` `check`, `REQUEST_INVALID` with `params.parameter` `size`, `REQUEST_INVALID` with `params.parameter` `body`, all with status 400

### Requirement: Upload size limit
An uploaded file larger than 5 MB (5,242,880 bytes) SHALL be rejected with 413, code `FILE_TOO_LARGE` and `params.maxBytes` 5242880, before validation; no job is stored.

#### Scenario: File over 5 MB
- **WHEN** a file of 5,242,881 bytes is uploaded to a running server
- **THEN** the response is 413 with code `FILE_TOO_LARGE` and `params.maxBytes` 5242880, and no job was stored
