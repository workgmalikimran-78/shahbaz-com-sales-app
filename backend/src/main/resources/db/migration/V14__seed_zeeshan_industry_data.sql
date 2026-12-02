-- Real business seed data for Zeeshan Industry (Karachi) - manufacturer, importer, wholesaler,
-- and retailer of industrial chemicals, thinners, and automotive paints/coatings, operating
-- since 2000. Replaces the generic placeholder company_settings row from V12 and adds a
-- realistic catalog/warehouse/customer baseline so the app reflects this business rather than
-- synthetic test fixtures.
--
-- Pricing (PKR, per liter) below is ILLUSTRATIVE placeholder data, not sourced from a real
-- price list - adjust via the product management API/UI once real figures are available. Tax
-- rate uses Pakistan's standard 18% GST as a reasonable default, not confirmed against this
-- specific business's actual tax treatment.

UPDATE company_settings
SET company_name = 'Zeeshan Industry',
    address = 'Head Office: Haroon Bahria Society, Naval Colony, Karachi | Factory: Hub River Road, near Hub Northern Bypass, Karachi',
    default_currency = 'PKR',
    invoice_prefix = 'ZI-INV'
WHERE id = (SELECT id FROM company_settings ORDER BY created_at ASC LIMIT 1);

-- Warehouses: the factory (manufacturing + bulk stock, default for sales fulfillment) and the
-- head office (smaller counter/retail stock). SalesApplicationService.postSale looks up exactly
-- one default warehouse (findByDefaultWarehouseTrue) - any pre-existing default (e.g. an ad-hoc
-- test warehouse created while verifying earlier phases) must be cleared first, or that lookup
-- throws on a non-unique result. A no-op on a fresh database with no prior warehouses.
UPDATE warehouses SET is_default = false WHERE is_default = true;

INSERT INTO warehouses (code, name, address, is_default) VALUES
    ('WH-FACTORY', 'Factory - Hub River Road', 'Hub River Road, near Hub Northern Bypass, Karachi', true),
    ('WH-HEADOFFICE', 'Head Office - Naval Colony', 'Haroon Bahria Society, Naval Colony, Karachi', false);

-- Product categories matching the three product lines.
INSERT INTO product_categories (name) VALUES
    ('Industrial Chemicals'),
    ('Thinners'),
    ('Paints & Coatings');

-- Industrial Chemicals (sold by the liter).
INSERT INTO products (sku, name, category_id, uom, purchase_price, sale_price, tax_rate_percent, min_stock_level)
SELECT v.sku, v.name, c.id, 'LTR', v.purchase_price, v.sale_price, 18.00, v.min_stock_level
FROM (VALUES
    ('CHEM-BUAC', 'Butyl Acetate',     320.00, 380.00, 100),
    ('CHEM-BUGL', 'Butyl Glycol',      450.00, 520.00, 75),
    ('CHEM-XYLE', 'Xylene',            280.00, 330.00, 150),
    ('CHEM-NAPH', 'Naphtha',           260.00, 310.00, 150),
    ('CHEM-METH', 'Methanol',          210.00, 250.00, 150),
    ('CHEM-DNSP', 'Denatured Spirit',  240.00, 290.00, 100)
) AS v(sku, name, purchase_price, sale_price, min_stock_level)
JOIN product_categories c ON c.name = 'Industrial Chemicals';

-- Thinners (sold by the liter).
INSERT INTO products (sku, name, category_id, uom, purchase_price, sale_price, tax_rate_percent, min_stock_level)
SELECT v.sku, v.name, c.id, 'LTR', v.purchase_price, v.sale_price, 18.00, v.min_stock_level
FROM (VALUES
    ('THIN-NC',   'NC Thinner',        300.00, 360.00, 100),
    ('THIN-AUTO', 'Auto Thinner',      320.00, 380.00, 100),
    ('THIN-2K',   '2K Thinner',        380.00, 450.00, 75),
    ('THIN-WOOD', 'Wood Thinner',      290.00, 345.00, 75),
    ('THIN-EPOX', 'Epoxy Thinner',     400.00, 470.00, 50),
    ('THIN-STOV', 'Stoving Thinner',   410.00, 480.00, 50),
    ('THIN-CLEN', 'Cleaning Thinner',  250.00, 300.00, 100)
) AS v(sku, name, purchase_price, sale_price, min_stock_level)
JOIN product_categories c ON c.name = 'Thinners';

