# Ghi chú cho trenpt: chạy BE local với FE (longht, 17/11/2026)

longht chạy thử FE với BE thật trên máy local: nhánh `longht`, BE develop `4ace2cb` và `634b9c8`. Không sửa BE; các điểm dưới đây cần
BE xem. Cách dựng dữ liệu demo: `docs/demo-data-setup.md`.

## Cấu hình

1. **Múi giờ:**
   - `application-dev.yml` đặt datasource `serverTimezone=UTC`.
   - Chưa có `spring.jpa.properties.hibernate.jdbc.time_zone=Asia/Ho_Chi_Minh`.

   `Migrate_V11.sql` (đầu file) yêu cầu cả DB lẫn BE dùng giờ Việt Nam (+07:00, NFR 2.6). Local đang tạm ghi đè bằng
   `SPRING_DATASOURCE_URL` (`serverTimezone=Asia/Ho_Chi_Minh`) trong `backend/.env`.
2. **Audit:** thiết kế DB dùng Hibernate Envers (`audit_revision`, `audit_revision_entity`), nhưng chưa entity nào có `@Audited`.
3. **`start-local.ps1`:** thông báo lỗi ghi "JDK 25", trong khi `pom.xml` dùng `java.version` 21.
4. **Mật khẩu seed:**
   - Hash trong `Migrate_V11.sql` (`$2a$10$xLmLeVA6…`) không khớp ghi chú "Ipoms@2026 (or password123)": cả 10 tài
     khoản đăng nhập web đều báo 401 `INVALID_CREDENTIALS`. PIN `1234` thì đúng.
   - Local đã đặt lại mật khẩu (xem `docs/demo-data-setup.md`).
   - Cần sửa hash trong file seed, hoặc sửa lại ghi chú.

## Endpoint (chạy demo 17/11)

Luồng chạy hết, mọi bước trả 200: Lab phát lệnh → thợ 5 công đoạn (công đoạn 3 / 4 chạy theo mẻ) → QC1 / QC2 → đóng gói.
FE gắn `TODO(BE-BUSINESS)` / BE THIẾU FIELD cho các điểm sau:

- **Danh sách trả `Page` của Spring** (`number`, không có `page`) ở `/jobs`, `/lab-orders`, `/packing-orders`, `/defect-reports`,
  `/process-logs`. `/rx-orders` thì dùng `PageResponse`. Log BE cũng cảnh báo "Serializing PageImpl instances as-is is not
  supported". FE tạm thêm `page` trong `http.get`.
- **`GET /rx-orders/{id}/production-setup`:**
  - gửi `skipArCoat` thay vì `hasArCoat`;
  - `changeRequest` luôn null (FE cần `recall`);
  - draft không có `savedAt` / `savedBy`;
  - thiếu `contactAddress`, `photos`, `mirrorColor`.
- **`POST /rx-orders/{id}/release`:** không lưu `blankId` của JOB, không kiểm phôi / base / dia.
- **`/lab-orders`, `/packing-orders`:** `dueDate` = null dù đơn có `requestedDate`.
- **`POST /rx-orders/{id}/waiting-blank`:** chỉ đọc `note`, bỏ `expectedDate`.
- **`POST /rx-orders/{id}/cannot-produce`:** cần `reasonCategoryId` (FE tra từ mã); `GET /catalog/reason-categories` bỏ qua `group`.
- **`POST /jobs/{id}/qc-pass`:** bỏ qua body, cho đạt mọi tròng và ghi số đo 0.
- **`POST /jobs/batch-*`:** start / complete từng JOB, không tạo `coating_batch`.
- **`POST /jobs/{id}/defect-reports`:**
  - chuyển đơn sang RETURNED;
  - nhận biết QC theo `department = "QC"`, trong khi seed là `QUALITY`;
  - không ghi `ng_qty`.
- **`POST /rx-orders/{id}/ready-to-delivery`:** kiểm JOB COMPLETED thay vì tròng PASS_2, không đổi tròng sang READY_TO_DELIVERY.
- **`GET /jobs`:** không có `lenses[]`, chỉ có `lensStatus` của tròng đầu.
- **Nối thêm 17/11 (BE `634b9c8`):**
  - `GET /employees`, `GET /reports/worker-statistics`, `PUT /system-parameters/{key}`, `PUT /production-steps/{id}` và
    `/activate|deactivate` **không chặn role**. Ví dụ: `accountant` xem được thống kê lỗi theo thợ (chỉ dành cho Lab Leader / Giám đốc)
    và sửa được tham số hệ thống.
  - `GET /employees`: không lọc `keyword`, `position`, `role`; không chia trang (trả mọi nhân viên); thiếu `linkedUser`.
  - `GET /reports/worker-statistics`: `output` / `okQty` đếm số lần ghi công đoạn, không đếm số tròng.
  - `PUT /system-parameters/{key}`:
    - không kiểm min / max / kiểu;
    - không lưu `reason`;
    - không 409 theo `version`, không `PARAMETER_AFFECTS_DEALERS`;
    - key không tồn tại thì tạo mới thay vì 404.
  - `PUT /production-steps/{id}`, `/activate|deactivate`: bỏ qua `seq`, `version`; `version` không tăng sau khi sửa.
- **Chưa có endpoint:**
  - CS nhận đơn: demo phải dùng `/rx-orders/{id}/transition`;
  - `POST /production-stages/{id}/steps`;
  - `POST /defect-reports/{id}/confirm|dismiss`.
