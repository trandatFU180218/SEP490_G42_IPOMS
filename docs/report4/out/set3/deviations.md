# Set 3 – Báo cáo lệch (code ↔ nghiệp vụ brief mục 4 / Report 3 v1.7 ↔ tên trong brief)

Nguồn: code nhánh `thanglm`, commit `6b0c1d6` (đã gồm Mục A–H của `fix_log.md`), ngày 26/11/2026. Đường dẫn tính từ `backend/src/main/java/vn/ipoms/`.
Mức: **[CAO]** ảnh hưởng nghiệp vụ / số liệu, **[TB]** cần nhóm quyết định, **[THẤP]** chỉ ảnh hưởng tên trên diagram hoặc trường hợp hiếm.
Diagram vẽ theo code.

Quy ước: `rx_order.delivered_date` (DATETIME, `RxOrder.deliveredDate`) là `delivered_at` trong brief (quyết định Mục 0 của `fix_log.md`).

## A. Thiếu trong code (bước nghiệp vụ không có method tương ứng)

| # | Mức | Nghiệp vụ | Code hiện tại | Bằng chứng | Quyết định |
|---|---|---|---|---|---|
| A1 | [TB] | UC-SL-10 bước 8: "System notifies the Accountant of the new evidence". | Backend không có service thông báo (không có class `Notification*`). `submitEvidence` chỉ đổi trạng thái. | `service/finance/impl/PaymentRequestServiceImpl.java:150-201` | **Không sửa code. Sẽ sửa Report 3** (bỏ bước thông báo hoặc ghi là Kế toán thấy request trong danh sách chờ đối soát). Sequence không vẽ bước này. |
| A2 | [TB] | UC-AC-10 hộp thoại Confirm có "Reconciliation note (optional)". | `ConfirmPaymentRequest` chỉ có `actualAmount`, `receivedDate`, `bankRef`, `version`; `confirm` không lưu ghi chú đối soát. `payment_request.note` là ghi chú của Sales lúc tạo. | `dto/request/finance/ConfirmPaymentRequest.java`; `PaymentRequestServiceImpl.java:449-455` | **Không sửa code. Sẽ sửa Report 3** (bỏ trường ghi chú khỏi hộp thoại Confirm). Sequence không vẽ. |
| A3 | [THẤP] | UC-AC-10 Step 8.2: đơn quá hạn được trả hết thì hiện trong kết quả xác nhận. | Response của `confirm` chỉ có danh sách phân bổ; `overdueDays` chỉ có ở `preview`. | `PaymentRequestServiceImpl.java:572-575`, `:525-529` | Bỏ qua (mục thấp). |
| A4 | [THẤP] | Brief nêu class `PaymentAllocation / PrepaymentAllocationService` xử lý FIFO. | Không có `PaymentAllocationService`. FIFO lúc xác nhận ở private `allocationRows`, `orderDebts` của `PaymentRequestServiceImpl`. | `PaymentRequestServiceImpl.java:516, 535` | Đã chốt: vẽ self-call. |
| A5 | [THẤP] | Brief nêu `DataScopeService`. | Không có. Phạm vi dùng `SecurityUtils` + private `requireAssignedDealer`, `visibleRequests`. | `PaymentRequestServiceImpl.java:331, 638` | Vẽ self-call `requireAssignedDealer`. |

## B. Code khác nghiệp vụ hoặc có rủi ro (còn lại)

| # | Mức | Nghiệp vụ | Code | Bằng chứng |
|---|---|---|---|---|
| B1 | [THẤP] | `@PastOrPresent receivedDate` theo ngày VN. | Bean Validation dùng múi giờ JVM. Lệch nếu server không chạy giờ VN, chỉ quanh nửa đêm. Bỏ qua (mục thấp). | `dto/request/finance/ConfirmPaymentRequest.java` |
| B2 | [THẤP] | Một chuyến chỉ thuộc một đơn. | `recordSuccess` / `recordFailure` vẫn lặp qua danh sách đơn của chuyến (code cũ). Trên sequence là `loop` chạy 1 lần, hoặc bỏ `loop`. Bỏ qua (mục thấp). | `service/delivery/impl/DeliveryServiceImpl.java:220, 247` |

