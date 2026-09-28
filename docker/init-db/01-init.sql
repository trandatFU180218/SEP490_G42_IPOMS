-- ==============================================================================
-- SEP490_G42_IPOMS - Database Initialization Script
-- ==============================================================================
-- Thư mục này dành cho nhóm đặt các script DDL (tạo bảng) và DML (dữ liệu ban đầu)
-- khi hoàn thiện bản thiết kế Database.
--
-- Lưu ý: Mọi tệp .sql đặt tại /docker/init-db/ sẽ được PostgreSQL Docker container
-- tự động chạy theo thứ tự alphabet trong lần đầu tiên khởi tạo database volume.
-- ==============================================================================

-- Kích hoạt extension sinh UUID (hỗ trợ tạo khóa chính UUID cho các bảng nếu cần)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
