-- Sales returns and credit notes. Schema only this phase.

CREATE TABLE sales_returns (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    return_number VARCHAR(30) UNIQUE,
    sale_id       UUID NOT NULL REFERENCES sales(id),
    customer_id   UUID NOT NULL REFERENCES customers(id),
    status        VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                      CHECK (status IN ('DRAFT', 'POSTED', 'CANCELLED')),
    total_amount  NUMERIC(19,4) NOT NULL DEFAULT 0,
    returned_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by    UUID REFERENCES users(id),
    updated_by    UUID REFERENCES users(id),
    version       BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_sales_returns_sale_id ON sales_returns(sale_id);
CREATE INDEX idx_sales_returns_customer_id ON sales_returns(customer_id);

CREATE TABLE sales_return_items (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sales_return_id  UUID NOT NULL REFERENCES sales_returns(id) ON DELETE CASCADE,
    sale_item_id     UUID NOT NULL REFERENCES sale_items(id),
    quantity         NUMERIC(19,4) NOT NULL,
    amount           NUMERIC(19,4) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by       UUID REFERENCES users(id)
);

CREATE INDEX idx_sales_return_items_sales_return_id ON sales_return_items(sales_return_id);

CREATE TABLE credit_notes (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    credit_note_number  VARCHAR(30) UNIQUE,
    customer_id         UUID NOT NULL REFERENCES customers(id),
    sales_return_id     UUID REFERENCES sales_returns(id),
    amount              NUMERIC(19,4) NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'ISSUED'
                            CHECK (status IN ('ISSUED', 'APPLIED', 'VOID')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by          UUID REFERENCES users(id),
    updated_by          UUID REFERENCES users(id),
    version             BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_credit_notes_customer_id ON credit_notes(customer_id);