## C. Đã khớp

| Nghiệp vụ | Code | Bằng chứng |
|---|---|---|
| Giao theo cặp, mã SH- (CS-08, DR-13) | `createShipment`: 1..số cặp còn lại mỗi dòng (không tính chuyến FAILED); chặn dòng huỷ và tròng chưa sẵn sàng; chỉ đơn Ready to Delivery / On Delivering / Fail Delivery; khoá dòng đơn; thiếu user → 401. | `DeliveryServiceImpl.java:89-190`; `CodeGeneratorServiceImpl.java:54` |
| Lần On Delivering đầu ghi `delivered_date`, chốt `payment_term_days`, giờ VN | `PrepaymentAllocationServiceImpl.onFirstDelivery`. | `PrepaymentAllocationServiceImpl.java:28-36`; `DeliveryServiceImpl.java:130` |
| Hạn nợ = DATE(`delivered_date`) + term | `CreditCalculationServiceImpl.summarize`, `PaymentRequestServiceImpl.orderDebts`. | `CreditCalculationServiceImpl.java:248-250`; `PaymentRequestServiceImpl.java:543-544` |
| **(Mục F)** Dòng đã huỷ (UC-LL-08) không chặn Success Delivery; phiếu bảo hành chỉ gồm dòng không huỷ | `undeliveredLineIds` lọc dòng huỷ theo `CancelledOrderLine.isCancelled`; `WarrantyTicketServiceImpl.getCoveredItems` cũng lọc. | `DeliveryServiceImpl.java:277-281`; `service/production/CancelledOrderLine.java`; `WarrantyTicketServiceImpl.java:255-271` |
| **(Mục F, H)** Trạng thái đơn sau mỗi kết quả giao (UC-CS-03, nhiều chuyến), vòng đời đơn theo Table 2.7 | `settleOrderStatus`: giao đủ (không tính dòng huỷ) → Success Delivery; còn chuyến ON_DELIVERING → giữ On Delivering; ngược lại → Fail Delivery. Chỉ ghi kết quả khi đơn On Delivering (Precondition UC-CS-03), khác → 409; luật trên bảo đảm đơn không Fail Delivery khi còn chuyến đang giao. Ma trận trạng thái không có Fail → Success. Đổi trạng thái qua `OrderStateMachineService`. | `DeliveryServiceImpl.java:258-274, 292-309`; `OrderStateMachineServiceImpl.java:80-83` |
| Success Delivery tạo warranty ticket WT- (đơn gốc, chưa có ticket) | `recordSuccess` → `createWarrantyTicket(orderId, AUTO, null)` khi kết quả là SUCCESS_DELIVERY. | `DeliveryServiceImpl.java:220-228` |
| Mọi đổi trạng thái đơn qua `OrderStateMachineService.transition`, ghi `order_status_history.reason` | CS-08, CS-03. | `OrderStateMachineServiceImpl.java:99-136` |
| Ảnh POD và chứng từ qua `FileStorageService` + `attachment`, xoá file khi rollback | `saveProofPhotos`, `submitEvidence`. | `DeliveryServiceImpl.java:325-359`; `PaymentRequestServiceImpl.java:175-194` |
| Trạng thái payment; nộp lại khi REJECTED (GBR-SL-21); CANCELLED chỉ từ WAITING_EVIDENCE / REJECTED | `submitEvidence`, `checkReconcilable`, `cancelPaymentRequest`. | `PaymentRequestServiceImpl.java:163-166, 351-354, 660-670` |
| SL-17 lưu người huỷ, thời điểm, lý do (GBR-SL-22) | Mục E. | `PaymentRequestServiceImpl.java:357-363` |
| Four-eyes | Chặn người tạo và người nộp chứng từ → `PAYMENT_SELF_DECISION`. | `PaymentRequestServiceImpl.java:665-669` |
| Bank ref không trùng request CONFIRMED | `existsByBankRefIgnoreCaseAndStatusAndIdNot` → 409. | `PaymentRequestServiceImpl.java:439-442` |
| FIFO + trả trước | `allocationRows` / `orderDebts`; trả trước ở `onFirstDelivery`. | `PaymentRequestServiceImpl.java:516-548`; `PrepaymentAllocationServiceImpl.java:38-49` |
| Tự gỡ đơn hold credit sau Confirm (GBR-AC-16) | `confirm` → `releaseHeldOrders`, trả `releasedOrderCodes`. | `PaymentRequestServiceImpl.java:458-461`; `CreditCalculationServiceImpl.java:141-190` |
| **(Mục G)** Giờ VN cho quyết định và export | `decidedAt` = `DateTimeUtils.now()` khi Confirm/Reject; "Exported at" và tên file export theo `DateTimeUtils.now()`. | `PaymentRequestServiceImpl.java:453, 472, 506`; `PaymentRequestController.java:108` |
| **(Mục G)** `GET /deliveries`, `GET /deliveries/{id}` có kiểm tra quyền | `@PreAuthorize("hasRole('CS')")`. FE không gọi 2 API này (lượt giao đọc qua chi tiết đơn); không có permission riêng cho giao hàng, nên cấp như các API ghi của CS. Dealer / Sales không truy cập được, nên không cần lọc phạm vi. | `controller/delivery/DeliveryController.java:44-46, 132-134` |

