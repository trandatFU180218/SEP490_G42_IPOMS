# Khởi tạo và nâng cấp IPOMS bằng MySQL Workbench

Bộ Workbench dùng MySQL 8.4, schema `ipoms` và múi giờ `+07:00`. Tất cả file cần cho Admin, Kế toán và Giám đốc nằm trong thư mục này. Docker tiếp tục dùng bộ độc lập ở [docker/init-db](../../docker/init-db).

## Đường chuẩn (từ 11/12/2026)

1. **Thành viên dựng DB local (dev / demo):** [ipoms-schema-full.sql](ipoms-schema-full.sql) rồi [ipoms-data-demo.sql](ipoms-data-demo.sql). Không chạy thêm migration hay file demo nào: hai file đã có migration 17–22, dữ liệu dịch vụ của demo7 và quyền `CREDIT_REQUEST_VIEW`. Dữ liệu sinh theo một ngày demo; số đơn, số JOB và khoảng ngày ghi ở đầu file data. Demo ngày khác: [sinh lại](#sinh-dữ-liệu-theo-ngày-demo).
   ```bash
   mysql --default-character-set=utf8mb4 -u<user> -p < docs/db/ipoms-schema-full.sql
   mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo.sql
   ```
2. **DB đang có dữ liệu (máy thành viên, Railway):** **sao lưu trước** (`mysqldump --single-transaction --routines ipoms > ipoms-backup.sql`), rồi chạy `docker/init-db` 17 → 18 → 19 → 20 → 21 → 22 theo thứ tự trên đúng schema. Mỗi file kiểm trước khi đổi nên chạy lại không sao, không xoá dữ liệu.
   - 17 điền `std_minutes_applied` cho các lần đã hoàn thành theo phút **đang cấu hình lúc chạy**, còn 21 mới điền phút chuẩn của các bước. Nếu DB chưa từng chạy 17, chạy **21 trước 17** (18 → 19 → 20 → 21 → 17) thì "Thời gian / định mức" của các lần cũ theo phút mới, giống bộ 2 file ở mục 1. Thứ tự này không đổi sản lượng hay số lần làm nhanh (đã kiểm 11/12 trên bộ 63 đơn cũ: cùng 180 và 2).
   - DB chưa từng chạy phần dữ liệu của demo7 (danh mục dịch vụ, luật dịch vụ) thì chạy thêm [ipoms-data-demo7.sql](ipoms-data-demo7.sql) sau 20. File không còn `USE`, nên chọn đúng schema trước.
3. **Docker dựng mới:** `docker/init-db` 01 → 22 chạy tự động khi tạo volume. Bộ này chỉ có tài khoản, danh mục và cấu hình, **không có dữ liệu đơn**. **Không nạp thêm `ipoms-data-demo.sql` lên DB này**: file đó đã gồm tài khoản và danh mục nên báo trùng khoá (1062). Cần dữ liệu demo thì dựng DB riêng bằng 2 file ở mục 1, hoặc [Chạy DB demo bằng Docker](#chạy-db-demo-bằng-docker).
4. **Quy tắc khi viết script schema mới:**
   - Chạy lại được: kiểm cột / bảng / ràng buộc trước khi thêm, không xoá dữ liệu.
   - Không viết cứng `USE`: script chạy trên schema đang chọn.
   - Thêm cùng lúc vào `docker/init-db/NN-…` (số tiếp theo), bản giống hệt trong [workbench](workbench/), và `ipoms-schema-full.sql`.
   - Sinh lại `ipoms-data-demo.sql` bằng `python docs/db/tools/build_demo_data.py --demo-date YYYY-MM-DD`.
   - Không tạo thêm `ipoms-data-demoN.sql`.

## Chọn điểm bắt đầu

| Database hiện tại | Cách chạy |
|---|---|
| MySQL mới, chưa có bảng IPOMS | Chạy [Migrate_V11.sql](Migrate_V11.sql) một lần, sau đó chạy các file trong [workbench](workbench/) từ `02` đến `22`. |
| Đã chạy bản `Migrate_V11.sql` hiện tại, có dữ liệu của nhóm | Sao lưu schema **kèm dữ liệu**, thử trên bản sao ở một MySQL riêng và tạm dừng BE khi nâng cấp. Bắt đầu từ migration còn thiếu trong bảng bên dưới. Chạy lại baseline sẽ đụng bảng và seed đang có. |
| Đã chạy một số migration Docker hoặc chỉnh tay | Đối chiếu `SHOW CREATE TABLE`, khóa, seed và bảng audit với **toàn bộ file** tương ứng. Bỏ qua file đã áp dụng đầy đủ. Nếu chỉ có một phần của `02`–`04`, đối chiếu từng lệnh trên bản sao trước khi áp dụng phần thiếu. `08` tự nhận biết các cột tài chính đã có đúng kiểu. |
| DB dùng V14 hoặc baseline khác | Xác định phiên bản bảng đơn hàng, lịch sử và Worker/QC trước. Quy trình này đã kiểm tra với V11 hiện tại trong Git. |

Trong Workbench, mở từng file bằng **File → Open SQL Script** và chạy toàn bộ file trên cùng kết nối. Chọn chế độ dừng khi có lỗi. Các script chọn đích `ipoms` nên chỉ đổi **default schema** trong giao diện là chưa đủ để thử trên bản sao cùng máy chủ. Tài khoản chạy migration cần quyền sửa schema, tạo bảng tạm và tạo/xóa procedure. MySQL tự commit DDL. Nếu lỗi giữa file, xem **Action Output** và kiểm tra những lệnh đã thành công trước khi tiếp tục.

## Bộ file gộp (dựng nhanh DB mới)

Hai file, nạp theo thứ tự, là đủ một DB demo (chỉ dev/staging, không nạp production):

1. [ipoms-schema-full.sql](ipoms-schema-full.sql): 85 bảng và danh mục cố định (trạng thái, công đoạn, role, mã lỗi tiếng Việt theo init-db 13).
2. [ipoms-data-demo.sql](ipoms-data-demo.sql): tài khoản mẫu theo role, 4 đại lý / 4 chi nhánh cùng 4 đại lý mới mã tạm, 5 worker + 2 QC, danh mục 3.846 tròng và luật dịch vụ, hơn 200 đơn RX trong 4 tháng tới ngày demo, đủ trạng thái kèm JOB, QC, lỗi / làm lại, giao hàng, bảo hành, phiếu thanh toán và công nợ (trong hạn, sắp đến hạn, quá hạn, gần và vượt hạn mức), danh mục 873 phôi. Bản ghi chờ xử lý cho từng role: [docs/demo-scenarios.md](../demo-scenarios.md). Đủ số liệu cho Dashboard Director, Thống kê sản xuất, Thống kê worker, Công nợ.

```bash
mysql --default-character-set=utf8mb4 -u<user> -p < docs/db/ipoms-schema-full.sql
mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo.sql
```

> **File `ipoms-data-demo2.sql` … `ipoms-data-demo9.sql` là lịch sử, không chạy lẻ.** Nội dung của chúng đã nằm trong bộ 2 file gộp và các migration `docker/init-db` (demo5 = 16, schema của demo7 = 20, demo8 = 01 / 15, demo9 = 19). `ipoms-data-demo5.sql` **không chạy lại được** (lần 2 báo lỗi `DROP INDEX`). `ipoms-data-demo7.sql` không còn `USE ipoms;` (11/12): chọn đúng schema trước khi chạy.

**Bằng Docker** (MySQL riêng, project `ipoms_demo`, không đụng DB dev hay staging). Xem mục [Chạy DB demo bằng Docker](#chạy-db-demo-bằng-docker) bên dưới.

> File compose demo có tên project riêng (`ipoms_demo`, 03/12). Trước đó nó trùng project `docker` và service `mysql` với `docker-compose.dev.yml`, nên `up` có thể **thay container `ipoms_mysql_dev`** (dữ liệu dev vẫn còn trong volume, chạy lại `docker compose -f docker-compose.dev.yml up -d` là về). Ai đã dựng demo bằng bản cũ: volume cũ tên `docker_ipoms_mysql_data_demo`, bản mới dùng `ipoms_demo_ipoms_mysql_data_demo` và tự nạp lại dữ liệu demo; xoá volume cũ khi không cần (`docker volume rm docker_ipoms_mysql_data_demo`). `docker-compose.staging.yml` vẫn chung project `docker` với file dev: đừng chạy hai file này cùng lúc trên một máy.

**DB đã dựng bằng bộ file cũ** (`ipoms-schema-full.sql` + `ipoms-data-demo.sql` bản Review 1.1 trước 30/11/2026 + `ipoms-data-demo2.sql` + `ipoms-data-demo3.sql`): sao lưu, chạy các migration [workbench/14](workbench/14-dealer-phone-and-warranty-order-index.sql) và [workbench/15](workbench/15-warranty-old-lens-tracking.sql) (đổi schema, chạy lại không sao), rồi chạy **một lần** [ipoms-data-demo4.sql](ipoms-data-demo4.sql) (chỉ có dữ liệu) để có đúng dữ liệu của bộ 2 file trên, cộng dữ liệu phôi:

```bash
mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/workbench/14-dealer-phone-and-warranty-order-index.sql
mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/workbench/15-warranty-old-lens-tracking.sql
mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo4.sql
```

**Bản cập nhật sau demo4:** chạy [ipoms-data-demo5.sql](ipoms-data-demo5.sql) (luồng bảo hành thống nhất qua đơn -BH, chỉ đổi schema, chạy lại không sao). DB đã có dữ liệu demo chỉ cần chạy file này; DB mới dựng từ bộ 2 file gộp đã có sẵn thay đổi.

```bash
mysql --default-character-set=utf8mb4 -u<user> -p ipoms < docs/db/ipoms-data-demo5.sql
```

- Phần đơn (3 đại lý, 4 worker, QC02, 50 đơn 08–11/2026) chỉ chạy được một lần; DB có đơn tự tạo trùng mã `2608-…`–`2610-…` hoặc `2611-101` trở lên sẽ báo lỗi.
- Phần phôi lấy từ file Excel `TRA CUU TRONG RX VA PHOI.xlsx.xlsm` (sheet `DS PHÔI`, `DS THÀNH PHẨM`; không lưu trong repo): 1 phiên bản nhập `BLANK` hiện hành, 870 phôi, 35.518 dòng tròng → phôi cho 1.557 / 3.844 tròng RX. Quy tắc ghép: cùng chiết suất + vật liệu + màu + tính năng (4 slicer chung của file Excel); tròng SV / FF PRO dùng phôi SV, tròng BF dùng phôi FT / RT đúng design. Phôi không có mã trong sheet được đặt mã `PHOI-nnnn`. SQL đã sinh nằm ở [staging/demo4-blank-catalog.sql](staging/demo4-blank-catalog.sql) (bộ 2 file mới cũng nạp file này).
- Sinh lại: `python docs/db/tools/build_demo4.py` (Docker). Script dựng lại DB theo bộ file cũ, chạy demo4 và so với bộ 2 file trước khi có ngày demo, nên không còn khớp bộ hiện tại. Khi file Excel đổi: đặt file vào `docs/db/`, chạy `python docs/db/tools/blank_catalog_from_excel.py "docs/db/TRA CUU TRONG RX VA PHOI.xlsx.xlsm" docs/db/staging/demo4-blank-catalog.sql` (cần `openpyxl`), rồi sinh lại bộ 2 file. `build_demo4.py` chỉ đúng với bộ cũ.

Tài khoản mới (`dealer_hcm`, `branch_hcm1`, `branch_hcm2`, `dealer_dn`, `branch_dn1`, `dealer_hp`) dùng chung mật khẩu với tài khoản `dealer`; worker `W02`–`W05` dùng PIN của `worker`.

Cách sinh lại theo ngày demo: xem [Sinh dữ liệu theo ngày demo](#sinh-dữ-liệu-theo-ngày-demo).

## Sinh dữ liệu theo ngày demo

Mọi mốc thời gian trong [ipoms-data-demo.sql](ipoms-data-demo.sql) tính theo **ngày demo**. File trong repo đang sinh cho
03/01/2027 (xem đầu file). Demo ngày khác thì chạy lại một lệnh, Docker phải đang chạy, mất khoảng 1 phút:

```bash
python docs/db/tools/build_demo_data.py --demo-date 2027-01-15
```

Lệnh ghi lại `ipoms-data-demo.sql` và [docs/demo-scenarios.md](../demo-scenarios.md) (bản ghi, các bước bấm, bản dự phòng cho
từng role). Cùng ngày demo và cùng nguồn thì luôn ra cùng dữ liệu. Thêm `--out-dir <thư mục>` để ghi thử ra chỗ khác.
Ngày demo sớm nhất là 28/11/2026.

- **Khoảng thời gian:** 4 tháng, tới 17:30 ngày làm việc liền trước ngày demo. Demo vào đầu tháng thì tháng đó vẫn có số: xưởng
  làm cả Chủ nhật trong tuần đầu; demo đúng ngày 1 thì có thêm ca đêm 00:10–07:00.
- **Sau ngày demo** chỉ có ngày hẹn giao, ngày hẹn phôi, hạn thanh toán và ngày hiệu lực của bảng giá nháp.
- **Đồng hồ máy chạy BE phải đúng ngày demo.** Nạp bộ sinh cho 03/01 rồi mở vào 20/02 thì các màn lọc tháng này sẽ trống.
- **Tài khoản nhận tiền `FACTORY_BANK_*`** là giá trị giả ghi rõ DEMO, không chuyển tiền thật vào đó.

**Ảnh** (chuyển khoản, giao hàng, bảo hành, tròng lỗi) là hình tự vẽ bằng [tools/demo_images.py](tools/demo_images.py), nằm ở
[demo-files/demo](demo-files/demo). File SQL chỉ lưu đường dẫn `demo/<tên>.png`, nên phải chép ảnh cho BE:

```bash
mkdir -p backend/uploads && cp -r docs/db/demo-files/demo backend/uploads/     # UPLOAD_DIR mặc định là backend/uploads
```

Môi trường dùng `cloudinary` thì tải 9 ảnh lên với public id `<thư mục>/demo/<tên>` (phần này chưa thử). Thiếu ảnh thì màn vẫn
chạy, chỉ không xem được ảnh.

**Kiểm nhanh trước giờ demo** khi BE đã bật (chỉ đọc, không đổi dữ liệu):

```bash
python -X utf8 docs/db/tools/check_demo_screens.py --base http://localhost:8080 --today 2027-01-15 --password <mật khẩu demo> --pin <PIN demo>
```

Dòng cuối `every screen has data` là đủ số.

Script dựng MySQL tạm, chạy init-db 01..22, [staging/demo2-service-rules.sql](staging/demo2-service-rules.sql),
[staging/demo3-rx-lens-catalog.sql](staging/demo3-rx-lens-catalog.sql), phần dữ liệu của [ipoms-data-demo7.sql](ipoms-data-demo7.sql),
[staging/demo4-blank-catalog.sql](staging/demo4-blank-catalog.sql), bộ sinh
[tools/demo_data_generator.py](tools/demo_data_generator.py), rồi ghi file và tự nạp lại vào schema mới để so từng dòng. Schema đổi
thì `ipoms-schema-full.sql` cũng được ghi lại. Đừng sửa tay các file sinh ra; sửa nguồn rồi chạy lại.

[staging/review-1.1-demo.sql](staging/review-1.1-demo.sql), [tools/dashboard_demo_generator.py](tools/dashboard_demo_generator.py)
và [tools/build_demo4.py](tools/build_demo4.py) là nguồn của bộ cũ (63 đơn, 08–11/2026), giữ làm lịch sử.

## Chạy DB demo bằng Docker

Cần Docker Desktop đang chạy. Các lệnh dưới chạy trong Git Bash / PowerShell từ thư mục gốc repo.

1. **Kéo code mới**: `git pull`. Khi `docs/db/ipoms-schema-full.sql` hoặc `docs/db/ipoms-data-demo.sql` đổi, phải nạp lại DB (bước 5).
2. **Bật DB demo**:
   ```bash
   cd docker
   docker compose -f docker-compose.demo.yml up -d
   ```
   Cổng mặc định `3307`. Nếu cổng đã bị chiếm (`docker ps` thấy container khác đang giữ `3307`), chọn cổng khác:
   Git Bash `MYSQL_DEMO_PORT=3308 docker compose -f docker-compose.demo.yml up -d`;
   PowerShell `$env:MYSQL_DEMO_PORT=3308; docker compose -f docker-compose.demo.yml up -d`.
   File có `name: ipoms_demo`, nên container `ipoms_mysql_demo` và volume `ipoms_demo_ipoms_mysql_data_demo` tách hẳn
   khỏi DB dev / staging.
3. **Chờ nạp xong** (lần đầu của volume, khoảng 1–2 phút): `docker logs -f ipoms_mysql_demo`, đợi dòng
   `MySQL init process done. Ready for start up.` rồi Ctrl+C. Có dòng `ERROR` là file SQL lỗi: báo người sinh file.
4. **Kiểm tra số liệu**:
   ```bash
   docker exec ipoms_mysql_demo mysql -uipoms_user -pipoms_secret ipoms -e "SELECT (SELECT COUNT(*) FROM rx_order) orders, (SELECT COUNT(*) FROM blank) blanks, (SELECT COUNT(*) FROM lens_blank_conversion) conversions"
   ```
   Phải có 873 phôi, 35.521 dòng tròng → phôi; số đơn bằng số ghi ở đầu `ipoms-data-demo.sql`.
5. **Nạp lại từ đầu** (sau khi kéo file SQL mới, hoặc muốn xoá dữ liệu đã thử): xoá volume demo rồi bật lại,
   container tự nạp lại 2 file.
   ```bash
   docker compose -f docker-compose.demo.yml down -v
   docker compose -f docker-compose.demo.yml up -d      # nhớ đặt lại MYSQL_DEMO_PORT nếu dùng cổng khác
   ```
   `down -v` chỉ xoá volume của project `ipoms_demo`. Không chạy `down -v` với file dev / staging nếu không muốn mất DB đó.
6. **Chạy BE trên DB demo** (profile `dev`, `ddl-auto: none` nên BE không sửa bảng):
   ```bash
   cd backend
   DB_PORT=3307 DB_USER=ipoms_user DB_PASSWORD=ipoms_secret ./mvnw spring-boot:run
   ```
   PowerShell: `$env:DB_PORT=3307; $env:DB_USER='ipoms_user'; $env:DB_PASSWORD='ipoms_secret'; ./mvnw spring-boot:run`.
   Đổi `3307` theo cổng ở bước 2. Sau đó `cd frontend && npm run dev` (BE thật ở `:8080`).
7. **Tắt khi không dùng**: `docker compose -f docker-compose.demo.yml stop` (giữ dữ liệu); bật lại bằng `start`.

## Các migration sau V11

| File | Thay đổi và điểm cần kiểm tra nếu DB đã có dữ liệu |
|---|---|
| [02 – Quyền và audit](workbench/02-admin-foundation-v12.sql) | Vai trò gốc, quyền, mốc hết hiệu lực JWT, sản phẩm tạo thủ công và 11 bảng audit. Giữ tên/nhóm quyền đã có cùng ID và mã. Nếu phát hiện ID/mã quyền xung đột hoặc bộ role V11 khác mặc định, script dừng trước khi sửa bảng nghiệp vụ. |
| [03 – Tài chính](workbench/03-section-c-finance-v13.sql) | Hạn mức được duyệt, snapshot công nợ, chủ sở hữu tệp, phiên bản cấu hình và 9 bảng audit. Các trường snapshot mới có giá trị mặc định theo migration Docker. Số 0 trên phiếu cũ không xác nhận số dư lịch sử tại thời điểm lập. |
| [04 – Duyệt chiết khấu](workbench/04-section-c-approval.sql) | Bổ sung `DEALER_DISCOUNT`, giá trị chiết khấu trước đó và audit. Khóa `approval_request.target_key` được tính lại từ các cột nguồn để kiểm soát yêu cầu đang chờ. |
| [05 – Phiên làm việc tại trạm](workbench/05-section-c-station-session.sql) | Thêm `user_account.station_auth_valid_after`, ban đầu là `NULL`. |
| [06 – Lịch sử trả đơn](workbench/06-order-return-history.sql) | Nới `order_status_history.reason` từ 255 lên 500 ký tự. |
| [07 – QC2 sau Printing](workbench/07-qc2-after-printing.sql) | Chuyển hai bước seed QC2/Packing trong cùng transaction. Nếu tuyến đã đúng, script kết thúc. Nếu tuyến đã tùy biến hoặc còn tròng đang chạy cần chuyển trạng thái theo tuyến cũ, script dừng để người phụ trách sản xuất đối chiếu. |
| [08 – Trường đối soát](workbench/08-finance-srs-fields.sql) | Bổ sung `debt_note` và `transfer_date` ở bảng chính và audit. Giữ nguyên giá trị trường và tham số cảnh báo đã có. Chỉ seed 5 ngày khi chưa có `DUE_SOON_PAYMENT_DAYS`. |
| [09 – Mã đại lý tạm](workbench/09-dealer-temporary-code.sql) | Đồng bộ `DEALER_TMP` từ mã trong bảng đại lý, audit và bộ đếm hiện tại, giữ giá trị cao nhất. Dùng cả khi đã chạy `Migrate_Dealer_Tmp_Code_Sequence.sql` trước đây. |
| [10 – Tên bảng audit](workbench/10-lowercase-audit-tables.sql) | Chuẩn hóa tên vật lý của 20 bảng lịch sử thành `*_aud` để Hibernate ghi được trên MySQL phân biệt hoa thường. Một lệnh đổi tên giữ nguyên bản ghi, revision và khóa ngoại. Chạy lại được khi tên đã đúng. Nếu thiếu bảng hoặc đồng thời có cả hai tên hoa/thường, script dừng để kiểm tra. |
| [11 – Huỷ yêu cầu thanh toán (Set 3)](workbench/11-set3-delivery-payment-fixes.sql) | Thêm `payment_request.cancelled_by` (FK `user_account`) và `cancel_reason` (≤ 255) ở bảng chính và `payment_request_aud` (GBR-SL-22). Phiếu đã CANCELLED được điền người huỷ, lý do và thời điểm từ revision CANCELLED đầu tiên; không có lý do thì `'(migrated)'`. Sau đó thêm `chk_payment_request_cancelled`. Cần chạy 10 trước (script dừng nếu chưa có `payment_request_aud`). Chạy lại được. |
| [12 – QC2 sau công đoạn phủ cuối](workbench/12-qc2-after-last-coating.sql) | Đưa bước QC2 về bước 2 của AR Coat và Packing về bước 2 của Printing & Packing (đảo lại 07). Cổng QC2 thật do BE xác định theo tuyến: sau AR Coat, hoặc sau Hard Coat nếu tuyến không có AR. Tròng PASS_1 của JOB đang chạy đã phủ xong công đoạn phủ cuối mà chưa bắt đầu công đoạn 5 được đưa lại vào hàng chờ QC2 (PASS_2 nếu lần QC2 gần nhất là PASS). Script dừng nếu tuyến đã tùy biến hoặc có JOB đã bắt đầu công đoạn 5 với tròng PASS_1. Chạy lại được. |
| [13 – Tên tiếng Việt cho dữ liệu mẫu](workbench/13-vietnamese-seed-names.sql) | Đổi tên 8 nhóm lỗi, 8 mã lỗi mặc định và 15 bước sản xuất từ tiếng Anh sang tiếng Việt (màn Admin "Danh mục lỗi", "Công đoạn sản xuất"). Chỉ đổi dòng còn đúng tên tiếng Anh ban đầu nên giữ tên Admin đã sửa; chạy lại được. Không đổi tên công đoạn (BE ánh xạ theo tên) và QC1 / QC2. Tên bước chờ xưởng xác nhận. |
| [14 – SĐT đại lý không trùng, nhiều đơn cho 1 yêu cầu bảo hành](workbench/14-dealer-phone-and-warranty-order-index.sql) | Gộp `Migrate_Dealer_Phone_Unique.sql` và `Migrate_V16_Warranty_Order_Index.sql` vào bộ khởi tạo: thêm `uq_dealer_phone` (UC-SL-03) và đổi `rx_order.warranty_request_id` từ UNIQUE sang index thường để 1 yêu cầu bảo hành có nhiều đơn -BH (UC-CS-14). Script dừng trước khi sửa bảng nếu đã có đại lý trùng số điện thoại. DB đã chạy 2 migration cũ thì file này không đổi gì; chạy lại được. |
| [15 – Theo dõi tròng cũ của yêu cầu bảo hành](workbench/15-warranty-old-lens-tracking.sql) | Thêm vào `warranty_request`: lý do, người và thời điểm QC yêu cầu gửi tròng (UC-QC-05 bước 4.1), người và thời điểm CS ghi "Received at lab" (UC-CS-06 bước 7.1). Cột cho phép NULL, khoá ngoại tới `user_account`. Chạy lại được. |
| [16 – Bảo hành thống nhất qua đơn -BH](workbench/16-warranty-unified-bh.sql) | Một yêu cầu bảo hành có nhiều JOB (bỏ unique `production_job.warranty_request_id`, giữ index), `warranty_request.open_key` không còn tính REJECTED. Chạy lại không sao. Cùng nội dung với `ipoms-data-demo5.sql` (file đó không chạy lại được). |
| [17 – Định mức làm nhanh lưu theo lần thực hiện](workbench/17-stage-execution-std-minutes-applied.sql) | Thêm `stage_execution.std_minutes_applied` (chốt 10/12, UC-WK-02 bước 12.1): định mức lúc bấm Hoàn thành = tổng phút các bước đang bật, không tính bước QC (SC-18). Cờ làm nhanh và "Thời gian / định mức" đọc giá trị này, đổi SC-18 sau đó không đổi kỳ cũ. Lần đã hoàn thành chưa có giá trị được điền định mức cấu hình lúc chạy script; `is_flagged` cũ giữ nguyên. Không xoá dữ liệu, chạy lại được: chạy lại sau khi nạp file dữ liệu demo để điền các lần còn trống. Docker: `docker/init-db/17-…`. |
| [18 – Quyền xem đề xuất tín dụng, người xác minh mã đại lý](workbench/18-accountant-recheck.sql) | Quyền 22 `CREDIT_REQUEST_VIEW` cho SALES, ACCOUNTANT, DIRECTOR; `dealer.verified_by` / `verified_at` (và `dealer_aud`). Đại lý đã xác minh trước đó giữ NULL. Chạy lại không sao. |
| [19 – Phạm vi mắt của Rework / Remake](workbench/19-rework-eye-scope.sql) | Đưa các cột của `ipoms-data-demo9.sql` vào bộ migration: `stage_execution.eye` (R/L/BOTH, mặc định BOTH), `stage_execution.lab_disposition_id` (nullable, FK `lab_disposition`), `lab_disposition.eye` (lấy theo mắt của báo cáo lỗi khi vừa thêm cột). Dòng cũ: `eye = BOTH`, `lab_disposition_id = NULL`. Không xoá dữ liệu, chạy lại được, chạy cùng `ipoms-data-demo9.sql` không xung đột. Docker: `docker/init-db/19-…`. |
| [20 – Cột dịch vụ và màu của demo7](workbench/20-service-color-warranty-columns.sql) | `additional_service.tint_type` (và trong `additional_service_aud`), CHECK `price_unit` nhận `ORDER`, `color_feature.is_photochromic`, `service_rule.photochromic_required`, bảng `rx_order_service`. Thiếu các cột này thì danh sách dịch vụ và chi tiết đơn lỗi 500. Phần bảo hành của demo7 / demo8 đã có từ 01, 14, 15. Không `USE`, chạy lại không sao. Dữ liệu dịch vụ của demo7 không nằm trong 20. |
| [21 – Phút chuẩn của các bước sản xuất](workbench/21-production-step-std-minutes.sql) | Điền `production_step.std_minutes` **chỉ khi đang NULL** theo bảng quy trình (11/12): CĐ1 1/1/1/60, CĐ2 5/2/2/1/1, CĐ3 90/210, CĐ4 90, CĐ5 2/1. QC1, QC2 và "Nhuộm màu (tuỳ chọn)" để NULL. Khớp theo công đoạn + tên bước; câu SELECT cuối liệt kê bước không khớp (phải rỗng). Lần đã hoàn thành giữ định mức đã lưu. Không `USE`, chạy lại không sao. |
| [22 – Index ngày cho báo cáo](workbench/22-report-date-indexes.sql) | Thêm 4 index cột ngày mà dashboard và thống kê lọc theo kỳ: `qc_inspection.inspected_at`, `stage_execution.completed_at`, `lab_disposition.decided_at`, `warranty_request.requested_at`. Không đổi dữ liệu; chạy lại không sao. Không `USE`. |

Chạy tiếp từ bước sau bước cuối DB đã chạy, theo thứ tự đến 22 (xem [Đường chuẩn](#đường-chuẩn-từ-11122026), mục 2, về thứ tự 17 / 21), trước khi khởi động lại BE. Các file `ipoms-data-demo2…9.sql` là lịch sử, không chạy lẻ.

V11 hiện tại trong `docs/db` đã tích hợp thay đổi V15 về trạng thái và V16 về Worker/QC. Các file V15, V16 và các script rời cũ ở thư mục cha phục vụ lịch sử nâng cấp. Luồng tạo đại lý hiện tại dùng mật khẩu tạm.
Baseline hiện tại cũng đã tích hợp soft-delete của `warranty_ticket`; `Migrate_V11_Warranty_Ticket_Soft_Delete.sql` chỉ dùng để nâng cấp DB đã tạo từ baseline cũ.

## Kiểm tra sau khi chạy

Trên DB mới từ đúng bộ file trên, truy vấn đầu cho **85 bảng, 20 bảng audit, 47 dòng phân quyền**. DB có thêm dữ liệu hoặc bảng riêng có thể cho số lớn hơn. Kiểm tra thêm vị trí QC2, độ dài lý do, tham số và bộ đếm bằng các truy vấn sau.

```sql
USE ipoms;
SELECT COUNT(*) AS tables_total,
       SUM(BINARY RIGHT(table_name, 4) = '_aud') AS audit_tables,
       (SELECT COUNT(*) FROM role_permission) AS role_permissions
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE';

SELECT id, name, stage_id, seq FROM production_step WHERE id IN (16,17) ORDER BY id;
-- Sau migration 12: QC2 stage_id=4, seq=2. Packing stage_id=5, seq=2.
SELECT character_maximum_length FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'order_status_history' AND column_name = 'reason';
-- 500
SELECT param_value FROM system_parameter WHERE param_key = 'DUE_SOON_PAYMENT_DAYS';
SELECT last_seq FROM code_sequence WHERE code_type = 'DEALER_TMP' AND period = '0000';
```

Để kiểm thử kết quả API, tạo thêm dữ liệu đúng tình huống, ví dụ một phiếu có số thực nhận để đối soát hoặc lượt QC2 trong kỳ báo cáo. Bộ khởi tạo cung cấp schema và dữ liệu danh mục.

## Khi thay đổi schema lần sau

Theo quy tắc ở [Đường chuẩn](#đường-chuẩn-từ-11122026), mục 4: script chạy lại được, không `USE` cứng, thêm cùng lúc vào `docker/init-db` (số tiếp theo), [workbench](workbench/) và `ipoms-schema-full.sql`, rồi [sinh lại](#sinh-dữ-liệu-theo-ngày-demo) `ipoms-data-demo.sql`. Không tạo thêm `ipoms-data-demoN.sql`. Ghi WHY / WHAT ở đầu script và kiểm trên DB dựng mới lẫn một bản sao có dữ liệu (không chạy thử vào DB thật).
