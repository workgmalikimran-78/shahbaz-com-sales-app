# Web App Design

**Status**: Phase 3 implemented the auth/dashboard/customer/product/category/warehouse/inventory/user/role modules against real Phase 1/2 APIs. Phase 8 added real KPI/report data to the Dashboard and a live notification bell over WebSocket — see [web-app/README.md](../web-app/README.md) for how to run it. Sales/invoice/payment entry remain intentionally unbuilt here by design (§1) — that's `mobile-app/`'s job.

## 1. Platform Role (binding principle, not just a suggestion)

The web app is **management-focused only**: master-data management (customers, products, warehouses, users, roles), configuration, dashboards, and reporting. It explicitly **does not implement a parallel sales-entry or payment-collection flow** — that workflow belongs entirely to `mobile-app/` (see [MOBILE_APP_DESIGN.md](MOBILE_APP_DESIGN.md), [ARCHITECTURE.md](ARCHITECTURE.md) §2). Any sales/payment data the web app shows is a **view and manage** surface over transactions the mobile app (or backend) originated — never a second entry path for the same transaction type.

## 2. Module Boundaries (17 modules, per the original spec)

| # | Module | Entry role |
|---|---|---|
| 1 | Admin Authentication | own entry (login) |
| 2 | Admin Dashboard | ✅ view only (real KPIs since Phase 8) |
| 3 | Salesman Management | own entry (user/role admin) |
| 4 | Customer Management | own entry (master data CRUD) |
| 5 | Product Management | own entry (master data CRUD) |
| 6 | Inventory Management | own entry (stock adjustments, not sale-driven decrements) |
| 7 | Warehouse Management | own entry (master data CRUD) |
| 8 | Sales Management | **view & manage, not re-enter** — oversight of mobile-originated sales |
| 9 | Invoice Management | **view & manage, not re-enter** |
| 10 | Payment Management | **view & manage, not re-enter** (an admin may record an exceptional/legacy payment the business process routes through the office, but this is not a duplicate of the salesman's mobile collection flow) |
| 11 | Customer Ledger | view only |
| 12 | Sales History | view only |
| 13 | Reports and Analytics | ✅ view only (8 reports, Phase 8 — see §6) |
| 14 | Notification Management | own entry (templates/config) — not built; the live bell (§7) is read-only, no config UI yet |
| 15 | User Roles and Permissions | own entry |
| 16 | Company Settings | own entry |
| 17 | Audit Logs | view only |

## 3. Client Architecture (as built)

- **Stack**: Vite + React 18 + TypeScript + MUI v5 (+ MUI X DataGrid for list views) + React Router v6 + TanStack Query v5 + Axios + React Hook Form + `@stomp/stompjs`/`sockjs-client` (Phase 8). KPIs/reports render as number cards and plain lists, not charts — Recharts (or similar) remains a nice-to-have, not yet added.
- **Folder layout**: `src/api/` (one typed module per resource: `auth.ts`, `customers.ts`, `products.ts`, `warehouses.ts`, `inventory.ts`, `users.ts`, `roles.ts`, `reports.ts`, plus `client.ts` for the shared Axios instance and `tokenStorage.ts`), `src/auth/` (`AuthContext`, `ProtectedRoute`), `src/notifications/` (`NotificationsContext` — the live WebSocket bell), `src/components/` (`Layout` — app bar + role-gated drawer nav + notification bell), `src/pages/` (one per module).

## 4. Auth Flow Contract (resolved)

Phase 1's `POST /api/v1/auth/login` returns both `accessToken` and `refreshToken` in the JSON response body. Phase 3's choice: **localStorage**, with an Axios response interceptor that, on a 401 from any non-auth endpoint, transparently calls `/api/v1/auth/refresh` once (de-duplicated via a shared in-flight promise so concurrent 401s don't each trigger their own refresh), retries the original request, and redirects to `/login` only if the refresh itself fails. Acceptable for an internal admin tool; revisit with an httpOnly-cookie approach if this ever needs to defend more strictly against XSS-based token theft.

## 5. RBAC-Driven UI Gating Contract

`GET /api/v1/users/me` returns the caller's role codes; the backend's JWT also carries them as claims. Phase 3's navigation/menu gating should key off these role codes (and, where finer granularity is needed, the permission codes a role carries — see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §3 Group A) rather than re-deriving access rules independently in the frontend.

## 6. Dashboard / Reporting (implemented, Phase 8)

The Dashboard now shows real KPI cards (today's sales total + count, outstanding receivables, low-stock product count) and two live lists (top products in the last 30 days, low-stock alerts) backed by `GET /api/v1/reports/*` (`src/api/reports.ts`, see [API_SPECIFICATION.md](API_SPECIFICATION.md) §3e and [DATABASE_DESIGN.md](DATABASE_DESIGN.md)). The master-data counts from Phase 3 remain alongside them. The original spec's exact "12 named reports" wasn't available to cross-check titles against when this was built — 8 reports covering the KPIs/analytics unambiguously implied by what Phases 2/5 actually shipped were built instead of guessing at exact names; a settings-driven list of additional named reports can be layered on top of `ReportingApplicationService` without a backend redesign.

## 7. Real-Time Notifications (implemented, Phase 8)

A bell icon in `Layout.tsx`'s app bar (`src/notifications/NotificationsContext.tsx`) opens a STOMP-over-SockJS connection to the backend's `/ws` endpoint on login, subscribes to `/topic/admin-notifications`, and shows a live badge count + dropdown list of recent events (new invoice, payment received, low stock — see [ARCHITECTURE.md](ARCHITECTURE.md) and the backend's `RealtimeNotificationListener`). The JWT access token travels as a `?token=` query param, since SockJS's handshake has no equivalent to a normal REST Bearer header; the backend's `JwtHandshakeInterceptor` validates it there. Verified live end-to-end: posting a sale via the API surfaced a new-invoice notification in the browser's bell dropdown with no page reload.

**A real bug found and fixed via this live verification**: `sockjs-client` references the Node-only `global` identifier; Vite's dependency pre-bundling left it undefined, crashing the entire app before React rendered anything (confirmed: a blank page, `ReferenceError: global is not defined`). Neither `vite.config.ts`'s top-level `define` nor `optimizeDeps.esbuildOptions.define` reliably reached every scope sockjs-client references `global` from — the fix that actually worked was a runtime shim in `index.html` (`window.global = window.global || window`), which both config changes were kept alongside as defense-in-depth. A second live-found bug: the backend's CORS config didn't set `allowCredentials`, which SockJS's XHR-polling fallback requires even though this app's actual auth is the query-param JWT, not a cookie — fixed in `SecurityConfig.corsConfigurationSource()`.
