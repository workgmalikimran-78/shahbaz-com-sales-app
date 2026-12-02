# Database Design

## 1. Conventions

- **Primary keys: `UUID` everywhere**, not `BIGSERIAL`. A future offline mobile client (Phase 4/6) must be able to generate a candidate row id locally, before any server round-trip — a sequence-backed `BIGSERIAL` can't be allocated offline, but a UUID can be generated client-side with negligible collision risk. The **authoritative business number** (`invoice_number`, `sale_number`, `payment_number`, `customer_code`, …) is always a *separate*, server-assigned column — the schema never treats a client-generated id as the official number (see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md)).
- **Money**: `NUMERIC(19,4)`, never `float`/`double`, matching `BigDecimal` in Java.
- **Timestamps**: `TIMESTAMPTZ`, UTC.
- **Audit columns**: every table gets `created_at`, `updated_at` (both `TIMESTAMPTZ NOT NULL DEFAULT now()`); most also get `created_by`/`updated_by` (`UUID NULL REFERENCES users(id)`), populated by Hibernate's `@CreatedBy`/`@LastModifiedBy` via `AuditingConfig`. Exceptions: `refresh_tokens` and `login_audit_logs` skip `created_by`/`updated_by` — a refresh token or a login attempt is always self-service, so "who else created it" doesn't apply; append-only ledgers (`stock_movements`, `audit_logs`) skip `updated_at`/`updated_by` since rows are never mutated in place.
- **Optimistic locking**: a `version BIGINT NOT NULL DEFAULT 0` column (mapped via JPA `@Version`) on tables with real concurrent-mutation risk: `users`, `customers`, `products`, `inventory`, `sales`, `invoices`, `payments`, `payment_allocations`, `customer_ledger`. Append-only tables (`stock_movements`, `sale_items`, `audit_logs`, etc.) don't need it — nothing updates them in place.

## 2. Tables Added Beyond the Spec's Literal List

The original spec's table list (Document A §7) didn't literally name every table the stated business rules require. Four were added, each tied to a specific, explicit requirement:

| Table | Required by |
|---|---|
| `role_permissions` | "Permissions at module + action level" (roles↔permissions many-to-many) |
| `refresh_tokens` | "JWT authentication with refresh tokens" |
| `password_reset_tokens` | "Password reset" |
| `login_audit_logs` | "Login audit logs" — a dedicated, query-optimized login-event trail, distinct in purpose from the generic entity-change `audit_logs` table |

## 3. Table Catalog (32 tables, 6 domain groups)

### Group A — Identity & Access (Phase 1: full API)
`roles`, `permissions`, `role_permissions`, `users`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `login_audit_logs`.

### Group B — Customer (schema only this phase)
`customers`, `customer_addresses`.

### Group C — Catalog & Inventory (schema only)
`product_categories`, `products`, `warehouses`, `inventory`, `stock_movements`.

### Group D — Sales & Billing (Phase 5: full API)
`sales` (+ `idempotency_key`, `client_transaction_id`, `original_created_at`), `sale_items`, `invoices`, `payments` (+ `idempotency_key`), `payment_allocations`, `customer_ledger`. `client_transaction_id`/`original_created_at` remain unused until Phase 6 (offline sync) — Phase 5 only uses `idempotency_key`.

### Group E — Returns / Credit (schema only)
`sales_returns`, `sales_return_items`, `credit_notes`.

### Group F — Messaging / Notifications / Audit / System (schema only; `outbox_events` foundational)
`notification_templates`, `notifications`, `message_delivery_logs`, `email_delivery_logs`, `print_logs`, `audit_logs`, `outbox_events`, `company_settings`.

Full column/FK/index detail lives in the Flyway migrations themselves (`backend/src/main/resources/db/migration/V1`–`V11`) — they are the source of truth; this doc stays at the architectural-decision level rather than duplicating DDL that would drift.

## 4. Flyway Migration Plan

`backend/src/main/resources/db/migration/V<n>__<description>.sql`, sequential, grouped by domain:

