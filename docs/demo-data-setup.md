# Dữ liệu demo: FE nối BE thật trên máy local

longht, 17/11/2026. Dùng khi demo luồng Lab Leader → Thợ → QC → đóng gói với BE thật (nhánh `longht`, BE develop `4ace2cb`
và `634b9c8`). Chỉ áp dụng cho DB local: không chạy trên DB dùng chung.

## 1. Chạy BE và FE

1. MySQL 8.4 với `default-time-zone='+07:00'` trong `my.ini` (mục `[mysqld]`). Kiểm: `SELECT @@global.time_zone` trả `+07:00`.
2. DB `ipoms` đã nạp `docs/db/Migrate_V11.sql`.
3. `backend/.env` (đã gitignore, không commit) gồm:
   - `JAVA_HOME`, `DB_USER`, `DB_PASSWORD`.
   - `SPRING_DATASOURCE_URL`: URL của `application-dev.yml`, đổi `serverTimezone=Asia/Ho_Chi_Minh`.
4. Chạy BE: `powershell -File backend\start-local.ps1`. Kiểm: `http://localhost:8080/api/health`, `http://localhost:8080/swagger-ui/index.html`.
5. `frontend/.env.development.local` (gitignored; chỉ nạp với `npm run dev`, không ảnh hưởng `npm run dev:mock`):
   ```
   VITE_MOCK_DOMAINS=catalog,dealer,finance,warranty
   ```
   Các domain auth, account, order, production, quality, report gọi BE qua proxy Vite (`/api` → `http://localhost:8080`). Các path BE
   chưa có vẫn chạy mock, danh sách ở `BE_MISSING` trong `frontend/src/services/mockDomains.ts`.
6. Chạy FE: `cd frontend && npm run dev`, mở `http://localhost:5173`.

## 2. Tài khoản

**Mật khẩu web:** hash trong `Migrate_V11.sql` không khớp ghi chú của file (cả `Ipoms@2026` lẫn `password123` đều sai).
Trên DB local đã đặt lại mật khẩu của **10 tài khoản seed** về `Ipoms@2026`, `must_change_password = 0`:

```sql
-- Hash BCrypt (cost 10) của "Ipoms@2026", sinh bằng spring-security-crypto (BCryptPasswordEncoder)
UPDATE user_account
SET password_hash = '$2a$10$B0Dhxv.bW5kKEcQ5GyQctuRoJkjKczcS4QyzeJEKnY7UP7IeJh8ZC',
    must_change_password = 0, failed_login_count = 0, locked_until = NULL
WHERE id BETWEEN 1 AND 10;
```

| Tài khoản | Role | Đăng nhập |
|---|---|---|
| admin, director, accountant, sales, cs, dealer, branch | theo tên | web: `Ipoms@2026` |
| lablead | LAB_LEADER | web: `Ipoms@2026` (PIN 1234 cũng được) |
| qc | QC | web: `Ipoms@2026` (PIN 1234 cũng được) |
| worker | WORKER | trạm: mã `worker`, PIN `1234` (giữ nguyên seed) |

## 3. Đơn demo

DB seed không có đơn RX. BE chưa có endpoint "CS nhận đơn", nên đơn được chuẩn bị bằng API, ngoài FE:

1. `dealer` gửi đơn: `POST /api/v1/rx-orders/submit`.
   - Body: `dealerId: 1`, `salesEmployeeCode: "sales"`, một dòng tròng `lensProductId` 2 (AR Crystal, có công đoạn 4) hoặc 1 (Coat One), hai mắt R / L.
   - Body có tiếng Việt thì gửi từ file UTF-8 (`--data-binary @file.json`): curl trên Git Bash gửi chuỗi trực tiếp bị sai mã hoá → 400.
2. `lablead` chuyển đơn sang RECEIVED:
   - `POST /api/v1/rx-orders/{id}/transition`, body `{"targetStatus":"RECEIVED","reason":"Demo data: CS receive"}`.
   - Chỉ dùng để chuẩn bị dữ liệu. FE không gọi `/transition`.

Trạng thái ngày 17/11:

| Đơn | Mã | Tròng | Trạng thái |
|---|---|---|---|
| 1 | DLR-HN-001-2611-001 | AR Crystal | READY_TO_DELIVERY (chạy thử bằng API, JOB `J-DEMO-1`) |
| 2 | DLR-HN-001-2611-002 | AR Crystal | READY_TO_DELIVERY (chạy thử qua proxy Vite, JOB `J-DEMO-2`) |
| 3 | DLR-HN-001-2611-003 | AR Crystal | RECEIVED: dùng để demo trên FE |
| 4 | DLR-HN-001-2611-004 | Coat One (không AR) | RECEIVED: dùng để demo trên FE |

## 4. Luồng demo trên FE

1. `lablead` → Duyệt đơn → mở đơn 3 hoặc 4.
   - Chọn công đoạn (AR tự tick theo lớp phủ), số JOB, phôi → Phát lệnh.
   - Đơn chuyển IN_PROCESS, tạo 1 JOB.
2. `worker` (PIN) → Trạm sản xuất → quét số JOB.
   - Bắt đầu / Hoàn thành công đoạn 1, 2. Sau công đoạn 2, JOB "Chờ QC" (QC1).
3. `qc` → Trạm QC → JOB đang chờ QC1 → "Đạt cả cặp" → Lưu kết quả.
4. `worker`: công đoạn 3 (và 4 nếu có AR) chạy theo mẻ (chọn JOB → Bắt đầu mẻ / Hoàn thành mẻ), sau đó công đoạn 5.
5. `qc`: QC2 → "Đạt cả cặp".
6. `worker` → Đóng gói → đơn có "Sẵn sàng giao" → đơn chuyển READY_TO_DELIVERY.

Lưu ý: BE không lưu số đo QC, phôi đã chọn hay mã mẻ. Chi tiết ở `docs/notes-for-trenpt-be-local.md`.
