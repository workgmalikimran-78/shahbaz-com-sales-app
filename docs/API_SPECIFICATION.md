# API Specification

## 1. Conventions

- **Base path**: `/api/v1`. Versioning is URI-based — a future breaking change ships as `/api/v2` alongside `/api/v1`, not a replacement.
- **Format**: JSON request/response bodies, `Content-Type: application/json`.
- **Auth**: `Authorization: Bearer <accessToken>` on every endpoint except `/api/v1/auth/**`.
- **Pagination**: list endpoints accept standard Spring `Pageable` query params (`page`, `size`, `sort`) and return a `PagedModel` (`content` + `page: {size, number, totalElements, totalPages}`).
- **Error envelope** (every non-2xx response):
  ```json
  {
    "timestamp": "2026-01-01T00:00:00Z",
    "status": 401,
    "error": "Unauthorized",
    "message": "Invalid username or password.",
    "path": "/api/v1/auth/login"
  }
  ```
- **Living source of truth**: once code exists (it does, as of this increment), `GET /v3/api-docs` (OpenAPI JSON) and `/swagger-ui.html` are authoritative for exact request/response shapes. This document is the pre-code design companion and a map of what exists vs. what's reserved for later.

## 2. Phase 1 Endpoints (implemented)

| Method | Path | Auth | Role/Permission | Purpose |
|---|---|---|---|---|
| POST | `/api/v1/auth/login` | public | — | Authenticate, returns access+refresh tokens and the user's profile summary |
| POST | `/api/v1/auth/refresh` | public* | — | Exchange a refresh token for a new access+refresh pair (rotates the old one) |
| POST | `/api/v1/auth/logout` | public* | — | Revoke a refresh token |
| POST | `/api/v1/auth/password-reset/request` | public | — | Request a password reset (always 202, never reveals whether the email exists) |
| POST | `/api/v1/auth/password-reset/confirm` | public | — | Confirm a password reset with the token + new password |
| GET | `/api/v1/users/me` | required | any authenticated user | Get the caller's own profile |
| PUT | `/api/v1/users/me` | required | any authenticated user | Update the caller's own full name/phone |
| GET | `/api/v1/users` | required | `SUPER_ADMIN` or `ADMIN` | Paginated list of all users |
| POST | `/api/v1/users/{id}/activate` | required | `SUPER_ADMIN` or `ADMIN` | Reactivate a user, reset failed-login counter |
| POST | `/api/v1/users/{id}/deactivate` | required | `SUPER_ADMIN` or `ADMIN` | Deactivate a user |
| GET | `/api/v1/roles` | required | any authenticated user | List the 6 reference roles |

\* "public" at the HTTP layer (no bearer token required to *call* the endpoint), but the request body itself carries the refresh token, which is validated against the database.

## 3. Error Model

| Exception | HTTP status |
|---|---|
| `InvalidCredentialsException` | 401 |
| `AccountDeactivatedException` | 403 |
| `InvalidRefreshTokenException` | 401 |
| `PasswordResetTokenExpiredException` | 400 |
| `WeakPasswordException` | 400 |
| `UserNotFoundException` | 404 |
| `AuthorizationDeniedException` (thrown by `@PreAuthorize`) | 403 |
| Spring Security filter-chain denial (no/invalid bearer token) | 401 |
| Spring Security filter-chain denial (valid token, wrong role, URL-pattern-based) | 403 |
| `MethodArgumentNotValidException` (Bean Validation failure) | 400 |
| Anything else | 500, with a correlation id in the message, full detail server-side logged only |

## 3b. Phase 2 Endpoints (implemented)

