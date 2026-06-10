DELETE FROM user_roles
WHERE role_id IN (
    SELECT id FROM roles WHERE role_code = 'REVIEWER'
);

UPDATE users
SET status = 0,
    deleted = 1
WHERE username = 'auditor';
