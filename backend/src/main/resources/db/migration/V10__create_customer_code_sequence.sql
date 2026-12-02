-- Backs server-side customer code generation ("Customer code generation" in the spec).
-- A DB sequence avoids the race condition a naive "count existing rows + 1" approach would
-- have under concurrent customer creation.
CREATE SEQUENCE customer_code_seq START WITH 1 INCREMENT BY 1;
