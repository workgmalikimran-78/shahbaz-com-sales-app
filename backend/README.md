# backend

Spring Boot 3 (Java 21) REST API — Phase 1: foundation, full baseline database schema (Flyway), authentication & RBAC. See [../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md) and [../docs/DATABASE_DESIGN.md](../docs/DATABASE_DESIGN.md) for design rationale.

This is deployed on Google Cloud Run — see [../docs/GCP_DEPLOYMENT.md](../docs/GCP_DEPLOYMENT.md) for the live infrastructure and how to ship a code change to it.

## JDK 21 pinning (read this first)

This machine's `java`/`mvn` on `PATH` resolve to Corretto 17 / OpenJDK 26, **not** 21. The build is configured to fail fast rather than silently compile against the wrong JDK:

- `pom.xml` sets `maven.compiler.release=21` and registers a `maven-toolchains-plugin` execution that requires a JDK 21 toolchain to be registered — without one, `./mvnw` fails at the `validate` phase with a clear error instead of compiling with the wrong JDK.
- Homebrew's `openjdk@21` is already installed on this machine (keg-only, not linked), matching the `.idea` project's configured SDK.

**One-time setup:**

```bash
mkdir -p ~/.m2
cp backend/.mvn/toolchains.xml.example ~/.m2/toolchains.xml
```

Then build/run normally:

```bash
cd backend
./mvnw clean verify
```

Running outside Docker without a toolchain configured will fail; running via Docker (`docker compose up --build` from `infrastructure/`) does not require any host JDK setup — both Dockerfile stages pin JDK 21 base images directly.

## Running locally (without Docker)

1. Start Postgres only: `docker compose -f ../infrastructure/docker-compose.yml up -d postgres`
2. `export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home && export PATH="$JAVA_HOME/bin:$PATH"`
3. `./mvnw -Dspring-boot.run.profiles=local spring-boot:run`

The `local` profile connects to `localhost:${DB_PORT:-5432}`; the `docker` profile (used inside the container) connects to the `postgres` service name. See `src/main/resources/application-local.yml` / `application-docker.yml`.

**Port 5432 already in use?** It's common for a native Postgres install (Homebrew, Postgres.app, etc.) to already be listening on `127.0.0.1:5432`, which can silently intercept connections meant for the Docker container (confirmed on this machine — the symptom is `FATAL: role "sales_app" does not exist`, because you're actually talking to the wrong Postgres). Fix: set `POSTGRES_HOST_PORT` in `infrastructure/.env` to a free port (e.g. `5434`) and `export DB_PORT=5434` before running the backend locally — the container's own internal port stays 5432 regardless, so `docker`-profile (service-to-service) traffic is unaffected either way.

**Docker image build hitting "Premature end of Content-Length delimited message body" from Maven Central?** This is a transient network issue inside the container's egress path (observed repeatedly on one Rancher Desktop setup, each retry failing on a different artifact) — not a code problem. The `Dockerfile` already mitigates it: dependencies resolve in a separate, BuildKit-cached layer (`RUN --mount=type=cache,target=/root/.m2`) so a retry resumes rather than re-downloading everything, and `-Dmaven.test.skip=true` keeps heavy test-only dependencies (Testcontainers et al.) out of the production image build entirely. If it still fails, just retry `docker compose build backend` — each attempt gets further with the cache warm.

## Running tests

```bash
./mvnw test
```

Integration tests use Testcontainers (a real Postgres in Docker) — Docker must be running.

**If Docker is Rancher Desktop (or anything other than Docker Desktop at `/var/run/docker.sock`):** Testcontainers' auto-detection doesn't find a non-default socket and may also negotiate too low a Docker API version against a newer engine. Point it explicitly at the real socket and pin the API version:

```bash
DOCKER_HOST=unix:///path/to/your/docker.sock ./mvnw test -DargLine="-Dapi.version=1.41"
```

