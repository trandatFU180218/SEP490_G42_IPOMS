USE `ipoms`;

-- =============================================================================
-- SEED DATA: RX ORDER WITH STATUS 'RECEIVED' (ID: 202)
-- Sửa đổi phù hợp với Schema V11 & Business Rules mới (GBR-CM-16, GBR-LL-10)
-- =============================================================================

-- 1. Cập nhật mã đơn chuẩn GBR-CM-16: {DealerCode}_{BranchCode}-{YYMM}-{Seq}
UPDATE `rx_order`
SET `order_code` = 'DLR-HN-001_CN-01-2611-001'
WHERE `id` = 201;

-- 2. Đảm bảo Counter Code Sequence cho ORDER đạt seq = 2
INSERT INTO `code_sequence` (`code_type`, `period`, `last_seq`)
VALUES ('ORDER', DATE_FORMAT(NOW(), '%y%m'), 2)
ON DUPLICATE KEY UPDATE `last_seq` = GREATEST(`last_seq`, 2);

-- 3. Đảm bảo có Blank tương thích cho Tròng 1.60 AR (Base 4.00, Dia 70)
INSERT IGNORE INTO `blank` (`id`, `catalog_import_id`, `blank_code`, `brand_id`, `refractive_index_id`, `lens_material_id`, `base`, `dia`, `blank_type`)
VALUES (3, 1, 'BLK-MR8-160-BASE4', 1, 4, 2, 4.00, 70, 'SV');

INSERT IGNORE INTO `lens_blank_conversion` (`id`, `catalog_import_id`, `lens_product_id`, `blank_id`)
VALUES (3, 1, 2, 3);

-- 4. Dọn dẹp trạng thái cũ của Order 202 (Đảm bảo tính Idempotent khi chạy lại)
DELETE FROM `rx_order_stage` WHERE `rx_order_id` = 202;
DELETE FROM `stage_execution` WHERE `production_job_id` IN (
    SELECT `id` FROM `production_job` WHERE `order_item_id` IN (203, 204)
);
DELETE FROM `job_lens` WHERE `production_job_id` IN (
    SELECT `id` FROM `production_job` WHERE `order_item_id` IN (203, 204)
);
DELETE FROM `production_job` WHERE `order_item_id` IN (203, 204);
DELETE FROM `order_status_history` WHERE `rx_order_id` = 202;

-- 5. Insert / Update Rx Order 202 với trạng thái RECEIVED (order_status_id = 4)
INSERT INTO `rx_order` (
    `id`, `order_code`, `dealer_id`, `branch_id`, `created_by`, `order_source`,
    `sales_employee_id`, `store_staff_name`, `customer_name`, `customer_phone`,
    `order_status_id`, `hold_credit`, `hold_discount`, `is_urgent`, `expected_date`,
    `discount_input`, `discount_pct`, `retail_total`, `discount_amount`, `total_amount`,
    `payment_term_days`, `note`, `submitted_at`, `is_deleted`, `created_at`, `updated_at`, `version`
) VALUES (
    202, 'DLR-HN-001_CN-01-2611-002', 1, 1, 9, 'DEALER',
    4, 'KTV Nguyễn Thu Hương', 'Lê Hoàng Nam', '0912345678',
    4, 0, 0, 0, DATE_ADD(CURDATE(), INTERVAL 3 DAY),
    'PERCENT', 10.00, 1650000, 165000, 1485000,
    30, 'Đơn kính thuốc 2 tròng (1 cặp cận loạn + 1 tròng lẻ viễn) đã được CS tiếp nhận chuyển sang Lab Leader.', NOW(), 0, NOW(), NOW(), 0
) ON DUPLICATE KEY UPDATE 
    `order_code` = VALUES(`order_code`),
    `order_status_id` = 4,
    `customer_name` = VALUES(`customer_name`),
    `retail_total` = VALUES(`retail_total`),
    `discount_amount` = VALUES(`discount_amount`),
    `total_amount` = VALUES(`total_amount`),
    `note` = VALUES(`note`);

-- 6. Insert Order Items cho Order 202
-- Item 1: Cặp tròng 1.60 AR (2 mắt R & L) - Lens Product ID = 2 (lw_code = 'SV160AR')
INSERT INTO `order_item` (
    `id`, `rx_order_id`, `line_no`, `lens_product_id`, `pair_type`, `quantity`,
    `unit_price`, `line_total`, `frame_type`, `frame_shape`,
    `frame_a`, `frame_b`, `frame_c`, `frame_d`, `bvd`, `pantoscopic_tilt`, `note`
) VALUES (
    203, 202, 1, 2, 'PAIR', 1,
    1200000, 1200000, 'FULL_RIM', 'RECTANGLE',
    54.0, 38.0, 18.0, 140.0, 12.0, 8.0, 'Cặp kính cận loạn học sinh'
) ON DUPLICATE KEY UPDATE 
    `lens_product_id` = VALUES(`lens_product_id`),
    `unit_price` = VALUES(`unit_price`),
    `line_total` = VALUES(`line_total`);

-- Item 2: Tròng lẻ 1.56 HC (1 mắt L) - Lens Product ID = 1 (lw_code = 'SV156HC')
INSERT INTO `order_item` (
    `id`, `rx_order_id`, `line_no`, `lens_product_id`, `pair_type`, `quantity`,
    `unit_price`, `line_total`, `frame_type`, `frame_shape`,
    `frame_a`, `frame_b`, `frame_c`, `frame_d`, `bvd`, `pantoscopic_tilt`, `note`
) VALUES (
    204, 202, 2, 1, 'SINGLE', 1,
    450000, 450000, 'NYLON', 'OVAL',
    52.0, 35.0, 17.0, 138.0, 12.0, 7.0, 'Thay tròng lẻ mắt trái cho khách viễn'
) ON DUPLICATE KEY UPDATE 
    `lens_product_id` = VALUES(`lens_product_id`),
    `unit_price` = VALUES(`unit_price`),
    `line_total` = VALUES(`line_total`);

-- 7. Insert Eyes cho Item 203 (Mắt phải R & Mắt trái L) và Item 204 (Mắt trái L)
INSERT INTO `order_eye` (
    `id`, `order_item_id`, `side`, `sph`, `cyl`, `axis`, `pd_far`, `pd_near`, `fitting_height`, `base`, `dia`, `over_limit`
) VALUES 
    (304, 203, 'R', -2.75, -0.50, 90, 31.0, 29.0, 19.0, 4.00, 70, 0),
    (305, 203, 'L', -3.25, -0.75, 85, 31.5, 29.5, 19.0, 4.00, 70, 0),
    (306, 204, 'L', 1.50, 0.00, NULL, 31.0, 29.0, 18.5, 4.00, 65, 0)
ON DUPLICATE KEY UPDATE 
    `sph` = VALUES(`sph`),
    `cyl` = VALUES(`cyl`),
    `axis` = VALUES(`axis`),
    `base` = VALUES(`base`),
    `dia` = VALUES(`dia`);

-- 8. Ghi nhận lịch sử trạng thái đơn hàng (Audit history)
INSERT INTO `order_status_history` (`rx_order_id`, `from_status_id`, `to_status_id`, `changed_by`, `changed_at`, `reason`)
VALUES 
    (202, 1, 2, 9, DATE_SUB(NOW(), INTERVAL 10 MINUTE), 'Đại lý gửi đơn lên hệ thống'),
    (202, 2, 4, 5, NOW(), 'CS đã kiểm tra và tiếp nhận đơn hàng, bàn giao cho Lab Leader');
