-- The product supports only administrator and maintenance-user roles.
UPDATE users
SET status = 0,
    deleted = 1
WHERE username = 'auditor';

DELETE ur
FROM user_roles ur
JOIN roles r ON r.id = ur.role_id
WHERE r.role_code = 'REVIEWER';

DELETE FROM roles
WHERE role_code = 'REVIEWER';
