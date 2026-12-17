# Design

## Context

The backend is an empty Spring Boot 4 skeleton: `ddl-auto: validate`, an empty Liquibase master changelog, MySQL 8.4 in `compose.yaml` and Testcontainers (`TestcontainersConfiguration`) for tests. Surefire runs the tests (there is no Failsafe), so test classes end in `Test` or `Tests`. Tests cover one representative case per rule (see proposal.md, Out of scope). Motivation and scope: see proposal.md. Required behavior: see `specs/catalog/spec.md` and `specs/tenancy/spec.md`.

## Goals / Non-Goals

**Goals:**
- The database itself enforces every catalog rule in the specs, so a later bug in the import cannot store an inconsistent catalog.
- The `catalog` package boundary is enforced by the compiler, not by convention.

**Non-Goals:**
- Write methods on `CatalogService` (they come with the commit change, which owns the transaction and locking).
- Performance tuning beyond indexes required by the constraints; a catalog is expected to hold hundreds of rows, not millions.

## Decisions

### D1: One Liquibase changelog, `changes/001-create-catalog.yaml`
Three `createTable` changesets plus one `sql` changeset for the CHECK constraints (`addCheckConstraint` is not in Liquibase OSS). Ids are `BIGINT AUTO_INCREMENT`, mapped with `GenerationType.IDENTITY`.
*Alternative:* let Hibernate generate the schema. Rejected: the project rules require Liquibase and `ddl-auto: validate`.

### D2: Column types
| Column | Type |
|---|---|
| `tenant_id` | `BIGINT NOT NULL` on all three tables |
| `name` | `VARCHAR(255) NOT NULL`, CHECK `CHAR_LENGTH(name) > 0` |
| `code` | `VARCHAR(50) NULL`, CHECK `code IS NULL OR CHAR_LENGTH(code) > 0` |
| `sort_order`, `estimated_duration_minutes` | `INT NULL`; CHECK `estimated_duration_minutes > 0` |
| `cleaning_schedule` | `VARCHAR(20) NULL`, CHECK `IN ('DAILY','WEEKLY','BIWEEKLY','MONTHLY')` |
| `active` | `BOOLEAN NULL` (Liquibase creates `BIT(1)` on MySQL) |

`active` stays nullable with no default, because the model makes it optional and leaves "empty" distinct from `false`; how the import treats an empty cell is decided there.
*Alternative for the schedule:* a MySQL `ENUM` column. Rejected: adding a value later needs an `ALTER` that rewrites the column; a CHECK plus a Java enum (`@Enumerated(STRING)`) is easier to change.

### D3: Case-insensitive, accent-sensitive collation `utf8mb4_0900_as_ci`
Set as the table collation on all three tables (via `modifySql` appending `COLLATE=utf8mb4_0900_as_ci`), so the unique keys on `name` and `code` compare "Büro" = "büro" but "Büro" ≠ "Buro". 0900 collations are NO PAD, so a trailing space would make a different name; trimming is the import's job.
*Alternatives:* the server default `utf8mb4_0900_ai_ci` — rejected, it treats "Büro" and "Buro" as duplicates, which would refuse valid German data; `utf8mb4_bin` — rejected, non-technical users would end up with "Büro" and "büro" as two area types.

### D4: Unique keys and tenant-safe foreign keys
- Unique `(tenant_id, name)` on each table; unique `(tenant_id, code)` on `cleaning_category` (MySQL allows many `NULL`s in a unique key, which gives "several categories without code").
- Unique `(tenant_id, id)` on the two parent tables, and composite foreign keys `(tenant_id, cleaning_area_type_id)` → `cleaning_area_type (tenant_id, id)` and `(tenant_id, cleaning_category_id)` → `cleaning_category (tenant_id, id)`, `ON DELETE RESTRICT`. This makes a cross-tenant reference impossible in the database and gives the "referenced records cannot be removed" rule.
- JPA maps each reference as a plain `@ManyToOne` on the single id column; the composite key exists only in the database.

*Alternative:* single-column foreign keys plus a tenant check in the service. Rejected: the check is easy to bypass from a future code path, and the composite key costs one extra unique index.
*Alternative:* map the composite key in JPA with `@JoinColumns`. Rejected: `tenant_id` would then belong to both a basic field and the association, which needs read-only column tricks for no gain.

