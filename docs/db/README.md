# Khởi tạo và nâng cấp IPOMS bằng MySQL Workbench

Bộ Workbench dùng MySQL 8.4, schema `ipoms` và múi giờ `+07:00`. Tất cả file cần cho Admin, Kế toán và Giám đốc nằm trong thư mục này. Docker tiếp tục dùng bộ độc lập ở [docker/init-db](../../docker/init-db).

## Chọn điểm bắt đầu

| Database hiện tại | Cách chạy |
|---|---|
| MySQL mới, chưa có bảng IPOMS | Chạy [Migrate_V11.sql](Migrate_V11.sql) một lần, sau đó chạy các file trong [workbench](workbench/) từ `02` đến `11`. |
| Đã chạy bản `Migrate_V11.sql` hiện tại, có dữ liệu của nhóm | Sao lưu schema **kèm dữ liệu**, thử trên bản sao ở một MySQL riêng và tạm dừng BE khi nâng cấp. Bắt đầu từ migration còn thiếu trong bảng bên dưới. Chạy lại baseline sẽ đụng bảng và seed đang có. |
| Đã chạy một số migration Docker hoặc chỉnh tay | Đối chiếu `SHOW CREATE TABLE`, khóa, seed và bảng audit với **toàn bộ file** tương ứng. Bỏ qua file đã áp dụng đầy đủ. Nếu chỉ có một phần của `02`–`04`, đối chiếu từng lệnh trên bản sao trước khi áp dụng phần thiếu. `08` tự nhận biết các cột tài chính đã có đúng kiểu. |
| DB dùng V14 hoặc baseline khác | Xác định phiên bản bảng đơn hàng, lịch sử và Worker/QC trước. Quy trình này đã kiểm tra với V11 hiện tại trong Git. |

Trong Workbench, mở từng file bằng **File → Open SQL Script** và chạy toàn bộ file trên cùng kết nối. Chọn chế độ dừng khi có lỗi. Các script chọn đích `ipoms` nên chỉ đổi **default schema** trong giao diện là chưa đủ để thử trên bản sao cùng máy chủ. Tài khoản chạy migration cần quyền sửa schema, tạo bảng tạm và tạo/xóa procedure. MySQL tự commit DDL. Nếu lỗi giữa file, xem **Action Output** và kiểm tra những lệnh đã thành công trước khi tiếp tục.

## Bộ file gộp (dựng nhanh DB mới)

Hai file, nạp theo thứ tự, là đủ một DB demo (chỉ dev/staging, không nạp production):

1. [ipoms-schema-full.sql](ipoms-schema-full.sql): 84 bảng và danh mục cố định (trạng thái, công đoạn, role, mã lỗi tiếng Việt theo init-db 13).
2. [ipoms-data-demo.sql](ipoms-data-demo.sql): tài khoản mẫu theo role, 4 đại lý / 4 chi nhánh, 5 worker + 2 QC, danh mục 3.844 tròng RX và luật dịch vụ, 63 đơn RX (08–11/2026) đủ trạng thái kèm JOB, QC, lỗi / làm lại, giao hàng, bảo hành, phiếu thanh toán và công nợ (có đơn quá hạn), danh mục phôi (870 phôi, tròng → phôi cho 1.557 tròng RX). Đủ số liệu cho Dashboard Director, Thống kê sản xuất, Thống kê worker, Công nợ.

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
- Sinh lại: `python docs/db/tools/build_demo4.py` (Docker). Script dựng lại DB theo bộ file cũ, chạy demo4 và kiểm tra kết quả trùng hoàn toàn bộ 2 file mới. Khi file Excel đổi: đặt file vào `docs/db/`, chạy `python docs/db/tools/blank_catalog_from_excel.py "docs/db/TRA CUU TRONG RX VA PHOI.xlsx.xlsm" docs/db/staging/demo4-blank-catalog.sql` (cần `openpyxl`), rồi sinh lại cả hai bộ.

Tài khoản mới (`dealer_hcm`, `branch_hcm1`, `branch_hcm2`, `dealer_dn`, `branch_dn1`, `dealer_hp`) dùng chung mật khẩu với tài khoản `dealer`; worker `W02`–`W05` dùng PIN của `worker`.

