-- IPOMS demo 8
-- Bổ sung phần schema còn thiếu khi database đã chạy demo7 nhưng
-- warranty_request đã có physical_lens_reason mà chưa có cột theo dõi nhận tròng cũ.
-- File idempotent: có thể chạy lại an toàn.

SET @stmt = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'warranty_request' AND column_name = 'physical_lens_reason'),
    'ALTER TABLE warranty_request ADD COLUMN physical_lens_reason VARCHAR(500) NULL',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'warranty_request' AND column_name = 'physical_lens_requested_by'),
    'ALTER TABLE warranty_request ADD COLUMN physical_lens_requested_by BIGINT NULL',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'warranty_request' AND column_name = 'physical_lens_requested_at'),
    'ALTER TABLE warranty_request ADD COLUMN physical_lens_requested_at DATETIME NULL',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'warranty_request'
          AND column_name = 'old_lens_received_by'
    ),
    'ALTER TABLE warranty_request ADD COLUMN old_lens_received_by BIGINT NULL',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'warranty_request' AND index_name = 'fk_warranty_request_physical_lens_by'),
    'ALTER TABLE warranty_request ADD KEY fk_warranty_request_physical_lens_by (physical_lens_requested_by)',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.table_constraints WHERE constraint_schema = DATABASE() AND table_name = 'warranty_request' AND constraint_name = 'fk_warranty_request_physical_lens_by' AND constraint_type = 'FOREIGN KEY'),
    'ALTER TABLE warranty_request ADD CONSTRAINT fk_warranty_request_physical_lens_by FOREIGN KEY (physical_lens_requested_by) REFERENCES user_account (id)',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'warranty_request'
          AND column_name = 'old_lens_received_at'
    ),
    'ALTER TABLE warranty_request ADD COLUMN old_lens_received_at DATETIME NULL',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = 'warranty_request'
          AND index_name = 'fk_warranty_request_old_lens_received_by'
    ),
    'ALTER TABLE warranty_request ADD KEY fk_warranty_request_old_lens_received_by (old_lens_received_by)',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

SET @stmt = IF(
    NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE()
          AND table_name = 'warranty_request'
          AND constraint_name = 'fk_warranty_request_old_lens_received_by'
          AND constraint_type = 'FOREIGN KEY'
    ),
    'ALTER TABLE warranty_request ADD CONSTRAINT fk_warranty_request_old_lens_received_by FOREIGN KEY (old_lens_received_by) REFERENCES user_account (id)',
    'SELECT 1'
);
PREPARE s FROM @stmt; EXECUTE s; DEALLOCATE PREPARE s;

-- Không chèn dữ liệu nghiệp vụ mới; các cột mới để NULL cho các request demo cũ.
-- Sau khi chạy file này, restart backend rồi gọi lại /api/v1/approval-requests.
