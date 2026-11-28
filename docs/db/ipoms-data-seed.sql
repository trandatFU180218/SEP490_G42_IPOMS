-- =====================================================================================
-- IPOMS – DỮ LIỆU NỀN (seed) – chạy SAU ipoms-schema-full.sql
-- Sinh ngày   : 28/11/2026, từ nhánh thanglm @ 79915f9
-- Cách sinh   : MySQL 8.4 sạch, chạy docker/init-db/01..12 + Migrate_Dealer_Phone_Unique.sql +
--               Migrate_V16_Warranty_Order_Index.sql,
--               rồi mysqldump --no-create-info. Đây là dữ liệu THẬT từ script, không gõ tay.
-- Nội dung    : dữ liệu khởi tạo của docker/init-db/01..12: 10 tài khoản mẫu theo role, nhân viên, 1 đại lý +
--               1 chi nhánh mẫu, quyền và phân quyền, danh mục tròng / phôi / dịch vụ, giới hạn kỹ thuật,
--               tham số hệ thống. Không có đơn hàng.
-- Mật khẩu    : user_account.password_hash là BCrypt y như docker/init-db/01-init.sql (không đổi, không ghi mật khẩu).
-- Không gồm    : 8 bảng danh mục cố định đã INSERT sẵn trong ipoms-schema-full.sql (code_sequence, defect_code,
--               defect_group, order_status, production_stage, production_step, reason_category, role).
-- Cột sinh     : các cột GENERATED (current_flag, pending_key, target_key…) không có trong INSERT; MySQL tự tính.
-- Ngày giờ     : DATETIME giờ VN (+07:00) như lúc sinh; created_at / start_at là thời điểm sinh file.
-- Cách nạp     : mysql -u<user> -p ipoms < docs/db/ipoms-data-seed.sql
--               (schema ipoms phải vừa tạo từ ipoms-schema-full.sql, chưa có dữ liệu ngoài danh mục cố định).
-- Số dòng (170 INSERT):
--   additional_service              2
--   blank                           3
--   branch                          1
--   brand                           1
--   catalog_import                  1
--   coating                         5
--   dealer                          1
--   employee                        8
--   lens_blank_conversion           3
--   lens_design                     2
--   lens_material                   2
--   lens_product                    2
--   lens_type                       3
--   permission                     21
--   refractive_index                8
--   role_permission                44
--   sales_assignment                1
--   service_group                   2
--   system_parameter               17
--   technical_limit                22
--   user_account                   10
--   user_role                      10
--   vision_zone                     1
-- =====================================================================================

SET NAMES utf8mb4;
SET time_zone = '+07:00';
SET FOREIGN_KEY_CHECKS = 0;
SET UNIQUE_CHECKS = 0;
START TRANSACTION;

