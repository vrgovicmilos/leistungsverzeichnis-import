# Tasks

Test methods are named after the spec scenario they verify (e.g. `duplicateNameIsRejectedForEachEntityType`). All catalog tests run against MySQL via `TestcontainersConfiguration` and empty the three tables in `@BeforeEach`. Every task is done when `cd backend && ./mvnw spotless:apply && ./mvnw -B verify` passes.

## 1. Schema

- [x] 1.1 Add `db/changelog/changes/001-create-catalog.yaml` (three tables, column types, `utf8mb4_0900_as_ci` table collation, unique keys, composite tenant foreign keys with `ON DELETE RESTRICT`, CHECK constraints per design D1–D4) and include it from `db.changelog-master.yaml`. Verify with the existing `LeistungsverzeichnisImportApplicationTests.contextLoads` and, in new `catalog/CatalogConstraintsTest` (D9), `unknownScheduleIsRejected` and `zeroDurationIsRejected` via `JdbcTemplate`.

## 2. Entities and repositories (package-private, `dev.vrgovic.lv.catalog`)

- [x] 2.1 Add `CleaningAreaType` entity and repository. Verify in `CatalogConstraintsTest`: `sameNameInTwoTenants`, `namesDifferingOnlyByAccentAreDistinct`; `contextLoads` still passes (schema validation).
- [x] 2.2 Add `CleaningCategory` entity and repository (`@ManyToOne` to area type). Verify in `CatalogConstraintsTest`: `categoryWithOnlyRequiredFields`, `categoryWithoutAreaTypeIsRejected`, `categoryReferencingAnotherTenantsAreaTypeIsRejected`, `duplicateCodeIsRejected`, `severalCategoriesWithoutCode`, `removingAReferencedAreaTypeFails`.
- [x] 2.3 Add public enum `CleaningSchedule` and `CleaningPerformanceType` entity and repository. Verify in `CatalogConstraintsTest`: `performanceTypeWithOnlyRequiredFields`, `performanceTypeWithoutCategoryIsRejected`, and the `@ParameterizedTest` `duplicateNameIsRejectedForEachEntityType` over area type, category and performance type.

## 3. Catalog read service

- [x] 3.1 Add `tenancy.TenantId` record (rejects values ≤ 0 in its constructor), the public records `CatalogSnapshot`, `AreaTypeView`, `CategoryView`, `PerformanceTypeView`, and `CatalogService.read(TenantId)` with ordered `join fetch` queries (D6). Verify in new `CatalogServiceTest`: `otherTenantsRecordsAreNotReturned`, `categoriesOrderedBySortOrderThenName`.

## 4. HTTP API and tenant resolution

- [x] 4.1 Add the `TenantId` argument resolver reading `X-Tenant-Id` with default 1 (D7) and `CatalogController` with `GET /api/catalog` (D8). Verify with MockMvc in new `catalog/CatalogApiTest`: `catalogWithOneRecordPerType` (asserts the exact JSON from the spec), `emptyCatalog`; and new `tenancy/TenancyApiTest`: `headerSelectsTheTenant`, `noHeaderUsesTenant1`.
- [x] 4.2 Add `api.ErrorCode` (with `TENANT_ID_INVALID`), `api.ApiException` and the single `api.ApiExceptionHandler` (D10); make `InvalidTenantIdException` an `ApiException` with params `header` and `value`, and remove the tenancy-specific handler. Verify in `TenancyApiTest`: `nonNumericHeader`, `zeroHeader` (assert `$.code` and `$.params.value`).
- [x] 4.3 Document the `X-Tenant-Id` header and its default in `README.md` under "Run locally". Verify by running the documented `curl` against the locally started backend and seeing an empty catalog JSON.

## Workflow follow-up

- Run `openspec validate add-catalog-model --strict` before archiving.
- Archive the change after review.
