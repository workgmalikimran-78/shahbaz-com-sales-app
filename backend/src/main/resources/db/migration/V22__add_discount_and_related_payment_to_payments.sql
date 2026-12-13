-- discount_amount: a waiver granted alongside the cash collected (e.g. early-payment discount)
-- that reduces the customer's outstanding balance the same way the cash amount does, but isn't
-- real money received - tracked separately so reports can tell the two apart. Defaults to 0 so
-- it participates safely in PaymentApplicationService's arithmetic without NPEs.
ALTER TABLE payments ADD COLUMN discount_amount NUMERIC(19,4) NOT NULL DEFAULT 0;

-- related_payment_id: optional link to another payment this one adjusts or reverses (e.g. a
-- bounced cheque's replacement payment), for traceability only - no special processing is
-- triggered by the link itself.
ALTER TABLE payments ADD COLUMN related_payment_id UUID REFERENCES payments (id);
