# Set 3 – Báo cáo lệch (code ↔ nghiệp vụ brief mục 4 / Report 3 v1.7 ↔ tên trong brief)

Nguồn: code nhánh `thanglm`, commit `6b0c1d6` (đã gồm Mục A–H của `fix_log.md`), ngày 26/11/2026. Đường dẫn tính từ `backend/src/main/java/vn/ipoms/`. **Cập nhật 27/11/2026:** đối chiếu Report 3 bản 27/11 (`Report3_v1.7 (2).txt`); code sửa ở commit `12b01b5` (export UC-AC-11) và `0a9593d` (UC-CS-03 Step 10.2); số dòng trong file này đã ánh xạ lại theo code mới.
Mức: **[CAO]** ảnh hưởng nghiệp vụ / số liệu, **[TB]** cần nhóm quyết định, **[THẤP]** chỉ ảnh hưởng tên trên diagram hoặc trường hợp hiếm.
Diagram vẽ theo code.

Quy ước: `rx_order.delivered_date` (DATETIME, `RxOrder.deliveredDate`) là `delivered_at` trong brief (quyết định Mục 0 của `fix_log.md`).

## A. Thiếu trong code (bước nghiệp vụ không có method tương ứng)

| # | Mức | Nghiệp vụ | Code hiện tại | Bằng chứng | Quyết định |
|---|---|---|---|---|---|
| A1 | [TB] | UC-SL-10 bước 8: "System notifies the Accountant of the new evidence". | Backend không có service thông báo (không có class `Notification*`). `submitEvidence` chỉ đổi trạng thái. | `service/finance/impl/PaymentRequestServiceImpl.java:153-204` | **Không sửa code. Sẽ sửa Report 3** (bỏ bước thông báo hoặc ghi là Kế toán thấy request trong danh sách chờ đối soát). Sequence không vẽ bước này. |
| A2 | [TB] | UC-AC-10 hộp thoại Confirm có "Reconciliation note (optional)". | `ConfirmPaymentRequest` chỉ có `actualAmount`, `receivedDate`, `bankRef`, `version`; `confirm` không lưu ghi chú đối soát. `payment_request.note` là ghi chú của Sales lúc tạo. | `dto/request/finance/ConfirmPaymentRequest.java`; `PaymentRequestServiceImpl.java:452-458` | **Không sửa code. Sẽ sửa Report 3** (bỏ trường ghi chú khỏi hộp thoại Confirm). Sequence không vẽ. |
| A3 | [THẤP] | UC-AC-10 Step 8.2: đơn quá hạn được trả hết thì hiện trong kết quả xác nhận. | Response của `confirm` chỉ có danh sách phân bổ; `overdueDays` chỉ có ở `preview`. | `PaymentRequestServiceImpl.java:619-622`, `:525-529` | Bỏ qua (mục thấp). |
| A4 | [THẤP] | Brief nêu class `PaymentAllocation / PrepaymentAllocationService` xử lý FIFO. | Không có `PaymentAllocationService`. FIFO lúc xác nhận ở private `allocationRows`, `orderDebts` của `PaymentRequestServiceImpl`. | `PaymentRequestServiceImpl.java:563, 582` | Đã chốt: vẽ self-call. |
| A5 | [THẤP] | Brief nêu `DataScopeService`. | Không có. Phạm vi dùng `SecurityUtils` + private `requireAssignedDealer`, `visibleRequests`. | `PaymentRequestServiceImpl.java:334, 685` | Vẽ self-call `requireAssignedDealer`. |
| A6 | ~~[TB]~~ **Đã sửa 27/11** | UC-AC-11 Step 3.1: không có request khớp filter → MSG-AC-30, không tạo file. | `export` ném `EXPORT_NO_DATA` (422, MSG-AC-30, mã đã có sẵn trong `ErrorCode`, dùng chung với UC-CS-13), không ghi AuthEvent. Lỗi tạo file → `EXPORT_FILE_CREATION_FAILED` (500, MSG-AC-32, Step 4.1). FE: nút Export Excel ở màn Accountant (thay nút "Đợt 2"), `apiClient` đọc lỗi JSON trong Blob nên hiện đúng MSG-AC-30 / 31 / 32. Test: `PaymentRequestServiceImplTest.exportWithNoMatchingRequestCreatesNoFile`, `exportFileThatCannotBeCreatedGivesFileCreationError`, `apiClient.test.ts`. | `PaymentRequestServiceImpl.java:485-487, 536-540` | Sequence 3.7 có `break` MSG-AC-30 và MSG-AC-32. |
| A7 | ~~[TB]~~ **Đã sửa 27/11** | UC-AC-11 bước 4: header có "the filters used"; có phần "Allocations (order code, amount)". | Sheet Metadata thêm Keyword, Dealer (mã - tên), Sales (họ tên), Status, Evidence submitted from / to ("All" khi không lọc). Sheet "Allocations" (Request code, Order code, Amount, Allocated at) lấy bằng một query `PaymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc` (method đã có, `@EntityGraph`, không N+1). Test: `exportHeaderShowsTheFiltersAndAllocationsComeFromOneQuery`. | `PaymentRequestServiceImpl.java:515-534, 543-561` | Sequence 3.7 vẽ lời gọi lấy allocations trước `ExcelExporter.export`; method thêm vào class 3.1. |
| A8 | ~~[TB]~~ **Đã sửa 27/11** | UC-CS-03 Step 10.2 (bản 27/11): giao đơn bảo hành "-BH", hoặc đơn gốc đã có phiếu bảo hành (giao remake) → không tạo ticket mới, warranty request liên kết sang processing status Closed (Table 2.12). | Trước: chỉ bỏ qua tạo ticket, không đóng request. Nay `recordSuccess` gọi `WarrantyTicketService.closeRequestsForDeliveredRemake(orderId)` cùng transaction: đơn "-BH" → request của đơn (`rx_order.warranty_request_id`); đơn gốc → request của các dòng đang IN_PRODUCTION (remake chạy trên đơn gốc, UC-LL-12). Gán CLOSED, `closed_at`, `close_reason` = "Warranty remake delivered"; bỏ qua request đã CLOSED / REJECTED. Không có cột người đóng (Table 2.12 ghi "system"). Test: `DeliveryResultTest` (2 case mới), `WarrantyRemakeDeliveredTest` (3 case). | `service/delivery/impl/DeliveryServiceImpl.java:224-232`; `service/warranty/impl/WarrantyTicketServiceImpl.java:80-103` | Sequence 3.3: `alt` tạo ticket / đóng request trong `opt` Success Delivery sau ref Settle order status; thêm `WarrantyRequestRepository`, `WarrantyRequest` vào class 3.1. |

