# Từ Điển Dữ Liệu & Quy Ước Cơ Sở Dữ Liệu - Nhà Máy Sản Xuất Tròng Kính (Data Dictionary)

## 1. Quy ước đặt tên (Naming Conventions)

- **Tên bảng (Tables)**: Chữ thường, số nhiều, nối bằng dấu gạch dưới (`snake_case`). Ví dụ: `dealers`, `orders`, `order_lens_items`, `production_logs`.
- **Tên cột (Columns)**: Chữ thường, `snake_case`. Ví dụ: `sphere_power`, `cylinder_power`, `axis_degree`, `refractive_index`.
- **Khóa chính (Primary Key)**: Luôn đặt tên là `id`. Kiểu `BIGSERIAL` (tự tăng) hoặc `UUID` (cho User, Order).
- **Khóa ngoại (Foreign Key)**: Đặt tên theo công thức `<tên_bảng_số_ít>_id`. Ví dụ: `dealer_id`, `order_id`, `worker_id`.

---

## 2. Các trường kiểm toán mặc định (Standard Audit Fields)

| Tên trường | Kiểu dữ liệu | Nullable | Mô tả |
| :--- | :--- | :--- | :--- |
| `created_at` | `TIMESTAMPTZ` | NO | Thời điểm tạo bản ghi (default: CURRENT_TIMESTAMP) |
| `created_by` | `VARCHAR(100)` | YES | Người tạo bản ghi (username hoặc ID) |
| `updated_at` | `TIMESTAMPTZ` | NO | Thời điểm cập nhật bản ghi gần nhất |
| `updated_by` | `VARCHAR(100)` | YES | Người cập nhật bản ghi gần nhất |
| `is_deleted` | `BOOLEAN` | NO | Cờ xóa mềm (Soft Delete, default: FALSE) |

---

## 3. Các thực thể cốt lõi cho nhà máy sản xuất tròng kính (Lens Factory Schema)

### 3.1. Bảng `dealers` (Đại lý mắt kính)
Quản lý các cửa hàng kính mắt, đại lý phân phối đặt tròng từ nhà máy.

| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | PK | Mã định danh đại lý |
| `dealer_code` | `VARCHAR(50)` | UNIQUE, NOT NULL | Mã đại lý (VD: `DL-HN-001`) |
| `name` | `VARCHAR(150)` | NOT NULL | Tên đại lý / Hiệu kính mắt |
| `phone` | `VARCHAR(20)` | NOT NULL | Số điện thoại liên hệ |
| `email` | `VARCHAR(100)` | NULL | Email nhận hóa đơn/thông báo |
| `address` | `TEXT` | NOT NULL | Địa chỉ giao hàng |
| `credit_limit` | `DECIMAL(14,2)` | DEFAULT 0 | Hạn mức công nợ cho phép (VND) |
| `current_debt` | `DECIMAL(14,2)` | DEFAULT 0 | Tổng công nợ hiện tại (VND) |
| `discount_rate` | `DECIMAL(5,2)` | DEFAULT 0 | Chiết khấu đại lý (%) |
| `status` | `VARCHAR(20)` | DEFAULT 'ACTIVE' | `ACTIVE`, `SUSPENDED`, `LOCKED_DEBT` |

### 3.2. Bảng `orders` (Đơn hàng tròng kính)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | PK | Mã định danh đơn hàng |
| `order_number` | `VARCHAR(50)` | UNIQUE, NOT NULL | Mã hiển thị (VD: `ORD-202609-0012`) |
| `dealer_id` | `UUID` | FK -> dealers(id) | Đại lý đặt hàng |
| `order_type` | `VARCHAR(30)` | NOT NULL | `COMMERCIAL` (tròng thương mại) hoặc `PRESCRIPTION_RX` (tròng thuốc theo toa) |
| `patient_name` | `VARCHAR(100)` | NULL | Tên bệnh nhân/khách hàng cuối (cho đơn RX) |
| `status` | `VARCHAR(30)` | NOT NULL | `DRAFT`, `CONFIRMED`, `IN_PRODUCTION`, `QC_PENDING`, `READY_TO_SHIP`, `DELIVERED`, `CANCELLED` |
| `total_amount` | `DECIMAL(14,2)` | NOT NULL | Tổng giá trị đơn hàng |
| `note` | `TEXT` | NULL | Ghi chú yêu cầu kỹ thuật đặc biệt |

