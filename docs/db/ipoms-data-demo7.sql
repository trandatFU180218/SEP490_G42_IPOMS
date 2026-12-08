-- =====================================================================================
-- IPOMS DEMO 7 - đồng bộ database cho bản web
-- =====================================================================================
-- Chạy sau ipoms-schema-full.sql và ipoms-data-demo.sql ... ipoms-data-demo5.sql.
-- File này thay cho việc phải chạy riêng các migration service/order của Demo 6,
-- migration 14 (dealer phone + nhiều đơn bảo hành), migration 15 (tròng cũ),
-- và migration soft-delete warranty_ticket.
-- Có thể chạy lại: phần DDL được kiểm tra trước, phần dữ liệu dùng UPDATE/NOT EXISTS.
-- Không chứa mật khẩu/token và không xoá dữ liệu nghiệp vụ hiện có.
-- mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo7.sql

USE ipoms;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;

DELIMITER $$
DROP PROCEDURE IF EXISTS ipoms_demo7_schema$$
CREATE PROCEDURE ipoms_demo7_schema()
BEGIN
    -- Dịch vụ nhuộm cần biết loại tint mà form phải thu thập.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'additional_service'
          AND column_name = 'tint_type'
    ) THEN
        ALTER TABLE additional_service ADD COLUMN tint_type VARCHAR(20) NULL AFTER is_mirror_coating;
    END IF;

    -- CS/Lab note is separate from the dealer's original description.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'warranty_request'
          AND column_name = 'cs_note'
    ) THEN
        ALTER TABLE warranty_request ADD COLUMN cs_note VARCHAR(255) NULL AFTER description;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE() AND table_name = 'additional_service'
          AND constraint_name = 'chk_additional_service_tint_type'
    ) THEN
        ALTER TABLE additional_service ADD CONSTRAINT chk_additional_service_tint_type
            CHECK (tint_type IN ('SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO'));
    END IF;

    -- Đánh dấu các tính năng đổi màu trong danh mục tròng.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'color_feature'
          AND column_name = 'is_photochromic'
    ) THEN
        ALTER TABLE color_feature ADD COLUMN is_photochromic TINYINT(1) NOT NULL DEFAULT 0;
    END IF;

    -- Bảng nối dành cho dịch vụ tính một lần theo toàn đơn.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = DATABASE() AND table_name = 'rx_order_service'
    ) THEN
        CREATE TABLE rx_order_service (
            rx_order_id BIGINT NOT NULL,
            additional_service_id BIGINT NOT NULL,
            unit_price DECIMAL(15, 0) NOT NULL,
            PRIMARY KEY (rx_order_id, additional_service_id),
            CONSTRAINT fk_rx_order_service_order
                FOREIGN KEY (rx_order_id) REFERENCES rx_order (id),
            CONSTRAINT fk_rx_order_service_catalog
                FOREIGN KEY (additional_service_id) REFERENCES additional_service (id),
            CONSTRAINT chk_rx_order_service_price CHECK (unit_price >= 0)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
    END IF;

    -- Cho phép thêm dịch vụ có đơn vị ORDER (ví dụ phí đánh gấp).
    IF EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE() AND table_name = 'additional_service'
          AND constraint_name = 'chk_additional_service_unit'
    ) THEN
        ALTER TABLE additional_service DROP CHECK chk_additional_service_unit;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE() AND table_name = 'additional_service'
          AND constraint_name = 'chk_additional_service_unit'
    ) THEN
        ALTER TABLE additional_service ADD CONSTRAINT chk_additional_service_unit
            CHECK (price_unit IN ('PAIR', 'PIECE', 'ORDER'));
    END IF;

    -- Rule có thể bắt buộc tròng đổi màu.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'service_rule'
          AND column_name = 'photochromic_required'
    ) THEN
        ALTER TABLE service_rule ADD COLUMN photochromic_required TINYINT(1) NOT NULL DEFAULT 0;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_schema = DATABASE() AND table_name = 'service_rule'
          AND constraint_name = 'chk_service_rule_photochromic'
    ) THEN
        ALTER TABLE service_rule ADD CONSTRAINT chk_service_rule_photochromic
            CHECK (photochromic_required = 0 OR photochromic_allowed = 1);
    END IF;

    -- Envers phải lưu cả tint_type khi service bị sửa.
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = DATABASE() AND table_name = 'additional_service_aud'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'additional_service_aud'
          AND column_name = 'tint_type'
    ) THEN
        ALTER TABLE additional_service_aud ADD COLUMN tint_type VARCHAR(20) NULL AFTER is_mirror_coating;
    END IF;

    -- Bù các thay đổi warranty mà các bản DB web cũ thường chưa có.
    -- 14: một số điện thoại chỉ thuộc một đại lý; một request có thể có nhiều đơn -BH.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = 'dealer'
          AND index_name = 'uq_dealer_phone'
    ) THEN
        IF EXISTS (
            SELECT 1 FROM dealer GROUP BY phone HAVING COUNT(*) > 1
        ) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Demo7: dealer.phone bị trùng; hãy xử lý dữ liệu trước khi chạy lại.';
        END IF;
        ALTER TABLE dealer ADD CONSTRAINT uq_dealer_phone UNIQUE (phone);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = 'rx_order'
          AND index_name = 'idx_rx_order_warranty_request'
    ) THEN
        ALTER TABLE rx_order ADD INDEX idx_rx_order_warranty_request (warranty_request_id);
    END IF;
    IF EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = 'rx_order'
          AND index_name = 'uq_rx_order_warranty_request'
    ) THEN
        ALTER TABLE rx_order DROP INDEX uq_rx_order_warranty_request;
    END IF;

    -- 15: lưu lý do QC yêu cầu tròng cũ và người/thời điểm CS nhận tròng.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'warranty_request'
          AND column_name = 'physical_lens_reason'
    ) THEN
        ALTER TABLE warranty_request
            ADD COLUMN physical_lens_reason VARCHAR(500) NULL AFTER old_lens_status,
            ADD COLUMN physical_lens_requested_by BIGINT NULL AFTER physical_lens_reason,
            ADD COLUMN physical_lens_requested_at DATETIME NULL AFTER physical_lens_requested_by,
            ADD COLUMN old_lens_received_by BIGINT NULL AFTER physical_lens_requested_at,
            ADD COLUMN old_lens_received_at DATETIME NULL AFTER old_lens_received_by,
            ADD KEY fk_warranty_request_physical_lens_by (physical_lens_requested_by),
            ADD KEY fk_warranty_request_old_lens_received_by (old_lens_received_by),
            ADD CONSTRAINT fk_warranty_request_physical_lens_by
                FOREIGN KEY (physical_lens_requested_by) REFERENCES user_account (id),
            ADD CONSTRAINT fk_warranty_request_old_lens_received_by
                FOREIGN KEY (old_lens_received_by) REFERENCES user_account (id);
    END IF;

    -- UC-CS-07: xoá ticket theo soft-delete, không mất lịch sử bảo hành.
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'warranty_ticket'
          AND column_name = 'deleted_at'
    ) THEN
        ALTER TABLE warranty_ticket
            ADD COLUMN deleted_at DATETIME NULL,
            ADD COLUMN deleted_by BIGINT NULL,
            ADD COLUMN delete_reason VARCHAR(255) NULL,
            ADD COLUMN active_rx_order_id BIGINT
                GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL THEN rx_order_id ELSE NULL END) STORED,
            ADD INDEX idx_warranty_ticket_rx_order (rx_order_id),
            ADD UNIQUE INDEX uq_warranty_ticket_active_order (active_rx_order_id),
            ADD CONSTRAINT fk_warranty_ticket_deleted_by
                FOREIGN KEY (deleted_by) REFERENCES user_account (id),
            ADD CONSTRAINT chk_warranty_ticket_delete_metadata CHECK (
                (deleted_at IS NULL AND deleted_by IS NULL AND delete_reason IS NULL)
                OR (deleted_at IS NOT NULL AND deleted_by IS NOT NULL
                    AND delete_reason IS NOT NULL AND CHAR_LENGTH(TRIM(delete_reason)) > 0)
            );
    END IF;
    IF EXISTS (
        SELECT 1 FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = 'warranty_ticket'
          AND index_name = 'uq_warranty_ticket_order'
    ) THEN
        ALTER TABLE warranty_ticket DROP INDEX uq_warranty_ticket_order;
    END IF;
