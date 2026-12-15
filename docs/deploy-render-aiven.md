# Deploy staging: Render (BE) + Aiven (MySQL) + Cloudinary (file upload) + Vercel (FE)

Phương án miễn phí thay Railway (Railway hết hạn từ 09/12/2026). Cách cũ (Railway + Vercel) vẫn ở [deployment.md](deployment.md);
phần chung (bộ 21 file SQL, kiểm tra sau deploy) đọc ở đó.

| Phần | Dịch vụ | Gói | Ghi chú |
|---|---|---|---|
| BE | Render, Web Service chạy Docker | Free (512 MB RAM) | Ngủ sau ~15 phút không có request; mục 5 giữ cho BE thức |
| DB | Aiven for MySQL | Free | MySQL 8, bắt buộc SSL, dung lượng nhỏ (theo dõi ở mục 6) |
| File upload | Cloudinary | Free | Ảnh đơn / QC / bảo hành / giao hàng, minh chứng thanh toán, file yêu cầu hạn mức |
| FE | Vercel | Hobby | Như cũ, chỉ đổi `VITE_API_BASE_URL` |

Ổ đĩa của Render free bị xoá mỗi lần khởi động lại hoặc deploy, nên BE lưu file lên Cloudinary (`STORAGE_TYPE=cloudinary`).
Máy dev, Docker và VPS vẫn lưu ra ổ đĩa (mặc định `STORAGE_TYPE=local`).

Thứ tự: (1) Cloudinary → (2) Aiven và 21 file SQL → (3) BE trên Render → (4) FE trên Vercel → (5) giữ BE thức → (6) kiểm tra.
Giá và giới hạn gói free của các dịch vụ có thể đổi: xem lại trang giá của từng dịch vụ trước khi làm.

## 1. Cloudinary

1. Tạo tài khoản tại cloudinary.com (một tài khoản chung của nhóm).
2. Dashboard → *API Keys* (hoặc *Programmable Media* → *Dashboard*): chép **API environment variable** dạng
   `cloudinary://API_KEY:API_SECRET@CLOUD_NAME`. Đây là `CLOUDINARY_URL`, coi như mật khẩu: không đưa vào git hay chat.

Không cần bật thêm gì. BE upload mọi file dưới dạng **raw** với kiểu phân phối **authenticated** ([CloudinaryFileStore](../backend/src/main/java/vn/ipoms/infrastructure/storage/CloudinaryFileStore.java)):

- không có URL công khai; chỉ BE (có API secret) tải được file;
- PDF và ảnh như nhau, không vướng chặn tải PDF của gói free;
- BE vẫn kiểm tra quyền và phạm vi dữ liệu rồi mới trả file; API và FE không đổi.

File nằm trong thư mục `CLOUDINARY_FOLDER` (mặc định `ipoms`), tên giống đường dẫn lưu trong DB, ví dụ `ipoms/defects/12/2b1f…e9.jpg`.
Dùng thư mục khác cho mỗi môi trường nếu chung một tài khoản (ví dụ `ipoms-staging`, `ipoms-demo`).

## 2. Aiven for MySQL

1. Tạo tài khoản tại aiven.io → *Create service* → **MySQL** → gói **Free**. Chọn vùng gần Singapore nhất mà gói free cho chọn.
2. Mở service → *Overview* → *Connection information*: chép `Host`, `Port`, `User` (`avnadmin`), `Password`.
   SSL bắt buộc (`ssl-mode=REQUIRED`).
3. Múi giờ: Aiven không cho `SET GLOBAL`. Đặt ở *Service settings* → *Advanced configuration* → `mysql.default_time_zone` = `+07:00`
   (để giá trị mặc định `CURRENT_TIMESTAMP` theo giờ Việt Nam). JDBC vẫn gửi giờ Việt Nam cho các cột DATETIME.
4. Chạy 21 file SQL theo thứ tự (DB `ipoms` phải chưa có; `01-init.sql` tự tạo, không dùng `defaultdb`):

```bash
export MYSQL_PWD='<AIVEN_PASSWORD>'
for f in docker/init-db/*.sql; do
  echo "== $f"
  # 01 tạo schema ipoms; các file sau chạy trên ipoms (03–09, 12, 20, 21 không tự có `USE ipoms`).
  case "$f" in */01-*) db= ;; *) db=ipoms ;; esac
  docker run --rm -i -e MYSQL_PWD mysql:8.4 \
    mysql -h <AIVEN_HOST> -P <AIVEN_PORT> -u avnadmin --ssl-mode=REQUIRED --default-character-set=utf8mb4 $db < "$f" || break
done
```

Trên Git Bash (Windows) thêm `MSYS_NO_PATHCONV=1` trước `docker run` nếu đường dẫn bị đổi. Dừng ngay ở file lỗi.

Đã kiểm tra trước (15/12/2026) với bộ 21 file: không có `DEFINER`, `SET GLOBAL` hay lệnh cần quyền SUPER; mọi bảng có khoá chính
(Aiven bật `sql_require_primary_key`). Vẫn có thể có khác biệt khác của Aiven: lỗi ở file nào thì báo lại để sửa file đó.