### 3.3. Bảng `order_lens_items` (Chi tiết cặp tròng kính gia công)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | PK | Định danh cặp tròng |
| `order_id` | `UUID` | FK -> orders(id) | Đơn hàng sở hữu |
| `lens_side` | `VARCHAR(10)` | NOT NULL | `OD` (Mắt phải) hoặc `OS` (Mắt trái) hoặc `PAIR` (Cả cặp) |
| `sph_right` | `DECIMAL(4,2)` | NULL | Độ cận/viễn mắt phải (Sphere SPH) |
| `cyl_right` | `DECIMAL(4,2)` | NULL | Độ loạn mắt phải (Cylinder CYL) |
| `axis_right` | `INT` | NULL | Trục mắt phải (0 - 180 độ) |
| `add_right` | `DECIMAL(4,2)` | NULL | Độ nhìn gần/lão thị mắt phải (ADD) |
| `sph_left` | `DECIMAL(4,2)` | NULL | Độ cận/viễn mắt trái (Sphere SPH) |
| `cyl_left` | `DECIMAL(4,2)` | NULL | Độ loạn mắt trái (Cylinder CYL) |
| `axis_left` | `INT` | NULL | Trục mắt trái (0 - 180 độ) |
| `add_left` | `DECIMAL(4,2)` | NULL | Độ nhìn gần mắt trái (ADD) |
| `refractive_index` | `VARCHAR(20)` | NOT NULL | Chiết suất (1.56, 1.60, 1.67, 1.74) |
| `coating_type` | `VARCHAR(100)` | NULL | Lớp phủ (Anti-Reflective, BlueCut, Photochromic đổi màu) |
| `barcode` | `VARCHAR(50)` | UNIQUE, NOT NULL | Mã vạch quét tại các trạm sản xuất |
| `current_stage` | `VARCHAR(50)` | DEFAULT 'BLOCKING' | Công đoạn sản xuất hiện tại |

### 3.4. Bảng `production_tracking_logs` (Nhật ký công đoạn sản xuất)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | PK | Mã log |
| `lens_item_id` | `UUID` | FK -> order_lens_items(id) | Cặp tròng đang thực hiện |
| `stage_name` | `VARCHAR(50)` | NOT NULL | `BLOCKING` (dán phôi), `GENERATING` (mài thô), `POLISHING` (đánh bóng), `COATING` (phủ lớp bảo vệ), `EDGING` (mài viền) |
| `worker_id` | `UUID` | FK -> app_users(id) | Công nhân trực tiếp thao tác |
| `machine_code` | `VARCHAR(50)` | NULL | Mã máy sản xuất RX |
| `started_at` | `TIMESTAMPTZ` | NOT NULL | Thời điểm bắt đầu gia công |
| `completed_at` | `TIMESTAMPTZ` | NULL | Thời điểm hoàn thành |
| `status` | `VARCHAR(20)` | NOT NULL | `IN_PROGRESS`, `COMPLETED`, `DEFECTIVE` |

### 3.5. Bảng `quality_checks` (Kiểm định chất lượng QC & Làm lại)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | PK | Mã biên bản QC |
| `lens_item_id` | `UUID` | FK -> order_lens_items(id) | Cặp tròng kiểm tra |
| `inspector_id` | `UUID` | FK -> app_users(id) | Nhân viên kiểm định QC |
| `check_result` | `VARCHAR(20)` | NOT NULL | `PASS` (Đạt) hoặc `FAIL` (Lỗi) |
| `defect_reason` | `VARCHAR(255)` | NULL | Lý do lỗi (xước, sai tâm, sai độ, vỡ mép, lỗi màng phủ) |
| `rework_required`| `BOOLEAN` | DEFAULT FALSE | Có cần tạo lệnh làm lại không |
| `checked_at` | `TIMESTAMPTZ` | DEFAULT CURRENT_TIMESTAMP | Thời điểm kiểm tra |

### 3.6. Bảng `dealer_payments` (Thanh toán & Công nợ đại lý)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | PK | Mã giao dịch |
| `dealer_id` | `UUID` | FK -> dealers(id) | Đại lý thực hiện thanh toán |
| `amount` | `DECIMAL(14,2)` | NOT NULL | Số tiền thanh toán (VND) |
| `payment_method` | `VARCHAR(50)` | NOT NULL | `BANK_TRANSFER`, `VNPAY`, `CASH` |
| `transaction_ref` | `VARCHAR(100)` | NULL | Mã tham chiếu ngân hàng/cổng thanh toán |
| `debt_before` | `DECIMAL(14,2)` | NOT NULL | Công nợ trước thanh toán |
| `debt_after` | `DECIMAL(14,2)` | NOT NULL | Công nợ sau thanh toán |
| `paid_at` | `TIMESTAMPTZ` | DEFAULT CURRENT_TIMESTAMP | Thời điểm thanh toán |

### 3.7. Bảng `worker_kpis` (Năng suất & KPI công nhân sản xuất)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | PK | Mã bản ghi KPI |
| `worker_id` | `UUID` | FK -> app_users(id) | Công nhân sản xuất |
| `work_date` | `DATE` | NOT NULL | Ngày làm việc |
| `completed_pairs`| `INT` | DEFAULT 0 | Tổng số cặp tròng hoàn thành |
| `defect_pairs` | `INT` | DEFAULT 0 | Số cặp tròng bị lỗi kỹ thuật |
| `kpi_score` | `DECIMAL(5,2)` | DEFAULT 0 | Điểm đánh giá năng suất ca làm việc |
