# Dữ liệu demo Review 1.1 trên staging

Bộ dữ liệu nằm ở `docs/db/staging/review-1.1-demo.sql`. Script này tách khỏi
`docker/init-db` để không tự động nạp vào local hay production, và chỉ chạy sau khi đã nạp đủ
`docker/init-db/01...12`.

## Cách nạp

Trên đúng kết nối MySQL tới schema staging `ipoms`, chạy:

```sql
SET @IPOMS_DEMO_ENV = 'STAGING';
SOURCE docs/db/staging/review-1.1-demo.sql;
```

Script sẽ dừng nếu không có biến xác nhận trên, nếu migration 12 chưa đặt QC2 đúng vị trí, hoặc
nếu bộ demo đã tồn tại. Dữ liệu liên hệ, tên nhân viên, đại lý và khách hàng đều là giả lập; email
dùng miền `example.invalid`. Script không tạo, đổi hay in mật khẩu.

## Tài khoản theo vai trò

Dùng các username seed của bộ `01-init.sql`; mật khẩu staging do người quản trị staging cung cấp
qua kênh riêng, không ghi trong tài liệu này.

| Vai trò | Username |
|---|---|
| System Admin | `admin` |
| Director | `director` |
| Accountant | `accountant` |
| Sales | `sales` |
| Customer Service | `cs` |
| Lab Leader | `lablead` |
| QC | `qc` |
| Worker | `worker` |
| Dealer Head Office | `dealer` |
| Dealer Branch | `branch` |

## Tình huống có sẵn

- Đơn `DEMO-R11-2611-001` đến `DEMO-R11-2611-012` phủ các mốc Pending, Received,
  Ready for Production, đang chờ QC1, đang chờ QC2, In và Đóng gói, Ready to Delivery,
  On Delivering và Success Delivery.
- Có cả sản phẩm Coat One (không AR) và AR Crystal. Đơn Coat One chờ QC2 sau Hard Coat;
  đơn AR chờ QC2 sau AR Coat.
- Bảo hành `WR-2611-901` đến `WR-2611-905` có đủ: mới gửi, CS đã nhận/đang chờ QC, miễn phí,
  có phí và QC từ chối. Tình huống có phí đã có đơn `DEMO-R11-2611-011-BH` đang sản xuất.
- Các dòng `SELECT` cuối script là bộ kiểm tra nhanh; không truy vấn mật khẩu, PIN hay token.
