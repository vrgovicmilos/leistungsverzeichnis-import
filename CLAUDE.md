# Working rules

- Work spec-driven with OpenSpec: propose a change, get it reviewed, then apply it. Project context and constraints are in `openspec/config.yaml`.
- Backend: `cd backend && ./mvnw -B verify` (needs Docker for Testcontainers). Format Java with `./mvnw spotless:apply`.
- Frontend: `cd frontend && npm run format && npm run build`.
- Never use H2; integration tests run against MySQL via Testcontainers.
- Schema changes go into a new Liquibase YAML file in `backend/src/main/resources/db/changelog/changes/`, included from `db.changelog-master.yaml`; never edit an applied changeset.
- Do not add Spring profiles, expose Swagger/OpenAPI in production, or put secrets in config files unless asked.
- Keep the `importing` package away from `catalog` repositories and entities; go through the catalog service.
