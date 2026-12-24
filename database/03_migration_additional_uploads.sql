-- =====================================================================
-- BMSathi Incremental Migration: Additional Uploads Support
-- Safe & idempotent: NEVER drops tables, NEVER deletes or overwrites
-- existing valid records. Run after 01_schema.sql on existing databases.
-- =====================================================================

USE bmsathi;

-- Add nullable `priority` column to `clubs` if missing
SET @col_priority := (
  SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'clubs' AND COLUMN_NAME = 'priority'
);
SET @sql_priority := IF(@col_priority = 0,
  'ALTER TABLE clubs ADD COLUMN priority VARCHAR(40) NULL AFTER instagram_link',
  'SELECT ''clubs.priority already exists'' AS info');
PREPARE stmt1 FROM @sql_priority;
EXECUTE stmt1;
DEALLOCATE PREPARE stmt1;

-- Add nullable `review_notes` column to `clubs` if missing
SET @col_review := (
  SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'clubs' AND COLUMN_NAME = 'review_notes'
);
SET @sql_review := IF(@col_review = 0,
  'ALTER TABLE clubs ADD COLUMN review_notes VARCHAR(500) NULL AFTER priority',
  'SELECT ''clubs.review_notes already exists'' AS info');
PREPARE stmt2 FROM @sql_review;
EXECUTE stmt2;
DEALLOCATE PREPARE stmt2;
