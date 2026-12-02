-- Backs server-side authoritative numbering for sales/invoices/payments (Phase 5). Per
-- docs/DATABASE_DESIGN.md §1: a client-generated id (UUID PK, or Phase 6's
-- client_transaction_id) is NEVER treated as the official number - these sequences are the
-- only source of sale_number/invoice_number/payment_number, same pattern as V10's
-- customer_code_seq.
CREATE SEQUENCE sale_number_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE invoice_number_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE payment_number_seq START WITH 1 INCREMENT BY 1;
