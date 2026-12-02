-- Notifications, WhatsApp/email delivery logs, print logs, and the generic entity-change
-- audit trail. Schema only this phase (see docs/IMPLEMENTATION_PLAN.md Phase 7/8).
-- Distinct from login_audit_logs (V1), which is a dedicated, query-optimized login-event
-- trail rather than a generic entity-change log.

CREATE TABLE notification_templates (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code           VARCHAR(100) NOT NULL UNIQUE,
    channel        VARCHAR(20) NOT NULL CHECK (channel IN ('WHATSAPP', 'EMAIL', 'SMS', 'PUSH')),
    subject        VARCHAR(255),
    body_template  TEXT NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by     UUID REFERENCES users(id),
    updated_by     UUID REFERENCES users(id)
);

CREATE TABLE notifications (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_user_id UUID REFERENCES users(id),
    title             VARCHAR(255) NOT NULL,
    body              TEXT,
    channel           VARCHAR(20) NOT NULL CHECK (channel IN ('WHATSAPP', 'EMAIL', 'SMS', 'PUSH', 'IN_APP')),
    status            VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                          CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'READ')),
    sent_at           TIMESTAMPTZ,
    read_at           TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by        UUID REFERENCES users(id)
);

CREATE INDEX idx_notifications_recipient_user_id ON notifications(recipient_user_id);
CREATE INDEX idx_notifications_status ON notifications(status);

CREATE TABLE message_delivery_logs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id     UUID REFERENCES notifications(id),
    channel             VARCHAR(20) NOT NULL,
    provider_message_id VARCHAR(255),
    status              VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                            CHECK (status IN ('PENDING', 'SENT', 'DELIVERED', 'FAILED')),
    error_message       VARCHAR(1000),
    attempted_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_message_delivery_logs_notification_id ON message_delivery_logs(notification_id);

CREATE TABLE email_delivery_logs (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id  UUID REFERENCES notifications(id),
    to_address       VARCHAR(255) NOT NULL,
    subject          VARCHAR(255),
    status           VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                         CHECK (status IN ('PENDING', 'SENT', 'DELIVERED', 'FAILED')),
    error_message    VARCHAR(1000),
    attempted_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_email_delivery_logs_notification_id ON email_delivery_logs(notification_id);

CREATE TABLE print_logs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    invoice_id   UUID REFERENCES invoices(id),
    printed_by   UUID REFERENCES users(id),
    printer_type VARCHAR(20) NOT NULL
                     CHECK (printer_type IN ('ESC_POS_BT', 'ESC_POS_USB', 'QZ_TRAY', 'BROWSER')),
    status       VARCHAR(20) NOT NULL DEFAULT 'SUCCESS'
                     CHECK (status IN ('SUCCESS', 'FAILED')),
    printed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_print_logs_invoice_id ON print_logs(invoice_id);

-- Generic entity-change audit trail (who changed what, old/new value snapshot).
CREATE TABLE audit_logs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_name  VARCHAR(100) NOT NULL,
    entity_id    UUID NOT NULL,
    action       VARCHAR(20) NOT NULL CHECK (action IN ('CREATE', 'UPDATE', 'DELETE')),
    changed_by   UUID REFERENCES users(id),
    changed_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    old_value    JSONB,
    new_value    JSONB
);

CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_name, entity_id);
CREATE INDEX idx_audit_logs_changed_by ON audit_logs(changed_by);
CREATE INDEX idx_audit_logs_changed_at ON audit_logs(changed_at);
