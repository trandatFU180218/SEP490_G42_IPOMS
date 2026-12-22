-- Date indexes of the report queries (dashboards UC-DR-01..05, statistics UC-LL-11 / UC-AC-12 / UC-AC-13). Apply after 21.
--
-- WHY: these queries read one period of a table, but no index starts with the date column, so MySQL scans the whole table.
-- WHAT: one index per date column that EXPLAIN shows in use on the demo data. No data or constraint changes.
-- Run on the selected schema. A second run is a no-op.

DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_22_report_date_indexes$$
CREATE PROCEDURE migrate_22_report_date_indexes()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'qc_inspection' AND index_name = 'idx_qc_inspection_time') THEN
    ALTER TABLE `qc_inspection` ADD INDEX `idx_qc_inspection_time` (`inspected_at`);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'stage_execution' AND index_name = 'idx_stage_execution_completed') THEN
    ALTER TABLE `stage_execution` ADD INDEX `idx_stage_execution_completed` (`completed_at`);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'lab_disposition' AND index_name = 'idx_lab_disposition_decided') THEN
    ALTER TABLE `lab_disposition` ADD INDEX `idx_lab_disposition_decided` (`decided_at`);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'warranty_request' AND index_name = 'idx_warranty_request_requested') THEN
    ALTER TABLE `warranty_request` ADD INDEX `idx_warranty_request_requested` (`requested_at`);
  END IF;
END$$
DELIMITER ;

CALL migrate_22_report_date_indexes();
DROP PROCEDURE migrate_22_report_date_indexes;
