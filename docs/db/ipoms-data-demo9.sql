-- IPOMS demo 9
-- Cập nhật schema cho luồng Rework không ghi đè lịch sử (DR-11) và Remake theo từng mắt (R / L / BOTH):
--   1. lab_disposition: thêm cột eye (R / L / BOTH) để Lab Leader chọn phạm vi mắt cần Rework / Remake.
--   2. stage_execution: thêm cột eye (R / L / BOTH, mặc định BOTH) và lab_disposition_id (FK -> lab_disposition.id,
--      nullable, có giá trị khi là bản ghi thuộc vòng Rework).
-- File idempotent: có thể chạy lại an toàn.

-- 1. lab_disposition.eye
SET @need_backfill_disp_eye = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'lab_disposition'
          AND column_name = 'eye'
    ),
    1,
    0
);

SET @stmt = IF(
    @need_backfill_disp_eye = 1,
    'ALTER TABLE lab_disposition ADD COLUMN eye VARCHAR(10) NOT NULL DEFAULT ''BOTH'' AFTER decision',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    @need_backfill_disp_eye = 1,
    'UPDATE lab_disposition ld JOIN defect_report dr ON dr.id = ld.defect_report_id SET ld.eye = UPPER(TRIM(dr.eye)) WHERE UPPER(TRIM(dr.eye)) IN (''R'', ''L'', ''BOTH'')',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'lab_disposition'
          AND constraint_name = 'chk_lab_disposition_eye'
          AND constraint_type = 'CHECK'
    ),
    'ALTER TABLE lab_disposition ADD CONSTRAINT chk_lab_disposition_eye CHECK (eye IN (''R'', ''L'', ''BOTH''))',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

-- 2. stage_execution.eye
SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'stage_execution'
          AND column_name = 'eye'
    ),
    'ALTER TABLE stage_execution ADD COLUMN eye VARCHAR(10) NOT NULL DEFAULT ''BOTH'' AFTER seq',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'stage_execution'
          AND constraint_name = 'chk_stage_execution_eye'
          AND constraint_type = 'CHECK'
    ),
    'ALTER TABLE stage_execution ADD CONSTRAINT chk_stage_execution_eye CHECK (eye IN (''R'', ''L'', ''BOTH''))',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

-- 3. stage_execution.lab_disposition_id
SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'stage_execution'
          AND column_name = 'lab_disposition_id'
    ),
    'ALTER TABLE stage_execution ADD COLUMN lab_disposition_id BIGINT NULL AFTER is_rework',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'stage_execution'
          AND index_name = 'idx_stage_execution_disposition'
    ),
    'ALTER TABLE stage_execution ADD KEY idx_stage_execution_disposition (lab_disposition_id)',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'stage_execution'
          AND constraint_name = 'fk_stage_execution_lab_disposition'
          AND constraint_type = 'FOREIGN KEY'
    ),
    'ALTER TABLE stage_execution ADD CONSTRAINT fk_stage_execution_lab_disposition FOREIGN KEY (lab_disposition_id) REFERENCES lab_disposition (id)',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;