END$$
DELIMITER ;

CALL ipoms_demo7_schema();
DROP PROCEDURE ipoms_demo7_schema;

START TRANSACTION;

-- Danh mục dịch vụ dùng cho màn tạo đơn và các rule tương ứng.
-- ON DUPLICATE KEY UPDATE giúp bản web tự bổ sung các mã còn thiếu mà không đổi ID
-- của dịch vụ đã được dùng trong order_item_service/price_list_item.
INSERT INTO additional_service (
    service_code, name, service_group_id, retail_price, price_unit,
    is_mandatory_over_limit, is_mirror_coating, tint_type, note, status
) VALUES
    ('100001', 'Nhuộm màu Mono-tone', 1, 300000, 'PAIR', 0, 0, 'SOLID', 'Không dùng cùng tròng đổi màu; nhập độ đậm và màu.', 'ACTIVE'),
    ('990101', 'Nhuộm màu Gradient', 1, 550000, 'PAIR', 0, 0, 'GRADIENT', 'Không dùng cùng tròng đổi màu; nhập độ đậm và màu.', 'ACTIVE'),
    ('100023', 'Phủ tráng gương', 2, 1500000, 'PAIR', 0, 1, NULL, 'Nhập màu tráng gương khi chọn dịch vụ.', 'ACTIVE'),
    ('990102', 'Đánh mỏng rìa SMART THIN', 2, 340000, 'PIECE', 0, 0, NULL, 'Chỉ áp dụng cho tròng đơn; tính theo số mắt.', 'ACTIVE'),
    ('990104', 'Phụ phí SMART THIN vượt dải Mcomp', 2, 250000, 'PIECE', 0, 0, NULL, 'Tính theo số mắt vượt Mcomp của SMART THIN.', 'ACTIVE'),
    ('990105', 'Phủ Blue Relax cho Tròng đổi màu', 2, 500000, 'PAIR', 0, 0, NULL, 'Chỉ áp dụng cho tròng đổi màu.', 'ACTIVE'),
    ('990106', 'Đánh vượt thông số Kỹ thuật', 2, 275000, 'PIECE', 1, 0, NULL, 'Hệ thống thêm khi vượt giới hạn kỹ thuật và đã xác nhận.', 'ACTIVE'),
    ('990107', 'Phí đánh gấp', 2, 500000, 'ORDER', 0, 0, NULL, 'Tính một lần cho cả đơn, không áp dụng chiết khấu.', 'ACTIVE')
