-- Lets a salesman attach a free-text comment when recording a payment in the mobile app
-- (e.g. "post-dated cheque, clears next Monday"). Optional - most payments won't have one.
ALTER TABLE payments ADD COLUMN notes VARCHAR(500);
