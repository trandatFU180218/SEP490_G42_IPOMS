# Set 3 – Báo cáo lệch (code ↔ nghiệp vụ brief mục 4 ↔ tên trong brief)

Nguồn: code nhánh `thanglm` (`a2e0ed2`), ngày 25/11/2026. Đường dẫn tính từ `backend/src/main/java/vn/ipoms/`.
Mức: **[CAO]** ảnh hưởng nghiệp vụ / số liệu, **[TB]** cần nhóm quyết định, **[THẤP]** chỉ ảnh hưởng tên trên diagram.
Không sửa code. Diagram vẫn vẽ theo code.

## A. Thiếu trong code (bước nghiệp vụ không có method tương ứng)

| # | Mức | Nghiệp vụ (brief mục 4) | Code hiện tại | Bằng chứng |
|---|---|---|---|---|
| A1 | [CAO] | Confirm xong thì "tính lại trạng thái tín dụng và **tự gỡ đơn đang hold credit** nếu đủ hạn mức". | `confirm` chỉ lưu allocation và cập nhật payment. Không gọi `CreditCalculationService`, không tìm đơn `holdCredit = true`, không gửi thông báo. `setHoldCredit(false)` chỉ có trong `CreditRequestServiceImpl` (AC-07 duyệt), `ApprovalRequestServiceImpl` và `RxOrderServiceImpl` (sửa và gửi lại). Trạng thái tín dụng không lưu vào DB mà được tính lại mỗi lần đọc (`CreditCalculationServiceImpl.calculate`), nên ý "tính lại" coi như đã có. | `service/finance/impl/PaymentRequestServiceImpl.java:427-452` |
| A2 | [TB] | Mâu thuẫn nguồn: brief ghi "tự gỡ", còn `docs/business/04-accountant.md:517` ghi "đại lý về trong hạn mức mà còn đơn bị giữ thì **báo**" (thông báo, không tự gỡ). | Code không làm cả hai. | Cần nhóm chốt: auto-release hay notify. Sequence 3.6 sẽ **không** vẽ bước này; chỉ thêm `note` "credit status is computed on read". |
| A3 | [THẤP] | Brief nêu `PaymentAllocation / PrepaymentAllocationService` là class xử lý FIFO. | Không có class `PaymentAllocationService`. Phân bổ FIFO lúc Confirm nằm ở 2 method private của `PaymentRequestServiceImpl`: `allocationRows` và `orderDebts`. `PrepaymentAllocationService` chỉ dùng phần trả trước khi giao lần đầu. | `PaymentRequestServiceImpl.java:502, 521`; `PrepaymentAllocationServiceImpl.java:28` |
| A4 | [THẤP] | Class chính có `DataScopeService` (brief Set 1) và yêu cầu áp data scope. | Không có `DataScopeService`. Phạm vi dữ liệu dùng `SecurityUtils` cùng các private `requireAssignedDealer` / `visibleRequests` trong `PaymentRequestServiceImpl`. | `PaymentRequestServiceImpl.java:327, 615` |
| A5 | [TB] | Payment request có `transfer_date` (ngày chuyển khoản, hiện trong export và evidence). | Không endpoint nào ghi `transferDate`: `submitEvidence` chỉ nhận `files`, không nhận ngày chuyển hoặc bank ref của Sales. Cột luôn null. | `entity/finance/PaymentRequest.java:88`; `PaymentRequestServiceImpl.java:151-202, 477, 601` |
| A6 | [TB] | SL-17: lý do huỷ. | Lý do huỷ không lưu ở `payment_request`; được ghi vào revision audit (Hibernate Envers) qua `PaymentCancellationAudit.record(reason)`. Nếu Report 3 / DB có cột `cancel_reason` thì code lệch. | `audit/PaymentCancellationAudit.java:20`; `PaymentRequestServiceImpl.java:351-356` |

## B. Code khác nghiệp vụ

