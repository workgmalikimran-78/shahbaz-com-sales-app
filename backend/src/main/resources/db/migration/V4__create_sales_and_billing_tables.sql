-- Sales, invoicing, payments, and the customer ledger. Schema only this phase (no
-- API/business logic yet - see docs/IMPLEMENTATION_PLAN.md Phase 2 and Phase 5).
--
-- idempotency_key / client_transaction_id / original_created_at on sales and payments
-- exist now, unused, specifically so the offline-first mobile sync design (Phase 6,
-- see docs/OFFLINE_SYNC_DESIGN.md) needs no breaking migration later: a client-generated
-- id is never treated as the authoritative sale_number/invoice_number/payment_number,
-- which are always separate server-assigned columns.

CREATE TABLE sales (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sale_number           VARCHAR(30) UNIQUE,
    customer_id           UUID NOT NULL REFERENCES customers(id),
    salesman_id           UUID NOT NULL REFERENCES users(id),
    status                VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                              CHECK (status IN ('DRAFT', 'POSTED', 'CANCELLED')),
    subtotal              NUMERIC(19,4) NOT NULL DEFAULT 0,
    discount_total        NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_total             NUMERIC(19,4) NOT NULL DEFAULT 0,
    grand_total           NUMERIC(19,4) NOT NULL DEFAULT 0,
    idempotency_key       UUID UNIQUE,
    client_transaction_id UUID,
    original_created_at   TIMESTAMPTZ,
    posted_at             TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by            UUID REFERENCES users(id),
    updated_by            UUID REFERENCES users(id),
    version               BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_sales_customer_id ON sales(customer_id);
CREATE INDEX idx_sales_salesman_id ON sales(salesman_id);
CREATE INDEX idx_sales_status ON sales(status);
CREATE INDEX idx_sales_client_transaction_id ON sales(client_transaction_id);

CREATE TABLE sale_items (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sale_id          UUID NOT NULL REFERENCES sales(id) ON DELETE CASCADE,
    product_id       UUID NOT NULL REFERENCES products(id),
    quantity         NUMERIC(19,4) NOT NULL,
    unit_price       NUMERIC(19,4) NOT NULL,
    discount_amount  NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_amount       NUMERIC(19,4) NOT NULL DEFAULT 0,
    line_total       NUMERIC(19,4) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by       UUID REFERENCES users(id),
    updated_by       UUID REFERENCES users(id)
);

CREATE INDEX idx_sale_items_sale_id ON sale_items(sale_id);
CREATE INDEX idx_sale_items_product_id ON sale_items(product_id);

CREATE TABLE invoices (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_number  VARCHAR(30) NOT NULL UNIQUE,
    sale_id         UUID NOT NULL UNIQUE REFERENCES sales(id),
    customer_id     UUID NOT NULL REFERENCES customers(id),
    status          VARCHAR(20) NOT NULL DEFAULT 'ISSUED'
                        CHECK (status IN ('ISSUED', 'PAID', 'PARTIALLY_PAID', 'VOID')),
    total_amount    NUMERIC(19,4) NOT NULL DEFAULT 0,
    amount_paid     NUMERIC(19,4) NOT NULL DEFAULT 0,
    due_date        DATE,
    pdf_object_key  VARCHAR(500),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by      UUID REFERENCES users(id),
    updated_by      UUID REFERENCES users(id),
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_invoices_customer_id ON invoices(customer_id);
CREATE INDEX idx_invoices_status ON invoices(status);

CREATE TABLE payments (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_number   VARCHAR(30) UNIQUE,
    customer_id      UUID NOT NULL REFERENCES customers(id),
    payment_method   VARCHAR(30) NOT NULL
                         CHECK (payment_method IN ('CASH', 'BANK_TRANSFER', 'CHEQUE', 'OTHER')),
    amount           NUMERIC(19,4) NOT NULL,
    received_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    status           VARCHAR(20) NOT NULL DEFAULT 'RECORDED'
                         CHECK (status IN ('RECORDED', 'ALLOCATED', 'REVERSED')),
    idempotency_key  UUID UNIQUE,
    received_by      UUID REFERENCES users(id),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by       UUID REFERENCES users(id),
    updated_by       UUID REFERENCES users(id),
    version          BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_payments_customer_id ON payments(customer_id);
CREATE INDEX idx_payments_status ON payments(status);

CREATE TABLE payment_allocations (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id        UUID NOT NULL REFERENCES payments(id) ON DELETE CASCADE,
    invoice_id        UUID NOT NULL REFERENCES invoices(id),
    allocated_amount  NUMERIC(19,4) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by        UUID REFERENCES users(id),
    CONSTRAINT uq_payment_allocations_payment_invoice UNIQUE (payment_id, invoice_id)
);

CREATE INDEX idx_payment_allocations_invoice_id ON payment_allocations(invoice_id);

CREATE TABLE customer_ledger (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id     UUID NOT NULL REFERENCES customers(id),
    entry_type      VARCHAR(10) NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    amount          NUMERIC(19,4) NOT NULL,
    running_balance NUMERIC(19,4) NOT NULL,
    reference_type  VARCHAR(50),
    reference_id    UUID,
    description     VARCHAR(500),
    entry_date      TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by      UUID REFERENCES users(id),
    version         BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_customer_ledger_customer_date ON customer_ledger(customer_id, entry_date);
