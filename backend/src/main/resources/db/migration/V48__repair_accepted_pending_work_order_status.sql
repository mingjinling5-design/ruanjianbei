-- An older acceptance path could persist accepted_at while leaving the
-- employee-facing status at 待处理. The acceptance timestamp is authoritative.
UPDATE work_order
SET status = '处理中'
WHERE accepted_at IS NOT NULL
  AND status IN ('待接单', '待分派', '待处理')
  AND deleted = 0;