| # | Mức | Nghiệp vụ | Code | Bằng chứng |
|---|---|---|---|---|
| B1 | [TB] | Giao **theo cặp** (`delivery_item.pair_qty`). | `createShipment` nhận `orderItemIds` và luôn đặt `pairQty(1)`; không có tham số số cặp. Không kiểm tra item đã nằm trong chuyến khác đang giao, cũng không kiểm tra tổng cặp đã giao so với `quantity`. Phía success thì có kiểm tra cặp (`countItemsWithUndeliveredPairs`). | `service/delivery/impl/DeliveryServiceImpl.java:94-104, 148` |
| B2 | [TB] | Chỉ giao đơn đã đóng gói (Ready to Delivery). | `createShipment` không kiểm tra trạng thái item hoặc đơn trước khi lưu `Delivery` / `DeliveryItem`. Việc chặn chỉ nằm ở `OrderStateMachineService.transition` (READY_TO_DELIVERY / FAIL_DELIVERY → ON_DELIVERING). Đơn đang ON_DELIVERING thì `transition` trả về luôn mà không lỗi, nên vẫn tạo được chuyến thứ hai cho cùng item. | `DeliveryServiceImpl.java:75-114`; `OrderStateMachineServiceImpl.java:105-113` |
| B3 | [THẤP] | Hạn nợ = DATE(`delivered_at`) + term. | Tên trong code: cột `rx_order.delivered_date`, field `deliveredDate` (không phải `delivered_at`). `delivery.delivered_at` là ngày giao thành công của chuyến, khác với mốc công nợ. Logic khớp: chốt ở lần ON_DELIVERING đầu (`onFirstDelivery` bỏ qua nếu đã có), term lấy của đại lý, không có thì lấy `DEFAULT_PAYMENT_TERM_DAYS` (mặc định 30). | `entity/order/RxOrder.java:181-182`; `PrepaymentAllocationServiceImpl.java:31-35`; `PaymentRequestServiceImpl.java:529-530` |
| B4 | [THẤP] | Mốc giao lần đầu theo giờ VN. | `createShipment` truyền `LocalDateTime.now()` (giờ JVM), trong khi chỗ khác dùng `DateTimeUtils.now()`. Lệch nếu server không chạy múi giờ VN. | `DeliveryServiceImpl.java:108` |
| B5 | [THẤP] | `created_by` là CS thật. | `createdBy(csUserId != null ? csUserId : 1L)`: thiếu user thì gán cứng user 1 (controller dùng `.orElse(null)` chứ không ném UNAUTHORIZED như `/success`, `/fail`). | `DeliveryServiceImpl.java:88`; `controller/delivery/DeliveryController.java:80` |
| B6 | [THẤP] | SL-10 nộp chứng từ từ WAITING_EVIDENCE. | Code cho nộp lại khi đang **REJECTED** (REJECTED → EVIDENCE_SUBMITTED). Brief không nêu nhánh này; vẽ `note` trong sequence 3.5. | `PaymentRequestServiceImpl.java:164-167` |
| B7 | [THẤP] | Four-eyes: người tạo không được xác nhận. | Code chặt hơn: chặn cả người tạo **và** người nộp chứng từ (`PAYMENT_SELF_DECISION`), áp dụng cho preview, confirm và reject. | `PaymentRequestServiceImpl.java:637-647` |
| B8 | [THẤP] | Bank ref không trùng request đã CONFIRMED. | Khớp, so sánh không phân biệt hoa/thường (`existsByBankRefIgnoreCaseAndStatusAndIdNot`), lỗi `DuplicateResourceException("bankRef")` (409). | `PaymentRequestServiceImpl.java:432-435` |
| B9 | [THẤP] | `searchDeliveries` theo data scope. | `GET /deliveries` không có `@PreAuthorize` và không lọc phạm vi (CS / nhà máy thì không sao; nếu role khác vào được thì thấy hết). Cần kiểm tra SecurityConfig. | `DeliveryController.java:44-75` |

