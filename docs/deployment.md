# Deploy staging: Railway (BE + MySQL) và Vercel (FE)

Nguồn deploy: nhánh **`develop`**. Không deploy từ nhánh cá nhân, không push thẳng `develop` / `main`; thay đổi vào `develop` qua PR.

Thứ tự: (1) kiểm tra SQL trên máy → (2) tạo MySQL trên Railway và chạy 14 file SQL → (3) BE trên Railway → (4) FE trên Vercel → (5) kiểm tra.

## 1. Kiểm tra bộ SQL trên máy (bắt buộc trước khi chạy lên Railway)

Bộ khởi tạo là `docker/init-db/01…14*.sql`, chạy đúng thứ tự tên file. Không có Flyway; `ddl-auto: none` ở profile `dev` và `staging`, nên schema chỉ đến từ các file này.

```bash
# DB mới, container tạm (không đụng volume dev), cổng 33069
docker run -d --name ipoms_initdb_check -e MYSQL_DATABASE=ipoms -e MYSQL_USER=ipoms_user \
  -e MYSQL_PASSWORD=check -e MYSQL_ROOT_PASSWORD=rootcheck -e TZ=Asia/Ho_Chi_Minh -p 33069:3306 \
  -v "$(pwd)/docker/init-db:/docker-entrypoint-initdb.d:ro" mysql:8.4 \
  --default-time-zone=+07:00 --character-set-server=utf8mb4 --collation-server=utf8mb4_0900_ai_ci
docker logs -f ipoms_initdb_check   # phải thấy "running .../14-dealer-phone-and-warranty-order-index.sql" rồi "MySQL init process done"
docker rm -f ipoms_initdb_check
```

Trên Git Bash (Windows) thêm `MSYS_NO_PATHCONV=1` trước `docker run` và dùng `$(pwd -W)`.

## 2. MySQL trên Railway

1. Tạo service **MySQL** (ưu tiên image `mysql:8.4`, cùng bản với Docker/Workbench).
2. Đặt múi giờ server (một lần, bằng tài khoản root): `SET GLOBAL time_zone = '+07:00';`. JDBC cũng đặt `serverTimezone=Asia/Ho_Chi_Minh`, nhưng giá trị mặc định `CURRENT_TIMESTAMP` trong bảng theo múi giờ server.
3. Chạy 14 file theo thứ tự qua TCP proxy công khai của Railway (Host/Port/Password lấy ở tab *Connect* của service MySQL):

```bash
export MYSQL_PWD='<MYSQLPASSWORD>'
for f in docker/init-db/*.sql; do
  echo "== $f"
  docker run --rm -i -e MYSQL_PWD mysql:8.4 \
    mysql -h <PROXY_HOST> -P <PROXY_PORT> -u root --default-character-set=utf8mb4 < "$f" || break
done
```

Dừng ngay ở file lỗi, không chạy tiếp. Các file 01–06 tạo schema/seed; 07 chuyển QC2 vào công đoạn 5 (lịch sử), **12 đưa QC2 về sau công đoạn phủ cuối** (bắt buộc chạy sau 07); 13 đổi tên danh mục lỗi / bước sản xuất sang tiếng Việt; 14 thêm `uq_dealer_phone` và cho 1 yêu cầu bảo hành có nhiều đơn (UC-CS-14). Không bỏ file nào.

Schema luôn tên **`ipoms`**: `01-init.sql` chạy `CREATE DATABASE IF NOT EXISTS ipoms` và các file 01, 02, 10, 11 có `USE ipoms`. Schema mặc định Railway tạo (`railway`) không dùng; ở bước 3 đặt `DB_NAME=ipoms`. `ipoms` phải rỗng trước khi chạy 01. Không dùng các file trong `docs/db/workbench/` cho Railway (bộ đó dành cho Workbench có dữ liệu cũ).