| Method | Path | Permission | Purpose |
|---|---|---|---|
| POST | `/api/v1/customers` | `CUSTOMER:CREATE` | Create a customer (server-generates `customerCode` via `customer_code_seq`) |
| GET | `/api/v1/customers/{id}` | `CUSTOMER:READ` | Get a customer |
| GET | `/api/v1/customers?search=` | `CUSTOMER:READ` | Paginated list, optional name search |
| PUT | `/api/v1/customers/{id}` | `CUSTOMER:UPDATE` | Update a customer |
| POST | `/api/v1/customers/{id}/activate`, `/deactivate` | `CUSTOMER:UPDATE` | Status change |
| POST | `/api/v1/customers/{id}/addresses` | `CUSTOMER:UPDATE` | Add an address |
| GET | `/api/v1/customers/{id}/addresses` | `CUSTOMER:READ` | List addresses |
| DELETE | `/api/v1/customers/{id}/addresses/{addressId}` | `CUSTOMER:UPDATE` | Remove an address |
| POST | `/api/v1/products` | `PRODUCT:CREATE` | Create a product (rejects duplicate SKU/barcode) |
| GET | `/api/v1/products/{id}` | `PRODUCT:READ` | Get a product |
| GET | `/api/v1/products/barcode/{barcode}` | `PRODUCT:READ` | Barcode-scan lookup |
| GET | `/api/v1/products?search=` | `PRODUCT:READ` | Paginated list, name/SKU search |
| PUT | `/api/v1/products/{id}` | `PRODUCT:UPDATE` | Update a product (SKU/barcode immutable) |
| POST | `/api/v1/products/{id}/discontinue`, `/reactivate` | `PRODUCT:UPDATE` | Status change |
| POST | `/api/v1/product-categories` | `PRODUCT:CREATE` | Create a category (optional parent) |
| PUT | `/api/v1/product-categories/{id}` | `PRODUCT:UPDATE` | Update a category |
| GET | `/api/v1/product-categories` | `PRODUCT:READ` | List all categories |
| POST | `/api/v1/warehouses` | `WAREHOUSE:CREATE` | Create a warehouse |
| GET | `/api/v1/warehouses`, `/{id}` | `WAREHOUSE:READ` | List / get |
| PUT | `/api/v1/warehouses/{id}` | `WAREHOUSE:UPDATE` | Update |
| POST | `/api/v1/warehouses/{id}/activate`, `/deactivate` | `WAREHOUSE:UPDATE` | Status change |
| POST | `/api/v1/inventory/adjustments` | `INVENTORY:UPDATE` | Adjust stock (creates a `StockMovement` + updates `Inventory`; rejects a negative result unless `allowNegative`) |
| GET | `/api/v1/inventory`, `/by-product/{productId}` | `INVENTORY:READ` | List inventory |
| GET | `/api/v1/inventory/movements?productId=&warehouseId=` | `INVENTORY:READ` | Stock movement history |

## 3c. Phase 5 Endpoints (implemented)

| Method | Path | Permission | Purpose |
|---|---|---|---|
| POST | `/api/v1/sales` | `SALES:CREATE` | Create a DRAFT sale (pricing/tax resolved server-side from the product catalog; `idempotencyKey` optional — a repeat returns the existing draft) |
| GET | `/api/v1/sales/{id}`, `/api/v1/sales?page=&size=` | `SALES:READ` | Get / list sales |
| POST | `/api/v1/sales/{id}/post` | `SALES:UPDATE` | Post a DRAFT sale: decrements stock, assigns `saleNumber`, generates the invoice, debits the customer ledger — atomically |
| GET | `/api/v1/invoices/{id}`, `/api/v1/invoices?customerId=&page=&size=` | `INVOICE:READ` | Get / list invoices |
| POST | `/api/v1/payments` | `PAYMENT:CREATE` | Record a payment, optionally allocated across one or more of the customer's invoices (`idempotencyKey` optional — a repeat returns the existing payment) |
| GET | `/api/v1/payments/{id}`, `/api/v1/payments?page=&size=` | `PAYMENT:READ` | Get / list payments (with their allocations) |
| GET | `/api/v1/customers/{id}/ledger?page=&size=` | `LEDGER:READ` | Paginated customer ledger, newest first |

## 3d. Phase 7 Endpoints (implemented)

