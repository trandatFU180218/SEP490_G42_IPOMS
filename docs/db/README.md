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

Sinh ngày 28/11/2026 từ MySQL 8.4 sạch (init-db 01..12 + `Migrate_Dealer_Phone_Unique.sql` + `Migrate_V16_Warranty_Order_Index.sql`), dump thẳng, không gõ tay:

1. [ipoms-schema-full.sql](ipoms-schema-full.sql): 84 bảng và danh mục cố định (trạng thái, công đoạn, role, mã lỗi, bộ đếm mã).
2. Chọn **một** trong hai file data:
   - [ipoms-data-seed.sql](ipoms-data-seed.sql): dữ liệu nền (tài khoản mẫu theo role, đại lý mẫu, danh mục tròng, tham số), không có đơn hàng.
   - [ipoms-data-demo.sql](ipoms-data-demo.sql): dữ liệu nền + demo Review 1.1 (đơn, JOB, QC, giao hàng, bảo hành). Chỉ dùng cho dev/staging, không nạp production.

```bash
mysql -u<user> -p < docs/db/ipoms-schema-full.sql
mysql -u<user> -p ipoms < docs/db/ipoms-data-seed.sql   # hoặc ipoms-data-demo.sql
```

Khi schema hoặc seed đổi, sinh lại cả ba file theo cùng cách; đừng sửa tay.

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

**DB đã chạy hết bước 09** chỉ cần chạy bước 10, 11 rồi 12 trước khi khởi động lại BE; **DB đã chạy hết bước 10** chỉ cần chạy bước 11 và 12; **DB đã chạy hết bước 11** chỉ cần chạy bước 12. Workbench dùng file trong bảng trên. Với Docker có volume cũ, chạy [file 10 của Docker](../../docker/init-db/10-lowercase-audit-tables.sql) trên schema `ipoms` của container; MySQL chỉ tự nạp bộ khởi tạo khi volume còn mới. Giữ lại volume và bản sao lưu. Các file 02–09 giữ cách viết lịch sử để DB đang nâng cấp dở vẫn có thể hoàn tất theo đúng thứ tự.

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

Thêm migration cho cả [workbench](workbench/) và [docker/init-db](../../docker/init-db) trong cùng PR, ghi WHY/WHAT và kiểm tra cả DB mới lẫn bản sao Workbench có dữ liệu. Hai baseline hiện có khác biệt đã biết ở ràng buộc Worker/QC và nhãn hiển thị `RETURNED`. Quy trình trên đồng bộ phần Admin, Kế toán và Giám đốc, đồng thời giữ các cập nhật Worker/QC đã có trong bản Workbench.