## B. Code khác nghiệp vụ hoặc có rủi ro (còn lại)

| # | Mức | Nghiệp vụ | Code | Bằng chứng |
|---|---|---|---|---|
| B1 | [THẤP] | `@PastOrPresent receivedDate` theo ngày VN. | Bean Validation dùng múi giờ JVM. Lệch nếu server không chạy giờ VN, chỉ quanh nửa đêm. Bỏ qua (mục thấp). | `dto/request/finance/ConfirmPaymentRequest.java` |
| B2 | [THẤP] | Một chuyến chỉ thuộc một đơn. | `recordSuccess` / `recordFailure` vẫn lặp qua danh sách đơn của chuyến (code cũ). Trên sequence là `loop` chạy 1 lần, hoặc bỏ `loop`. Bỏ qua (mục thấp). | `service/delivery/impl/DeliveryServiceImpl.java:220, 252` |
| B3 | [THẤP] | UC-SL-10 Step 6.2: request không còn nhận chứng từ → MSG-SL-59; Step 7.1 lưu file lỗi → MSG-SL-60. | BE trả `PAYMENT_REQUEST_STATE_CHANGED` (mã `ERR-PAYMENT-REQUEST-STATE-CHANGED`) và `FILE_STORAGE_ERROR` (`ERR-FILE-STORAGE`); `messages.properties` không có MSG-SL-59 / MSG-SL-60. Sequence 3.6 ghi mã Report 3 ở message tới actor (như 3.4 ghi MSG-AC-22). Bỏ qua (mục thấp), FE map mã. | `exception/ErrorCode.java:79, 92`; `PaymentRequestServiceImpl.java:168` |
| B4 | [THẤP] | Brief (yêu cầu vẽ 3.5): "sinh mã PR- và nội dung chuyển khoản qua CodeGeneratorService". | Chỉ mã PR- qua `CodeGeneratorService.nextCode(CodeType.PR)`; nội dung chuyển khoản dựng ngay trong `createPaymentRequest` (mã bỏ "-" + mã đại lý chỉ chữ/số). Sequence vẽ `nextCode` + note. | `PaymentRequestServiceImpl.java:126-128` |

