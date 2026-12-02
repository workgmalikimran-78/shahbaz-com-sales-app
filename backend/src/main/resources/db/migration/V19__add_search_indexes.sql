-- Supports the new substring search (customers/products) and date-range/sort filters (payments/
-- sales/invoices) added for pagination at scale - see docs/IMPLEMENTATION_PLAN.md and the
-- *RepositoryCustomImpl classes. pg_trgm lets a leading-wildcard ILIKE '%term%' use a GIN index,
-- which a plain B-tree can't.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_customers_name_trgm ON customers USING gin (lower(name) gin_trgm_ops);
CREATE INDEX idx_customers_customer_code_trgm ON customers USING gin (lower(customer_code) gin_trgm_ops);
CREATE INDEX idx_customers_mobile_trgm ON customers USING gin (mobile gin_trgm_ops);

CREATE INDEX idx_products_name_trgm ON products USING gin (lower(name) gin_trgm_ops);
CREATE INDEX idx_products_sku_trgm ON products USING gin (lower(sku) gin_trgm_ops);
CREATE INDEX idx_products_barcode_trgm ON products USING gin (barcode gin_trgm_ops);

CREATE INDEX idx_payments_received_at ON payments (received_at);
CREATE INDEX idx_payments_customer_received_at ON payments (customer_id, received_at);
CREATE INDEX idx_sales_posted_at ON sales (posted_at);
CREATE INDEX idx_invoices_due_date ON invoices (due_date);