## C. Khớp nghiệp vụ (để đối chiếu, không cần sửa)

- Mã SH- (`generateShipmentNo` → `nextCode(CodeType.SH)`), PR- (`nextCode(CodeType.PR)`), WT- (`generateWarrantyTicketCode`), đều lấy từ `code_sequence` qua `CodeSequenceRepository.findForUpdate`.
- Mọi đổi trạng thái đơn trong Set 3 đi qua `OrderStateMachineService.transition` và ghi `order_status_history.reason`.
- Ảnh POD và chứng từ thanh toán lưu qua `FileStorageService.store` cộng một dòng `attachment` (một owner: `delivery` hoặc `paymentRequest`). Khi rollback thì xoá file (TransactionSynchronization).
- Success Delivery: chỉ khi mọi item của đơn đã giao đủ cặp; tạo `warranty_ticket` AUTO nếu đơn không phải đơn bảo hành và chưa có ticket.
- Payment status: WAITING_EVIDENCE → EVIDENCE_SUBMITTED → CONFIRMED / REJECTED; CANCELLED chỉ từ WAITING_EVIDENCE hoặc REJECTED.
- FIFO lúc Confirm: `findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc` (giao sớm trước, trùng thì mã đơn nhỏ hơn); phần dư không phân bổ = trả trước, được `PrepaymentAllocationService.onFirstDelivery` dùng ở lần giao đầu của đơn sau (FIFO theo `receivedDate`).
- Lưu bảng `payment_allocation` lúc xác nhận, không tính lại khi đọc (đúng ghi chú BE ở `docs/business/04-accountant.md:22`).
- Có `@Version` trên `PaymentRequest`; confirm/reject so version → `STALE_DATA`.

## D. Tên / chính tả cần lưu ý khi vẽ

| # | Ghi chú |
|---|---|
| D1 | CS-03 có **3** method service: `recordSuccess`, `recordFailure` và `updateDeliveryResult` (cũ, success=true luôn BAD_REQUEST). Sequence 3.3 vẽ `alt` `recordSuccess` / `recordFailure`, bỏ `updateDeliveryResult`; class diagram vẫn liệt kê vì là public. |
| D2 | Tên method controller khác tên service: `list` → `getRequests`, `detail` → `getRequest`, `updateResult` → `updateDeliveryResult`. Vẽ đúng từng tên. |
| D3 | Interface `PaymentRequestService.submitEvidence(Long id, …)` nhưng impl đặt tên tham số `paymentRequestId`. Class diagram dùng tên của interface. |
| D4 | `FileStorageService`, `ExcelExporter`, `PaymentCancellationAudit` là class cụ thể (không có interface), nằm trong `infrastructure/` và `audit/`. Vẽ stereotype `<<Component>>` thay cho `<<Interface>>`. |
| D5 | `PaymentRequestRepository.findById` và `UserRepository.findById` được **khai báo lại** (có `@EntityGraph`), nên được tính là method tự khai báo và liệt kê trên class diagram. |
| D6 | Không có lỗi chính tả trong tên class hay method của Set 3. |

## Câu hỏi cần nhóm trả lời trước khi vẽ
1. A1/A2: sau Confirm thì **tự gỡ** đơn hold credit (theo brief) hay chỉ **báo** (theo `04-accountant.md`)? Hiện code chưa làm cả hai. Mình đề xuất vẽ theo code: không có bước này, chỉ thêm `note`.
2. 3.3 vẽ **1 sequence** có `alt` Success/Fail hay 2 file riêng? Mình đề xuất 1 file có `alt`.
3. 3.6 có đưa bước **preview** vào cùng sequence với Confirm/Reject không? Mình đề xuất có, vì đó là bước Accountant xem trước phân bổ FIFO.
4. SL-17 Cancel không có trong danh sách sequence. Chỉ vẽ trên class diagram hay thêm sequence 3.8?
