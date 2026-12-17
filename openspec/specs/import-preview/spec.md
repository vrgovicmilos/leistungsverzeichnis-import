# import-preview Specification

## Purpose

Shows, before anything is written, what committing an uploaded file would change in the tenant's catalog: which records are created, updated, left unchanged or removed.

## Requirements

### Requirement: Preview against the current catalog
For a `VALID` job, the upload SHALL compute a preview against the tenant's catalog at upload time, without writing to the catalog. It has `areaTypes`, `categories` and `performanceTypes`, each with `created` (names, file order), `updated` (`{name, changes}`, file order), `unchanged` (a count) and `removed` (names, catalog read order), plus `hasRemovals`. The preview is stored with the job and not recomputed on read.

#### Scenario: Preview of a changed file
- **GIVEN** tenant 1's catalog was committed from `samples/valid.xlsx`
- **WHEN** `samples/valid-changed.xlsx` is uploaded for tenant 1
- **THEN** the preview shows for area types 5 unchanged; for categories 6 unchanged and `removed` `["Verbrauchsmaterial auffüllen"]`; for performance types `created` `["Regale und Ablagen abstauben"]`, `removed` `["Regale abstauben"]`, `updated` "Böden saugen" (`estimatedDurationMinutes` 15 → 20) and "Seife und Papier auffüllen" (`cleaningCategory` "Verbrauchsmaterial auffüllen" → "Sanitärobjekte reinigen"), 9 unchanged; and `hasRemovals` true

### Requirement: Records are matched by name
A file row and a catalog record of the same entity type SHALL be the same record exactly when their names are equal under the validation's name comparison (ignoring case, not accents). There is no other matching key, so a renamed record SHALL appear as one removal and one creation.

#### Scenario: Rename shows as removal plus creation
- **WHEN** the preview of `samples/valid-changed.xlsx` against the catalog from `samples/valid.xlsx` is computed
- **THEN** "Regale abstauben" is in `removed` and "Regale und Ablagen abstauben" in `created`, and neither is in `updated` (covered by the "Preview of a changed file" test)

### Requirement: Changed fields of an updated record
A matched record SHALL be `updated` when at least one field differs, else counted as `unchanged`. Each change is `{field, from, to}` with the API field names (`name`, `code`, `sortOrder`, `cleaningAreaType`, `cleaningCategory`, `cleaningSchedule`, `active`, `estimatedDurationMinutes`); empty values are null. `name` and `code` compare exactly, so a change in letter case is an update; references compare like names, so a parent's new spelling does not change its children.

#### Scenario: Spelling-only change is an update, not a rename
- **GIVEN** a catalog with area type "Büro" and category "Boden" with code "BODEN" in "Büro"
- **WHEN** a file with area type "BÜRO" and category "boden" with code "boden" in "BÜRO" is previewed
- **THEN** the area type is updated with change `name` "Büro" → "BÜRO", the category is updated with changes `name` "Boden" → "boden" and `code` "BODEN" → "boden" and no `cleaningAreaType` change, and nothing is created or removed

### Requirement: Re-upload of the committed file is unchanged
Uploading the file that was last committed SHALL produce a preview in which every record is `unchanged` and `hasRemovals` is false.

#### Scenario: Re-upload of the same file shows everything unchanged
- **GIVEN** `samples/valid.xlsx` was uploaded and committed for tenant 1
- **WHEN** `samples/valid.xlsx` is uploaded again for tenant 1
- **THEN** the preview has empty `created`, `updated` and `removed` lists, `unchanged` 5, 7 and 12, and `hasRemovals` false

### Requirement: Demo sample for the preview
The committed sample `samples/valid-changed.xlsx` SHALL be `samples/valid.xlsx` with exactly one updated field, one renamed performance type, one performance type moved to another category and one removed category, and SHALL validate without issues.

#### Scenario: Changed sample is valid
- **WHEN** `samples/valid-changed.xlsx` is validated
- **THEN** the result has no issues
