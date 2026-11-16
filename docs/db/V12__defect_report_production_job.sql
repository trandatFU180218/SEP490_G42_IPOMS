-- =====================================================================
-- IPOMS - Migration V12: Defect Report linked to ProductionJob + Eye
-- =====================================================================

USE `ipoms`;

-- 1. Add production_job_id column if not exists
SET @col_exists = (SELECT COUNT(*) FROM information_schema.columns 
    WHERE table_schema = 'ipoms' AND table_name = 'defect_report' AND column_name = 'production_job_id');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE `defect_report` ADD COLUMN `production_job_id` BIGINT NULL AFTER `id`', 'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. Migrate existing data: populate production_job_id from job_lens if job_lens_id exists
SET @has_job_lens_id = (SELECT COUNT(*) FROM information_schema.columns 
    WHERE table_schema = 'ipoms' AND table_name = 'defect_report' AND column_name = 'job_lens_id');
SET @sql = IF(@has_job_lens_id > 0, 
    'UPDATE `defect_report` dr JOIN `job_lens` jl ON jl.id = dr.job_lens_id SET dr.production_job_id = jl.production_job_id WHERE dr.production_job_id IS NULL', 
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3. Set fallback production_job_id for any orphan rows
UPDATE `defect_report` SET `production_job_id` = 1 WHERE `production_job_id` IS NULL;

-- 4. Alter production_job_id to NOT NULL
ALTER TABLE `defect_report` MODIFY COLUMN `production_job_id` BIGINT NOT NULL;

-- 5. Add Foreign Key for production_job_id if not exists
SET @fk_exists = (SELECT COUNT(*) FROM information_schema.table_constraints 
    WHERE constraint_schema = 'ipoms' AND table_name = 'defect_report' AND constraint_name = 'fk_defect_report_production_job');
SET @sql = IF(@fk_exists = 0, 
    'ALTER TABLE `defect_report` ADD CONSTRAINT `fk_defect_report_production_job` FOREIGN KEY (`production_job_id`) REFERENCES `production_job` (`id`)', 
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 6. Drop old foreign key fk_defect_report_job_lens and column job_lens_id
SET @old_fk = (SELECT COUNT(*) FROM information_schema.table_constraints 
    WHERE constraint_schema = 'ipoms' AND table_name = 'defect_report' AND constraint_name = 'fk_defect_report_job_lens');
SET @sql = IF(@old_fk > 0, 'ALTER TABLE `defect_report` DROP FOREIGN KEY `fk_defect_report_job_lens`', 'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @has_job_lens_col = (SELECT COUNT(*) FROM information_schema.columns 
    WHERE table_schema = 'ipoms' AND table_name = 'defect_report' AND column_name = 'job_lens_id');
SET @sql = IF(@has_job_lens_col > 0, 'ALTER TABLE `defect_report` DROP COLUMN `job_lens_id`', 'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 7. Standardize eye column: NOT NULL, CHECK IN ('R','L','BOTH')
UPDATE `defect_report` SET `eye` = 'BOTH' WHERE `eye` IS NULL OR `eye` = '';
ALTER TABLE `defect_report` MODIFY COLUMN `eye` VARCHAR(4) NOT NULL;

SET @chk_exists = (SELECT COUNT(*) FROM information_schema.table_constraints 
    WHERE constraint_schema = 'ipoms' AND table_name = 'defect_report' AND constraint_name = 'chk_defect_report_eye');
SET @sql = IF(@chk_exists = 0, 'ALTER TABLE `defect_report` ADD CONSTRAINT `chk_defect_report_eye` CHECK (`eye` IN (\'R\', \'L\', \'BOTH\'))', 'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
