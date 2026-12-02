-- Phase 7 gap found while wiring WhatsApp delivery: message_delivery_logs had no column
-- recording which phone number a message was actually sent to (email_delivery_logs already
-- has the equivalent to_address). Without this, a failed/successful WhatsApp send would be
-- unauditable - no way to tell which customer number was contacted.
ALTER TABLE message_delivery_logs ADD COLUMN to_number VARCHAR(30);
