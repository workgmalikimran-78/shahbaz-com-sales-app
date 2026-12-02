-- Lets the business configure a single admin mailbox that gets a copy whenever someone manually
-- re-sends an invoice email (see InvoiceApplicationService.sendEmail) - separate from the
-- customer's own email, and separate from the automatic outbox notification on invoice posting.
ALTER TABLE company_settings ADD COLUMN admin_notification_email VARCHAR(255);