| File | Contents |
|---|---|
| `V1__create_identity_and_rbac_tables.sql` | Group A |
| `V2__create_customer_tables.sql` | Group B |
| `V3__create_catalog_and_inventory_tables.sql` | Group C |
| `V4__create_sales_and_billing_tables.sql` | Group D |
| `V5__create_returns_and_credit_tables.sql` | Group E |
| `V6__create_messaging_notification_audit_tables.sql` | Group F (messaging/audit) |
| `V7__create_outbox_and_company_settings_tables.sql` | Group F (outbox/settings) |
| `V8__seed_roles_and_permissions.sql` | 6 roles × 90-permission matrix (15 modules × 6 actions), role→permission grants |
| `V9__seed_superadmin_and_demo_user.sql` | 1 SUPER_ADMIN + 1 SALESMAN dev-only seed account (password `ChangeMe123!`, documented in [backend/README.md](../backend/README.md) as dev-only) |
| `V10__create_customer_code_sequence.sql` | `customer_code_seq` (Phase 2) |
| `V11__create_sales_numbering_sequences.sql` | `sale_number_seq`, `invoice_number_seq`, `payment_number_seq` (Phase 5) |
| `V12__seed_default_company_settings.sql` | One default `company_settings` row (Phase 7) — PDF/receipt headers always have something to render |
| `V13__add_to_number_to_message_delivery_logs.sql` | `message_delivery_logs.to_number` (Phase 7) — gap found wiring WhatsApp delivery logging; mirrors `email_delivery_logs.to_address` |

**Why the full schema now, even though only Group A has an API:** Document B's own phase order puts "Backend foundation, database and authentication" in Phase 1 as a single unit — establishing the whole baseline schema up front means Phase 2+ add only controllers/services, never a breaking migration. `spring.jpa.hibernate.ddl-auto=validate` enforces that the JPA entity model and the actual schema never silently drift — Hibernate refuses to start if they disagree (this caught a real mismatch during Phase 1 development: `RefreshToken` originally extended the generic `Auditable` base, which expects `created_by`/`updated_by` columns the `refresh_tokens` table doesn't have, by design per §1 above — fixed by not extending it).

## 5. Live-API vs. Schema-Only Matrix (updated after Phase 7)

| Table | Live API? |
|---|---|
| `roles`, `permissions`, `role_permissions`, `users`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `login_audit_logs` | **Yes** — Phase 1 (`AuthController`, `UserController`, `RoleController`) |
| `customers`, `customer_addresses`, `product_categories`, `products`, `warehouses`, `inventory`, `stock_movements` | **Yes** — Phase 2 (`CustomerController`, `ProductController`, `ProductCategoryController`, `WarehouseController`, `InventoryController`) |
| `sales`, `sale_items`, `invoices`, `payments`, `payment_allocations`, `customer_ledger` | **Yes** — Phase 5 (`SaleController`, `InvoiceController`, `PaymentController`, plus `GET /api/v1/customers/{id}/ledger`) |
| `outbox_events`, `company_settings`, `notifications`, `email_delivery_logs`, `message_delivery_logs`, `print_logs` | **Yes** — Phase 7, but only as the engine behind PDF/receipt generation and the WhatsApp/email dispatch pipeline (`SalesApplicationService.postSale`, `OutboxProcessingService`, `InvoiceController`'s `/pdf` and `/receipt` endpoints) — there is still no CRUD API for any of these tables directly (e.g. no settings-management endpoint, no "list my notifications" endpoint) |
| `notification_templates` | No — schema only; the outbox processor builds notification text inline rather than from a template, since only one event type (`INVOICE_POSTED`) exists so far |
| `sales_returns`, `sales_return_items`, `credit_notes` (Group E), `audit_logs` | No — schema only, no controller/service yet |

`V10__create_customer_code_sequence.sql` and `V11__create_sales_numbering_sequences.sql` add Postgres `SEQUENCE`s (`customer_code_seq`, `sale_number_seq`, `invoice_number_seq`, `payment_number_seq`) backing server-side numbering — not tables, so they don't appear in the catalog above, but they're part of the baseline schema from Phase 2/5 onward.

## 6. Concurrency Notes

- Optimistic locking (`@Version`) is the default concurrency strategy across the schema (see §1). It fits this domain well: conflicting concurrent edits to the *same* row (e.g., two admins editing the same customer) are rare, and failing one of them with an optimistic-lock exception for a client-side retry is an acceptable UX.
- **Known hot path, still unresolved**: `inventory.quantity_on_hand` decrements on every posted sale (`SalesApplicationService.postSale`) see much higher contention than a typical row-level edit, especially from multiple salesmen selling the same product concurrently. Phase 5 ships with optimistic locking only (a concurrent post on the same inventory row fails with an optimistic-lock exception rather than corrupting the count) — no retry logic, no pessimistic locking, and no concurrent-sale stress test. `SELECT ... FOR UPDATE` or a dedicated stock-reservation step remain the candidate fixes, deliberately deferred until real concurrency testing is prioritized rather than guessed at.
