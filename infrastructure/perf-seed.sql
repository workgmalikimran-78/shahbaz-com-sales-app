-- ============================================================================
-- One-off performance-validation seed script - NOT a Flyway migration. Do not move this into
-- backend/src/main/resources/db/migration/ - it must never run automatically on startup.
--
-- Purpose: load realistic-to-large volumes so the new paginated/filtered Customers, Products,
-- Payments, Sales, and Invoices endpoints (see docs/IMPLEMENTATION_PLAN.md and the
-- *RepositoryCustomImpl classes) can be checked with EXPLAIN ANALYZE and timed requests against
-- data that actually stresses the new indexes, instead of a handful of demo rows.
--
-- Target volumes (roughly matching the brief's test-dataset table):
--   100,000 customers, 50,000 products (+ inventory), 500,000 payments,
--   1,000,000 sales + 1,000,000 matching invoices.
--
-- This bypasses the application layer entirely (direct INSERTs, not the REST API) - it is NOT
-- a correctness fixture (balances/ledger entries/allocations are not kept consistent), only a
-- volume fixture for query-performance validation. Run it against a disposable/local database,
-- never a database you care about keeping clean.
--
-- Usage (from the repo root, with the dockerized Postgres already running):
--   docker exec -i infrastructure-postgres-1 psql -U <POSTGRES_USER> -d <POSTGRES_DB> \
--     < infrastructure/perf-seed.sql
-- or directly against a local Postgres:
--   psql -h localhost -U <user> -d sales_db -f infrastructure/perf-seed.sql
--
-- Expect this to take a few minutes depending on hardware - \timing below reports each
-- statement's wall time so you can see where it goes. Every generated row is tagged with a
-- 'PERF-' prefix (customer_code/sku/sale_number/invoice_number/payment_number) specifically so
-- it is trivially identifiable and removable afterward - see the cleanup block at the bottom.
-- ============================================================================

\timing on

-- ---------------------------------------------------------------------------
-- 1) Customers (100,000). ~1/3 carry a non-zero outstanding balance so the new
--    hasOutstandingBalance filter has something real to exclude/include.
-- ---------------------------------------------------------------------------
INSERT INTO customers (
    customer_code, name, mobile, opening_balance, credit_limit, payment_terms_days,
    outstanding_balance, status
)
SELECT
    'PERF-CUST-' || i,
    'Perf Customer ' || i,
    '03' || lpad((100000000 + i)::text, 9, '0'),
    0,
    50000,
    30,
    CASE WHEN i % 3 = 0 THEN ((i % 5000) + 100)::numeric ELSE 0 END,
    'ACTIVE'
FROM generate_series(1, 100000) AS i;

-- ---------------------------------------------------------------------------
-- 2) Products (50,000) + one inventory row each in the seeded default warehouse.
--    ~60% in stock, ~40% at zero available quantity, so inStockOnly/sort=availableStock
--    have a realistic mix to filter/sort over.
-- ---------------------------------------------------------------------------
INSERT INTO products (sku, barcode, name, uom, purchase_price, sale_price, tax_rate_percent, min_stock_level, status)
SELECT
    'PERF-SKU-' || i,
    'PERF-BC-' || i,
    'Perf Product ' || i,
    'EACH',
    (100 + (i % 500))::numeric,
    (150 + (i % 500))::numeric,
    18.00,
    10,
    'ACTIVE'
FROM generate_series(1, 50000) AS i;

INSERT INTO inventory (product_id, warehouse_id, quantity_on_hand, reserved_quantity)
SELECT
    p.id,
    (SELECT id FROM warehouses WHERE is_default = true ORDER BY created_at ASC LIMIT 1),
    CASE WHEN (row_number() OVER (ORDER BY p.id)) % 5 < 3 THEN 50 ELSE 0 END,
    0
FROM products p
WHERE p.sku LIKE 'PERF-SKU-%';

