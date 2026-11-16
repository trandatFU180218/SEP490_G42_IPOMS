USE `ipoms`;

SET FOREIGN_KEY_CHECKS = 0;

-- 1. Xóa toàn bộ dữ liệu đơn hàng, kiểm tra chất lượng và sản xuất cũ
TRUNCATE TABLE `lab_disposition`;
TRUNCATE TABLE `defect_report`;
TRUNCATE TABLE `qc_inspection`;
TRUNCATE TABLE `stage_execution`;
TRUNCATE TABLE `coating_batch`;
TRUNCATE TABLE `job_lens`;
TRUNCATE TABLE `production_job`;
TRUNCATE TABLE `rx_order_stage`;
TRUNCATE TABLE `order_eye`;
TRUNCATE TABLE `order_item_service`;
TRUNCATE TABLE `order_item`;
TRUNCATE TABLE `order_status_history`;
TRUNCATE TABLE `approval_request`;
TRUNCATE TABLE `cannot_produce_report`;
TRUNCATE TABLE `credit_request`;
TRUNCATE TABLE `delivery_item`;
TRUNCATE TABLE `payment_allocation`;
TRUNCATE TABLE `recall_request`;
TRUNCATE TABLE `warranty_request`;
TRUNCATE TABLE `warranty_ticket`;
TRUNCATE TABLE `rx_order`;

-- 2. Đặt lại bộ đếm mã số đơn hàng và mã job
INSERT INTO `code_sequence` (`code_type`, `period`, `last_seq`)
VALUES ('ORDER', DATE_FORMAT(NOW(), '%y%m'), 2)
ON DUPLICATE KEY UPDATE `last_seq` = VALUES(`last_seq`);

-- 3. Tạo Đơn hàng 1 (Đơn 101 - Tròng 1.60 có phủ AR)
INSERT INTO `rx_order` (
    `id`, `order_code`, `dealer_id`, `branch_id`, `created_by`, `order_source`,
    `sales_employee_id`, `store_staff_name`, `customer_name`, `customer_phone`,
    `order_status_id`, `hold_credit`, `hold_discount`, `is_urgent`, `expected_date`,
    `discount_input`, `discount_pct`, `retail_total`, `discount_amount`, `total_amount`,
    `payment_term_days`, `note`, `submitted_at`, `is_deleted`, `created_at`, `updated_at`, `version`
) VALUES (
    101, 'DLR-HN-001_CN-01-2611-001', 1, 1, 9, 'DEALER',
    4, 'KTV Hoàng Văn Nam', 'Trần Văn An', '0987654321',
    4, 0, 0, 0, DATE_ADD(CURDATE(), INTERVAL 3 DAY),
    'PERCENT', 0.00, 1200000, 0, 1200000,
    30, 'Đơn kính cận loạn 1.60 AR Nano Crystal - Chờ Lab Leader thiết lập sản xuất', NOW(), 0, NOW(), NOW(), 0
);

INSERT INTO `order_item` (
    `id`, `rx_order_id`, `line_no`, `lens_product_id`, `pair_type`, `quantity`,
    `unit_price`, `line_total`, `frame_type`, `frame_shape`,
    `frame_a`, `frame_b`, `frame_c`, `frame_d`, `bvd`, `pantoscopic_tilt`, `note`
) VALUES (
    101, 101, 1, 2, 'PAIR', 1,
    1200000, 1200000, 'FULL_RIM', 'RECTANGLE',
    54.0, 38.0, 18.0, 140.0, 12.0, 8.0, 'Cặp kính cận loạn'
);

INSERT INTO `order_eye` (
    `id`, `order_item_id`, `side`, `sph`, `cyl`, `axis`, `pd_far`, `pd_near`, `fitting_height`, `base`, `dia`, `over_limit`
) VALUES 
    (101, 101, 'R', -3.00, -0.75, 90, 31.0, 29.0, 19.0, 4.00, 70, 0),
    (102, 101, 'L', -2.50, -0.50, 85, 31.5, 29.5, 19.0, 4.00, 70, 0);

INSERT INTO `order_status_history` (`rx_order_id`, `from_status_id`, `to_status_id`, `changed_by`, `changed_at`, `reason`)
VALUES 
    (101, 1, 2, 9, DATE_SUB(NOW(), INTERVAL 15 MINUTE), 'Đại lý gửi đơn lên hệ thống'),
    (101, 2, 4, 5, NOW(), 'CS đã tiếp nhận và chuyển giao cho Lab Leader');

-- 4. Tạo Đơn hàng 2 (Đơn 102 - Tròng 1.56 Coat One không phủ AR)
INSERT INTO `rx_order` (
    `id`, `order_code`, `dealer_id`, `branch_id`, `created_by`, `order_source`,
    `sales_employee_id`, `store_staff_name`, `customer_name`, `customer_phone`,
    `order_status_id`, `hold_credit`, `hold_discount`, `is_urgent`, `expected_date`,
    `discount_input`, `discount_pct`, `retail_total`, `discount_amount`, `total_amount`,
    `payment_term_days`, `note`, `submitted_at`, `is_deleted`, `created_at`, `updated_at`, `version`
) VALUES (
    102, 'DLR-HN-001_CN-01-2611-002', 1, 1, 9, 'DEALER',
    4, 'KTV Lê Thu Trang', 'Nguyễn Thị Bình', '0912345678',
    4, 0, 0, 1, DATE_ADD(CURDATE(), INTERVAL 2 DAY),
    'PERCENT', 5.00, 900000, 45000, 855000,
    30, 'Đơn kính cận 1.56 Coat One (đơn gấp) - Chờ Lab Leader thiết lập sản xuất', NOW(), 0, NOW(), NOW(), 0
);

INSERT INTO `order_item` (
    `id`, `rx_order_id`, `line_no`, `lens_product_id`, `pair_type`, `quantity`,
    `unit_price`, `line_total`, `frame_type`, `frame_shape`,
    `frame_a`, `frame_b`, `frame_c`, `frame_d`, `bvd`, `pantoscopic_tilt`, `note`
) VALUES (
    102, 102, 1, 1, 'PAIR', 1,
    900000, 900000, 'NYLON', 'OVAL',
    52.0, 36.0, 17.0, 138.0, 12.0, 7.0, 'Kính cận độ nhẹ'
);

INSERT INTO `order_eye` (
    `id`, `order_item_id`, `side`, `sph`, `cyl`, `axis`, `pd_far`, `pd_near`, `fitting_height`, `base`, `dia`, `over_limit`
) VALUES 
    (103, 102, 'R', -1.50, 0.00, NULL, 30.5, 28.5, 18.5, 4.00, 65, 0),
    (104, 102, 'L', -1.75, -0.25, 180, 31.0, 29.0, 18.5, 4.00, 65, 0);

INSERT INTO `order_status_history` (`rx_order_id`, `from_status_id`, `to_status_id`, `changed_by`, `changed_at`, `reason`)
VALUES 
    (102, 1, 2, 9, DATE_SUB(NOW(), INTERVAL 10 MINUTE), 'Đại lý gửi đơn lên hệ thống'),
    (102, 2, 4, 5, NOW(), 'CS đã tiếp nhận và chuyển giao cho Lab Leader');

SET FOREIGN_KEY_CHECKS = 1;
