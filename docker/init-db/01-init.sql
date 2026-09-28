-- ==========================================================
-- SEP490_G42_IPOMS - Lens Factory Database Seed Data
-- ==========================================================

-- 1. Create schema/extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. Create Roles Table
CREATE TABLE IF NOT EXISTS app_roles (
    id SERIAL PRIMARY KEY,
    name VARCHAR(50) UNIQUE NOT NULL,
    description VARCHAR(255)
);

-- 3. Create Users Table
CREATE TABLE IF NOT EXISTS app_users (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    username VARCHAR(50) UNIQUE NOT NULL,
    email VARCHAR(100) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- 4. Create User Roles Mapping
CREATE TABLE IF NOT EXISTS user_roles (
    user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
    role_id INT NOT NULL REFERENCES app_roles(id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, role_id)
);

-- 5. Seed Roles for Lens Factory Operations (Report 1 Stakeholders)
INSERT INTO app_roles (id, name, description)
VALUES 
    (1, 'ROLE_ADMIN', 'Quản trị viên toàn hệ thống'),
    (2, 'ROLE_MANAGER', 'Quản lý vận hành nhà máy sản xuất tròng kính'),
    (3, 'ROLE_SALES', 'Nhân viên kinh doanh phụ trách đơn hàng & đại lý'),
    (4, 'ROLE_TECHNICAL', 'Kỹ thuật viên duyệt thông số khúc xạ RX'),
    (5, 'ROLE_PRODUCTION', 'Công nhân trực tiếp vận hành máy mài/phủ tròng kính'),
    (6, 'ROLE_QC', 'Kiểm định viên chất lượng tròng kính thành phẩm'),
    (7, 'ROLE_WAREHOUSE', 'Thủ kho phôi kính, vật tư mài phủ & thành phẩm'),
    (8, 'ROLE_ACCOUNTANT', 'Kế toán quản lý công nợ đại lý'),
    (9, 'ROLE_DEALER', 'Đại diện cửa hàng / đại lý mắt kính')
ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, description = EXCLUDED.description;

-- 6. Seed Initial Admin User (password: admin123)
INSERT INTO app_users (id, username, email, password_hash, full_name, is_active)
VALUES (
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
    'admin',
    'admin@ipoms.local',
    '$2a$10$7EqJtq98hPqEX7fNZaFWoO.8/T.oT4iHhJbK9bNkW5dYrZ3kPzG7e',
    'Ban Quản Trị IPOMS',
    TRUE
) ON CONFLICT (username) DO NOTHING;

INSERT INTO user_roles (user_id, role_id)
VALUES ('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 1)
ON CONFLICT DO NOTHING;

-- 7. Create Dealers Table
CREATE TABLE IF NOT EXISTS dealers (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    dealer_code VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    email VARCHAR(100),
    address TEXT NOT NULL,
    credit_limit DECIMAL(14,2) DEFAULT 50000000.00,
    current_debt DECIMAL(14,2) DEFAULT 0.00,
    discount_rate DECIMAL(5,2) DEFAULT 10.00,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Seed Sample Eyeglass Dealers
INSERT INTO dealers (id, dealer_code, name, phone, email, address, credit_limit, current_debt, discount_rate)
VALUES 
    ('b1eebc99-9c0b-4ef8-bb6d-6bb9bd380b01', 'DL-HN-TRANGTIEN', 'Kính Mắt Tràng Tiền', '02438255555', 'contact@trangtienoptics.vn', 'Số 35 Tràng Tiền, Hoàn Kiếm, Hà Nội', 100000000.00, 15500000.00, 15.00),
    ('b2eebc99-9c0b-4ef8-bb6d-6bb9bd380b02', 'DL-HN-VIETLONG', 'Kính Mắt Việt Long', '02439744444', 'sales@vietlongoptic.com', 'Số 188 Bà Triệu, Hai Bà Trưng, Hà Nội', 50000000.00, 0.00, 12.00)
ON CONFLICT (dealer_code) DO NOTHING;

-- 8. System Parameters Seed
CREATE TABLE IF NOT EXISTS system_settings (
    key VARCHAR(100) PRIMARY KEY,
    value TEXT NOT NULL,
    description VARCHAR(255),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO system_settings (key, value, description)
VALUES 
    ('SYSTEM_NAME', 'SEP490_G42 - Lens Factory IPOMS', 'Tên hệ thống tích hợp sản xuất tròng kính'),
    ('FACTORY_NAME', 'Hanoi Optical Lens Manufacturing Plant', 'Tên nhà máy sản xuất tròng kính'),
    ('CURRENCY', 'VND', 'Đơn vị tiền tệ chính cho công nợ đại lý'),
    ('DEFAULT_CREDIT_LIMIT', '50000000', 'Hạn mức công nợ mặc định cho đại lý mới (VND)'),
    ('REWORK_APPROVAL_REQUIRED', 'true', 'Yêu cầu quản lý duyệt khi phát sinh gia công lại tròng lỗi')
ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, description = EXCLUDED.description;
