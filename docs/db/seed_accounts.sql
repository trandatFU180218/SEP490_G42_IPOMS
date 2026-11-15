USE `ipoms`;

-- 1. Update Admin (id=1) password and PIN
UPDATE `user_account` 
SET `password_hash` = '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya',
    `must_change_password` = 0,
    `status` = 'ACTIVE'
WHERE `id` = 1;

UPDATE `employee`
SET `employee_code` = 'admin',
    `pin_hash` = '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2',
    `status` = 'ACTIVE'
WHERE `id` = 1;

-- 2. Insert User Accounts for remaining roles (2 to 10)
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`) VALUES
  (2, 'director', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'director@ipoms.test', '0900000002', 'ACTIVE', 0),
  (3, 'accountant', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'accountant@ipoms.test', '0900000003', 'ACTIVE', 0),
  (4, 'sales', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'sales@ipoms.test', '0900000004', 'ACTIVE', 0),
  (5, 'cs', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'cs@ipoms.test', '0900000005', 'ACTIVE', 0),
  (6, 'lablead', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'lablead@ipoms.test', '0900000006', 'ACTIVE', 0),
  (7, 'qc', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'qc@ipoms.test', '0900000007', 'ACTIVE', 0),
  (8, 'worker', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'worker@ipoms.test', '0900000008', 'ACTIVE', 0),
  (9, 'dealer', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'dealer@ipoms.test', '0900000009', 'ACTIVE', 0),
  (10, 'branch', '$2a$10$xLmLeVA6oRUMThK2f6YxnuMVX92eY2FGvHkQ29UYzFb/xNJLex/ya', 'branch@ipoms.test', '0900000010', 'ACTIVE', 0)
ON DUPLICATE KEY UPDATE 
  `password_hash` = VALUES(`password_hash`),
  `status` = VALUES(`status`),
  `must_change_password` = VALUES(`must_change_password`);

-- 3. Link Roles in user_role
-- 1: DEALER, 2: BRANCH, 3: SALES, 4: CS, 5: LAB_LEADER, 6: QC, 7: WORKER, 8: ACCOUNTANT, 9: DIRECTOR, 10: ADMIN
INSERT INTO `user_role` (`user_id`, `role_id`) VALUES
  (1, 10),
  (2, 9),
  (3, 8),
  (4, 3),
  (5, 4),
  (6, 5),
  (7, 6),
  (8, 7),
  (9, 1),
  (10, 2)
ON DUPLICATE KEY UPDATE `role_id` = VALUES(`role_id`);

-- 4. Create Employee records for staff accounts (users 2 to 8)
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`) VALUES
  (2, 2, 'director', NULL, 'Lâm Quốc Việt', '0900000002', 'BOARD', 'Director', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (3, 3, 'accountant', NULL, 'Vũ Minh Châu', '0900000003', 'FINANCE', 'Chief Accountant', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (4, 4, 'sales', 'SL-01', 'Nguyễn Thanh Hà', '0900000004', 'SALES', 'Sales Executive', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (5, 5, 'cs', NULL, 'CS / Lab Office', '0900000005', 'CUSTOMER_SERVICE', 'CS Staff', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (6, 6, 'lablead', NULL, 'Trần Văn Trưởng', '0900000006', 'PRODUCTION', 'Lab Leader', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (7, 7, 'qc', NULL, 'Lê Thị Kiểm Định', '0900000007', 'QUALITY', 'QC Inspector', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE'),
  (8, 8, 'worker', NULL, 'Phạm Văn Thợ', '0900000008', 'PRODUCTION', 'Technician', '$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2', 'ACTIVE')
ON DUPLICATE KEY UPDATE 
  `pin_hash` = VALUES(`pin_hash`),
  `status` = VALUES(`status`),
  `full_name` = VALUES(`full_name`);

-- 5. Link dealer 1 to user 9 (dealer)
UPDATE `dealer` SET `head_office_user_id` = 9 WHERE `id` = 1;

-- 6. Insert branch for dealer 1 linked to user 10 (branch)
INSERT INTO `branch` (`id`, `dealer_id`, `branch_code`, `name`, `address`, `receiver_name`, `phone`, `email`, `user_id`, `status`, `created_by`) VALUES
  (1, 1, 'CN-01', 'Chi nhánh Cầu Giấy', '123 Cầu Giấy, Hà Nội', 'Nguyễn Văn Chi Nhánh', '0987654321', 'branch01@viettiepoptics.vn', 10, 'ACTIVE', 1)
ON DUPLICATE KEY UPDATE `user_id` = VALUES(`user_id`);

-- 7. Assign dealer 1 to sales employee 4
INSERT INTO `sales_assignment` (`id`, `dealer_id`, `sales_employee_id`, `start_at`, `assigned_by`) VALUES
  (1, 1, 4, NOW(), 1)
ON DUPLICATE KEY UPDATE `sales_employee_id` = VALUES(`sales_employee_id`);
