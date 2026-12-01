ALTER TABLE roles ADD COLUMN description VARCHAR(255);
ALTER TABLE permissions ADD COLUMN description VARCHAR(255);

INSERT INTO roles (name, description) VALUES
    ('ADMIN', 'Manages users, roles and application settings'),
    ('MANAGER', 'Supervises the support team and its workload'),
    ('AGENT', 'Handles and resolves support tickets'),
    ('EMPLOYEE', 'Submits and follows their own requests');

INSERT INTO permissions (name, description) VALUES
    ('TICKET_CREATE', 'Create tickets'),
    ('TICKET_READ_OWN', 'View own tickets'),
    ('TICKET_READ_ALL', 'View all tickets'),
    ('TICKET_UPDATE', 'Edit tickets and change their status'),
    ('TICKET_ASSIGN', 'Assign tickets to any agent'),
    ('TICKET_ASSIGN_SELF', 'Take unassigned tickets'),
    ('COMMENT_CREATE', 'Comment on tickets'),
    ('COMMENT_INTERNAL', 'Write and read internal notes'),
    ('INTERVENTION_CREATE', 'Log interventions on tickets'),
    ('DASHBOARD_VIEW', 'View team dashboards'),
    ('USER_READ', 'List users'),
    ('USER_MANAGE', 'Create, edit and disable users'),
    ('ROLE_MANAGE', 'Edit role permissions');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.name = 'ADMIN';

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.name IN (
    'TICKET_CREATE', 'TICKET_READ_OWN', 'TICKET_READ_ALL', 'TICKET_UPDATE', 'TICKET_ASSIGN',
    'TICKET_ASSIGN_SELF', 'COMMENT_CREATE', 'COMMENT_INTERNAL', 'INTERVENTION_CREATE',
    'DASHBOARD_VIEW', 'USER_READ')
WHERE r.name = 'MANAGER';

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.name IN (
    'TICKET_CREATE', 'TICKET_READ_OWN', 'TICKET_READ_ALL', 'TICKET_UPDATE', 'TICKET_ASSIGN_SELF',
    'COMMENT_CREATE', 'COMMENT_INTERNAL', 'INTERVENTION_CREATE', 'USER_READ')
WHERE r.name = 'AGENT';

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.name IN (
    'TICKET_CREATE', 'TICKET_READ_OWN', 'COMMENT_CREATE')
WHERE r.name = 'EMPLOYEE';

CREATE INDEX idx_user_roles_role_id ON user_roles (role_id);
CREATE INDEX idx_role_permissions_permission_id ON role_permissions (permission_id);
