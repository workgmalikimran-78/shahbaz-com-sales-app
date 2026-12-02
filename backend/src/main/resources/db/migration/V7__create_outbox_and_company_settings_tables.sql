-- Transactional Outbox (empty, no producer/consumer wired yet - see docs/ARCHITECTURE.md
-- "data-consistency approach" and docs/IMPLEMENTATION_PLAN.md Phase 7) and company settings.

CREATE TABLE outbox_events (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type    VARCHAR(100) NOT NULL,
    aggregate_id      UUID NOT NULL,
    event_type        VARCHAR(100) NOT NULL,
    payload           JSONB NOT NULL,
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                          CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    attempts          INT NOT NULL DEFAULT 0,
    last_attempted_at TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_outbox_events_status_created_at ON outbox_events(status, created_at);
CREATE INDEX idx_outbox_events_aggregate ON outbox_events(aggregate_type, aggregate_id);

CREATE TABLE company_settings (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    company_name    VARCHAR(200) NOT NULL,
    address         VARCHAR(500),
    tax_registration_no VARCHAR(100),
    default_currency    VARCHAR(10) NOT NULL DEFAULT 'USD',
    invoice_prefix       VARCHAR(20) NOT NULL DEFAULT 'INV',
    logo_object_key      VARCHAR(500),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by      UUID REFERENCES users(id),
    updated_by      UUID REFERENCES users(id)
);
