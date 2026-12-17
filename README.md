# Leistungsverzeichnis Import

Import tool for cleaning service catalogs (Leistungsverzeichnis): upload an Excel file, review the validation result and the changes, then import.

## Run locally

Prerequisites: Java 21, Node.js 22+, Docker.

```bash
docker compose up -d --wait mysql
(cd backend && ./mvnw spring-boot:run)
(cd frontend && npm ci && npm run dev)
```

Open http://localhost:5173. The backend runs on port 8080.

Every API request acts for one tenant, taken from the `X-Tenant-Id` header (a positive whole number). Without the header the backend uses tenant 1; there is no authentication. To list a tenant's catalog:

```bash
curl -H 'X-Tenant-Id: 1' http://localhost:8080/api/catalog
```

## Tests

```bash
(cd backend && ./mvnw -B verify)   # unit and integration tests, MySQL via Testcontainers
(cd frontend && npm run format:check && npm run build)
```

## Decisions & non-goals

- **No authentication.** The `X-Tenant-Id` header stands in for the authenticated context and is trusted. In production the tenant would come from the user's token (or an API key per economic unit), with a membership check on every request. `TenantIdArgumentResolver` is the only place that would change.

## How this was built

Spec-driven with [OpenSpec](https://github.com/Fission-AI/OpenSpec): the specs are in `openspec/specs/`, and each completed change (proposal, design, tasks) is in `openspec/changes/archive/`.