## C. Đã khớp

| Nghiệp vụ | Code | Bằng chứng |
|---|---|---|
| Giao theo cặp, mã SH- (CS-08, DR-13) | `createShipment`: 1..số cặp còn lại mỗi dòng (không tính chuyến FAILED); chặn dòng huỷ và tròng chưa sẵn sàng; chỉ đơn Ready to Delivery / On Delivering / Fail Delivery; khoá dòng đơn; thiếu user → 401. | `DeliveryServiceImpl.java:89-190`; `CodeGeneratorServiceImpl.java:54` |
| Lần On Delivering đầu ghi `delivered_date`, chốt `payment_term_days`, giờ VN | `PrepaymentAllocationServiceImpl.onFirstDelivery`. | `PrepaymentAllocationServiceImpl.java:28-36`; `DeliveryServiceImpl.java:130` |
| Hạn nợ = DATE(`delivered_date`) + term | `CreditCalculationServiceImpl.summarize`, `PaymentRequestServiceImpl.orderDebts`. | `CreditCalculationServiceImpl.java:248-250`; `PaymentRequestServiceImpl.java:590-591` |
| **(Mục F)** Dòng đã huỷ (UC-LL-08) không chặn Success Delivery; phiếu bảo hành chỉ gồm dòng không huỷ | `undeliveredLineIds` lọc dòng huỷ theo `CancelledOrderLine.isCancelled`; `WarrantyTicketServiceImpl.getCoveredItems` cũng lọc. | `DeliveryServiceImpl.java:282-286`; `service/production/CancelledOrderLine.java`; `WarrantyTicketServiceImpl.java:282-298` |
| **(Mục F, H)** Trạng thái đơn sau mỗi kết quả giao (UC-CS-03, nhiều chuyến), vòng đời đơn theo Table 2.7 | `settleOrderStatus`: giao đủ (không tính dòng huỷ) → Success Delivery; còn chuyến ON_DELIVERING → giữ On Delivering; ngược lại → Fail Delivery. Chỉ ghi kết quả khi đơn On Delivering (Precondition UC-CS-03), khác → 409; luật trên bảo đảm đơn không Fail Delivery khi còn chuyến đang giao. Ma trận trạng thái không có Fail → Success. Đổi trạng thái qua `OrderStateMachineService`. | `DeliveryServiceImpl.java:263-279, 297-314`; `OrderStateMachineServiceImpl.java:80-83` |
| Success Delivery tạo warranty ticket WT- (đơn gốc, chưa có ticket) | `recordSuccess` → `createWarrantyTicket(orderId, AUTO, null)` khi kết quả là SUCCESS_DELIVERY. | `DeliveryServiceImpl.java:220-233` |
| Mọi đổi trạng thái đơn qua `OrderStateMachineService.transition`, ghi `order_status_history.reason` | CS-08, CS-03. | `OrderStateMachineServiceImpl.java:99-136` |
| Ảnh POD và chứng từ qua `FileStorageService` + `attachment`, xoá file khi rollback | `saveProofPhotos`, `submitEvidence`. | `DeliveryServiceImpl.java:330-364`; `PaymentRequestServiceImpl.java:178-197` |
| Trạng thái payment; nộp lại khi REJECTED (GBR-SL-21); CANCELLED chỉ từ WAITING_EVIDENCE / REJECTED | `submitEvidence`, `checkReconcilable`, `cancelPaymentRequest`. | `PaymentRequestServiceImpl.java:166-169, 354-357, 707-717` |
| SL-17 lưu người huỷ, thời điểm, lý do (GBR-SL-22) | Mục E. | `PaymentRequestServiceImpl.java:360-366` |
| Four-eyes | Chặn người tạo và người nộp chứng từ → `PAYMENT_SELF_DECISION`. | `PaymentRequestServiceImpl.java:712-716` |
| Bank ref không trùng request CONFIRMED | `existsByBankRefIgnoreCaseAndStatusAndIdNot` → 409. | `PaymentRequestServiceImpl.java:442-445` |
| FIFO + trả trước | `allocationRows` / `orderDebts`; trả trước ở `onFirstDelivery`. | `PaymentRequestServiceImpl.java:563-595`; `PrepaymentAllocationServiceImpl.java:38-49` |
| Tự gỡ đơn hold credit sau Confirm (GBR-AC-16) | `confirm` → `releaseHeldOrders`, trả `releasedOrderCodes`. | `PaymentRequestServiceImpl.java:461-464`; `CreditCalculationServiceImpl.java:141-190` |
| **(Mục G)** Giờ VN cho quyết định và export | `decidedAt` = `DateTimeUtils.now()` khi Confirm/Reject; "Exported at" và tên file export theo `DateTimeUtils.now()`. | `PaymentRequestServiceImpl.java:456, 475, 517`; `PaymentRequestController.java:108` |
| **(Mục G)** `GET /deliveries`, `GET /deliveries/{id}` có kiểm tra quyền | `@PreAuthorize("hasRole('CS')")`. FE không gọi 2 API này (lượt giao đọc qua chi tiết đơn); không có permission riêng cho giao hàng, nên cấp như các API ghi của CS. Dealer / Sales không truy cập được, nên không cần lọc phạm vi. | `controller/delivery/DeliveryController.java:44-46, 132-134` |

