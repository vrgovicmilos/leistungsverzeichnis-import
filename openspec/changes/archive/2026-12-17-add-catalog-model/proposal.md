# Proposal

## Why

Reading, validating, previewing and committing a workbook all need a place to store a tenant's Leistungsverzeichnis and a service to read it. Nothing exists yet: the Liquibase changelog is empty and the backend has no domain code.

## What Changes

- Add the three catalog tables `cleaning_area_type`, `cleaning_category` and `cleaning_performance_type` in one new Liquibase changelog, with exactly the fields of the fixed data model plus `tenant_id`.
- Enforce in the database: required fields, uniqueness per tenant (names per table, category codes), references within the same tenant, allowed `cleaning_schedule` values and `estimated_duration_minutes > 0`.
- Add the `catalog` backend package: JPA entities and repositories kept package-private, and a public `CatalogService` that returns a tenant's whole catalog as immutable records, with references expressed by name.
- Resolve the tenant on the server from the `X-Tenant-Id` request header, defaulting to tenant 1, never from the file; an invalid header returns a coded error.
- Add a read-only endpoint `GET /api/catalog` that lists the current tenant's catalog, which the task requires for showing the imported data.

## Capabilities

### New Capabilities

- `catalog`: how a tenant's catalog is stored and read: the three entities, their fields, uniqueness and reference rules, and the read API.
- `tenancy`: how the backend determines which tenant a request acts for.

### Modified Capabilities

None.

## Out of scope

- **Writing the catalog**: only the commit step needs it, with its own transaction and stale-preview rules; it comes with the preview-and-commit change.
- **The `catalog_state` version table** for locking and stale-preview detection: technical, not a domain entity; also part of the preview-and-commit change.
- **A Tenant table or entity**: the data model is fixed to three entities; a `tenant_id` column is enough.
- **Authentication and tenant authorization**: deliberate non-goal for the time box; the header is trusted.
- **Extra fields** (audit, soft delete, history): not in the fixed model.
- **Frontend changes**: nothing to show until the import flow exists.
- **Exhaustive constraint tests** (every schedule value, negative numbers, each rule for every entity type): one representative test per rule fits the time box; each rule is one database constraint, so its other cases run through the same check.

## Impact

- New: `backend/src/main/resources/db/changelog/changes/001-create-catalog.yaml`, included from `db.changelog-master.yaml`.
- New packages `catalog`, `tenancy` and `api` (shared error format) under `dev.vrgovic.lv`.
- New HTTP endpoint `GET /api/catalog`; new request header `X-Tenant-Id`.
- No new dependencies.
