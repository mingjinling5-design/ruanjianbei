-- Repair legacy rows whose Chinese running status was persisted as mojibake.
-- Hex literals keep this migration independent of the SQL client's encoding.
UPDATE devices
SET running_status = CASE
    WHEN status = 0 THEN CONVERT(0xE5819CE794A8 USING utf8mb4)
    ELSE CONVERT(0xE8BF90E8A18CE4B8AD USING utf8mb4)
END
WHERE running_status IS NULL
   OR TRIM(running_status) = ''
   OR running_status NOT IN (
       CONVERT(0xE8BF90E8A18CE4B8AD USING utf8mb4),
       CONVERT(0xE6A380E4BFAEE4B8AD USING utf8mb4),
       CONVERT(0xE5BC82E5B8B8 USING utf8mb4),
       CONVERT(0xE5819CE794A8 USING utf8mb4)
   );