### D5: Package-private entities and repositories in `dev.vrgovic.lv.catalog`
`CleaningAreaType`, `CleaningCategory`, `CleaningPerformanceType` (entities) and their Spring Data repositories are package-private. The public API is `CatalogService` with `CatalogSnapshot read(TenantId)`, returning immutable records `AreaTypeView`, `CategoryView`, `PerformanceTypeView` with references by name, and the public enum `CleaningSchedule`. `importing` can then not reach entities or repositories at all.
*Alternative:* public classes plus an ArchUnit rule. Rejected: a new test dependency for something the compiler already gives us.

### D6: Reading the catalog
`read` runs in one `@Transactional(readOnly = true)` method, so the three queries see the same InnoDB snapshot (REPEATABLE READ). Categories and performance types are loaded with `join fetch` of their parent to avoid N+1. Ordering happens in the queries (`ORDER BY sort_order IS NULL, sort_order, name`).
*Alternative:* one query joining all three tables. Rejected: area types without categories would need an outer join and de-duplication in Java, which is more code than three queries.

### D7: Tenant resolution in `dev.vrgovic.lv.tenancy`
`TenantId` is a record with a positive `long`. A `HandlerMethodArgumentResolver` provides it to any controller parameter of type `TenantId`, reading `X-Tenant-Id` (missing → 1). Bad values throw `InvalidTenantIdException` (an `ApiException`, see D10) with code `TENANT_ID_INVALID` and params `{header, value}`; the response is a 400 `ProblemDetail` with title `Invalid tenant id` and an English detail such as `Header X-Tenant-Id must be a positive whole number, got "abc"`.
*Alternative:* a servlet filter storing the tenant in a request-scoped bean. Rejected: hidden state; the argument resolver makes each endpoint's tenant dependency visible in its signature and is easy to test.

### D8: `GET /api/catalog` in `CatalogController`
In the `catalog` package, using only `CatalogService`. It returns `CatalogSnapshot` as JSON; Jackson writes empty optional fields as `null` (default inclusion).

### D9: All database constraint tests in one class, `CatalogConstraintsTest`
It lives in the `catalog` package so it can use the package-private repositories, and uses `JdbcTemplate` where an entity cannot express the bad value (an unknown schedule). The duplicate-name rule is one `@ParameterizedTest` over the three entity types.
*Alternative:* a separate schema test (raw SQL) and storage test (repositories). Rejected: both test the same constraints from the same container; one class means one setup and one place to look.

### D10: One shared error format in `dev.vrgovic.lv.api`
A public `ErrorCode` enum holds each code with its HTTP status and English title. A public `ApiException` base class carries a code, an English detail and a `params` map. One `@RestControllerAdvice` (`ApiExceptionHandler`) turns any `ApiException` into an RFC 9457 `ProblemDetail` with the extension fields `code` and `params`. Modules throw subclasses and never build responses; `api` depends on no other package. The frontend localizes by `code`.
*Alternative:* one exception handler per module (as first built in `tenancy`). Rejected: every module would repeat the ProblemDetail mapping, and the response shape could drift between modules.
*Alternative:* localized messages in the backend (`MessageSource`, `Accept-Language`). Rejected: the UI owns the language; the backend would need its own translations, and messages could not be rendered differently per screen.

## Risks / Trade-offs

- [Hibernate schema validation may disagree with Liquibase types (`BIT(1)` vs boolean, `VARCHAR` vs native enum for `@Enumerated`)] → `contextLoads` fails early; if needed, pin the mapping with `@JdbcTypeCode(SqlTypes.VARCHAR)` on the schedule field.
- [Spring Data or Hibernate may not handle package-private repositories or entities] → both are supported today; if not, move them to a public `catalog.internal` subpackage and add a reflection test that `importing` does not reference it.
- [The collation is set per table, so a future table created without it gets the server default] → the next catalog-related changelog must copy the `modifySql`; noted in the changelog file's header comment.
- [The header is trusted: anyone can read any tenant] → accepted non-goal (no authentication); the resolver is the single place to replace later.

## Migration Plan

First changelog of the project; no existing data. Rollback during development: `docker compose down -v` to drop the local volume.
