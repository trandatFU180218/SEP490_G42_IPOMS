-- IPOMS Demo 6: gộp các thay đổi DB cho dịch vụ, tính năng đổi màu và dịch vụ cấp đơn.
-- Chạy trên schema đã có ipoms-schema-full.sql và dữ liệu demo hiện tại.
-- Chạy file này một lần theo đúng thứ tự từ trên xuống trước khi khởi động BE mới.
-- Không chạy đồng thời bốn migration rời tương ứng sau khi file này đã chạy.
-- Sao lưu DB trước khi nâng cấp. DDL của MySQL tự commit.

USE ipoms;
SET NAMES utf8mb4;

-- 1. Dịch vụ nhuộm có thể yêu cầu loại tint tương ứng.
ALTER TABLE additional_service
    ADD COLUMN tint_type VARCHAR(20) NULL,
    ADD CONSTRAINT chk_additional_service_tint_type
        CHECK (tint_type IN ('SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO'));

-- 2. Đánh dấu các tính năng đổi màu trong danh mục tròng.
ALTER TABLE color_feature
    ADD COLUMN is_photochromic TINYINT(1) NOT NULL DEFAULT 0;

UPDATE color_feature
SET is_photochromic = 1
WHERE LOWER(TRIM(name)) IN ('a-spin', 'trans', 'light adapt');

-- 3. Lưu các dịch vụ tính theo toàn đơn và cho phép đơn giá ORDER.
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

ALTER TABLE additional_service
    DROP CHECK chk_additional_service_unit,
    ADD CONSTRAINT chk_additional_service_unit
        CHECK (price_unit IN ('PAIR', 'PIECE', 'ORDER'));

-- 4. Rule dịch vụ bắt buộc tròng đổi màu.
ALTER TABLE service_rule
    ADD COLUMN photochromic_required TINYINT(1) NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_service_rule_photochromic
        CHECK (photochromic_required = 0 OR photochromic_allowed = 1);

-- 5. Bổ sung snapshot cho lịch sử AdditionalService.
-- Cần có bảng additional_service_aud từ baseline Envers.
ALTER TABLE additional_service_aud
    ADD COLUMN tint_type VARCHAR(20) NULL;

-- Kiểm tra nhanh sau khi chạy.
SELECT column_name
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name IN ('additional_service', 'color_feature', 'service_rule', 'additional_service_aud')
  AND column_name IN ('tint_type', 'is_photochromic', 'photochromic_required')
ORDER BY table_name, ordinal_position;

SELECT table_name
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name = 'rx_order_service';

SELECT price_unit, COUNT(*) AS service_count
FROM additional_service
GROUP BY price_unit
ORDER BY price_unit;

SELECT name, is_photochromic
FROM color_feature
WHERE is_photochromic = 1
ORDER BY name;
