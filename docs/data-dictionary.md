# Từ Điển Dữ Liệu & Quy Ước Cơ Sở Dữ Liệu (Data Dictionary & DB Conventions)

## 1. Quy ước đặt tên (Naming Conventions)

- **Tên bảng (Tables)**: Chữ thường, số nhiều, nối bằng dấu gạch dưới (`snake_case`). Ví dụ: `app_users`, `products`, `orders`, `order_details`.
- **Tên cột (Columns)**: Chữ thường, `snake_case`. Ví dụ: `full_name`, `created_at`, `unit_price`.
- **Khóa chính (Primary Key)**: Luôn đặt tên là `id`. Ưu tiên kiểu `BIGSERIAL` (tự tăng) hoặc `UUID` đối với các bảng nhạy cảm (User, Order).
- **Khóa ngoại (Foreign Key)**: Đặt tên theo công thức `<tên_bảng_số_ít>_id`. Ví dụ: `user_id`, `role_id`, `category_id`.
- **Chỉ mục (Indexes)**:
  - Khóa chính: `pk_<tên_bảng>`
  - Khóa ngoại: `fk_<tên_bảng>_<tên_bảng_tham_chiếu>`
  - Unique Index: `uq_<tên_bảng>_<tên_cột>`
  - Index thường: `idx_<tên_bảng>_<tên_cột>`

---

## 2. Các trường kiểm toán mặc định (Standard Audit Fields)

Hầu hết các bảng dữ liệu nghiệp vụ quan trọng nên kế thừa các trường quản lý sau:

| Tên trường | Kiểu dữ liệu | Nullable | Mô tả |
| :--- | :--- | :--- | :--- |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | NO | Thời điểm tạo bản ghi (default: CURRENT_TIMESTAMP) |
| `created_by` | `VARCHAR(100)` | YES | Người tạo bản ghi (username hoặc user ID) |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | NO | Thời điểm cập nhật bản ghi gần nhất |
| `updated_by` | `VARCHAR(100)` | YES | Người cập nhật bản ghi gần nhất |
| `is_deleted` | `BOOLEAN` | NO | Cờ xóa mềm (Soft Delete, default: FALSE) |

---

## 3. Khởi tạo mẫu các bảng cốt lõi (Core Tables Template)

### 3.1. Bảng `app_roles` (Vai trò người dùng)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `SERIAL` | PK | Mã vai trò |
| `name` | `VARCHAR(50)` | UNIQUE, NOT NULL | Tên vai trò (VD: `ROLE_ADMIN`, `ROLE_STAFF`) |
| `description` | `VARCHAR(255)` | NULL | Mô tả chi tiết chức trách |

### 3.2. Bảng `app_users` (Người dùng hệ thống)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | PK | Định danh người dùng |
| `username` | `VARCHAR(50)` | UNIQUE, NOT NULL | Tên đăng nhập |
| `email` | `VARCHAR(100)` | UNIQUE, NOT NULL | Email liên lạc |
| `password_hash` | `VARCHAR(255)` | NOT NULL | Mật khẩu mã hóa BCrypt |
| `full_name` | `VARCHAR(100)` | NULL | Họ và tên |
| `is_active` | `BOOLEAN` | DEFAULT TRUE | Trạng thái kích hoạt tài khoản |
| `created_at` | `TIMESTAMPTZ` | DEFAULT CURRENT_TIMESTAMP | Ngày tạo |
| `updated_at` | `TIMESTAMPTZ` | DEFAULT CURRENT_TIMESTAMP | Ngày cập nhật |

### 3.3. Bảng `system_settings` (Tham số cấu hình hệ thống)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `key` | `VARCHAR(100)` | PK | Khóa tham số (VD: `SYSTEM_NAME`) |
| `value` | `TEXT` | NOT NULL | Giá trị cấu hình |
| `description` | `VARCHAR(255)` | NULL | Diễn giải chức năng |
| `updated_at` | `TIMESTAMPTZ` | DEFAULT CURRENT_TIMESTAMP | Thời gian cập nhật |