DB Railway đã có dữ liệu từ lần trước: chỉ chạy các file **sau** file cuối cùng đã chạy (ví dụ đã chạy đến 12 thì chạy 13 rồi 14). Sao lưu trước.

Seed có tài khoản demo mật khẩu `Ipoms@2026`: đổi mật khẩu sau khi lên staging.

## 3. Backend trên Railway

Service từ repo GitHub, nhánh **`develop`**, *Root Directory* `backend` (Railway dùng `backend/Dockerfile`). Ứng dụng đọc cổng từ biến `PORT` do Railway cấp.

| Biến | Giá trị |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `staging` |
| `DB_HOST` / `DB_PORT` | `${{MySQL.MYSQLHOST}}` / `${{MySQL.MYSQLPORT}}` (mạng nội bộ Railway) |
| `DB_NAME` | `ipoms` (schema do `01-init.sql` tạo) |
| `DB_USER` / `DB_PASSWORD` | `${{MySQL.MYSQLUSER}}` / `${{MySQL.MYSQLPASSWORD}}` nếu user đó có quyền trên `ipoms`; nếu không, tạo user riêng với `GRANT ALL ON ipoms.*` |
| `JWT_SECRET` | khoá Base64 ≥ 256 bit, **bắt buộc**: thiếu thì BE không khởi động (chỉ profile `dev` có khoá riêng). Tạo bằng `openssl rand -base64 48`. Đổi khoá thì mọi người phải đăng nhập lại |
| `CORS_ALLOWED_ORIGINS` | URL Vercel, ví dụ `https://ipoms.vercel.app` (nhiều URL cách nhau bằng dấu phẩy) |
| `UPLOAD_DIR` | `/app/uploads`, gắn **Volume** Railway vào `/app/uploads` để ảnh/tệp không mất khi deploy lại |
| `MAIL_ENABLED` | `false` (mặc định của profile `staging`) |

**Email:** Railway Hobby/Trial chặn SMTP 465/587. Với `MAIL_ENABLED=false`, BE không gửi mà ghi log `Mail disabled (app.mail.enabled=false); not sent to …`; nghiệp vụ không bị lỗi. Chỉ đặt `MAIL_ENABLED=true` (cùng `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`) trên host cho phép SMTP. Chức năng có gửi mail (chỉ là thông báo, không có mật khẩu tạm):
- Kết quả duyệt yêu cầu phê duyệt chiết khấu / điều khoản (UC-DR-08) → người tạo yêu cầu.
- Kết quả xử lý yêu cầu thu hồi đơn (UC-CS-02) → người gửi yêu cầu.
- Yêu cầu bảo hành mới (UC-SL-11) → nhân viên CS.

Múi giờ JVM là `Asia/Ho_Chi_Minh` (đặt trong Dockerfile).

## 4. Frontend trên Vercel

Project từ repo GitHub, nhánh **`develop`**, *Root Directory* `frontend`, framework Vite (build `npm run build`, output `dist`). `frontend/vercel.json` chuyển mọi đường dẫn về `index.html` cho router.

| Biến | Giá trị |
|---|---|
| `VITE_API_BASE_URL` | `https://<backend>.up.railway.app/api/v1` |

Biến `VITE_*` được nhúng lúc build: đổi biến thì phải deploy lại.

## 5. Kiểm tra sau deploy

1. `GET https://<backend>/api/health` trả OK; log BE không có lỗi kết nối DB.
2. Đăng nhập bằng một tài khoản demo trên URL Vercel (không lỗi CORS).
3. Admin → Stage Configuration: QC2 nằm ở AR Coat, Packing ngay sau Stamping (kết quả của file 12).
4. Chạy thử luồng chính: tạo đơn → CS tiếp nhận → Lab Leader release → trạm quét công đoạn → QC1/QC2 → Ready to Delivery → giao.
5. Tải ảnh/tệp lên, deploy lại BE, ảnh vẫn còn (Volume).
