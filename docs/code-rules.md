# Quy tắc mã nghiệp vụ

Mọi mã nghiệp vụ do **server** sinh khi tạo bản ghi (hoặc khi nộp, với mã đơn). FE không gửi mã, không tự sinh mã.

## 1. Bảng mã

| Bảng.cột | `code_type` | Định dạng | Kỳ đếm | Ví dụ |
| --- | --- | --- | --- | --- |
| `rx_order.order_code` | `ORDER` | `{DealerCode}[_{BranchCode}][-{EmployeeCode}]-{YYMM}-{Seq}` | tháng | `DL001_CN01-EMP0005-2611-001` |
| `credit_request.request_code` | `CR` | `CR-{YYMM}-{Seq}` | tháng | `CR-2611-001` |
| `approval_request.request_code` | `AP` | `AR-{YYMM}-{Seq}` | tháng | `AR-2611-001` |
| `payment_request.request_code` | `PR` | `PR-{YYMM}-{Seq}` | tháng | `PR-2611-001` |
| `payment_request.transfer_content` | (dùng chung số của `PR`) | `PR{YYMM}{Seq} {DealerCode}` | tháng | `PR2611001 TMP00001` |
| `warranty_ticket.ticket_code` | `WT` | `WT-{YYMM}-{Seq}` | tháng | `WT-2611-001` |
| `warranty_request.request_code` | `WR` | `WR-{YYMM}-{Seq}` | tháng | `WR-2611-001` |
| `delivery.shipment_no` | `SH` | `SH-{YYMM}-{Seq}` | tháng | `SH-2611-001` |
| `coating_batch.batch_code` (stage 3) | `HC` | `HC-{YYMMDD}-{Seq}` | ngày | `HC-261114-01` |
| `coating_batch.batch_code` (stage 4) | `AR` | `AR-{YYMMDD}-{Seq}` | ngày | `AR-261114-01` |

## 2. Luật chung

- **Một bảng đếm chung** `code_sequence` (PK `code_type` + `period`), entity `CodeSequence`, enum `CodeType`.
  Không tạo bảng đếm riêng cho từng loại mã.
- `period` lấy theo giờ Việt Nam (`DateTimeUtils.now()`): `yyMM` cho loại đếm theo tháng, `yyMMdd` cho `HC`, `AR`.
  Sang kỳ mới thì `Seq` bắt đầu lại từ 1 (dòng mới của kỳ đó).
- `Seq` đệm số 0 đến độ dài tối thiểu (`CodeType.minSeqDigits`: 3 cho loại theo tháng, 2 cho mẻ phủ) và được dài hơn
  khi vượt (`999` → `1000`); khớp regex `[0-9]{3,}` / `[0-9]{2,}` trong CHECK của SQL.
- Mỗi loại đếm chung toàn nhà máy, không đếm riêng theo đại lý.
- **Tên hằng `CodeType` là khoá đếm, không phải tiền tố in ra.** Phiếu duyệt Giám đốc có khoá `AP` nhưng in tiền tố `AR`,
  vì khoá `AR` thuộc mẻ phủ AR. Tiền tố lấy từ `CodeType.getPrefix()`, không viết chuỗi `"AR-"` trong service.

## 3. Sinh số an toàn khi chạy đồng thời

- Trong cùng transaction tạo bản ghi: đọc dòng `(code_type, period)` bằng `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`),
  chưa có thì tạo với `last_seq = 0`, tăng `last_seq` lên 1, ghép mã, lưu bản ghi.
- Transaction rollback thì số cũng rollback, nên không tạo lỗ hổng số do lỗi nghiệp vụ.
- Cột mã luôn có UNIQUE trong DB làm chốt chặn cuối.

## 4. Mã đơn RX (GBR-CM-16)

- Chỉ sinh khi **nộp** đơn; nháp có `order_code = NULL` (CHECK `chk_rx_order_code_submitted`).
- `DealerCode` là `dealer.dealer_code` tại thời điểm nộp (có thể là mã tạm `TMP...`, DR-23); mã đơn không đổi khi
  đại lý được cấp mã chính thức.
- `_{BranchCode}` chỉ có khi đơn thuộc chi nhánh; `-{EmployeeCode}` (`employee.employee_code`) chỉ có khi Sales tạo đơn.
  Quy chuẩn định dạng mã nhân viên sẽ chốt khi làm API tạo nhân viên.
- `rx_order.order_code` là `VARCHAR(70)` để đủ chỗ cho mã đại lý, chi nhánh và nhân viên.
- Chưa dùng hậu tố `-GAP`, `-BH`, `-MAI`. Đơn bảo hành `-BH` sẽ bổ sung ở đây khi làm UC bảo hành.

## 5. Mã đối soát của phiếu thanh toán (`payment_request.transfer_content`)

- Hệ thống không thực hiện chuyển khoản; đây là chuỗi đại lý ghi vào nội dung chuyển khoản để Kế toán đối chiếu sao kê.
- Dùng **cùng** `{YYMM}{Seq}` với `request_code` của chính phiếu đó, không lấy số mới.
- Chỉ chữ, số và một dấu cách (CHECK `^PR[0-9]{7,} [A-Za-z0-9]+$`), vì một số ngân hàng bỏ ký tự `-`.

## 6. Thêm loại mã mới

1. Thêm hằng vào `CodeType` (khoá, tiền tố, kỳ, số chữ số).
2. Thêm giá trị vào CHECK `chk_code_sequence_type` (và `chk_code_sequence_period` nếu đếm theo ngày) trong SQL.
3. Thêm CHECK định dạng cho cột mã và một dòng vào bảng mục 1.
