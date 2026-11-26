# IPOMS – Sửa code Set 3 (Delivery & Payment) trước khi vẽ diagram

Nguồn đối chiếu: Report 3 bản _20 (v1.7), DB V15. Đọc kèm `docs/report4/out/set3/deviations.md`.
Phạm vi: chỉ sửa đúng các mục dưới đây. Mỗi mục làm xong thì build, chạy test rồi báo kết quả. Không đổi tên class hay method đang có nếu mục đó không yêu cầu.

---

## Mục 0 – Kiểm tra trước, CHƯA sửa
Báo lại cho người dùng 3 điều:
1. Phiên bản Flyway cao nhất trong `src/main/resources/db/migration` (ví dụ V15). Migration mới trong file này đặt số kế tiếp, gọi tạm là **V16**.
2. Bảng `rx_order` trong migration đang có cột `delivered_date` (DATE) hay `delivered_at` (DATETIME)? Entity `RxOrder` map cột nào?
3. Ràng buộc `chk_payment_request_evidence` hiện tại có bắt `transfer_date IS NOT NULL` khi status là EVIDENCE_SUBMITTED không? Nếu có thì UC-SL-10 (chỉ nộp file) sẽ lỗi khi lưu: hãy chạy thử hoặc viết test để xác nhận.

Dừng lại chờ người dùng xác nhận rồi mới làm mục A trở đi.

---

## Mục A – [CAO] Tự gỡ đơn "On Hold – Credit" sau khi xác nhận thanh toán (GBR-AC-16)
Nguồn: GBR-AC-16; UC-AC-10 bước 8 và luồng Step 8.1_Held orders released (MSG-AC-42); JOB-05; GBR-AC-08; GBR-CM-20.
Report 3 là bản chốt. `docs/business/04-accountant.md:517` ("chỉ báo") đã cũ: sửa dòng đó thành "tự gỡ (GBR-AC-16)".

1. Tìm xem code đã có logic gỡ hold khi tăng hạn mức (UC-AC-03) hoặc duyệt yêu cầu tăng hạn mức (UC-AC-07) chưa.
   - Có rồi: tách thành method dùng chung.
   - Chưa có: tạo mới.
   Đặt trong service đang lo tín dụng (ví dụ `CreditCalculationService`):
   `List<RxOrder> releaseHeldOrders(Long dealerId)` (hoặc tên theo quy ước của repo).
2. Thuật toán (đúng GBR-AC-16):
   - Lấy các đơn của đại lý có `hold_credit = 1`, sắp theo `submitted_at` tăng dần (cũ nhất trước). Khoá ghi (PESSIMISTIC_WRITE), hoặc khoá dòng dealer, để 2 lần xác nhận cùng lúc không gỡ trùng.
   - `base` = credit used của đại lý **không tính** các đơn đang hold credit. Theo GBR-AC-03 thì open orders vốn đã loại đơn On Hold – Credit; credit used = current debt + open orders − RX prepayment, không âm.
   - Duyệt từng đơn: nếu `base + order.total_amount < credit_limit` (nhỏ hơn hẳn) thì gỡ: `hold_credit = 0`; credit_request PENDING loại RELEASE_HELD_ORDER của đơn chuyển CLOSED, `decided_by = NULL` (System), `decided_at = now`, `decision_note = "Auto-released: back within the credit limit"`; rồi `base += order.total_amount`. Ngược lại thì **dừng**, không xét các đơn sau.
   - Trạng thái đơn giữ Pending, không đổi trạng thái. Đơn còn `hold_discount = 1` vẫn chưa vào hàng CS (GBR-CM-20); hàng CS đã lọc theo cờ thì không cần sửa thêm.
3. Gọi `releaseHeldOrders(dealerId)` ở cuối `PaymentRequestServiceImpl.confirm(...)`, **cùng transaction**, sau khi đã lưu phân bổ FIFO và tính lại công nợ.
   Cũng gọi ở: cập nhật hạn mức khi hạn mức **tăng** (UC-AC-03), và duyệt yêu cầu tăng hạn mức (UC-AC-07), nếu 2 chỗ này chưa có.
4. Response của confirm trả thêm danh sách mã đơn được gỡ (ví dụ `releasedOrderCodes`), để FE hiện MSG-AC-42 cùng MSG-AC-27. Nếu FE đã có màn này thì báo vị trí cần sửa FE, không tự sửa FE khi người dùng chưa đồng ý.
5. Test (unit hoặc integration):
   - Hạn mức 10tr, công nợ 6tr, 2 đơn hold 2tr (cũ) và 3tr (mới); thanh toán 3tr → nợ 3tr → gỡ cả 2 (3+2=5 < 10, 5+3=8 < 10).
   - Cùng dữ liệu nhưng thanh toán 0,5tr → nợ 5,5tr → 5,5+2 = 7,5 < 10 gỡ đơn 1; 7,5+3 = 10,5 không < 10 thì dừng.
   - Đơn cũ nhất không vừa thì dừng luôn, kể cả khi đơn sau nhỏ hơn và sẽ vừa.
   - Đơn có cả hold_discount: gỡ hold_credit nhưng đơn không vào danh sách của CS.
   - Credit request của đơn được gỡ → CLOSED, decided_by NULL, có note.

---

