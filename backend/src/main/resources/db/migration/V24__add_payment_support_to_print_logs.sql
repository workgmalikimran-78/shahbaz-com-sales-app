-- print_logs was Invoice-only; payments now get the same Print/Email/WhatsApp document actions
-- as invoices, so a print log needs to be able to point at either document type. invoice_id was
-- already nullable at the DB level (V6) even though the JPA entity marked it non-null - this adds
-- the payment side and a check constraint so exactly one of the two is ever set per row.

ALTER TABLE print_logs ADD COLUMN payment_id UUID REFERENCES payments(id);

ALTER TABLE print_logs ADD CONSTRAINT print_logs_exactly_one_document_check
    CHECK ((invoice_id IS NOT NULL)::int + (payment_id IS NOT NULL)::int = 1);

CREATE INDEX idx_print_logs_payment_id ON print_logs(payment_id);
