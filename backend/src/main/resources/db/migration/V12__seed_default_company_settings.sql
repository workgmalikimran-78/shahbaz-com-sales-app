-- Phase 7: the invoice PDF/receipt header reads this single row. company_settings has no real
-- settings-management API yet (schema-only until now), so this seed guarantees PDF generation
-- always has something to render rather than requiring a settings API to exist first.
INSERT INTO company_settings (company_name, address, tax_registration_no, default_currency, invoice_prefix)
VALUES ('Shahbaz & Co.', 'Head Office', NULL, 'USD', 'INV');
