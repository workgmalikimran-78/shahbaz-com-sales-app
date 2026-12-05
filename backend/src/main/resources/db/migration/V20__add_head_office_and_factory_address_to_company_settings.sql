ALTER TABLE company_settings
    ADD COLUMN head_office_address VARCHAR(500),
    ADD COLUMN factory_address VARCHAR(500);

-- Splits the single packed "address" string V14 seeded (kept in place, read-only going forward)
-- into the two new independently-editable fields.
UPDATE company_settings
SET head_office_address = 'Haroon Bahria Society, Naval Colony, Karachi',
    factory_address = 'Hub River Road, near Hub Northern Bypass, Karachi'
WHERE id = (SELECT id FROM company_settings ORDER BY created_at ASC LIMIT 1);