INSERT INTO `additional_service` (`id`, `service_code`, `name`, `service_group_id`, `retail_price`, `price_unit`, `is_mandatory_over_limit`, `is_mirror_coating`, `note`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (1,'100001','Nhuộm màu đơn sắc (Solid Tint)',1,150000,'PAIR',0,0,NULL,'ACTIVE',1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `additional_service` (`id`, `service_code`, `name`, `service_group_id`, `retail_price`, `price_unit`, `is_mandatory_over_limit`, `is_mirror_coating`, `note`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (2,'100023','Phủ tráng gương (Mirror Coating)',2,250000,'PAIR',0,1,NULL,'ACTIVE',1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `blank` (`id`, `catalog_import_id`, `blank_code`, `brand_id`, `refractive_index_id`, `lens_material_id`, `base`, `dia`, `add_power`, `blank_type`) VALUES (1,1,'BLK-CR39-156-BASE4',1,3,1,4.00,70,NULL,'SV');
INSERT INTO `blank` (`id`, `catalog_import_id`, `blank_code`, `brand_id`, `refractive_index_id`, `lens_material_id`, `base`, `dia`, `add_power`, `blank_type`) VALUES (2,1,'BLK-MR8-160-BASE6',1,4,2,6.00,75,NULL,'SV');
INSERT INTO `blank` (`id`, `catalog_import_id`, `blank_code`, `brand_id`, `refractive_index_id`, `lens_material_id`, `base`, `dia`, `add_power`, `blank_type`) VALUES (3,1,'BLK-MR8-160-BASE4',1,4,2,4.00,70,NULL,'SV');
INSERT INTO `branch` (`id`, `dealer_id`, `branch_code`, `name`, `address`, `receiver_name`, `phone`, `email`, `user_id`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (1,1,'CN-01','Chi nhánh Cầu Giấy','123 Cầu Giấy, Hà Nội','Nguyễn Văn Chi Nhánh','0987654321','branch01@viettiepoptics.vn',10,'ACTIVE',1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `brand` (`id`, `name`) VALUES (1,'Essilor');
INSERT INTO `catalog_import` (`id`, `import_type`, `version_no`, `file_name`, `row_count`, `rows_changed`, `is_current`, `imported_by`, `imported_at`) VALUES (1,'LENS',1,'initial_catalog.xlsx',2,2,1,1,'2026-11-28 11:26:38');
INSERT INTO `coating` (`id`, `name`, `has_ar_coat`) VALUES (1,'Coat One',0);
INSERT INTO `coating` (`id`, `name`, `has_ar_coat`) VALUES (2,'HYD Crystal',1);
INSERT INTO `coating` (`id`, `name`, `has_ar_coat`) VALUES (3,'HYD Diamond',1);
INSERT INTO `coating` (`id`, `name`, `has_ar_coat`) VALUES (4,'Blue Relax',1);
INSERT INTO `coating` (`id`, `name`, `has_ar_coat`) VALUES (5,'DriveXPRO',1);
INSERT INTO `dealer` (`id`, `dealer_code`, `code_status`, `name`, `tax_code`, `address`, `phone`, `email`, `contact_person`, `default_discount_pct`, `credit_limit`, `payment_term_days`, `status`, `head_office_user_id`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`, `debt_note`) VALUES (1,'DLR-HN-001','VERIFIED','Kính mắt Việt Tiệp Hà Nội','0101234567','123 Phố Huế, Hai Bà Trưng, Hà Nội','0901234567','dealer01@viettiepoptics.vn','Nguyễn Văn Nam',10.00,50000000,30,'ACTIVE',9,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0,NULL);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (1,1,'admin',NULL,'System Administrator',NULL,'IT','Administrator','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (2,2,'director',NULL,'Lâm Quốc Việt',NULL,'BOARD','Director','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (3,3,'accountant',NULL,'Vũ Minh Châu',NULL,'FINANCE','Chief Accountant','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (4,4,'sales',NULL,'Nguyễn Thanh Hà',NULL,'SALES','Sales Executive','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (5,5,'cs',NULL,'CS / Lab Office',NULL,'CUSTOMER_SERVICE','CS Staff','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (6,6,'lablead',NULL,'Trần Văn Trưởng',NULL,'PRODUCTION','Lab Leader','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (7,7,'qc',NULL,'Lê Thị Kiểm Định',NULL,'QUALITY','QC Inspector','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `employee` (`id`, `user_id`, `employee_code`, `sales_code`, `full_name`, `phone`, `department`, `position`, `pin_hash`, `status`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (8,8,'worker',NULL,'Phạm Văn Thợ',NULL,'PRODUCTION','Technician','$2a$10$dO43EbxXyH/x4WaDKoBeP.gfCdp8lh4.0JPejUTMCgnpDVa9zvqO2','ACTIVE',NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `lens_blank_conversion` (`id`, `catalog_import_id`, `lens_product_id`, `blank_id`) VALUES (1,1,1,1);
INSERT INTO `lens_blank_conversion` (`id`, `catalog_import_id`, `lens_product_id`, `blank_id`) VALUES (2,1,2,2);
INSERT INTO `lens_blank_conversion` (`id`, `catalog_import_id`, `lens_product_id`, `blank_id`) VALUES (3,1,2,3);
INSERT INTO `lens_design` (`id`, `name`) VALUES (2,'Smart Thin');
INSERT INTO `lens_design` (`id`, `name`) VALUES (1,'Standard');
INSERT INTO `lens_material` (`id`, `name`) VALUES (1,'CR-39');
INSERT INTO `lens_material` (`id`, `name`) VALUES (2,'MR-8');
INSERT INTO `lens_product` (`id`, `daisy_code`, `name_daisy`, `lw_code`, `brand_id`, `lens_type_id`, `lens_design_id`, `vision_zone_id`, `refractive_index_id`, `lens_material_id`, `coating_id`, `lens_color_id`, `color_feature_id`, `retail_price_pair`, `retail_price_piece`, `status`, `catalog_import_id`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (1,'PROD-SV-156-HC','Tròng Cầu 1.56 Phủ Cứng Coat One','SV156HC',1,1,1,1,3,1,1,NULL,NULL,800000,450000,'ACTIVE',1,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `lens_product` (`id`, `daisy_code`, `name_daisy`, `lw_code`, `brand_id`, `lens_type_id`, `lens_design_id`, `vision_zone_id`, `refractive_index_id`, `lens_material_id`, `coating_id`, `lens_color_id`, `color_feature_id`, `retail_price_pair`, `retail_price_piece`, `status`, `catalog_import_id`, `created_by`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (2,'PROD-SV-160-AR','Tròng Cầu 1.60 Phủ Nano AR Crystal','SV160AR',1,1,1,1,4,2,2,NULL,NULL,1200000,650000,'ACTIVE',1,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `lens_type` (`id`, `code`, `name`) VALUES (1,'SV','Single vision');
INSERT INTO `lens_type` (`id`, `code`, `name`) VALUES (2,'BF','Bifocal');
INSERT INTO `lens_type` (`id`, `code`, `name`) VALUES (3,'PAL','Progressive');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (1,'ACCOUNT_MANAGE','Manage internal user accounts','ACCOUNT');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (2,'ROLE_MANAGE','Manage roles and permissions','ACCOUNT');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (3,'EMPLOYEE_MANAGE','Manage employee records','ACCOUNT');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (4,'DEALER_COMMERCIAL_VIEW','View dealer commercial data','DEALER');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (5,'DEALER_FINANCE_VIEW','View dealer debt and credit','FINANCE');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (6,'DEALER_FINANCE_MANAGE','Manage dealer credit terms and Sales','FINANCE');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (7,'CREDIT_REQUEST_REVIEW','Approve or reject credit requests','FINANCE');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (8,'PAYMENT_VIEW','View payment requests','FINANCE');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (9,'PAYMENT_RECONCILE','Confirm or reject payment requests','FINANCE');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (10,'PAYMENT_EXPORT','Export payment requests','FINANCE');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (11,'APPROVAL_REQUEST_REVIEW','Approve or reject exceptional terms','APPROVAL');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (12,'CATALOG_VIEW_INTERNAL','Look up finished lenses and blanks','CATALOG');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (13,'CATALOG_MANAGE','Manage and import the commercial catalog','CATALOG');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (14,'PRODUCTION_CONFIG_MANAGE','Manage stages routes and defect codes','PRODUCTION_CONFIG');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (15,'SYSTEM_PARAMETER_MANAGE','Manage system parameters','SYSTEM');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (16,'PRODUCTION_REPORT_VIEW','View production statistics','REPORT');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (17,'PRODUCTION_REPORT_EXPORT','Export production statistics','REPORT');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (18,'DASHBOARD_OVERVIEW_VIEW','View management overview and product KPIs','DASHBOARD');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (19,'DASHBOARD_BLANK_VIEW','View blank usage analytics','DASHBOARD');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (20,'DASHBOARD_RX_VIEW','View RX technical analytics','DASHBOARD');
INSERT INTO `permission` (`id`, `code`, `name`, `permission_group`) VALUES (21,'DASHBOARD_EXPORT','Export permitted dashboard data','DASHBOARD');
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (1,'1.50',1.50);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (2,'1.53 Trivex',1.53);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (3,'1.56',1.56);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (4,'1.60 MR-8',1.60);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (5,'1.60 PMX',1.60);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (6,'1.67 MR-7',1.67);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (7,'1.70',1.70);
INSERT INTO `refractive_index` (`id`, `name`, `index_value`) VALUES (8,'1.74 MR-10',1.74);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,1);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,2);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,3);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (1,4);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (3,4);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,4);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,4);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (1,5);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (3,5);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,5);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,5);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,6);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,7);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,7);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (1,8);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (3,8);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,8);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,9);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,10);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,11);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (1,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (2,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (3,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (4,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (5,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (6,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,12);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,13);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (5,14);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,14);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (10,15);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (5,16);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,16);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,16);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (8,17);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,17);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,18);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (5,19);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,19);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (5,20);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,20);
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (9,21);
INSERT INTO `sales_assignment` (`id`, `dealer_id`, `sales_employee_id`, `start_at`, `end_at`, `reason`, `assigned_by`) VALUES (1,1,4,'2026-11-28 11:26:38',NULL,NULL,1);
INSERT INTO `service_group` (`id`, `name`) VALUES (2,'Dịch vụ lớp phủ');
INSERT INTO `service_group` (`id`, `name`) VALUES (1,'Nhuộm màu tròng kính');
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (1,'MIN_CREDIT_LIMIT','5000000','INT','0','999999999999','VND','Minimum credit limit; a new dealer starts here (GBR-AC-04)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (2,'MAX_CREDIT_LIMIT','500000000','INT','0','999999999999','VND','Maximum credit limit (GBR-AC-04) - set by the System Admin',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (3,'DEFAULT_PAYMENT_TERM_DAYS','30','INT','1','365','day','Default RX payment term (GBR-AC-06)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (4,'CREDIT_WARNING_PERCENT','80','INT','1','100','%','Credit status Near limit from this % of the limit (GBR-AC-07, GBR-CM-17)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (5,'MAX_DISCOUNT_PERCENT','65','DECIMAL','0','100','%','Discount above this needs Director approval (GBR-CM-19)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (6,'DUE_SOON_DAYS','1','INT','0','30','day','Due-soon highlight of orders (GBR-CM-27)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (7,'LOGIN_LOCK_THRESHOLD','5','INT','3','10','time','Failed sign-ins before the account is locked',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (8,'LOGIN_LOCK_MINUTES','15','INT','1','1440','minute','Lock period',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (9,'STATION_IDLE_MINUTES','5','INT','1','60','minute','Automatic sign-out of a shared station (GBR-WK-02)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (10,'DEFECT_RATE_TARGET_PERCENT','5','DECIMAL','0','100','%','Target defect rate (GBR-DR-04)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (11,'DASHBOARD_ALERT_PERCENT','10','DECIMAL','0','100','%','Dashboard alert threshold (GBR-DR-04)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (12,'DASHBOARD_ALERT_MIN_LENSES','15','INT','1','10000','lens','Minimum lenses per quarter for an alert (GBR-DR-04)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (13,'DASHBOARD_MIN_SAMPLE','10','INT','1','10000','lens','Minimum sample size (GBR-DR-04)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (14,'FACTORY_BANK_NAME','','STRING',NULL,NULL,NULL,'Factory bank (GBR-SL-14) - set by the System Admin',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (15,'FACTORY_BANK_ACCOUNT_NO','','STRING',NULL,NULL,NULL,'Factory bank account number (GBR-SL-14)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (16,'FACTORY_BANK_ACCOUNT_NAME','','STRING',NULL,NULL,NULL,'Factory bank account name (GBR-SL-14)',NULL,'2026-11-28 11:26:38',0);
INSERT INTO `system_parameter` (`id`, `param_key`, `param_value`, `value_type`, `min_value`, `max_value`, `unit`, `description`, `updated_by`, `updated_at`, `version`) VALUES (17,'DUE_SOON_PAYMENT_DAYS','5','INT','1','30','day','Payment due-soon warning period (GBR-SL-37).',NULL,'2026-11-28 11:26:41',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (1,1,1,NULL,-10.00,6.00,-6.00,0.00,10.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (2,1,2,NULL,-10.00,6.00,-6.00,0.00,10.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (3,1,3,NULL,-12.00,6.00,-6.00,0.00,12.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (4,1,4,NULL,-13.00,10.00,-6.00,0.00,13.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (5,1,6,NULL,-16.00,8.00,-6.00,0.00,16.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (6,1,7,NULL,-18.00,12.00,-6.00,0.00,18.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (7,1,8,NULL,-20.00,16.00,-6.00,0.00,20.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (8,2,1,NULL,-6.00,4.00,-4.00,0.00,6.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (9,2,2,NULL,-8.00,6.00,-4.00,0.00,8.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (10,2,3,NULL,-8.00,6.00,-4.00,0.00,8.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (11,2,4,NULL,-8.00,6.00,-4.00,0.00,8.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (12,3,1,NULL,-10.00,6.00,-6.00,0.00,10.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (13,3,2,NULL,-10.00,6.00,-6.00,0.00,10.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (14,3,3,NULL,-10.00,6.00,-6.00,0.00,10.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (15,3,4,NULL,-12.00,8.00,-6.00,0.00,12.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (16,3,6,NULL,-14.00,9.00,-6.00,0.00,14.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (17,3,7,NULL,-16.00,10.00,-6.00,0.00,16.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (18,3,8,NULL,-20.00,13.00,-6.00,0.00,20.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (19,1,4,2,-20.00,16.00,-6.00,0.00,20.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (20,1,5,2,-20.00,16.00,-6.00,0.00,20.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (21,1,6,2,-22.00,16.00,-6.00,0.00,22.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `technical_limit` (`id`, `lens_type_id`, `refractive_index_id`, `lens_design_id`, `sph_min`, `sph_max`, `cyl_min`, `cyl_max`, `mcomp`, `is_active`, `updated_by`, `created_at`, `updated_at`, `version`) VALUES (22,1,8,2,-24.00,16.00,-6.00,0.00,24.00,1,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',0);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (1,'admin','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','admin@ipoms.local',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (2,'director','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','director@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (3,'accountant','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','accountant@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (4,'sales','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','sales@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (5,'cs','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','cs@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (6,'lablead','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','lablead@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (7,'qc','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','qc@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (8,'worker','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','worker@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (9,'dealer','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','dealer@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_account` (`id`, `username`, `password_hash`, `email`, `phone`, `status`, `must_change_password`, `failed_login_count`, `locked_until`, `last_login_at`, `auth_valid_after`, `created_by`, `updated_by`, `created_at`, `updated_at`, `deleted_at`, `version`, `station_auth_valid_after`) VALUES (10,'branch','$2a$10$jsmPyspOWYh/ttXKxDkP..nmTArnTdGS8eJneM5mF3bKiMwPmo/xW','branch@ipoms.test',NULL,'ACTIVE',0,0,NULL,NULL,NULL,NULL,NULL,'2026-11-28 11:26:38','2026-11-28 11:26:38',NULL,0,NULL);
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (1,10,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (2,9,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (3,8,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (4,3,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (5,4,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (6,5,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (7,6,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (8,7,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (9,1,NULL,'2026-11-28 11:26:38');
INSERT INTO `user_role` (`user_id`, `role_id`, `assigned_by`, `assigned_at`) VALUES (10,2,NULL,'2026-11-28 11:26:38');
INSERT INTO `vision_zone` (`id`, `name`) VALUES (1,'Distance');

COMMIT;
SET UNIQUE_CHECKS = 1;
SET FOREIGN_KEY_CHECKS = 1;