## D. Tên / chính tả cần lưu ý khi vẽ

| # | Ghi chú |
|---|---|
| D1 | Tên method controller khác tên service: `list` → `getRequests`, `detail` → `getRequest`, `updateResult` → `updateDeliveryResult`. |
| D2 | `PaymentRequestService.submitEvidence(Long id, …)` nhưng impl đặt tên tham số `paymentRequestId`. Class diagram dùng tên của interface. |
| D3 | `FileStorageService`, `ExcelExporter`, `PaymentCancellationAudit` là class cụ thể → `<<Component>>`. `CancelledOrderLine` là class tiện ích static → không vẽ. |
| D4 | Method khai báo lại (có `@EntityGraph`) tính là tự khai báo: `PaymentRequestRepository.findById` (`repository/finance/PaymentRequestRepository.java:28-30`), `PaymentRequestRepository.findAll(spec, pageable)` (`:24-26`), `DeliveryRepository.findAll(spec, pageable)` (`repository/delivery/DeliveryRepository.java:33-35`), `UserRepository.findById`. Cả ba method trên class 3.1 đều có `@Override` + `@EntityGraph` nên giữ (kiểm lại 27/11). |
| D5 | CS-03 có 3 method service: `recordSuccess`, `recordFailure`, `updateDeliveryResult` (cũ). Sequence Record Delivery Result vẽ `alt` hai method mới; class diagram vẫn liệt kê `updateDeliveryResult`. |
| D6 | Brief ghi "CreditCalculationService / CreditCheckService": code chỉ có `CreditCalculationService`. |
| D7 | `DeliveryService.createShipment` có 2 khối javadoc liền nhau. Không ảnh hưởng diagram. |
| D8 | `DeliveryItemRepository.countItemsWithUndeliveredPairs` đã đổi thành `findItemIdsWithUndeliveredPairs` (Mục F). Không có lỗi chính tả trong tên class / method của Set 3. |
| D9 | Class diagram 3.1 không vẽ `*ServiceImpl` (38 class, 79 method). Sequence dùng lifeline interface (`DeliveryService`…) và không vẽ self-call method private. |

## E. Report 3 cần sửa / đã kiểm (thông báo của UC-CS-08, UC-CS-03)

