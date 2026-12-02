# Architecture

## 1. Purpose & Scope

This document describes the architecture of the Sales Management & Invoicing System as of **Increment 1**: repo scaffold, design docs, and backend Phase 1 (foundation, database, authentication/RBAC). It also records the decisions made now specifically so later increments (customer/product APIs, sales/invoicing/payments, the two real frontends, printing, WhatsApp/email, dashboards, offline sync, CI/CD, cloud deployment) aren't architecturally boxed out.

## 2. System Context

```
          ┌───────────────┐        ┌──────────────────┐
          │   web-app      │        │   mobile-app       │
          │ (React, MUI)   │        │ (React Native,     │
          │ management-    │        │  Expo, offline-    │
          │ focused)       │        │  first salesman)    │
          └───────┬────────┘        └─────────┬──────────┘
                  │        REST (JWT)           │
                  └─────────────┬────────────────┘
                                 │
                         ┌───────▼────────┐
                         │    backend      │
                         │ Spring Boot 3   │
                         │ (Java 21)       │
                         └───────┬────────┘
                                 │
                         ┌───────▼────────┐
                         │   PostgreSQL    │
                         │ (single, shared)│
                         └─────────────────┘
```

One shared backend, one centralized database, two independent frontends. **Platform split principle** (binding for all future phases): mobile owns the complete salesman transactional workflow (customer/product lookup, cart, sales entry, invoice creation, payment collection) and must work fully offline with background sync; web is management-focused (master data, configuration, dashboards, reporting) and never duplicates that entry flow. See [MOBILE_APP_DESIGN.md](MOBILE_APP_DESIGN.md), [WEB_APP_DESIGN.md](WEB_APP_DESIGN.md), [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md).

## 3. Repo Layout

The repo root **is** the project's top-level folder (no nested `sales-management-system/` directory) — the git repo and the pre-existing `.idea` project already model this directory as the root, and nesting would create a redundant second root with no benefit.

```
shahbaz-com-sales-app/
├── backend/            Spring Boot API (this increment: real code)
├── mobile-app/         React Native/Expo (scaffold only - Phase 4)
├── web-app/            React/MUI (scaffold only - Phase 3)
├── database/           README pointing at the canonical migration location
├── infrastructure/     docker-compose.yml (backend + postgres, local dev)
└── docs/               this file and its siblings
```

## 4. Backend Layering (strict)

```
presentation   → REST controllers, request/response DTOs, exception handling, auth endpoints
     ↓ (depends on)
application    → application services, use-cases, transaction orchestration
     ↓ (depends on)
domain         → entities, domain services, business rules, repository interfaces (ports)
     ↑ (implemented by)
infrastructure → JPA repository implementations, security, external integrations, config
```

Rules, enforced by package structure and code review, not just convention:
- No business logic in controllers — a controller calls exactly one application service method and maps the result to a DTO.
- No direct database access from controllers — only `infrastructure.persistence.jpa.*` touches Spring Data JPA; everything else depends on the `domain.repository.*` interfaces (Dependency Inversion).
- Domain entities are never returned from a controller — `presentation.dto.*` + `presentation.mapper.*` translate domain objects to API shapes.

Current package map (`com.shahbazcom.sales.*`):

| Package | Contents (Phase 1) |
|---|---|
| `presentation.controller` | `AuthController`, `UserController`, `RoleController` |
| `presentation.dto.{auth,user,role}` | Request/response records |
| `presentation.exception` | `GlobalExceptionHandler`, `ApiErrorResponse` |
| `presentation.mapper` | `UserDtoMapper`, `RoleDtoMapper` (plain static mappers) |
| `application.service` | `AuthApplicationService`, `TokenRefreshApplicationService`, `PasswordResetApplicationService`, `UserProfileApplicationService`, `RoleApplicationService`, `TokenIssuer` |
| `application.exception` | `InvalidCredentialsException`, `AccountDeactivatedException`, `InvalidRefreshTokenException`, `PasswordResetTokenExpiredException`, `WeakPasswordException`, `UserNotFoundException` |
| `domain.model` | `User`, `Role`, `Permission`, `RefreshToken`, `PasswordResetToken`, `LoginAuditLog`, `Auditable` |
| `domain.model.enums` | `UserStatus`, `LoginEventType` |
| `domain.service` | `PasswordPolicy`, `AccountLockoutPolicy` |
| `domain.repository` | `UserRepository`, `RoleRepository`, `RefreshTokenRepository`, `PasswordResetTokenRepository`, `LoginAuditLogRepository` (interfaces/ports) |
| `infrastructure.persistence.jpa` | Spring Data JPA interfaces implementing the domain ports |
| `infrastructure.security` | `SecurityConfig`, `JwtTokenProvider`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `UserPrincipal`, `JwtAuthenticationEntryPoint`, `RestAccessDeniedHandler` |
| `infrastructure.config` | `OpenApiConfig`, `AuditingConfig` |

## 5. Technology Stack

| Layer | Choice | Version (pinned) |
|---|---|---|
| Language/runtime | Java | 21 |
| Framework | Spring Boot | 3.3.5 |
| Security | Spring Security | (via Boot BOM, 6.3.x) |
| Persistence | Spring Data JPA / Hibernate | (via Boot BOM) |
| Database | PostgreSQL | 16 |
| Migrations | Flyway | (via Boot BOM, `flyway-database-postgresql`) |
| JWT | `io.jsonwebtoken:jjwt` | 0.12.6 |
| API docs | springdoc-openapi | 2.6.0 |
| Boilerplate | Lombok | (via Boot BOM) |
| Build | Maven (wrapper committed) | 3.9.9 |
| Container runtime | Docker / Docker Compose | local dev only this increment |
| Test | JUnit 5, Mockito, AssertJ, Testcontainers | (via Boot BOM / 1.20.4) |

