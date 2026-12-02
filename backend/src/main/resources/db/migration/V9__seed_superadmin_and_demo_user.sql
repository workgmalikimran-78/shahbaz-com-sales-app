-- Dev-only convenience seed: 1 SUPER_ADMIN + 1 SALESMAN, needed to manually verify login
-- and RBAC enforcement locally (see docs/IMPLEMENTATION_PLAN.md verification steps and
-- backend/README.md). Password for both is 'ChangeMe123!' (BCrypt-hashed below, generated
-- with Spring Security's own BCryptPasswordEncoder). This is NOT a production credential:
-- rotate or remove before any non-local environment.

INSERT INTO users (username, email, full_name, password_hash, status)
VALUES ('superadmin', 'superadmin@shahbazcom.local', 'Super Admin',
        '$2a$10$g8KFFRV7CYRCjro8wXx88.cRvJ2Wtp3K50t.Hdm35Vsfv/GwGpGre', 'ACTIVE');

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.username = 'superadmin' AND r.code = 'SUPER_ADMIN';

INSERT INTO users (username, email, full_name, password_hash, status)
VALUES ('demo.salesman', 'demo.salesman@shahbazcom.local', 'Demo Salesman',
        '$2a$10$g8KFFRV7CYRCjro8wXx88.cRvJ2Wtp3K50t.Hdm35Vsfv/GwGpGre', 'ACTIVE');

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.username = 'demo.salesman' AND r.code = 'SALESMAN';