| # | Mức | Report 3 v1.7 | Code / FE | Kết luận |
|---|---|---|---|---|
| E1 | [TB] | UC-CS-08 (dòng 8101-8136) chỉ có exception flow 8.1 (thiếu / sai input) và 9.1 (không lưu được). Không có nhánh "đơn đã đổi trạng thái" hay "số cặp vượt số còn lại". | `createShipment` trả 409 `ORDER_STATE_CHANGED` khi đơn không ở Ready to Delivery / On Delivering / Fail Delivery, khi dòng đã huỷ hoặc tròng chưa đóng gói (DR-13), hoặc khi `pairQty` ngoài 1..số cặp còn lại (`DeliveryServiceImpl.java:104-105, 149-155, 182-183`). Sequence 3.2 vẽ 2 nhánh `break` hiện MSG-CS-04. | **Sẽ sửa Report 3:** thêm exception flow cho UC-CS-08, ví dụ "Step 9.2_Order or pairs changed: the order status has changed, a line was cancelled or the pairs were already sent. System shows MSG-CS-04, saves nothing and refreshes Order Detail." MSG-CS-04 (định nghĩa dòng 11025) đang dùng cho cùng tình huống ở UC-CS-01 (dòng 7708), UC-CS-02 (7770), UC-CS-04 (7882), UC-CS-12 (8325). **Cùng thiếu ở UC-CS-03** (exception flow chỉ có 8.1 và 9.1, dòng 7826-7834): `recordSuccess` / `recordFailure` trả 409 `ORDER_STATE_CHANGED` khi chuyến đã có kết quả hoặc đơn không còn On Delivering (`DeliveryServiceImpl.java:286-287, 304-306`); sequence 3.3 vẽ `break` hiện MSG-CS-04 ở cả hai nhánh. Sẽ thêm exception flow "Delivery or order changed: the delivery already has a result or the order is no longer On delivering. System shows MSG-CS-04, saves nothing and refreshes Order Detail." |
| E2 | – | UC-CS-08 bước 10 (dòng 8126): "System shows MSG-CM-17 and refreshes the Order Detail screen". MSG-CM-17 (dòng 10483): Toast, "Record saved", "Saved successfully." | FE `DispatchDialog` hiện `cs.saved` = "Saved successfully." (`frontend/src/domains/delivery/components/DeliveryDialogs.tsx:51`, `locales/en/orders.json:631`). | **Khớp.** MSG-CM-17 đúng là thông báo lưu thành công của UC-CS-08; sequence 3.2 dùng ở message 1.3 của đoạn Return result. |
| E3 | [THẤP] | MSG-CS-04: "The order status has changed to {status}. The screen has been refreshed." | FE hiện câu chung cho mã `ORDER_STATE_CHANGED`: "The order status changed. Reload the page and try again." (`frontend/src/locales/en/common.json:42`); BE không trả `{status}`. | Ghi nhận, không sửa trong lượt này; **báo người làm FE màn CS** (văn bản khác MSG-CS-04, không có trạng thái mới). |
| E4 | [THẤP] | UC-CS-03 Step 8.1 (dòng 7828-7830): thiếu ảnh / ngày giao → MSG-CM-02; ảnh sai định dạng → MSG-CM-03; ngày giao sau hiện tại → MSG-CM-04. Step 7.1 (dòng 7813): lý do Fail bắt buộc, tối đa 255, không ghi mã. | `recordSuccess` trả 400 khi thiếu ảnh, ảnh không phải JPG/PNG/WEBP **hoặc lớn hơn 10 MB**, hoặc `deliveredAt` sau hiện tại (`DeliveryServiceImpl.java:204-208, 325-328`); `recordFailure` trả 400 khi lý do rỗng hoặc dài hơn 255 (`:235-238`). Sequence 3.3 ghi đúng mã UC-CS-03: MSG-CM-02 / MSG-CM-03 / MSG-CM-04 (Success), MSG-CM-02 / MSG-CM-08 (Fail). | Chỗ Report 3 chưa có mã phù hợp, giữ mã gần nhất: (a) MSG-CM-04 có văn bản "{field} must be between {min} and {max}" (dòng 10431), không hợp với "ngày giao sau hiện tại" → nên dùng một mã "không được sau hôm nay" (dùng chung với UC-AC-10) hoặc sửa văn bản; (b) ảnh lớn hơn 10 MB: UC-CS-03 không nêu giới hạn dung lượng → dùng MSG-CM-03, nên bổ sung giới hạn và mã vào Step 8.1; (c) lý do Fail rỗng / dài quá: không có trong exception flow → dùng MSG-CM-02 / MSG-CM-08, nên thêm vào Step 8.1. |
| E5 | [THẤP] | UC-CS-08: một chuyến giao chỉ thuộc **một đơn**. | `lockDeliveringOrders` vẫn đọc `List<Long>` orderId của chuyến (`findOrderIdsByDeliveryId`) và lặp; `recordSuccess` / `recordFailure` lặp `settleOrderStatus` theo danh sách đó (`DeliveryServiceImpl.java:220, 252, 297-314`). `createShipment` (sau Mục B) chỉ tạo chuyến cho một đơn. | Code còn hỗ trợ một chuyến nhiều đơn (dữ liệu cũ); sequence 3.3 vẽ theo nghiệp vụ (một đơn), có note "A delivery belongs to one order (UC-CS-08)". |

## F. Mục lục sequence của Report 4 và quy ước ref