## 6. Cross-Cutting Concerns

- **AuthN/AuthZ**: stateless JWT (access token, short-lived) + opaque, hashed, rotating refresh tokens (see §8). RBAC via `@PreAuthorize`, backed by role codes (`ROLE_<code>`) and permission codes (`<MODULE>:<ACTION>`) both embedded as Spring Security authorities.
- **Exception handling**: a single `@RestControllerAdvice` (`GlobalExceptionHandler`) maps every domain/application exception to the standard error envelope (see [API_SPECIFICATION.md](API_SPECIFICATION.md)); 401/403 raised by the security filter chain itself are formatted identically by `JwtAuthenticationEntryPoint`/`RestAccessDeniedHandler`. Note: Spring Security 6's method-level `@PreAuthorize` throws `AuthorizationDeniedException` from *inside* the controller call stack, which Spring MVC's own exception resolution sees before the security filter chain does — `GlobalExceptionHandler` handles it directly for that reason.
- **Validation**: Bean Validation (`jakarta.validation`) on every request DTO.
- **API versioning**: URI-based, `/api/v1/...` now; a future `/api/v2` would coexist, not replace.
- **CORS**: permissive (`*`) for local development; must be tightened to real origins before any non-local deployment.

## 7. Data-Consistency Approach (designed now, mostly unused until later phases)

- **Transactional Outbox**: `outbox_events` exists from Phase 1's migrations, empty, with no producer/consumer yet. Rationale: the critical sales/invoice/payment transaction (Phase 5) must never call WhatsApp/email/notifications while holding an open DB transaction; instead it writes an outbox row in the same transaction as the business data, and a separate poller (Phase 7) delivers it with retries, guaranteeing at-least-once delivery without coupling DB commit to a flaky external call.
- **Idempotency**: `sales.idempotency_key` and `payments.idempotency_key` (unique, nullable) exist now so Phase 5/6 can accept a client-submitted idempotency key without a breaking migration — required for the offline mobile sync design (a retried submission must never create a duplicate sale or payment).
- **Optimistic locking**: a `version` column (`@Version`) is present on every table with real concurrent-mutation risk (`users`, `customers`, `products`, `inventory`, `sales`, `invoices`, `payments`, `payment_allocations`, `customer_ledger`) per [DATABASE_DESIGN.md](DATABASE_DESIGN.md).

## 8. Authentication Design Notes

- **JWT library**: `jjwt`, not Spring Security's OAuth2 Resource Server support — this backend *issues* tokens and needs custom refresh-token rotation/revocation, which is the opposite trust model from "validate tokens issued by an external authorization server."
- **Refresh token rotation**: every `/auth/refresh` call revokes the presented token and issues a new one, linking `replaced_by_token_id`. Reuse of an already-revoked token is rejected outright (treated as a possible compromise signal).
- **Per-request re-authorization**: `CustomUserDetailsService` reloads the user (and current roles/permissions, fetched eagerly) from the database on *every* request rather than trusting only what was embedded in the JWT at issuance. Deliberate Phase 1 trade-off: a small per-request DB read, in exchange for role changes and account deactivation taking effect immediately instead of only after token expiry. Revisit with JWT-embedded claims + a cache if this becomes a latency concern at scale.

## 9. Local Dev Environment

- **JDK 21 pin**: this machine's `java`/`mvn` on `PATH` resolve to Corretto 17 / OpenJDK 26, not 21. `pom.xml` enforces `maven.compiler.release=21` plus a `maven-toolchains-plugin` execution that fails the build fast if no JDK 21 toolchain is registered (`~/.m2/toolchains.xml`, templated at `backend/.mvn/toolchains.xml.example`), rather than silently compiling with the wrong JDK. The Docker build path needs none of this — both Dockerfile stages pin JDK 21 base images directly.
- **Docker topology**: `infrastructure/docker-compose.yml` runs `postgres` (image `postgres:16`) + `backend` (built from `backend/Dockerfile`). No `web-app`/`mobile-app` service yet (see §3).
- **Testcontainers on non-standard Docker sockets** (e.g. Rancher Desktop): documented in [backend/README.md](../backend/README.md) — needs `DOCKER_HOST` pointed at the real socket and an explicit `api.version` system property.

## 10. Deferred, and Why

| Deferred to | What | Why not now |
|---|---|---|
| Phase 2 | Customer/Product/Inventory/Warehouse CRUD APIs | Schema exists; APIs are the next increment's whole scope |
| Phase 3 | Real web-app code | Needs Phase 2's APIs to call |
| Phase 4 | Real mobile-app code | Needs Phase 2's APIs; offline design depends on Phase 1's idempotency columns |
| Phase 5 | Sales/Invoice/Payment/Ledger/Returns business logic | The core financial workflow — deserves its own focused increment, not bolted onto foundation work |
| Phase 6 | Offline-first mobile sync | Depends on Phase 4 (mobile app exists) and Phase 5 (sales/payment APIs exist) |
| Phase 7 | PDF/WhatsApp/email/printer integrations | Depends on Phase 5 (invoices/payments exist to attach to) |
| Phase 8 | WebSocket real-time notifications, dashboards/reports | Depends on there being real transactions to report on |
| Phase 9 | CI/CD pipeline, cloud/managed Postgres deployment | Explicit user decision: local Docker Compose only for this increment |

See [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) for the full phase breakdown and exit criteria.