(find your socket with `docker context inspect | grep -i host`). If Ryuk — Testcontainers' cleanup sidecar — fails to start because it can't bind-mount that socket path, add `TESTCONTAINERS_RYUK_DISABLED=true` (containers then aren't auto-reaped between runs; harmless for local dev, just `docker ps -a` and remove stale ones occasionally).

**Known flakiness on a heavily-loaded Docker host:** each integration test class (`AuthControllerIntegrationTest`, `UserControllerIntegrationTest`, `RbacEnforcementIntegrationTest`) passes in a few seconds when run alone. If many *other* unrelated containers are already running on the same Docker VM, running the full suite in one `mvn test` can intermittently hit a 30s HikariCP timeout with `Connection ... refused` against the Postgres testcontainer — a host networking/resource-contention artifact, not an application bug (confirmed: every test passes, and passes fast, in isolation). If you see this, either close other Docker workloads first, or run classes individually: `./mvnw test -Dtest=AuthControllerIntegrationTest`.

## Seeded dev accounts (local/dev only — see `V9__seed_superadmin_and_demo_user.sql`)

| username | role | password |
|---|---|---|
| `superadmin` | SUPER_ADMIN | `ChangeMe123!` |
| `demo.salesman` | SALESMAN | `ChangeMe123!` |

These are **dev-only convenience seeds**, not real credentials. Rotate or remove them before any non-local environment; never reuse this password anywhere.

## Business seed data (`V14__seed_zeeshan_industry_data.sql`)

Seeds the app with Zeeshan Industry's actual business data instead of synthetic fixtures: `company_settings` (name, address, PKR currency), two warehouses (`WH-FACTORY` default, `WH-HEADOFFICE`), three product categories with a 17-product catalog (Industrial Chemicals, Thinners, Paints & Coatings — including the Tavito line) with opening stock at the factory, and 5 sample customers assigned to `demo.salesman`. **Pricing is illustrative placeholder data** (PKR/liter), not a real price list — adjust via the product management UI once real figures are available. Tax rate uses Pakistan's standard 18% GST as a default assumption.

## API docs

Once running: `http://localhost:8080/swagger-ui.html` (Swagger UI) / `http://localhost:8080/v3/api-docs` (OpenAPI JSON).

## Notifications (Phase 7): email, WhatsApp, PDF, receipts

Posting a sale writes an `outbox_events` row (see `SalesApplicationService.postSale`); a separate scheduled job (`OutboxProcessingService`, every `OUTBOX_PROCESSING_FIXED_DELAY_MS` ms, default 10s) drains it and attempts delivery over whichever channels the customer has contact info for. Nothing about the sale-posting transaction itself depends on these succeeding.

Both channels carry the **actual invoice PDF as a real attachment**, not just a text mention — `OutboxProcessingService` renders it once via `InvoicePdfGenerator` and passes a `FileAttachment` into both senders (best-effort: a PDF-generation failure degrades to a plain-text send rather than failing the event). `SmtpEmailSender` attaches it as real multipart MIME; `WhatsAppBusinessApiSender` implements Meta's two-step media flow (upload to `/media`, then send a `document`-type message referencing the returned id).

| Env var | Purpose | Default |
|---|---|---|
| `MAIL_HOST` / `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` | SMTP relay credentials (any provider - SES, SendGrid SMTP, etc.) | unset (email sends fail fast with a clear "not configured" message, no exception) |
| `MAIL_FROM_ADDRESS` | From address on outgoing invoice emails | `invoices@shahbazcom.example` |
| `WHATSAPP_PHONE_NUMBER_ID` / `WHATSAPP_ACCESS_TOKEN` | Official WhatsApp Business Cloud API (Meta Graph API) credentials | unset (same fail-fast behavior) |
| `WHATSAPP_API_BASE_URL` | Graph API base URL, only needs overriding for a pinned API version | `https://graph.facebook.com/v20.0` |
| `OUTBOX_PROCESSING_ENABLED` | Set `false` to disable the scheduled dispatcher entirely (integration tests do this) | `true` |

**No real provider credentials exist in this environment.** What's actually verified:
- `SmtpEmailSenderTest` sends a real email over SMTP to an embedded **GreenMail** test server and asserts it was received intact, including a real PDF attachment parsed back out of the MIME multipart body - this proves the `JavaMailSender`/`MimeMessageHelper` wiring genuinely works, not just that a mock was called. Point `MAIL_HOST` at a real provider's SMTP relay and it works unchanged.
- `WhatsAppBusinessApiSenderTest` asserts the exact HTTP requests (URL, bearer header, JSON body for the text path; URL/method/multipart-content-type for the media upload plus the follow-up document-message JSON body for the attachment path) built against Meta's documented Cloud API contract, using a stubbed HTTP server (`MockRestServiceServer`) - it has **not** been tested against the real Meta endpoint, which needs a verified Meta Business account and a registered phone number.
- `InvoicePdfGeneratorTest` / `EscPosReceiptFormatterTest` fully exercise PDF and ESC/POS receipt generation - these have no external dependency at all. `GET /api/v1/invoices/{id}/pdf` and `/receipt` are also covered end-to-end by `InvoiceDocumentsIntegrationTest` against a real Postgres.
- The ESC/POS bytes are formatting logic only - actually sending them to a physical printer over Bluetooth/USB/QZ Tray is a client-side transport concern that has not been implemented or tested against real hardware.

See [../docs/IMPLEMENTATION_PLAN.md](../docs/IMPLEMENTATION_PLAN.md) Phase 7 for the full breakdown.

## Real-time notifications and reports (Phase 8)

`/ws` is a STOMP-over-SockJS endpoint for admin-facing live notifications (new invoice, payment received, low stock) — see `WebSocketConfig`/`JwtHandshakeInterceptor`/`RealtimeNotificationListener` and [../docs/API_SPECIFICATION.md](../docs/API_SPECIFICATION.md) §3e. `/api/v1/reports/*` exposes 8 real KPI/report endpoints over Group D data (`ReportingApplicationService`, JdbcTemplate-based).

Two bugs only surfaced when this was verified live against the actual dockerized backend + a real browser, not by any automated test:
- **CORS**: `SecurityConfig`'s CORS config needed `allowCredentials(true)` — SockJS's XHR-polling fallback (used to probe `/ws/info` before a WebSocket upgrade) sends credentialed cross-origin requests by default, even though this app's real auth is the `?token=` query param, not a cookie.
- **`/actuator/health` reporting `DOWN`**: adding `spring-boot-starter-mail` (Phase 7) auto-registers a `MailHealthIndicator` that attempts a live SMTP connection and fails the whole health check whenever `MAIL_HOST` is unset. Fixed via `management.health.mail.enabled=false` — whether an optional notification channel is configured must never affect whether the app itself reports healthy. Regression-guarded by `AuthControllerIntegrationTest#actuatorHealthReportsUpEvenWithoutMailOrWhatsappConfigured`.

If you rebuild the Docker image after pulling backend changes, remember containers don't pick up new code on their own: `docker compose -f ../infrastructure/docker-compose.yml up -d --build backend`.

## Company settings API

`GET`/`PUT /api/v1/settings` (`SETTINGS:READ`/`SETTINGS:UPDATE` — already granted to SUPER_ADMIN/ADMIN by the Phase 1 permission seed, no migration needed) reads/updates the single `company_settings` row that backs invoice PDF/receipt headers (`CompanySettingsApplicationService`, single-row-only: `update` always mutates the existing seeded row rather than creating a new one). Exposed on the web app as a Settings page restricted to SUPER_ADMIN/ADMIN.