ON DUPLICATE KEY UPDATE
    name = VALUES(name), service_group_id = VALUES(service_group_id),
    retail_price = VALUES(retail_price), price_unit = VALUES(price_unit),
    is_mandatory_over_limit = VALUES(is_mandatory_over_limit),
    is_mirror_coating = VALUES(is_mirror_coating), tint_type = VALUES(tint_type),
    note = VALUES(note), status = 'ACTIVE';

UPDATE additional_service SET
    name = CASE service_code
        WHEN '100001' THEN 'Nhuộm màu Mono-tone'
        WHEN '990101' THEN 'Nhuộm màu Gradient'
        WHEN '100023' THEN 'Phủ tráng gương'
        WHEN '990102' THEN 'Đánh mỏng rìa SMART THIN'
        WHEN '990104' THEN 'Phụ phí SMART THIN vượt dải Mcomp'
        WHEN '990105' THEN 'Phủ Blue Relax cho Tròng đổi màu'
        WHEN '990106' THEN 'Đánh vượt thông số Kỹ thuật'
        WHEN '990107' THEN 'Phí đánh gấp'
    END,
    retail_price = CASE service_code
        WHEN '100001' THEN 300000 WHEN '990101' THEN 550000 WHEN '100023' THEN 1500000
        WHEN '990102' THEN 340000 WHEN '990104' THEN 250000 WHEN '990105' THEN 500000
        WHEN '990106' THEN 275000 WHEN '990107' THEN 500000 ELSE retail_price END,
    price_unit = CASE service_code
        WHEN '990102' THEN 'PIECE' WHEN '990104' THEN 'PIECE' WHEN '990106' THEN 'PIECE'
        WHEN '990107' THEN 'ORDER' ELSE 'PAIR' END,
    is_mandatory_over_limit = IF(service_code = '990106', 1, 0),
    is_mirror_coating = IF(service_code = '100023', 1, 0),
    tint_type = CASE service_code WHEN '100001' THEN 'SOLID' WHEN '990101' THEN 'GRADIENT' ELSE tint_type END,
    note = CASE service_code
        WHEN '100001' THEN 'Không dùng cùng tròng đổi màu; nhập độ đậm và màu.'
        WHEN '990101' THEN 'Không dùng cùng tròng đổi màu; nhập độ đậm và màu.'
        WHEN '100023' THEN 'Nhập màu tráng gương khi chọn dịch vụ.'
        WHEN '990102' THEN 'Chỉ áp dụng cho tròng đơn; tính theo số mắt.'
        WHEN '990104' THEN 'Tính theo số mắt vượt Mcomp của SMART THIN.'
        WHEN '990105' THEN 'Chỉ áp dụng cho tròng đổi màu.'
        WHEN '990106' THEN 'Hệ thống thêm khi vượt giới hạn kỹ thuật và đã xác nhận.'
        WHEN '990107' THEN 'Tính một lần cho cả đơn, không áp dụng chiết khấu.'
        ELSE note END,
    status = 'ACTIVE'
