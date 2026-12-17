# import-commit Specification

## Purpose

Applies a validated import job to the tenant's catalog all at once, only if the catalog still matches the preview the user saw and only with explicit confirmation of removals.

## Requirements

### Requirement: Commit applies the preview
`POST /api/imports/{id}/commit` with body `{"confirmRemovals": true|false}` (missing body or field means false) SHALL, in one transaction, make the tenant's catalog equal to the job's file: create, update and remove records exactly as the stored preview shows. On success it returns 200 with the job, now `COMMITTED` with `committedAt` set. If any step fails, the catalog SHALL be unchanged.

#### Scenario: Commit creates the catalog
- **GIVEN** tenant 1 has an empty catalog and an uploaded `samples/valid.xlsx` job
- **WHEN** the job is committed with `confirmRemovals` false
- **THEN** the response is 200 with status `COMMITTED` and `committedAt` set, and `GET /api/catalog` returns the 5 area types, 7 categories and 12 performance types of the file with all their fields

### Requirement: Removals must be confirmed
When the preview has removals, a commit without `confirmRemovals` true SHALL be rejected with 409, code `REMOVALS_NOT_CONFIRMED` and `params.removals` (the number of records to remove), and change nothing. With `confirmRemovals` true the removed records SHALL be deleted.

#### Scenario: Commit with removals and without confirmation is rejected
- **GIVEN** tenant 1's catalog was committed from `samples/valid.xlsx` and `samples/valid-changed.xlsx` is uploaded
- **WHEN** the new job is committed with `confirmRemovals` false
- **THEN** the response is 409 with code `REMOVALS_NOT_CONFIRMED` and `params.removals` 2, the job is still `VALID` and the catalog still equals `samples/valid.xlsx`

#### Scenario: Commit with confirmed removals
- **GIVEN** the same jobs as above
- **WHEN** the new job is committed with `confirmRemovals` true
- **THEN** the response is 200 and the catalog equals `samples/valid-changed.xlsx`: "Verbrauchsmaterial auffüllen" and "Regale abstauben" are gone, "Regale und Ablagen abstauben" exists and "Seife und Papier auffüllen" is in "Sanitärobjekte reinigen"

### Requirement: Stale previews are rejected
Each tenant's catalog SHALL have a version that every commit increments. A job remembers the version its preview was computed on; committing it when the catalog's version differs SHALL be rejected with 409, code `IMPORT_STALE` and params `baseVersion` and `currentVersion`, and change nothing. Concurrent commits for one tenant SHALL be serialized.

#### Scenario: Second of two jobs on the same version is stale
- **GIVEN** tenant 1 uploaded `samples/valid.xlsx` (job A) and then `samples/valid-changed.xlsx` (job B), both on the empty catalog
- **WHEN** job A is committed and then job B is committed with `confirmRemovals` true
- **THEN** A succeeds, B gets 409 `IMPORT_STALE` with `baseVersion` 0 and `currentVersion` 1, and the catalog equals `samples/valid.xlsx`

### Requirement: Only valid, uncommitted jobs can be committed
Committing a job that is already `COMMITTED` SHALL return 409 `IMPORT_ALREADY_COMMITTED` with `params.committedAt`; committing an `INVALID` job SHALL return 409 `IMPORT_INVALID` with `params.errors` (its number of ERROR issues). Neither changes the catalog or the job.

#### Scenario: Committing twice is rejected
- **GIVEN** a committed job
- **WHEN** it is committed again
- **THEN** the response is 409 with code `IMPORT_ALREADY_COMMITTED` and the catalog's version did not change

#### Scenario: Committing an invalid job is rejected
- **GIVEN** an uploaded `samples/invalid.xlsx` job
- **WHEN** it is committed with `confirmRemovals` true
- **THEN** the response is 409 with code `IMPORT_INVALID`, `params.errors` greater than 0, and the catalog is unchanged

### Requirement: Categories can exchange codes
A commit SHALL succeed when categories exchange their codes, or a category takes over the code of a category removed in the same commit, although category codes are unique per tenant at every moment.

#### Scenario: Two categories swap codes
- **GIVEN** a catalog with category "Boden" code "A" and category "Fenster" code "B"
- **WHEN** a file with "Boden" code "B" and "Fenster" code "A" is uploaded and committed
- **THEN** the commit succeeds and the catalog has "Boden" with code "B" and "Fenster" with code "A"
