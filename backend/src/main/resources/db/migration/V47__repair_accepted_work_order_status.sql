-- Repair legacy rows where an order was accepted but its workflow status was not advanced.
UPDATE work_order
SET status = '处理中'
WHERE accepted_at IS NOT NULL
  AND status IN ('待接单', '待分派')
  AND deleted = 0;
