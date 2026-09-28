-- ==========================================================
-- SEP490_G42_IPOMS - Local Database Initialization & Seed Data
-- ==========================================================

-- 1. Create schema/extensions if needed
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

-- 5. Seed Roles
INSERT INTO app_roles (id, name, description)
VALUES 
    (1, 'ROLE_ADMIN', 'System Administrator with full access'),
    (2, 'ROLE_MANAGER', 'Store or Inventory Manager'),
    (3, 'ROLE_STAFF', 'Operational staff member'),
    (4, 'ROLE_CUSTOMER', 'Standard customer account')
ON CONFLICT (id) DO NOTHING;

-- 6. Seed Initial Admin User (password: admin123 - bcrypt hash placeholder)
INSERT INTO app_users (id, username, email, password_hash, full_name, is_active)
VALUES (
    'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
    'admin',
    'admin@ipoms.local',
    '$2a$10$7EqJtq98hPqEX7fNZaFWoO.8/T.oT4iHhJbK9bNkW5dYrZ3kPzG7e',
    'IPOMS Administrator',
    TRUE
) ON CONFLICT (username) DO NOTHING;

INSERT INTO user_roles (user_id, role_id)
VALUES ('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 1)
ON CONFLICT DO NOTHING;

-- 7. System Parameters Seed
CREATE TABLE IF NOT EXISTS system_settings (
    key VARCHAR(100) PRIMARY KEY,
    value TEXT NOT NULL,
    description VARCHAR(255),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO system_settings (key, value, description)
VALUES 
    ('SYSTEM_NAME', 'SEP490 G42 IPOMS', 'Official Application Title'),
    ('MAINTENANCE_MODE', 'false', 'Flag for system maintenance'),
    ('DEFAULT_CURRENCY', 'VND', 'Default currency for order management')
ON CONFLICT (key) DO NOTHING;
