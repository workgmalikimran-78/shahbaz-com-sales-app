-- Matches fields the business's real paper "Bill Invoice" already carries (Vehicle No, Ref No,
-- Cartage) that weren't tracked anywhere in the system before. All three are optional per sale.
-- cartage_amount is NOT NULL DEFAULT 0 because it participates in sales.grand_total's arithmetic
-- (see SalesApplicationService.createDraft) - a null would make that computation NPE.
ALTER TABLE sales ADD COLUMN vehicle_no VARCHAR(50);
ALTER TABLE sales ADD COLUMN reference_no VARCHAR(100);
ALTER TABLE sales ADD COLUMN cartage_amount NUMERIC(19,4) NOT NULL DEFAULT 0;