-- ---------------------------------------------------------------------------
-- 3) Sales (1,000,000), all assigned to the seeded demo.salesman - this is deliberately the
--    worst case for the salesmanId filter (maximum rows under one value), which is exactly
--    what needs to stay fast. Spread over the last ~3 years so date-range filtering is
--    meaningful; mostly POSTED (invoices are only generated for POSTED sales below).
-- ---------------------------------------------------------------------------
INSERT INTO sales (sale_number, customer_id, salesman_id, status, grand_total, posted_at, created_at)
SELECT
    'PERF-SALE-' || i,
    c.id,
    (SELECT id FROM users WHERE username = 'demo.salesman'),
    'POSTED',
    (500 + (i % 20000))::numeric,
    now() - ((i % 1095) || ' days')::interval,
    now() - ((i % 1095) || ' days')::interval
FROM generate_series(1, 1000000) AS i
JOIN customers c ON c.customer_code = 'PERF-CUST-' || (((i - 1) % 100000) + 1);

-- ---------------------------------------------------------------------------
-- 4) Invoices (1,000,000), one per perf sale, same customer. Status mix: mostly ISSUED/PAID,
--    some PARTIALLY_PAID/VOID, so outstandingOnly/status filters have a real mix.
-- ---------------------------------------------------------------------------
INSERT INTO invoices (invoice_number, sale_id, customer_id, status, total_amount, amount_paid, due_date, created_at)
SELECT
    'PERF-INV-' || s.sale_number_suffix,
    s.id,
    s.customer_id,
    CASE (s.sale_number_suffix % 10)
        WHEN 0 THEN 'PAID'
        WHEN 1 THEN 'PARTIALLY_PAID'
        WHEN 2 THEN 'VOID'
        ELSE 'ISSUED'
    END,
    s.grand_total,
    CASE (s.sale_number_suffix % 10) WHEN 0 THEN s.grand_total WHEN 1 THEN s.grand_total / 2 ELSE 0 END,
    (s.created_at + interval '30 days')::date,
    s.created_at
FROM (
    SELECT id, customer_id, grand_total, created_at,
           substring(sale_number FROM 11)::int AS sale_number_suffix
    FROM sales
    WHERE sale_number LIKE 'PERF-SALE-%'
) AS s;

-- ---------------------------------------------------------------------------
-- 5) Payments (500,000), all received by the seeded demo.salesman (same worst-case rationale
--    as sales). Spread over the same ~3-year window; method/status cycled for realistic mixes.
-- ---------------------------------------------------------------------------
INSERT INTO payments (payment_number, customer_id, payment_method, amount, received_at, status, received_by)
SELECT
    'PERF-PMT-' || i,
    c.id,
    (ARRAY['CASH', 'BANK_TRANSFER', 'CHEQUE', 'OTHER'])[(i % 4) + 1],
    (100 + (i % 10000))::numeric,
    now() - ((i % 1095) || ' days')::interval,
    (ARRAY['RECORDED', 'ALLOCATED', 'REVERSED'])[(i % 3) + 1],
    (SELECT id FROM users WHERE username = 'demo.salesman')
FROM generate_series(1, 500000) AS i
JOIN customers c ON c.customer_code = 'PERF-CUST-' || (((i - 1) % 100000) + 1);

\timing off

-- ---------------------------------------------------------------------------
-- Cleanup (commented out - uncomment and run manually once validation is done):
--
-- DELETE FROM invoices WHERE invoice_number LIKE 'PERF-INV-%';
-- DELETE FROM sales WHERE sale_number LIKE 'PERF-SALE-%';
-- DELETE FROM payments WHERE payment_number LIKE 'PERF-PMT-%';
-- DELETE FROM inventory WHERE product_id IN (SELECT id FROM products WHERE sku LIKE 'PERF-SKU-%');
-- DELETE FROM products WHERE sku LIKE 'PERF-SKU-%';
-- DELETE FROM customers WHERE customer_code LIKE 'PERF-CUST-%';
-- ---------------------------------------------------------------------------
