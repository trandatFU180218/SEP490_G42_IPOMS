-- =====================================================================================
-- IPOMS - DEMO 5: unified warranty flow (every warranty request is reworked on a new "-BH" order).
-- Run after : ipoms-data-demo4.sql, or on any DB that already has migrations 14 and 15. Back up first.
-- Content   : schema change only, no data. Safe to run again.
-- Load      : mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo5.sql
--             (Workbench: set the target schema as default schema before running.)
-- =====================================================================================
--
-- WHY (file 00 §5 update 03/12/2026):
-- * One warranty request can own several production jobs: a "-BH" order cancelled before production
--   and then a "-BH2" order released again, or a QC remake while the warranty rework is produced.
--   The unique key on production_job.warranty_request_id blocks both.
-- * A request rejected by QC (processing_status = REJECTED) is final and must not block a new request
--   on the same lens and eye; open_key only excluded CLOSED.
-- WHAT: replace uq_production_job_warranty by a plain index (kept for the foreign key);
-- recompute warranty_request.open_key so that REJECTED is no longer open.
-- A second run is a no-op. After it the schema equals docs/db/ipoms-schema-full.sql.
DELIMITER $$
DROP PROCEDURE IF EXISTS migrate_16_warranty_unified_bh$$
CREATE PROCEDURE migrate_16_warranty_unified_bh()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics
                 WHERE table_schema = DATABASE() AND table_name = 'production_job'
                   AND index_name = 'idx_production_job_warranty') THEN
    ALTER TABLE `production_job`
      ADD KEY `idx_production_job_warranty` (`warranty_request_id`);
  END IF;

  IF EXISTS (SELECT 1 FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'production_job'
               AND index_name = 'uq_production_job_warranty') THEN
    ALTER TABLE `production_job` DROP INDEX `uq_production_job_warranty`;
  END IF;

  IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                 WHERE table_schema = DATABASE() AND table_name = 'warranty_request'
                   AND column_name = 'open_key'
                   AND generation_expression LIKE '%REJECTED%') THEN
    ALTER TABLE `warranty_request` DROP INDEX `uq_warranty_request_open`;
    ALTER TABLE `warranty_request`
      MODIFY COLUMN `open_key` varchar(30) GENERATED ALWAYS AS (
        (case when ((`request_status` in (_utf8mb4'SUBMITTED',_utf8mb4'ACCEPTED'))
                    and ((`processing_status` is null)
                         or (`processing_status` not in (_utf8mb4'CLOSED',_utf8mb4'REJECTED'))))
              then concat(`order_item_id`,_utf8mb4':',`eye`) end)) STORED;
    ALTER TABLE `warranty_request` ADD UNIQUE KEY `uq_warranty_request_open` (`open_key`);
  END IF;
END$$
DELIMITER ;

CALL migrate_16_warranty_unified_bh();
DROP PROCEDURE migrate_16_warranty_unified_bh;
