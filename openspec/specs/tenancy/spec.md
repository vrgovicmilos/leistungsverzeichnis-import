# tenancy Specification

## Purpose

Determines on the server which tenant (a customer's economic unit) an API request acts for, so that all catalog reads and writes are scoped to that tenant.

## Requirements

### Requirement: Tenant from request header
The backend SHALL take the tenant of an API request from the `X-Tenant-Id` header when it contains a positive whole number. Data sent in the request body or in an uploaded file SHALL NOT determine the tenant.

#### Scenario: Header selects the tenant
- **GIVEN** tenant 1 has an area type "Büro" and tenant 2 has an area type "Sanitär"
- **WHEN** `GET /api/catalog` is requested with header `X-Tenant-Id: 2`
- **THEN** the response contains "Sanitär" and not "Büro"

### Requirement: Default tenant
When a request has no `X-Tenant-Id` header, the backend SHALL act for tenant 1. This default exists for the demo; there is no authentication.

#### Scenario: No header uses tenant 1
- **GIVEN** tenant 1 has an area type "Büro" and tenant 2 has an area type "Sanitär"
- **WHEN** `GET /api/catalog` is requested without an `X-Tenant-Id` header
- **THEN** the response contains "Büro" and not "Sanitär"

### Requirement: Invalid tenant header is rejected
When the `X-Tenant-Id` header is present but empty, not a whole number, or not greater than 0, the backend SHALL reject the request with status 400 and a problem detail with code `TENANT_ID_INVALID` and params `{"header": "X-Tenant-Id", "value": <received value>}`, and SHALL NOT read or change any catalog data. Title and detail are English and meant for developers, not users.

#### Scenario: Non-numeric header
- **WHEN** `GET /api/catalog` is requested with header `X-Tenant-Id: abc`
- **THEN** the response is 400 with `code` `TENANT_ID_INVALID` and `params.value` `"abc"`

#### Scenario: Zero header
- **WHEN** `GET /api/catalog` is requested with header `X-Tenant-Id: 0`
- **THEN** the response is 400 with `code` `TENANT_ID_INVALID` and `params.value` `"0"`

