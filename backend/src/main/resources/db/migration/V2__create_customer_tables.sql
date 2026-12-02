-- Customer master data and ledger-adjacent balances. Schema only this phase — no CRUD
-- API yet (see docs/IMPLEMENTATION_PLAN.md Phase 2), modeled fully now to avoid later
-- breaking migrations.

CREATE TABLE customers (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_code        VARCHAR(30) NOT NULL UNIQUE,
    name                 VARCHAR(200) NOT NULL,
    contact_person       VARCHAR(200),
    mobile               VARCHAR(30),
    whatsapp_number      VARCHAR(30),
    email                VARCHAR(255),
    tax_registration_no  VARCHAR(100),
    opening_balance      NUMERIC(19,4) NOT NULL DEFAULT 0,
    credit_limit         NUMERIC(19,4) NOT NULL DEFAULT 0,
    payment_terms_days   INT NOT NULL DEFAULT 0,
    assigned_salesman_id UUID REFERENCES users(id),
    outstanding_balance  NUMERIC(19,4) NOT NULL DEFAULT 0,
    status               VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                             CHECK (status IN ('ACTIVE', 'DEACTIVATED')),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by           UUID REFERENCES users(id),
    updated_by           UUID REFERENCES users(id),
    version              BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_customers_assigned_salesman_id ON customers(assigned_salesman_id);
CREATE INDEX idx_customers_status ON customers(status);

CREATE TABLE customer_addresses (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id   UUID NOT NULL REFERENCES customers(id) ON DELETE CASCADE,
    address_type  VARCHAR(30) NOT NULL DEFAULT 'BUSINESS',
    line1         VARCHAR(255) NOT NULL,
    line2         VARCHAR(255),
    city          VARCHAR(100),
    state         VARCHAR(100),
    postal_code   VARCHAR(20),
    country       VARCHAR(100),
    is_default    BOOLEAN NOT NULL DEFAULT false,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by    UUID REFERENCES users(id),
    updated_by    UUID REFERENCES users(id)
);

CREATE INDEX idx_customer_addresses_customer_id ON customer_addresses(customer_id);
