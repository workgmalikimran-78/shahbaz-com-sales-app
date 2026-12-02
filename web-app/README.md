# web-app

React/TypeScript admin web app — Phase 3: auth, dashboard, customer/product/category/warehouse/inventory management, user list, role list. Phase 8 added real KPI/report data on the Dashboard and a live notification bell (new invoice, payment received, low stock) over a WebSocket connection to the backend's `/ws` endpoint. A later pass added **Invoices**/**Payments** history views (management-only, read-only), a dedicated **Reports** page (date-range filters, CSV export per report over all 8 backend report endpoints), and a **Settings** page (SUPER_ADMIN/ADMIN only) to edit the single `company_settings` row backing invoice PDF/receipt headers and the invoice number prefix. See [../docs/WEB_APP_DESIGN.md](../docs/WEB_APP_DESIGN.md) for the design and [../docs/IMPLEMENTATION_PLAN.md](../docs/IMPLEMENTATION_PLAN.md) for what's deferred to later phases.

**Note on `vite.config.ts`**: it sets `define: { global: "globalThis" }` and mirrors that into `optimizeDeps.esbuildOptions.define` - `sockjs-client` (used by the notification bell) references the Node-only `global` identifier, and Vite's dependency pre-bundling step does not automatically inherit the top-level `define`. `index.html` also sets `window.global = window.global || window` as a runtime fallback - confirmed live that the `define` alone did not reach every scope sockjs-client references `global` from, while the runtime shim reliably does.

This app is **management-focused only**: master-data management (customers, products, warehouses, users, roles), configuration, dashboards, and reporting. It does **not** implement a parallel sales-entry or payment-collection flow — that workflow belongs entirely to `mobile-app/`.

## Running locally

1. Start the backend (see [../backend/README.md](../backend/README.md)) — either `docker compose -f ../infrastructure/docker-compose.yml up` or `./mvnw spring-boot:run` directly.
2. `cp .env.example .env.local` (defaults to `http://localhost:8080`; change `VITE_API_BASE_URL` if your backend runs elsewhere).
3. `npm install`
4. `npm run dev` — serves on `http://localhost:5173`.

Seeded dev accounts (see [../backend/README.md](../backend/README.md)): `superadmin` / `demo.salesman`, password `ChangeMe123!`.

## Building

```bash
npm run build
```

Type-checks (`tsc -b`) then produces a static bundle in `dist/`. There's no CI/deployment pipeline wired up yet (Phase 9).

## Stack

Vite, React 18, TypeScript, MUI v5 (+ MUI X DataGrid), React Router v6, TanStack Query v5, Axios, React Hook Form, `@stomp/stompjs` + `sockjs-client` for the live notification bell.
