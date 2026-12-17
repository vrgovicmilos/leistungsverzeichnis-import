# Design

## Context

`ImportValidator.validate(InputStream)` returns all issues and an `ImportDraft` (pure Java, no Spring). `CatalogService.read(TenantId)` returns a `CatalogSnapshot`; catalog entities and repositories are package-private, so `importing` can only go through `CatalogService`. `NameKeys` gives ICU collation keys that agree with MySQL `utf8mb4_0900_as_ci`. Errors are `ApiException` + `ErrorCode` → ProblemDetail with `code` and `params`. `application.yml` already limits multipart uploads to 5 MB per file. Test contexts today: plain `@SpringBootTest` and `@SpringBootTest` + MockMvc, each starting its own MySQL container. Motivation: proposal.md. Behavior and codes: `specs/import-jobs`, `specs/import-preview`, `specs/import-commit`.

## Goals / Non-Goals

**Goals:**
- The preview the user confirms is exactly what the commit writes, or the commit is refused.
- The `importing` → `catalog` boundary stays one-way: `catalog` knows nothing about jobs, drafts or files.

**Non-Goals:**
- Marking a stale job on read (`GET` still shows it `VALID`); the commit tells.
- Concurrency tests with real parallel threads: serialization comes from a row lock, tested sequentially (stale scenario).
- Streaming or capping huge issue lists beyond paging.

## Decisions

### D1: Package layout
- `importing.job`: `ImportJob` entity + repository (package-private), `ImportJobService` (upload, read, issues, commit), `ImportJobView` (response), `IssueSummary`.
- `importing.preview`: `CatalogDiff` (pure: `CatalogSnapshot` + `ImportDraft` + `NameKeys` → `Diff`), `ImportPreview` (the stored/returned preview), and the mapping from a `Diff` to the catalog's write command.
- `importing.ImportController`: the four endpoints.
- `catalog`: `CatalogState` entity + repository (package-private), `VersionedCatalog(long version, CatalogSnapshot catalog)`, `CatalogChanges` (public write command, see D6) and three new `CatalogService` methods: `readVersioned`, `lockForWrite`, `apply`.

*Alternative:* the catalog computes the diff from a desired snapshot. Rejected: the preview and the commit would then run two different diff implementations, and the catalog would need the import's name comparison.

### D2: Upload flow (synchronous)
1. `ImportValidator.validate` on the uploaded stream; SHA-256 computed while reading (`DigestInputStream`).
2. If no errors: `catalogService.readVersioned(tenant)`, one read-only transaction, so catalog and version are from the same MySQL snapshot (REPEATABLE READ); a missing `catalog_state` row means version 0.
3. `CatalogDiff` → preview.
4. Insert the job (own short transaction) with draft, issues and preview as JSON.

Validation runs outside any transaction, so no database connection is held for the ~1.5 s of a 10,000-row file.
*Alternative:* store the file and validate in a background worker. Rejected: measured fast enough; adds a queue, polling and a job state machine (proposal: out of scope).

### D3: `import_job` stores JSON as text, serialized explicitly
Columns: `id CHAR(36)` (UUID, readable in SQL), `tenant_id`, `status VARCHAR(20)` (check constraint VALID/INVALID/COMMITTED), `file_name VARCHAR(255)` (client file name without path, cut to 255 code points, may be null), `file_sha256 CHAR(64)`, `base_catalog_version BIGINT` (null for INVALID), `draft`, `issues`, `preview` as MySQL `JSON` (draft null only when a FILE error left no draft, because `counts` is derived from it; preview null for INVALID), `created_at`, `committed_at DATETIME(6)` (UTC). Index on `(tenant_id, created_at)` for a later job list. The entity maps the JSON columns as `String`; `ImportJobService` serializes with the application's Jackson `JsonMapper`. Lookups are always `findByIdAndTenantId`, so another tenant's id is simply not found.
*Alternatives:* Hibernate `@JdbcTypeCode(SqlTypes.JSON)`: rejected, it depends on Hibernate's own Jackson integration matching Spring Boot 4's Jackson 3, and gives less control over the format. Separate `import_issue` rows: rejected, issues are written once and read in pages of one job; a table means up to tens of thousands of inserts per upload for no query benefit.

