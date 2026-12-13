-- Adds the draft -> post lifecycle to payments (mirrors sales' DRAFT/POSTED pattern) and
-- per-allocation instrument details (cash or cheque, with cheque number/bank/clearing date)
-- so one payment can capture a collection slip covering several bills in different instruments.

ALTER TABLE payments DROP CONSTRAINT payments_status_check;
ALTER TABLE payments ADD CONSTRAINT payments_status_check
    CHECK (status IN ('DRAFT', 'RECORDED', 'ALLOCATED', 'REVERSED'));

ALTER TABLE payments DROP CONSTRAINT payments_payment_method_check;
ALTER TABLE payments ADD CONSTRAINT payments_payment_method_check
    CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'CHEQUE', 'MIXED', 'OTHER'));

ALTER TABLE payments ADD COLUMN posted_at TIMESTAMPTZ NULL;

ALTER TABLE payment_allocations ADD COLUMN instrument_type VARCHAR(10) NOT NULL DEFAULT 'CASH'
    CHECK (instrument_type IN ('CASH', 'CHEQUE'));
ALTER TABLE payment_allocations ADD COLUMN cheque_number VARCHAR(50) NULL;
ALTER TABLE payment_allocations ADD COLUMN bank_name VARCHAR(100) NULL;
ALTER TABLE payment_allocations ADD COLUMN clearing_date DATE NULL;
