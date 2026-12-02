-- Seeds the 6 roles from the spec and a module x action permission matrix.
-- Role-to-permission grants here are a reasonable Phase 1 default (full fine-grained
-- tuning belongs to later phases as each module's real API lands); the only grants this
-- increment's tests depend on are SUPER_ADMIN having everything and SALESMAN NOT having
-- USER:* (see RbacEnforcementIntegrationTest).

INSERT INTO roles (code, name, description) VALUES
    ('SUPER_ADMIN',       'Super Administrator', 'Unrestricted access to all modules and actions.'),
    ('ADMIN',             'Administrator',       'Full operational access, excluding destructive audit/settings actions.'),
    ('SALES_MANAGER',     'Sales Manager',        'Oversees sales operations, customers, and reporting.'),
    ('SALESMAN',          'Salesman',             'Field sales: own customers, sales entry, invoicing, payment collection.'),
    ('ACCOUNTANT',        'Accountant',           'Payments, invoicing, ledger, and financial reporting.'),
    ('INVENTORY_MANAGER', 'Inventory Manager',    'Product catalog, inventory, and warehouse management.');

-- module x action permission matrix (15 modules x 6 actions = 90 permissions)
INSERT INTO permissions (module, action, code, description)
SELECT m.module, a.action, m.module || ':' || a.action,
       a.action || ' access to the ' || m.module || ' module'
FROM unnest(ARRAY['AUTH','USER','ROLE','CUSTOMER','PRODUCT','INVENTORY','WAREHOUSE',
                   'SALES','INVOICE','PAYMENT','LEDGER','REPORT','NOTIFICATION',
                   'SETTINGS','AUDIT']) AS m(module)
CROSS JOIN unnest(ARRAY['CREATE','READ','UPDATE','DELETE','APPROVE','EXPORT']) AS a(action);

-- SUPER_ADMIN: every permission.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p WHERE r.code = 'SUPER_ADMIN';

-- ADMIN: everything except deleting audit logs or company settings.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'ADMIN'
  AND NOT (p.module = 'AUDIT' AND p.action = 'DELETE')
  AND NOT (p.module = 'SETTINGS' AND p.action = 'DELETE');

-- SALES_MANAGER: manage sales-adjacent modules end to end, read-only on inventory/warehouse.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'SALES_MANAGER'
  AND (
    (p.module IN ('CUSTOMER','PRODUCT','SALES','INVOICE','PAYMENT','LEDGER','REPORT')
       AND p.action IN ('CREATE','READ','UPDATE','APPROVE','EXPORT'))
    OR (p.module IN ('INVENTORY','WAREHOUSE','NOTIFICATION') AND p.action = 'READ')
  );

-- SALESMAN: the offline transactional workflow modules only (own customers/sales/invoices/payments),
-- read-only on the product catalog and inventory for cart/pricing lookups.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'SALESMAN'
  AND (
    (p.module IN ('CUSTOMER','SALES','INVOICE','PAYMENT') AND p.action IN ('CREATE','READ','UPDATE'))
    OR (p.module IN ('PRODUCT','INVENTORY','LEDGER') AND p.action = 'READ')
  );

-- ACCOUNTANT: financial modules.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'ACCOUNTANT'
  AND (
    (p.module IN ('PAYMENT','INVOICE','LEDGER','REPORT') AND p.action IN ('CREATE','READ','UPDATE','EXPORT'))
    OR (p.module IN ('CUSTOMER','SALES') AND p.action = 'READ')
  );

-- INVENTORY_MANAGER: catalog and warehouse modules.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.code = 'INVENTORY_MANAGER'
  AND (
    (p.module IN ('PRODUCT','INVENTORY','WAREHOUSE') AND p.action IN ('CREATE','READ','UPDATE','DELETE'))
    OR (p.module = 'REPORT' AND p.action = 'READ')
  );