## D. Tên / chính tả cần lưu ý khi vẽ

| # | Ghi chú |
|---|---|
| D1 | Tên method controller khác tên service: `list` → `getRequests`, `detail` → `getRequest`, `updateResult` → `updateDeliveryResult`. |
| D2 | `PaymentRequestService.submitEvidence(Long id, …)` nhưng impl đặt tên tham số `paymentRequestId`. Class diagram dùng tên của interface. |
| D3 | `FileStorageService`, `ExcelExporter`, `PaymentCancellationAudit` là class cụ thể → `<<Component>>`. `CancelledOrderLine` là class tiện ích static → không vẽ. |
| D4 | Method khai báo lại (có `@EntityGraph`) tính là tự khai báo: `PaymentRequestRepository.findById`, `PaymentRequestRepository.findAll`, `DeliveryRepository.findAll`, `UserRepository.findById`. |
| D5 | CS-03 có 3 method service: `recordSuccess`, `recordFailure`, `updateDeliveryResult` (cũ). Sequence 3.3 vẽ `alt` hai method mới; class diagram vẫn liệt kê `updateDeliveryResult`. |
| D6 | Brief ghi "CreditCalculationService / CreditCheckService": code chỉ có `CreditCalculationService`. |
| D7 | `DeliveryService.createShipment` có 2 khối javadoc liền nhau. Không ảnh hưởng diagram. |
| D8 | `DeliveryItemRepository.countItemsWithUndeliveredPairs` đã đổi thành `findItemIdsWithUndeliveredPairs` (Mục F). Không có lỗi chính tả trong tên class / method của Set 3. |

## Đã chốt với người dùng
- 3.3: 1 file, `alt` Success / Fail. 3.6: preview trước `alt` Confirm / Reject; vẽ `releaseHeldOrders` với `alt` "có đơn vừa hạn mức". SL-17 chỉ trên class diagram. FIFO là self-call.
- B1 (dòng huỷ), B2 (nhiều chuyến) của bản trước: đã sửa code (Mục F). Không thêm bước chuyển Fail → Success; chỉ ghi kết quả khi đơn On Delivering (Mục H).
- A1, A2: không sửa code, sửa Report 3.
- Mục thấp: chỉ sửa giờ VN và quyền 2 API đọc giao hàng (Mục G); còn lại bỏ qua.
- Class diagram không vẽ 7 repository tra cứu; sequence chỉ vẽ tới service gọi chúng.
