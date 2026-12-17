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

## Tests

```bash
(cd backend && ./mvnw -B verify)   # unit and integration tests, MySQL via Testcontainers
(cd frontend && npm run format:check && npm run build)
```

## How this was built

Spec-driven with [OpenSpec](https://github.com/Fission-AI/OpenSpec): the specs are in `openspec/specs/`, and each completed change (proposal, design, tasks) is in `openspec/changes/archive/`.
