DELETE FROM knowledge_libraries
WHERE created_by IS NULL;

UPDATE devices
SET status = 0,
    deleted = 1
WHERE device_code IN ('DX-2025', 'RB-410', 'VF-800');

DELETE FROM user_roles
WHERE user_id IN (
    SELECT id FROM users WHERE username IN ('auditor', 'worker')
);

UPDATE users
SET status = 0,
    deleted = 1
WHERE username IN ('auditor', 'worker');
