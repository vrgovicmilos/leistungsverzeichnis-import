# Tasks

## 0. Test infrastructure

- [x] 0.1 Change `TestcontainersConfiguration` to one static MySQL container started once per test run and returned by the `@ServiceConnection` bean (design D9); verify `./mvnw -B verify` passes with the existing tests, shows one MySQL container start in the log, and record the build time before and after

## 1. Schema and catalog write path

- [x] 1.1 Add `002-create-import-job-and-catalog-state.yaml` (`import_job` and `catalog_state` as in design D3/D6, `utf8mb4_0900_as_ci`, status check constraint, `(tenant_id, created_at)` index) and include it in `db.changelog-master.yaml`; verify `LeistungsverzeichnisImportApplicationTests.contextLoads` passes (Liquibase runs, `ddl-auto: validate` accepts the entities added in 1.2 and 3.1)
- [x] 1.2 Add `CatalogState` entity + repository, `VersionedCatalog`, `CatalogService.readVersioned` (version 0 when no row) and `lockForWrite` (`INSERT IGNORE` + `SELECT ... FOR UPDATE`, `Propagation.MANDATORY`); verified together with 1.3 by `CatalogServiceTest.twoCategoriesSwapCodes`, which runs `lockForWrite` + `apply` in one transaction on a tenant without `catalog_state` row and asserts `readVersioned` then returns version 1
- [x] 1.3 Add `CatalogChanges` and `CatalogService.apply` with the five flushed phases of design D6 (clear changed and removed codes first; parents first for inserts/updates; children first for deletes) and the version increment; verify with `CatalogServiceTest.twoCategoriesSwapCodes` (swap scenario at service level, catalog afterwards has "Boden"/"B" and "Fenster"/"A")

## 2. Preview diff and demo sample

- [x] 2.1 Implement `CatalogDiff` (name-matched via `NameKeys`, exact compare for `name`/`code`, key compare for references, design D5) producing the `ImportPreview` and the `CatalogChanges`; verify with `CatalogDiffTest.spellingOnlyChangeIsAnUpdateNotARename`
- [x] 2.2 Add `valid-changed()` to `SampleWorkbookGenerator` ("Böden saugen" duration 20, "Regale abstauben" renamed to "Regale und Ablagen abstauben", "Seife und Papier auffüllen" moved to "Sanitärobjekte reinigen", category "Verbrauchsmaterial auffüllen" removed), write `samples/valid-changed.xlsx`; verify with `SampleWorkbooksTest.changedSampleIsValid`

## 3. Upload and read jobs

- [x] 3.1 Add `ImportJob` entity + repository, `IssueSummary`, `ImportJobView` and `ImportJobService.upload` (validate outside a transaction, SHA-256, `readVersioned`, diff, insert; design D2/D3), `ImportController` `POST /api/imports` and `GET /api/imports/{id}`, error codes `FILE_REQUIRED` and `IMPORT_NOT_FOUND` (non-UUID id included); verify with `ImportApiTest.uploadOfAValidFile`, `ImportApiTest.uploadOfAnInvalidFile` (also asserts the `byCheck` order of the summary scenario) and `ImportApiTest.jobIsReadableAfterUpload`
- [x] 3.2 Add `GET /api/imports/{id}/issues` with filters and paging (design D4) and `REQUEST_INVALID` for bad enum, `page` and `size` values in `ApiExceptionHandler`; verify with `ImportApiTest.issuesArePagedAndFilteredByCheck`

## 4. Commit

- [x] 4.1 Add `ImportJobService.commit` (lock, checks in the order of design D6, recompute, `apply`, mark `COMMITTED`) and `POST /api/imports/{id}/commit` with codes `IMPORT_ALREADY_COMMITTED`, `IMPORT_INVALID`, `IMPORT_STALE`, `REMOVALS_NOT_CONFIRMED`; verify with `ImportCommitTest.commitCreatesTheCatalog`, `ImportCommitTest.reUploadOfTheSameFileShowsEverythingUnchanged` and `ImportCommitTest.previewOfAChangedFile`
- [x] 4.2 Verify the removal and state rules with `ImportCommitTest.commitWithRemovalsAndWithoutConfirmationIsRejected`, `ImportCommitTest.commitWithConfirmedRemovals`, `ImportCommitTest.secondOfTwoJobsOnTheSameVersionIsStale`, `ImportCommitTest.committingTwiceIsRejected` and `ImportCommitTest.committingAnInvalidJobIsRejected`
- [x] 4.3 Map unreadable commit bodies to `REQUEST_INVALID`; verify with `ImportApiTest.malformedRequests` (all four cases) and `ImportApiTest.anotherTenantsJobIsNotFound` (GET, issues and commit)

## 5. Upload limit

- [x] 5.1 Map `MaxUploadSizeExceededException` to `FILE_TOO_LARGE` (413, `maxBytes` from `MultipartProperties`); verify with `ImportUploadLimitTest.fileOverFiveMegabytesIsRejected` (`RANDOM_PORT`, real Tomcat, design D8)

## 6. Documentation and checks

- [x] 6.1 Add the import endpoints, error codes and the rename limitation to README; verify the documented `curl` upload → read → commit sequence works against `docker compose` + the running backend with `samples/valid.xlsx` and `samples/valid-changed.xlsx`
- [x] 6.2 Measure upload and first commit of `samples/large.xlsx` (10,000 rows) and record the times; if the commit takes over 10 s, switch the catalog's inserts to `JdbcTemplate.batchUpdate` with `rewriteBatchedStatements=true` (design D10) and measure again; verify the whole build with `cd backend && ./mvnw spotless:apply && ./mvnw -B verify` (18 new test methods green)

## Workflow follow-up

- Archive the change after review, sync the three new specs to `openspec/specs/`, commit and push; check CI is green.
