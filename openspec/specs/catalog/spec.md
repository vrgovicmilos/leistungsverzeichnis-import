# catalog Specification

## Purpose

Stores each tenant's Leistungsverzeichnis — cleaning area types, cleaning categories and cleaning performance types — with the fixed fields and integrity rules, and lets the current tenant read its whole catalog.

## Requirements

### Requirement: Catalog data is scoped to a tenant
Every cleaning area type, cleaning category and cleaning performance type SHALL belong to exactly one tenant. Uniqueness rules apply within a tenant only, and reading the catalog SHALL return only the records of the tenant the request acts for.

#### Scenario: Same name in two tenants
- **GIVEN** tenant 1 has a cleaning area type "Büro"
- **WHEN** a cleaning area type "Büro" is stored for tenant 2
- **THEN** it is stored and both tenants each have one area type "Büro"

#### Scenario: Other tenants' records are not returned
- **GIVEN** tenant 1 has an area type "Büro" and tenant 2 has an area type "Sanitär"
- **WHEN** the catalog is read for tenant 2
- **THEN** the result contains "Sanitär" and does not contain "Büro"

### Requirement: Every record has a name unique per entity type and tenant
Cleaning area types, cleaning categories and cleaning performance types SHALL each have a required name of 1 to 255 characters; a cleaning area type has no other domain fields. Within one tenant, no two records of the same entity type SHALL have the same name. Names SHALL be compared ignoring letter case but not accents, so "Büro" and "büro" are the same name and "Büro" and "Buro" are different names.

#### Scenario: Duplicate name is rejected for each entity type
- **GIVEN** tenant 1 has a record named "Büro" of one entity type (area type, category or performance type)
- **WHEN** another record of the same entity type named "büro" is stored for tenant 1
- **THEN** storing fails and tenant 1 still has one record of that type named "Büro"

#### Scenario: Names differing only by accent are distinct
- **GIVEN** tenant 1 has a cleaning area type "Büro"
- **WHEN** a cleaning area type "Buro" is stored for tenant 1
- **THEN** it is stored

### Requirement: Cleaning category fields
A cleaning category SHALL have a required name (1 to 255 characters), an optional code (1 to 50 characters), an optional integer sort order, and a required reference to one cleaning area type of the same tenant.

#### Scenario: Category with only required fields
- **GIVEN** tenant 1 has a cleaning area type "Büro"
- **WHEN** a cleaning category "Bodenflächen reinigen" referencing "Büro" is stored without code and sort order
- **THEN** it is stored with empty code and empty sort order

#### Scenario: Category without area type is rejected
- **WHEN** a cleaning category without a cleaning area type is stored
- **THEN** storing fails

#### Scenario: Category referencing another tenant's area type is rejected
- **GIVEN** tenant 2 has a cleaning area type "Büro" and tenant 1 has none
- **WHEN** a cleaning category for tenant 1 referencing tenant 2's "Büro" is stored
- **THEN** storing fails

### Requirement: Category codes are unique per tenant
Within one tenant, no two cleaning categories SHALL have the same code, compared ignoring letter case. Any number of categories MAY have no code.

#### Scenario: Duplicate code is rejected
- **GIVEN** tenant 1 has a cleaning category with code "BODEN"
- **WHEN** another cleaning category with code "boden" is stored for tenant 1
- **THEN** storing fails

#### Scenario: Several categories without code
- **GIVEN** tenant 1 has a cleaning category without code
- **WHEN** another cleaning category without code is stored for tenant 1
- **THEN** it is stored

### Requirement: Cleaning performance type fields
A cleaning performance type SHALL have a required name (1 to 255 characters), a required reference to one cleaning category of the same tenant, an optional cleaning schedule, an optional active flag and an optional estimated duration in whole minutes.

#### Scenario: Performance type with only required fields
- **GIVEN** tenant 1 has a cleaning category "Bodenflächen reinigen"
- **WHEN** a cleaning performance type "Abfall leeren" referencing it is stored without schedule, active flag and duration
- **THEN** it is stored with all three optional fields empty

#### Scenario: Performance type without category is rejected
- **WHEN** a cleaning performance type without a cleaning category is stored
- **THEN** storing fails

### Requirement: Cleaning schedule values
The cleaning schedule of a performance type SHALL be empty or one of DAILY, WEEKLY, BIWEEKLY, MONTHLY.

#### Scenario: Unknown schedule is rejected
- **WHEN** a performance type with schedule "YEARLY" is written to the catalog storage
- **THEN** storing fails

### Requirement: Estimated duration is positive
The estimated duration of a performance type SHALL be empty or an integer greater than 0.

#### Scenario: Zero duration is rejected
- **WHEN** a performance type with estimated duration 0 is stored
- **THEN** storing fails

### Requirement: Referenced records cannot be removed
A cleaning area type that is referenced by a category, and a cleaning category that is referenced by a performance type, SHALL NOT be removable; removing it fails and leaves the catalog unchanged.

#### Scenario: Removing a referenced area type fails
- **GIVEN** tenant 1 has an area type "Büro" and a category referencing it
- **WHEN** the area type "Büro" is removed
- **THEN** removing fails and both records still exist

### Requirement: Read the current tenant's catalog
`GET /api/catalog` SHALL return status 200 and a JSON object with the lists `areaTypes`, `categories` and `performanceTypes` of the current tenant. Each record carries its fields; references are given by the referenced record's name. Empty optional fields are `null`.

#### Scenario: Catalog with one record per type
- **GIVEN** tenant 1 has area type "Büro", category "Bodenflächen reinigen" with code "BODEN", sort order 10 and area type "Büro", and performance type "Abfall leeren" in that category with schedule DAILY, active true and duration 5
- **WHEN** `GET /api/catalog` is requested for tenant 1
- **THEN** the response is 200 with `areaTypes` `[{"name":"Büro"}]`, `categories` `[{"name":"Bodenflächen reinigen","code":"BODEN","sortOrder":10,"cleaningAreaType":"Büro"}]` and `performanceTypes` `[{"name":"Abfall leeren","cleaningCategory":"Bodenflächen reinigen","cleaningSchedule":"DAILY","active":true,"estimatedDurationMinutes":5}]`

#### Scenario: Empty catalog
- **GIVEN** tenant 3 has no catalog records
- **WHEN** `GET /api/catalog` is requested for tenant 3
- **THEN** the response is 200 with three empty lists

### Requirement: Catalog read order is stable
The catalog lists SHALL be ordered so the same catalog always reads the same way: area types and performance types by name; categories by sort order ascending with empty sort order last, then by name.

#### Scenario: Categories ordered by sort order then name
- **GIVEN** tenant 1 has categories "C" with sort order 1, "A" without sort order, "B" with sort order 2 and "D" with sort order 1
- **WHEN** the catalog is read for tenant 1
- **THEN** the categories are returned in the order "C", "D", "B", "A"
