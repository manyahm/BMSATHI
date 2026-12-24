-- =====================================================================
-- BMSathi Incremental Migration: Widen Scholarship Text Columns
-- Safe & idempotent: NEVER drops tables, NEVER deletes or overwrites
-- existing valid records. Fixes MySQL strict-mode Data truncation errors
-- when importing server/data/Scholarships.xlsx (rows exceed VARCHAR(120)
-- on verification_status [max 146 chars] and VARCHAR(150) on
-- last_date_text [max 237 chars]; start_date_text reaches 95/100 chars).
-- =====================================================================

USE bmsathi;

ALTER TABLE scholarships
  MODIFY COLUMN start_date_text VARCHAR(255) NULL,
  MODIFY COLUMN last_date_text VARCHAR(500) NULL,
  MODIFY COLUMN verification_status VARCHAR(500) NULL;

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'scholarships'
  AND COLUMN_NAME IN ('start_date_text', 'last_date_text', 'verification_status')
ORDER BY ORDINAL_POSITION;
