# database

Flyway/Spring Boot requires migrations on the classpath to auto-run, so the **canonical migration location is [`backend/src/main/resources/db/migration/`](../backend/src/main/resources/db/migration/)**, not this folder.

`migrations/` here is reserved for future non-Flyway tooling (manual `psql` scripts, ERD exports, ad-hoc data fixes) — it is intentionally not a copy of the backend migrations, to avoid drift between two copies of the same SQL.

See [../docs/DATABASE_DESIGN.md](../docs/DATABASE_DESIGN.md) for the schema itself.
