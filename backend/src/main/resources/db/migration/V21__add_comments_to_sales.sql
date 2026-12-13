-- Free-text comment a salesman can attach when drafting an invoice (e.g. "deliver after 5pm").
-- Optional - most sales won't have one.
ALTER TABLE sales ADD COLUMN comments VARCHAR(1000);