Danh sách sequence ở brief mục 3 đã cũ. Report 4 trên Drive hiện tại (26/11/2026):

| Mục | Sequence |
|---|---|
| 1.2 | Submit RX Order |
| 1.3 | Receive Rx Order (bước đổi trạng thái `transition` ở message 1.1.1.4) |
| 1.4 | Create Manual Ticket |
| 1.5 | Submit Claim Warranty |
| 1.6 | Accept Claim Warranty |
| 1.7 | Qc Inspect Claim |
| 1.8 | Create Warranty Order |
| 2.2 | Approve order lifecycle |
| 2.3 | Record process status lifecycle |
| 2.4 | Confirm QC Pass lifecycle |
| 3.2, 3.3 | đang trống (Set 3 điền) |

Quy ước (đã chốt):
- `ref` gọi theo **tên interaction**, không theo số mục (số mục dịch khi thêm hình). Mỗi ref phải có một hình "sd <cùng tên>"; `docs/report4/tools/check_sequence.py` kiểm điều này.
- Số mục **không dịch**. Hình phụ đặt chung dưới mục gọi chúng (như 2.2 có nhiều hình): 3.2 = hình chính `seq_3.2_record_on_delivering` + `seq_3.2b_allocate_prepayment` ("sd Allocate prepayment (FIFO)") + `seq_3.2c_change_order_status` ("sd Change order status"). Record Delivery Result vẫn là 3.3.
- **Thứ tự mục Set 3 trong Report 4** (nộp 08:00 28/11/2026, chưa có các sequence còn lại): 3.1 class diagram; 3.2 Record On Delivering (+ 3.2b sd Allocate prepayment (FIFO), 3.2c sd Change order status); 3.3 Record Delivery Result (+ 3.3b sd Settle order status after delivery result); 3.4 Reconcile Payment Request (+ 3.4b sd Release held orders); 3.5 Create Payment Request (UC-SL-07); 3.6 Submit Payment Evidence (UC-SL-10); 3.7 Export Payment Requests (UC-AC-11) (27/11: mỗi UC một hình). Brief đánh Reconcile là 3.6.
- "sd Change order status" là hình dùng chung cho mọi sequence đổi trạng thái đơn (message đầu là found message từ mép khung).

## Đã chốt với người dùng
- 27/11: một sequence cho mỗi UC: 3.5 SL-07, 3.6 SL-10 (đánh số từ 1, có `break` lưu file lỗi → MSG-SL-60), 3.7 AC-11. File 3.5 gộp cũ đã xoá.
- 3.3 Record Delivery Result: 1 file, `alt` Success / Fail. Reconcile Payment Request: preview trước `alt` Confirm / Reject; vẽ `releaseHeldOrders` với `alt` "có đơn vừa hạn mức". SL-17 chỉ trên class diagram.
- FIFO trong Reconcile: không self-call private, không ref. Vẽ thẳng các lời gọi repository mà `allocationRows` / `orderDebts` dùng (`RxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc`, loop `PaymentAllocationRepository.sumByOrderId` cho từng đơn — code dùng method này (`PaymentRequestServiceImpl.java:587`), còn `sumConfirmedByOrderIds` là của `CreditCalculationService.calculate`; loop `save(allocation)`) + note quy tắc FIFO (đơn giao sớm nhất trừ trước, trùng thì mã đơn nhỏ hơn). Quá dài thì tách "sd Allocate payment (FIFO)" theo quy ước mục F.
- Sequence 3.2 theo brief 2.2 (Database, SQL ngắn không có return, đánh số lồng, `break` cho nhánh lỗi), nội dung theo `IPOMS_seq_3.2.drawio` (3 trang: 3.2, 3.2b, 3.2c).
- Class diagram 3.1 bỏ 3 `*ServiceImpl`; lifeline sequence là interface, không self-call method private.
- B1 (dòng huỷ), B2 (nhiều chuyến) của bản trước: đã sửa code (Mục F). Không thêm bước chuyển Fail → Success; chỉ ghi kết quả khi đơn On Delivering (Mục H).
- A1, A2: không sửa code, sửa Report 3.
- Mục thấp: chỉ sửa giờ VN và quyền 2 API đọc giao hàng (Mục G); còn lại bỏ qua.
- Class diagram không vẽ 7 repository tra cứu; sequence chỉ vẽ tới service gọi chúng.
