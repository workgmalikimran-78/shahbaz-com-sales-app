# shahbaz-com-sales-app

Enterprise Sales Management & Invoicing System — a shared Spring Boot/PostgreSQL backend consumed by two independent frontends: a React/MUI **web admin app** (management-focused) and a React Native/Expo **mobile salesman app** (fully offline-capable sales entry, invoicing, and payment collection with background sync).

This repo is being built incrementally. Current status: backend Phases 1-2 (foundation, auth, customer/product/inventory APIs) and web-app Phase 3 (admin UI) are implemented and tested; see [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) for the full 9-phase roadmap and what's done vs. deferred.

## Repo layout

- `backend/` — Spring Boot 3 (Java 21) REST API, PostgreSQL via Flyway migrations. See [backend/README.md](backend/README.md) to run it.
- `web-app/` — React/TypeScript admin web app (Phase 3: auth, customers, products, categories, warehouses, inventory, users, roles). See [web-app/README.md](web-app/README.md).
- `mobile-app/` — React Native/Expo salesman app. Scaffolded only; real implementation starts in Phase 4.
- `database/` — see [database/README.md](database/README.md) for where migrations actually live.
- `infrastructure/` — Docker Compose for local development.
- `docs/` — architecture, database design, API spec, and per-platform design docs:
  - [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
  - [docs/DATABASE_DESIGN.md](docs/DATABASE_DESIGN.md)
  - [docs/API_SPECIFICATION.md](docs/API_SPECIFICATION.md)
  - [docs/MOBILE_APP_DESIGN.md](docs/MOBILE_APP_DESIGN.md)
  - [docs/WEB_APP_DESIGN.md](docs/WEB_APP_DESIGN.md)
  - [docs/OFFLINE_SYNC_DESIGN.md](docs/OFFLINE_SYNC_DESIGN.md)
  - [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md)

## Quick start

```bash
cp infrastructure/.env.example infrastructure/.env   # fill in real values; change POSTGRES_HOST_PORT if 5432 is already taken on your machine
docker compose -f infrastructure/docker-compose.yml up --build
```

Then, in a second terminal, run the web app:

```bash
cd web-app
cp .env.example .env.local
npm install
npm run dev
```

Open `http://localhost:5173` and sign in with `superadmin` / `ChangeMe123!` (seeded dev account — see [backend/README.md](backend/README.md)).

See [backend/README.md](backend/README.md) for JDK pinning, running the backend outside Docker, and a known Testcontainers/host-networking caveat.
