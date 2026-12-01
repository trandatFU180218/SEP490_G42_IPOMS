-- Chạy trên DB demo sau ipoms-schema-full.sql và ipoms-data-demo.sql.
-- Chạy Migrate_Service_Rule_Photochromic_Required.sql trước file này.
-- Chạy Migrate_Additional_Service_Tint_Type.sql trước file này.
-- Chạy Migrate_Rx_Order_Service.sql trước file này.
-- Chạy thêm Migrate_Color_Feature_Photochromic.sql trước khi khởi động BE mới.
-- mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo2.sql
-- 100001 và 100023 là mã có sẵn. Các mã 990xxx trong file dành riêng cho demo.
-- PAIR tính theo số lượng dòng tròng, PIECE tính theo số mắt, ORDER tính một lần mỗi đơn.
-- BE lọc service_rule theo loại tròng, chiết suất tối thiểu và tính năng đổi màu.
-- Ngưỡng Mcomp theo từng chiết suất hiện được thể hiện trong ghi chú demo.

SET NAMES utf8mb4;

CREATE TEMPORARY TABLE demo2_additional_service (
    service_code CHAR(6) PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    service_group_id BIGINT NOT NULL,
    retail_price DECIMAL(15, 0) NOT NULL,
    price_unit VARCHAR(10) NOT NULL,
    is_mandatory_over_limit TINYINT NOT NULL,
    is_mirror_coating TINYINT NOT NULL,
    note VARCHAR(255) NOT NULL
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

INSERT INTO demo2_additional_service VALUES
    ('100001', 'Nhuộm màu Mono-tone', 1, 300000, 'PAIR', 0, 0,
     'Không dùng cùng tròng đổi màu. Với Solid/Gradient, nhập độ đậm (0–100%) và chọn màu.'),
    ('990101', 'Nhuộm màu Gradient', 1, 550000, 'PAIR', 0, 0,
     'Không dùng cùng tròng đổi màu. Với Solid/Gradient, nhập độ đậm (0–100%) và chọn màu.'),
    ('100023', 'Phủ tráng gương', 2, 1500000, 'PAIR', 0, 1,
     'Nhập màu tráng gương khi chọn dịch vụ.'),
    ('990102', 'Đánh mỏng rìa SMART THIN', 2, 340000, 'PIECE', 0, 0,
     'Chỉ áp dụng cho tròng đơn. Mcomp tham chiếu: 1.60 −20; 1.67 −22; 1.74 −24.'),
    ('990104', 'Phụ phí SMART THIN vượt dải Mcomp', 2, 250000, 'PIECE', 0, 0,
     'Ngưỡng Mcomp tham chiếu: 1.60 dưới −20; 1.67 dưới −22; 1.74 dưới −24.'),
    ('990105', 'Phủ Blue Relax cho Tròng đổi màu', 2, 500000, 'PAIR', 0, 0,
     'Dành cho tròng đổi màu.'),
    ('990106', 'Đánh vượt thông số Kỹ thuật', 2, 275000, 'PIECE', 1, 0,
     'Hệ thống thêm khi mắt vượt giới hạn kỹ thuật và người đặt xác nhận. Tính theo số mắt vượt.'),
    ('990107', 'Phí đánh gấp', 2, 500000, 'ORDER', 0, 0,
     'Tính một lần cho cả đơn và cộng sau chiết khấu.');

START TRANSACTION;

-- Cập nhật tại chỗ theo mã để giữ ID và các khóa ngoại của dữ liệu demo.
UPDATE additional_service AS service
JOIN demo2_additional_service AS demo ON demo.service_code = service.service_code
SET service.name = demo.name,
    service.service_group_id = demo.service_group_id,
    service.retail_price = demo.retail_price,
    service.price_unit = demo.price_unit,
    service.is_mandatory_over_limit = demo.is_mandatory_over_limit,
    service.is_mirror_coating = demo.is_mirror_coating,
    service.note = demo.note,
    service.status = 'ACTIVE';

INSERT INTO additional_service (
    service_code, name, service_group_id, retail_price, price_unit,
    is_mandatory_over_limit, is_mirror_coating, note, status
)
SELECT demo.service_code, demo.name, demo.service_group_id, demo.retail_price, demo.price_unit,
       demo.is_mandatory_over_limit, demo.is_mirror_coating, demo.note, 'ACTIVE'
FROM demo2_additional_service AS demo
LEFT JOIN additional_service AS service ON service.service_code = demo.service_code
WHERE service.id IS NULL
ORDER BY demo.service_code;

-- Nhuộm dùng với mọi loại tròng thường. SMART THIN dùng cho tròng đơn từ 1.60.
INSERT INTO service_rule (
    additional_service_id, lens_type_id, min_index_value, photochromic_allowed
)
SELECT service.id, lens_type.id, demo.min_index_value, demo.photochromic_allowed
FROM additional_service AS service
JOIN (
    SELECT '100001' AS service_code, NULL AS lens_type_code,
           CAST(NULL AS DECIMAL(3,2)) AS min_index_value, 0 AS photochromic_allowed
    UNION ALL SELECT '990101', NULL, NULL, 0
    UNION ALL SELECT '990102', 'SV', 1.60, 1
    UNION ALL SELECT '990104', 'SV', 1.60, 1
) AS demo ON demo.service_code = service.service_code
LEFT JOIN lens_type ON lens_type.code = demo.lens_type_code
WHERE (demo.lens_type_code IS NULL OR lens_type.id IS NOT NULL)
  AND NOT EXISTS (
      SELECT 1
      FROM service_rule AS rule
      WHERE rule.additional_service_id = service.id
        AND rule.lens_type_id <=> lens_type.id
        AND rule.min_index_value <=> demo.min_index_value
        AND rule.photochromic_allowed = demo.photochromic_allowed
  );

INSERT INTO service_rule (
    additional_service_id, photochromic_allowed, photochromic_required
)
SELECT id, 1, 1
FROM additional_service
WHERE service_code = '990105'
  AND NOT EXISTS (
      SELECT 1
      FROM service_rule
      WHERE additional_service_id = additional_service.id
        AND lens_type_id IS NULL
        AND min_index_value IS NULL
        AND photochromic_allowed = 1
        AND photochromic_required = 1
  );

UPDATE additional_service
SET tint_type = CASE service_code
    WHEN '100001' THEN 'SOLID'
    WHEN '990101' THEN 'GRADIENT'
END
WHERE service_code IN ('100001', '990101');

COMMIT;

SELECT service.id, service.service_code, service.name, service.retail_price,
       service.price_unit, service.is_mandatory_over_limit, service.is_mirror_coating
FROM additional_service AS service
JOIN demo2_additional_service AS demo ON demo.service_code = service.service_code
ORDER BY service.id;

SELECT service.service_code, lens_type.code AS lens_type_code,
       rule.min_index_value, rule.photochromic_allowed, rule.photochromic_required
FROM service_rule AS rule
JOIN additional_service AS service ON service.id = rule.additional_service_id
JOIN demo2_additional_service AS demo ON demo.service_code = service.service_code
LEFT JOIN lens_type ON lens_type.id = rule.lens_type_id
ORDER BY service.service_code, rule.id;

DROP TEMPORARY TABLE demo2_additional_service;