-- Paints & Coatings - the Tavito automotive paint/coating line (sold by the liter).
INSERT INTO products (sku, name, category_id, uom, purchase_price, sale_price, tax_rate_percent, min_stock_level)
SELECT v.sku, v.name, c.id, 'LTR', v.purchase_price, v.sale_price, 18.00, v.min_stock_level
FROM (VALUES
    ('PAINT-TAV-WHT', 'Tavito Automotive Paint - White',   1200.00, 1450.00, 20),
    ('PAINT-TAV-BLK', 'Tavito Automotive Paint - Black',   1200.00, 1450.00, 20),
    ('PAINT-TAV-RED', 'Tavito Automotive Paint - Red',     1250.00, 1500.00, 20),
    ('PAINT-TAV-HPC', 'Tavito High-Performance Coating',   1800.00, 2150.00, 15)
) AS v(sku, name, purchase_price, sale_price, min_stock_level)
JOIN product_categories c ON c.name = 'Paints & Coatings';

-- Opening stock at the factory warehouse, with a matching OPENING stock movement per the
-- established convention (every inventory change is backed by a stock_movements row).
INSERT INTO inventory (product_id, warehouse_id, quantity_on_hand)
SELECT p.id, w.id,
    CASE c.name
        WHEN 'Industrial Chemicals' THEN 500
        WHEN 'Thinners' THEN 300
        WHEN 'Paints & Coatings' THEN 100
    END
FROM products p
JOIN product_categories c ON c.id = p.category_id
JOIN warehouses w ON w.code = 'WH-FACTORY'
WHERE p.sku LIKE 'CHEM-%' OR p.sku LIKE 'THIN-%' OR p.sku LIKE 'PAINT-%';

INSERT INTO stock_movements (product_id, warehouse_id, movement_type, quantity, reference_type, notes)
SELECT p.id, w.id, 'OPENING',
    CASE c.name
        WHEN 'Industrial Chemicals' THEN 500
        WHEN 'Thinners' THEN 300
        WHEN 'Paints & Coatings' THEN 100
    END,
    'SEED',
    'Opening stock (seed data)'
FROM products p
JOIN product_categories c ON c.id = p.category_id
JOIN warehouses w ON w.code = 'WH-FACTORY'
WHERE p.sku LIKE 'CHEM-%' OR p.sku LIKE 'THIN-%' OR p.sku LIKE 'PAINT-%';

-- Sample customers (illustrative example businesses, not real third parties), assigned to the
-- seeded demo salesman so the mobile app has real-looking customers to work with. customer_code
-- uses the same sequence + format ("CUST-%06d") the application itself generates with.
INSERT INTO customers (customer_code, name, contact_person, mobile, payment_terms_days, credit_limit, assigned_salesman_id)
SELECT 'CUST-' || LPAD(nextval('customer_code_seq')::text, 6, '0'), v.name, v.contact_person, v.mobile, 30, 200000.00, u.id
FROM (VALUES
    ('Al-Rehman Auto Paints', 'Rehman Ali', '+92 300 1112233'),
    ('City Hardware & Paints Store', 'Shahid Iqbal', '+92 301 2223344'),
    ('New Karachi Auto Refinishers', 'Faisal Mahmood', '+92 302 3334455'),
    ('Bashir Paint Traders', 'Bashir Ahmed', '+92 303 4445566'),
    ('Metro Chemical Traders', 'Kamran Siddiqui', '+92 304 5556677')
) AS v(name, contact_person, mobile)
CROSS JOIN (SELECT id FROM users WHERE username = 'demo.salesman') AS u;

-- Business addresses (all Karachi, per the real company's operating city) for the customers above.
INSERT INTO customer_addresses (customer_id, address_type, line1, city, country, is_default)
SELECT c.id, 'BUSINESS', c.name || ' Shop', 'Karachi', 'Pakistan', true
FROM customers c
WHERE c.name IN (
    'Al-Rehman Auto Paints', 'City Hardware & Paints Store', 'New Karachi Auto Refinishers',
    'Bashir Paint Traders', 'Metro Chemical Traders'
);