**Sinh lại** (khi init-db, migration hoặc dữ liệu nguồn đổi; Docker phải đang chạy): `python docs/db/tools/build_demo_data.py`. Script dựng MySQL tạm, chạy init-db 01..15, [staging/review-1.1-demo.sql](staging/review-1.1-demo.sql), [staging/demo2-service-rules.sql](staging/demo2-service-rules.sql), [staging/demo3-rx-lens-catalog.sql](staging/demo3-rx-lens-catalog.sql), bộ sinh [tools/dashboard_demo_generator.py](tools/dashboard_demo_generator.py) (50 đơn, seed cố định), [staging/demo4-blank-catalog.sql](staging/demo4-blank-catalog.sql) (phôi), rồi ghi lại 2 file trên và tự kiểm tra (nạp vào schema mới phải ra đúng DB đã dựng). Đừng sửa tay 2 file; sửa nguồn rồi chạy lại.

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
   Bộ hiện tại: 63 đơn, 888 phôi, 35.521 dòng tròng → phôi.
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
| [17 – Định mức làm nhanh lưu theo lần thực hiện](workbench/17-stage-execution-std-minutes-applied.sql) | Thêm `stage_execution.std_minutes_applied` (chốt 10/12, UC-WK-02 bước 12.1): định mức lúc bấm Hoàn thành = tổng phút các bước đang bật, không tính bước QC (SC-18). Cờ làm nhanh và "Thời gian / định mức" đọc giá trị này, đổi SC-18 sau đó không đổi kỳ cũ. Lần đã hoàn thành chưa có giá trị được điền định mức cấu hình lúc chạy script; `is_flagged` cũ giữ nguyên. Không xoá dữ liệu, chạy lại được: chạy lại sau khi nạp file dữ liệu demo để điền các lần còn trống. Docker: `docker/init-db/17-…`. |
| [19 – Phạm vi mắt của Rework / Remake](workbench/19-rework-eye-scope.sql) | Đưa các cột của `ipoms-data-demo9.sql` vào bộ migration: `stage_execution.eye` (R/L/BOTH, mặc định BOTH), `stage_execution.lab_disposition_id` (nullable, FK `lab_disposition`), `lab_disposition.eye` (lấy theo mắt của báo cáo lỗi khi vừa thêm cột). Dòng cũ: `eye = BOTH`, `lab_disposition_id = NULL`. Không xoá dữ liệu, chạy lại được, chạy cùng `ipoms-data-demo9.sql` không xung đột. Docker: `docker/init-db/19-…`. |

Chạy tiếp từ bước sau bước cuối DB đã chạy, theo thứ tự đến 15, rồi chạy [ipoms-data-demo5.sql](ipoms-data-demo5.sql), trước khi khởi động lại BE (ví dụ **DB đã chạy hết bước 13** chỉ cần chạy 14 rồi 15). Workbench dùng file trong bảng trên. Với Docker có volume cũ, chạy [file 10 của Docker](../../docker/init-db/10-lowercase-audit-tables.sql) trên schema `ipoms` của container; MySQL chỉ tự nạp bộ khởi tạo khi volume còn mới. Giữ lại volume và bản sao lưu. Các file 02–09 giữ cách viết lịch sử để DB đang nâng cấp dở vẫn có thể hoàn tất theo đúng thứ tự.

V11 hiện tại trong `docs/db` đã tích hợp thay đổi V15 về trạng thái và V16 về Worker/QC. Các file V15, V16 và các script rời cũ ở thư mục cha phục vụ lịch sử nâng cấp. Luồng tạo đại lý hiện tại dùng mật khẩu tạm.
Baseline hiện tại cũng đã tích hợp soft-delete của `warranty_ticket`; `Migrate_V11_Warranty_Ticket_Soft_Delete.sql` chỉ dùng để nâng cấp DB đã tạo từ baseline cũ.

## Kiểm tra sau khi chạy

Trên DB mới từ đúng bộ file trên, truy vấn đầu cho **84 bảng, 20 bảng audit, 44 dòng phân quyền**. DB có thêm dữ liệu hoặc bảng riêng có thể cho số lớn hơn. Kiểm tra thêm vị trí QC2, độ dài lý do, tham số và bộ đếm bằng các truy vấn sau.

```sql
USE ipoms;
SELECT COUNT(*) AS tables_total,
       SUM(BINARY RIGHT(table_name, 4) = '_aud') AS audit_tables,
       (SELECT COUNT(*) FROM role_permission) AS role_permissions
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE';

SELECT id, name, stage_id, seq FROM production_step WHERE id IN (16,17) ORDER BY id;
-- QC2: stage_id=5, seq=2. Packing: stage_id=5, seq=3.
SELECT character_maximum_length FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'order_status_history' AND column_name = 'reason';
-- 500
SELECT param_value FROM system_parameter WHERE param_key = 'DUE_SOON_PAYMENT_DAYS';
SELECT last_seq FROM code_sequence WHERE code_type = 'DEALER_TMP' AND period = '0000';
```

Để kiểm thử kết quả API, tạo thêm dữ liệu đúng tình huống, ví dụ một phiếu có số thực nhận để đối soát hoặc lượt QC2 trong kỳ báo cáo. Bộ khởi tạo cung cấp schema và dữ liệu danh mục.

## Khi thay đổi schema lần sau

Bản cập nhật cho DB đang chạy đặt thẳng trong `docs/db` theo số tiếp theo (`ipoms-data-demo6.sql`, `demo7`...), không thêm file vào [workbench](workbench/). Docker tự nạp [docker/init-db](../../docker/init-db) nên thay đổi schema vẫn cần một bản ở đó; làm trong cùng PR, ghi WHY/WHAT và kiểm tra cả DB mới lẫn bản sao Workbench có dữ liệu. Hai baseline hiện có khác biệt đã biết ở ràng buộc Worker/QC và nhãn hiển thị `RETURNED`. Quy trình trên đồng bộ phần Admin, Kế toán và Giám đốc, đồng thời giữ các cập nhật Worker/QC đã có trong bản Workbench.