Seed có tài khoản demo mật khẩu `Ipoms@2026`: đổi mật khẩu sau khi lên staging.

## 3. Backend trên Render

Repo có sẵn Blueprint [render.yaml](../render.yaml): Web Service `ipoms-backend`, Docker từ `backend/Dockerfile`, vùng Singapore,
gói Free, nhánh `main`, health check `/api/health`.

1. Tạo tài khoản render.com, kết nối GitHub (cần quyền đọc repo).
2. *New* → **Blueprint** → chọn repo → Render đọc `render.yaml` và hỏi các biến `sync: false`:

| Biến | Giá trị |
|---|---|
| `DB_HOST` / `DB_PORT` | Host / Port của Aiven |
| `DB_USER` / `DB_PASSWORD` | `avnadmin` / mật khẩu Aiven |
| `CORS_ALLOWED_ORIGINS` | URL Vercel của FE, ví dụ `https://<ten>.vercel.app` (nhiều URL cách nhau bằng dấu phẩy) |
| `CLOUDINARY_URL` | `cloudinary://API_KEY:API_SECRET@CLOUD_NAME` ở mục 1 |

Biến đã điền sẵn trong `render.yaml`: `SPRING_PROFILES_ACTIVE=staging`, `DB_NAME=ipoms`, `DB_SSL_MODE=REQUIRED`,
`STORAGE_TYPE=cloudinary`, `CLOUDINARY_FOLDER=ipoms`, `MAIL_ENABLED=false`, `JAVA_TOOL_OPTIONS` (giữ JVM trong 512 MB),
`JWT_SECRET` do Render tự sinh một lần (khoá Base64 256 bit; đổi khoá thì mọi người phải đăng nhập lại).

3. Deploy đầu tiên build Maven trong Docker, mất vài phút. Xong thì mở `https://<ten-service>.onrender.com/api/health`.
4. Merge vào `main` thì Render tự deploy lại (`autoDeploy: true`).

Không dùng Render Persistent Disk (chỉ có ở gói trả phí); `UPLOAD_DIR` không cần đặt khi `STORAGE_TYPE=cloudinary`.

## 4. Frontend trên Vercel

Như [deployment.md](deployment.md) mục 4, với:

| Biến | Giá trị |
|---|---|
| `VITE_API_BASE_URL` | `https://<ten-service>.onrender.com/api/v1` |

Biến `VITE_*` được nhúng lúc build: đổi biến thì phải deploy lại. FE và BE cùng deploy từ nhánh **`main`**: `frontend/vercel.json`
(`ignoreCommand`) chỉ build `main`, `render.yaml` đặt `branch: main`.

## 5. Giữ BE thức (gói Free)

Render free ngủ sau ~15 phút không có request; lần gọi sau phải khởi động lại Spring Boot (khoảng 1 phút, FE báo lỗi mạng
hoặc chờ lâu). Đặt một dịch vụ gọi `GET https://<ten-service>.onrender.com/api/health` mỗi 10–14 phút, ví dụ UptimeRobot
(monitor HTTP(s), 5–10 phút) hoặc cron-job.org. Gói free có khoảng 750 giờ chạy mỗi tháng, đủ cho một service chạy liên tục.

Trước buổi demo / bảo vệ: mở `/api/health` trước vài phút để chắc BE đã thức.

## 6. Kiểm tra sau deploy và theo dõi

1. `GET /api/health` trả OK, log Render không có lỗi kết nối DB (lỗi SSL → kiểm tra `DB_SSL_MODE=REQUIRED`).
2. Đăng nhập tài khoản demo trên URL Vercel (không lỗi CORS).
3. Tải một ảnh lên (ví dụ ảnh đơn RX), mở lại thấy ảnh; trên Cloudinary *Media Library* thấy file trong thư mục `ipoms/…`
   (loại *raw*, *authenticated*). Deploy lại BE (*Manual Deploy*), ảnh vẫn mở được.
4. Mở một minh chứng thanh toán dạng PDF.
5. Các bước còn lại như [deployment.md](deployment.md) mục 5 (Stage Configuration, luồng chính).

Theo dõi: dung lượng DB trên Aiven (bảng `*_aud` tăng dần), credit hằng tháng trên Cloudinary, email cảnh báo của Aiven
(gói free có thể bị tắt khi lâu không dùng) và Render.

## 7. Chuyển file cũ (nếu có)

File đang nằm trên ổ đĩa (thư mục `UPLOAD_DIR` của máy cũ) giữ đúng đường dẫn trong DB khi upload lên Cloudinary với
`public_id = <CLOUDINARY_FOLDER>/<đường dẫn>`, `resource_type = raw`, `type = authenticated`. DB không phải sửa.
Railway đã dừng từ 09/12/2026 nên file trên Volume cũ có thể không còn; khi đó chỉ file upload mới có trên Cloudinary.