### D4: Issues paging in memory
`GET .../issues` loads the job's issue JSON, filters (check, severity, sheet ignoring case) and slices. Issues are already in validation order. Unknown enum values and bad `page`/`size` are `REQUEST_INVALID` (parameter binding errors are mapped in `ApiExceptionHandler`).
*Alternative:* query inside the JSON with `JSON_TABLE`. Rejected: MySQL-specific SQL for at most a few MB per job.

### D5: Preview = name-matched diff (user decision)
`CatalogDiff` keys catalog and draft records by `NameKeys.key(name)` per entity type. Matched with a field difference → `updated` with `{field, from, to}`; matched, no difference → `unchanged`; only in the draft → `created`; only in the catalog → `removed`. `name` and `code` compare with `String.equals`, so a case-only change is visible and gets written (the user sees the new spelling). References compare by key, because the draft spells a reference like the referenced row and the catalog like the stored parent; a parent's new spelling is the parent's change, not the children's.

**Known limitation:** a rename is one removal plus one creation; for a category, every performance type of it moves to a "new" category. Users see this in the preview and must confirm the removal. *Possible next step:* match categories by `code` first (stable identifier by the task's definition), then by name.
*Alternatives:* match by row position or a hidden id column in the file. Rejected: ids are not part of the file contract, and positions shift with every inserted row.

### D6: Commit transaction and write order (user decision: recompute under lock)
`ImportJobService.commit` is one `@Transactional` method:
1. `catalogService.lockForWrite(tenant)`: `INSERT IGNORE INTO catalog_state (tenant_id, version) VALUES (?, 0)`, then `SELECT version ... FOR UPDATE`. It is the first statement of the transaction, so every later plain read starts its REPEATABLE READ snapshot after the lock and sees the latest committed catalog. `Propagation.MANDATORY`, so it cannot run without the caller's transaction.
2. Load the job (`findByIdAndTenantId`, `PESSIMISTIC_WRITE`) and check in this order: not found → `IMPORT_NOT_FOUND`; `COMMITTED` → `IMPORT_ALREADY_COMMITTED`; `INVALID` → `IMPORT_INVALID`; `base_catalog_version` ≠ locked version → `IMPORT_STALE`; preview has removals and not confirmed → `REMOVALS_NOT_CONFIRMED`.
3. `catalogService.read(tenant)` (joins the transaction) and `CatalogDiff` on the stored draft. Equal versions guarantee it equals the stored preview; the recomputed diff is used because it is derived from the rows the lock protects, not from JSON written earlier.
4. `catalogService.apply(tenant, CatalogChanges)`: changes are addressed by the catalog's exact stored names (from the snapshot read in step 3), so `catalog` needs no collation logic.
5. `catalog_state.version + 1`; job → `COMMITTED`, `committed_at = now`.

Inside `apply`, with an explicit `flush()` after each phase, because Hibernate executes all inserts of a flush before its updates and deletes, whatever the call order:
1. Set `code = NULL` on every existing category whose code changes or that is removed. This is what makes a code swap or a takeover of a removed category's code pass the `(tenant_id, code)` unique key; MySQL has no deferrable constraints.
2. Area types: insert created, update changed names.
3. Categories: insert created, update changed (name, code, sort order, area type).
4. Performance types: insert created, update changed.
5. Delete removed performance types, then categories, then area types (children first; every kept child already points to a kept parent after steps 3–4, because the file is a complete snapshot).

A constraint violation (should be impossible after validation) rolls everything back and surfaces as a 500.
*Alternatives:* optimistic `@Version` on `catalog_state`, checked when the version is incremented at the end: rejected, a stale commit would run all its writes (and could hit unique-key errors caused by the other commit) before failing, and the catalog read for the recompute would not be protected. A conditional `UPDATE ... SET version = version + 1 WHERE version = ?` as the first statement would also lock the row, but it cannot report `currentVersion` and mixes the check with the write. Delete everything and re-insert: rejected, it changes every id and would break any future reference to catalog records. Temporary placeholder codes instead of NULL: rejected, NULL is always free in a unique key, a placeholder can collide.

### D7: Error codes (user decision: 409 for every commit rejection)
| Code | Status | params |
|---|---|---|
| `FILE_REQUIRED` | 400 | – |
| `FILE_TOO_LARGE` | 413 | `maxBytes` |
| `REQUEST_INVALID` | 400 | `parameter`, `value` |
| `IMPORT_NOT_FOUND` | 404 | `id` |
| `IMPORT_ALREADY_COMMITTED` | 409 | `committedAt` |
| `IMPORT_INVALID` | 409 | `errors` |
| `IMPORT_STALE` | 409 | `baseVersion`, `currentVersion` |
| `REMOVALS_NOT_CONFIRMED` | 409 | `removals` |

All commit rejections are 409: the request is well-formed but conflicts with the job's or catalog's state; the frontend switches on `code`, not status. `MaxUploadSizeExceededException` → `FILE_TOO_LARGE` with `maxBytes` from `MultipartProperties`; a non-UUID path id is `IMPORT_NOT_FOUND` (no separate "bad id" code to explain).
*Alternative:* 422 for `REMOVALS_NOT_CONFIRMED` and `IMPORT_INVALID`. Rejected: no client benefit, and one status for all commit conflicts is simpler to document.

### D8: Tests
- `ImportApiTest`, `ImportCommitTest` (MockMvc context, reused by `CatalogApiTest`): upload, read, issues, commit scenarios. Each test clears jobs and the catalog of the tenants it uses.
- `CatalogDiffTest` (pure unit): the spelling-only scenario. `CatalogServiceTest.twoCategoriesSwapCodes`: the code-swap scenario directly on `CatalogService.apply`, where the write order lives.
- `ImportUploadLimitTest` (`webEnvironment = RANDOM_PORT`, `RestClient`): MockMvc does not parse multipart through Tomcat, so it never applies `max-file-size`. This is a third Spring context, but no third container (D9).
- `SampleWorkbooksTest` gets the `valid-changed.xlsx` scenario; `SampleWorkbookGenerator` writes it.

### D9: One MySQL container for the whole test run (user decision)
`TestcontainersConfiguration` holds a `static` `MySQLContainer`, started once per JVM, and its `@ServiceConnection` bean returns that instance. Every Spring test context (plain, MockMvc, `RANDOM_PORT`) connects to it; Liquibase runs against it once and finds the changelog already applied in later contexts. Testcontainers' Ryuk stops it when the JVM exits. Tests already isolate themselves by deleting the data of the tenants they use, so sharing the database changes no test.
*Alternative:* one container per context (today). Rejected: each context pays its own MySQL start, and the size-limit test would add a third. Measured with the image cached: `verify` went from 72.5 s (two starts) to 66.6 s (one start) with the same 85 tests, so about 6 s per avoided start. Testcontainers reuse mode (`withReuse(true)`): rejected, it needs a per-machine `~/.testcontainers.properties` setting and leaves containers running between builds, which CI does not want.

### D10: Insert performance: measure first, threshold 10 s (user decision)
The catalog keeps plain JPA inserts (`persist` per record; IDENTITY ids, so Hibernate sends one INSERT per row). Task 6.2 measures the first commit of `samples/large.xlsx` (10,000 rows into an empty catalog). Over 10 s: inserts switch to `JdbcTemplate.batchUpdate` with `rewriteBatchedStatements=true` on the JDBC URL, inside `catalog` and in the same transaction; ids of inserted parents are then read back by name before the children are inserted. Under 10 s: plain JPA stays and the time is recorded.
*Alternative:* batch from the start. Rejected: more code in the write path (two write mechanisms, manual id lookup) for a cost nobody has measured yet; 10 s is still acceptable for a one-off initial import that a user confirms explicitly.

## Risks / Trade-offs

- [10,000 inserts with IDENTITY ids are not batched by Hibernate] → measured before optimizing, see D10.
- [Issue JSON of a badly broken 10,000-row file can reach several MB and is parsed on every issues page] → acceptable at this size; a cap or an `import_job_issue` table is the next step.
- [Tomcat answers 413 with `Connection: close` and stops reading the body; a client that keeps writing (no `Expect: 100-continue`) can get a broken pipe instead of the problem detail, already for a file just over the limit. Seen with the JDK HTTP client; curl and `expectContinue(true)` get the 413] → `ImportUploadLimitTest` sends `Expect: 100-continue`; the frontend checks the size before uploading (next change).
- [Jobs are never cleaned up] → out of scope; `created_at` index allows a later cleanup job.
- [The lock serializes all commits of one tenant] → intended; commits are rare and short.

## Migration Plan

Changelog `002-create-import-job-and-catalog-state.yaml`, included after 001. `catalog_state` gets no backfill: a missing row is version 0 and is created on the first commit. Rollback: drop both tables (no catalog data is touched).