| Method | Path | Permission | Purpose |
|---|---|---|---|
| GET | `/api/v1/invoices/{id}/pdf` | `INVOICE:READ` | Renders the invoice as a one-page PDF (`application/pdf`) |
| GET | `/api/v1/invoices/{id}/receipt?width=MM_58\|MM_80&printerType=ESC_POS_BT\|ESC_POS_USB\|QZ_TRAY\|BROWSER` | `INVOICE:READ` | Raw ESC/POS bytes (`application/octet-stream`) for a thermal receipt printer; the caller is responsible for actually transmitting them to a printer (not implemented here — see docs/IMPLEMENTATION_PLAN.md Phase 7). Logs a `PrintLog` row. |

Notification delivery (WhatsApp/email on invoice posting) has no public endpoint — it's driven entirely by the `outbox_events` → `OutboxProcessingService` pipeline, not a client-triggered call.

## 3e. Phase 8 Endpoints (implemented)

All gated by `REPORT:READ` unless noted. `from`/`to` are ISO dates (`yyyy-MM-dd`).

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/v1/reports/sales-summary?from=&to=` | Total/count of POSTED sales in the range |
| GET | `/api/v1/reports/sales-trend?days=` | Daily POSTED-sales totals for the trailing N days (default 30) |
| GET | `/api/v1/reports/top-products?from=&to=&limit=` | Top products by quantity sold in the range |
| GET | `/api/v1/reports/top-customers?from=&to=&limit=` | Top customers by sales value in the range |
| GET | `/api/v1/reports/receivables-aging` | Outstanding-invoice total + current/1-30/31-60/61+ day overdue buckets, as of today |
| GET | `/api/v1/reports/low-stock?limit=` | Inventory rows at or below their product's `min_stock_level` |
| GET | `/api/v1/reports/payment-collection?from=&to=` | Total payments collected (excluding REVERSED) in the range |
| GET | `/api/v1/reports/salesman-leaderboard?from=&to=&limit=` | Salesmen ranked by POSTED-sales value in the range |

### WebSocket: `/ws` (STOMP over SockJS)

Not REST — a persistent connection, authenticated by `JwtHandshakeInterceptor` rather than the normal JWT filter chain (`/ws/**` is `permitAll` in `SecurityConfig` for exactly this reason). The client passes the JWT access token as a `?token=` query param on the handshake URL, since SockJS's HTTP-based transports have no equivalent to a Bearer header. Only tokens carrying an admin-facing role (`SUPER_ADMIN`, `ADMIN`, `SALES_MANAGER`, `ACCOUNTANT`, `INVENTORY_MANAGER`) are accepted — this channel is for staff notifications, not the salesman mobile app. Subscribing to `/topic/admin-notifications` delivers a JSON `{type, title, message, occurredAt}` for each `INVOICE_POSTED`, `PAYMENT_RECEIVED`, and `LOW_STOCK` event, published only after the triggering transaction commits (`@TransactionalEventListener(phase = AFTER_COMMIT)` — see `RealtimeNotificationListener`). Verified live end-to-end from `web-app`: posting a sale via the API surfaced a notification in the browser with no page reload (see docs/WEB_APP_DESIGN.md §7).

## 4. Reserved Future Base Paths (design TBD, not implemented)

| Path | Phase |
|---|---|
| `/api/v1/sales-returns`, `/api/v1/credit-notes` | 5 (returns/credit notes specifically — not implemented; see docs/IMPLEMENTATION_PLAN.md) |
| `/api/v1/notifications` | a "list my notifications"/mark-read API for the `notifications` table itself — not built; Phase 8 only covers the live WebSocket push, not a REST history endpoint |
| `/api/v1/company-settings` | schema + seed exist (Phase 7); no management API yet |

## 5. Versioning Strategy

URI-based (`/api/v1`, future `/api/v2` coexisting). No header-based or content-negotiation versioning. A future WebSocket endpoint reserves the `/ws` path prefix, separate from the REST API's `/api/v1` prefix.
