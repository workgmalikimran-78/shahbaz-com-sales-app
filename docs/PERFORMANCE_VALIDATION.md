# Performance Validation — Pagination & Filtering at Scale

## Purpose

This is a runbook, not a report of numbers already measured. The data-scalability work (server-side
pagination, filtering, sorting, and new indexes on Customers/Products/Payments/Sales/Invoices — see
`IMPLEMENTATION_PLAN.md` and the `*RepositoryCustomImpl` classes in `backend/src/main/java/com/shahbazcom/sales/infrastructure/persistence/jpa/`)
needs to be checked against realistic data volumes, not just the handful of demo rows the app ships
with. `infrastructure/perf-seed.sql` loads ~100k customers, ~50k products, ~500k payments, and ~1M
sales/invoices directly into Postgres (bypassing the application layer — it's a volume fixture, not a
correctness fixture). Follow the steps below against your own running backend/Postgres to get real
numbers; don't rely on this document asserting results it didn't actually produce.

## 1. Seed the data

```bash
docker exec -i infrastructure-postgres-1 psql -U <POSTGRES_USER> -d <POSTGRES_DB> \
  < infrastructure/perf-seed.sql
```

Run this against a disposable/local database only — it is not meant for an environment you care about
keeping clean. `\timing` is on inside the script, so each `INSERT` reports its own wall time; expect the
whole thing to take a few minutes depending on hardware. Every row is tagged with a `PERF-` prefix
(`customer_code`, `sku`, `sale_number`, `invoice_number`, `payment_number`) so it's trivially identifiable
and removable — the cleanup `DELETE` statements are commented out at the bottom of the script.

## 2. Confirm the new indexes exist and are being used

```bash
docker exec -it infrastructure-postgres-1 psql -U <POSTGRES_USER> -d <POSTGRES_DB> -c "\di idx_*"
```

Should list (among the pre-existing ones) the `V19__add_search_indexes.sql` indexes:
`idx_customers_name_trgm`, `idx_customers_customer_code_trgm`, `idx_customers_mobile_trgm`,
`idx_products_name_trgm`, `idx_products_sku_trgm`, `idx_products_barcode_trgm`,
`idx_payments_received_at`, `idx_payments_customer_received_at`, `idx_sales_posted_at`,
`idx_invoices_due_date`.

For each query below, prefix with `EXPLAIN ANALYZE` and confirm the plan uses an **Index Scan** or
**Bitmap Heap Scan** (not a **Seq Scan**) on the relevant table, and note the reported `actual time`.

```sql
-- Customers: substring search (needs the trgm GIN index, not a plain B-tree)
EXPLAIN ANALYZE SELECT * FROM customers WHERE lower(name) LIKE '%perf customer 5%' ORDER BY name LIMIT 20;

-- Customers: outstanding-balance filter
EXPLAIN ANALYZE SELECT * FROM customers WHERE outstanding_balance > 0 LIMIT 20;

-- Products: substring search across name/sku/barcode
EXPLAIN ANALYZE SELECT * FROM products WHERE lower(sku) LIKE '%perf-sku-12345%' LIMIT 20;

-- Payments: date range + customer, using the composite index
EXPLAIN ANALYZE SELECT * FROM payments
  WHERE customer_id = (SELECT id FROM customers WHERE customer_code = 'PERF-CUST-1')
    AND received_at BETWEEN now() - interval '30 days' AND now()
  ORDER BY received_at DESC LIMIT 20;

-- Sales: salesman-scoped list, deep page (last page is the real stress case, not page 0)
EXPLAIN ANALYZE SELECT * FROM sales
  WHERE salesman_id = (SELECT id FROM users WHERE username = 'demo.salesman')
  ORDER BY created_at DESC LIMIT 20 OFFSET 999980;

-- Invoices: due-date range
EXPLAIN ANALYZE SELECT * FROM invoices WHERE due_date BETWEEN current_date AND current_date + 30 LIMIT 20;
```

## 3. Time the real API endpoints (not just raw SQL)

With the backend running and an access token (`POST /api/v1/auth/login`) in `$TOKEN`:

```bash
time curl -s -H "Authorization: Bearer $TOKEN" \
  'http://localhost:8080/api/v1/customers?search=perf&hasOutstandingBalance=true&page=0&size=20' -o /dev/null -w '%{http_code}\n'

time curl -s -H "Authorization: Bearer $TOKEN" \
  'http://localhost:8080/api/v1/products?search=perf&inStockOnly=true&sort=availableStock,desc&page=0&size=20' -o /dev/null -w '%{http_code}\n'

time curl -s -H "Authorization: Bearer $TOKEN" \
  'http://localhost:8080/api/v1/payments?paymentNumberPrefix=PERF-PMT-1&page=0&size=20' -o /dev/null -w '%{http_code}\n'

time curl -s -H "Authorization: Bearer $TOKEN" \
  'http://localhost:8080/api/v1/sales?salesmanId=<demo.salesman-id>&page=20000&size=20' -o /dev/null -w '%{http_code}\n'

time curl -s -H "Authorization: Bearer $TOKEN" \
  'http://localhost:8080/api/v1/invoices?salesmanId=<demo.salesman-id>&outstandingOnly=true&page=0&size=20' -o /dev/null -w '%{http_code}\n'
```

What to look for: response time should stay in the tens-to-low-hundreds of milliseconds range
regardless of which page is requested (first page vs. a page near the end), and the response body's
`page.totalElements`/`page.totalPages` should reflect the full ~1M/~500k/~100k/~50k row counts — i.e.
confirm the *first page load never pulls the whole dataset* (check the response payload size, not just
status code, for a `size=20` request).

## 4. Mobile/web manual checks against the seeded backend

- Mobile (iOS Simulator, pointed at the seeded backend): open Customers/Products/History, confirm
  infinite scroll keeps loading further pages smoothly, the search box doesn't fire a request per
  keystroke (watch the backend's access log while typing), and switching a filter resets to page 0
  rather than showing a mix of old and new results.
- Web (Customers/Products/Payments pages): page deep into the grid (e.g. jump to a page number near the
  end via the pager), combine multiple filters, confirm the grid's `rowCount` matches the seeded totals.

## 5. Clean up

Uncomment and run the `DELETE` block at the bottom of `infrastructure/perf-seed.sql` once done, or just
`docker compose down -v` to drop the whole volume if this was a disposable environment.