## Mục B – [TB] Ghi chuyến giao On Delivering (UC-CS-08, DR-13, GBR-AC-03)
Sửa `createShipment` (DeliveryServiceImpl) và request DTO:
1. Request nhận danh sách `{orderItemId, pairQty}`. FE mặc định chọn hết số cặp chưa giao.
2. Kiểm tra phía server, theo thứ tự:
   - Khoá dòng đơn (PESSIMISTIC_WRITE) để bấm 2 lần không tạo 2 chuyến.
   - Trạng thái đơn ∈ {READY_TO_DELIVERY, ON_DELIVERING, FAIL_DELIVERY}; khác thì từ chối bằng mã lỗi hiện có của module.
   - Có ít nhất 1 dòng (MSG-CM-02); mỗi `orderItemId` thuộc đơn này.
   - `còn lại(item) = item.quantity − tổng pair_qty của item trong các delivery có status ON_DELIVERING hoặc SUCCESS` (chuyến FAILED không tính, vì cặp đó được gửi lại). Yêu cầu `1 ≤ pairQty ≤ còn lại`.
3. Lưu `delivery` (mã SH- từ code_sequence) và `delivery_item.pair_qty` = giá trị gửi lên (bỏ gán cứng 1).
4. Chuyến **đầu tiên** của đơn (thời điểm giao của đơn còn NULL):
   - ghi thời điểm giao;
   - chốt `rx_order.payment_term_days` = kỳ hạn của đại lý, NULL thì lấy tham số DEFAULT_PAYMENT_TERM_DAYS.
5. Đổi trạng thái qua OrderStateMachineService sang ON_DELIVERING. Nếu đơn đã ON_DELIVERING thì không gọi chuyển trạng thái (hoặc state machine cho phép giữ nguyên).
6. Giờ: dùng `Clock` hoặc `ZoneId Asia/Ho_Chi_Minh` (AppConstants.ZONE_ID) thay cho `LocalDateTime.now()` trần.
7. `createdBy` lấy từ user đang đăng nhập. **Bỏ fallback user 1**; không có user thì ném lỗi 401/403.
8. Test: giao một phần rồi giao phần còn lại; vượt số còn lại thì bị chặn; đơn sai trạng thái thì bị chặn; Fail delivery rồi gửi lại được; chuyến đầu ghi thời điểm giao và payment term, chuyến sau không đổi 2 giá trị này.

---

## Mục C – [TB] Thời điểm giao dùng cho FIFO và hạn thanh toán
Report 3: "earliest delivery time first, then lowest order code" (UC-AC-10 bước 8, GBR-AC-09); hạn = ngày giao + payment term (GBR-AC-03).
- Nếu DB đã có `delivered_at` (DATETIME, V13): entity map đúng cột này. FIFO sắp `delivered_at ASC, order_code ASC`. Hạn = `DATE(delivered_at) + payment_term_days`.
- Nếu DB vẫn là `delivered_date` (DATE): **báo người dùng trước**, đề xuất migration V16 làm đúng phần 3 của V13 (thêm `delivered_at`, chép dữ liệu, đổi index), rồi sửa entity và các query. Không tự sửa migration cũ đã chạy.

---

## Mục D – [TB] transfer_date (quyết định 20/11, GBR-SL-21: chứng từ chỉ là file)
- Code SL-10 không ghi `transfer_date` là **đúng** Report 3. Không thêm trường nhập.
- Nếu Mục 0.3 cho thấy CHECK đang bắt `transfer_date`: viết V16 đổi `chk_payment_request_evidence` thành
  `status IN ('WAITING_EVIDENCE','CANCELLED') OR evidence_submitted_at IS NOT NULL`. Giữ cột `transfer_date` nullable, không dùng nữa.
- Danh sách và export của Kế toán (UC-AC-08, UC-AC-11): cột, bộ lọc và sắp xếp "transfer date" đổi sang `evidence_submitted_at` (cũ nhất trước). Cột trong file export đổi tên thành "Evidence submitted at".
- Dialog Confirm: actual receipt date bắt buộc nhập, mặc định để trống hoặc là hôm nay, không lấy từ transfer_date.

---

## Mục E – [THẤP, nên làm] Lưu người huỷ và lý do huỷ payment request (GBR-SL-22)
GBR-SL-22 yêu cầu lưu người huỷ, thời gian và lý do trên request. Hiện code chỉ ghi vào audit.
- V16: `ALTER TABLE payment_request ADD COLUMN cancelled_by BIGINT NULL, ADD COLUMN cancel_reason VARCHAR(255) NULL`, FK `cancelled_by → user_account(id)`, CHECK `status <> 'CANCELLED' OR (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL)`.
  Dữ liệu cũ đã CANCELLED mà chưa có lý do: điền `'(migrated)'` trước khi thêm CHECK.
- `cancel(...)` ghi 3 cột; giữ ghi audit như cũ. Detail DTO (UC-SL-09) trả `cancelledBy`, `cancelledAt`, `cancelReason`.

---

## Mục F – Không sửa (chỉ ghi nhận)
- FIFO nằm trong 2 method private `allocationRows`, `orderDebts` của PaymentRequestServiceImpl: giữ nguyên. Không bắt buộc có class riêng; diagram vẽ đúng như code (self-call).

## Gộp migration
Các thay đổi DB của mục C, D, E gom vào **một** file `V16__set3_delivery_payment_fixes.sql`, có comment theo từng mục. Chỉ đưa vào những mục cần thiết theo kết quả Mục 0.

## Kết thúc
1. `mvn test` (hoặc gradle) xanh.
2. Viết `docs/report4/out/set3/fix_log.md`: mục nào đã sửa, file nào, test nào.
3. Không tạo lại inventory trong phiên này. Người dùng sẽ mở phiên mới và chạy lại Prompt 1 cho Set 3.