WHERE service_code IN ('100001','990101','100023','990102','990104','990105','990106','990107');

UPDATE color_feature
SET is_photochromic = 1
WHERE LOWER(TRIM(name)) IN ('a-spin', 'trans', 'light adapt');

UPDATE service_rule r
JOIN additional_service s ON s.id = r.additional_service_id
SET r.photochromic_required = 1, r.photochromic_allowed = 1
WHERE s.service_code = '990105';

INSERT INTO service_rule (additional_service_id, lens_type_id, min_index_value, photochromic_allowed, photochromic_required)
SELECT s.id, lt.id, x.min_index_value, x.photochromic_allowed, x.photochromic_required
FROM (
    SELECT '100001' service_code, NULL lens_type_code, NULL min_index_value, 0 photochromic_allowed, 0 photochromic_required
    UNION ALL SELECT '990101', NULL, NULL, 0, 0
    UNION ALL SELECT '990102', 'SV', 1.60, 1, 0
    UNION ALL SELECT '990104', 'SV', 1.60, 1, 0
    UNION ALL SELECT '990105', NULL, NULL, 1, 1
) x
JOIN additional_service s ON s.service_code = x.service_code
LEFT JOIN lens_type lt ON lt.code = x.lens_type_code
WHERE NOT EXISTS (
    SELECT 1 FROM service_rule old
    WHERE old.additional_service_id = s.id
      AND old.lens_type_id <=> lt.id
      AND old.min_index_value <=> x.min_index_value
      AND old.photochromic_allowed = x.photochromic_allowed
      AND old.photochromic_required = x.photochromic_required
);

COMMIT;

-- Kiểm tra sau deploy: nếu các truy vấn này trả đúng, BE mới có đủ cấu hình Demo 7.
SELECT service_code, name, retail_price, price_unit, tint_type,
       is_mandatory_over_limit, is_mirror_coating, status
FROM additional_service
WHERE service_code IN ('100001','990101','100023','990102','990104','990105','990106','990107')
ORDER BY service_code;

SELECT s.service_code, lt.code AS lens_type_code, r.min_index_value,
       r.photochromic_allowed, r.photochromic_required
FROM service_rule r
JOIN additional_service s ON s.id = r.additional_service_id
LEFT JOIN lens_type lt ON lt.id = r.lens_type_id
WHERE s.service_code IN ('100001','990101','990102','990104','990105')
ORDER BY s.service_code, r.id;

SELECT table_name FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'rx_order_service';
