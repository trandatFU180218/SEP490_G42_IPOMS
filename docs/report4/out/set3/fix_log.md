# Set 3 – Nhật ký sửa code (theo `docs/report4/FIX_SET3_SPEC.md`)

Nhánh `thanglm`. Nguồn nghiệp vụ chốt: Report 3 v1.7 (`docs/report4/Report3_v1.7.txt`); khác `docs/business/` thì theo Report 3 và ghi ở mục "Khác docs/business".

## Mục 0 – Kiểm tra (26/11/2026)

| Câu | Kết quả | Quyết định của người dùng |
|---|---|---|
| Migration | Không có Flyway. Schema chạy tay theo số `01`…`10` ở `docker/init-db/` và `docs/db/workbench/`; tên V16 đã dùng (`docs/db/Migrate_V16_Warranty_Order_Index.sql`). | Migration mới: `11-set3-delivery-payment-fixes.sql` ở cả hai thư mục. |
| Cột giao lần đầu | `rx_order.delivered_date` kiểu **DATETIME** (`01-init.sql:583`, `03-section-c-finance-v13.sql:6-8`); entity `RxOrder.deliveredDate` (`LocalDateTime`). Không có `rx_order.delivered_at`. | Chọn (a): giữ `delivered_date`; spec/brief ghi `delivered_at` của `rx_order` hiểu là `delivered_date`. |
| `chk_payment_request_evidence` | `status IN ('WAITING_EVIDENCE','CANCELLED') OR evidence_submitted_at IS NOT NULL`: không bắt `transfer_date`. SL-10 có gán `evidenceSubmittedAt` nên lưu được. | Chưa chạy MySQL; chạy thử 01 → 11 sau Mục E (chờ người dùng bật Docker). |

## Mục A – Tự gỡ đơn On Hold – Credit (GBR-AC-16) – XONG

Trước đó: chưa có logic gỡ tự động. `setHoldCredit(false)` chỉ có ở các chỗ gỡ thủ công (AC-07 duyệt RELEASE_HELD_ORDER, Director từ chối chiết khấu, sửa và gửi lại đơn). Vì vậy tạo mới, không tách từ code cũ.

| File | Thay đổi |
|---|---|
| `backend/.../service/finance/CreditCalculationService.java` | Thêm `List<RxOrder> releaseHeldOrders(Long dealerId)`. |
| `backend/.../service/finance/impl/CreditCalculationServiceImpl.java` | Cài đặt: khoá dòng dealer (`findByIdForUpdate`); lấy đơn hold credit theo `submitted_at` tăng dần; `base = calculate(dealerId,false).creditUsed()` (đã loại đơn hold credit, GBR-AC-03); `base + total < limit` thì gỡ, ngược lại thì dừng; bỏ qua đơn DRAFT/RETURNED/CANCELLED; credit_request PENDING RELEASE_HELD_ORDER chuyển CLOSED, `decided_by` NULL, `decided_at` = `DateTimeUtils.now()`, note "Auto-released: back within the credit limit". Gom tập trạng thái không phải open order thành hằng `NOT_OPEN_STATUSES` (dùng chung với `summarize`). |
| `backend/.../repository/order/RxOrderRepository.java` | Thêm `findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc`. |
| `backend/.../service/finance/impl/PaymentRequestServiceImpl.java` | `confirm`: gọi `releaseHeldOrders` sau khi lưu phân bổ FIFO và flush, cùng transaction; trả `releasedOrderCodes`. |
| `backend/.../dto/response/finance/PaymentRequestResponse.java` | `@Builder(toBuilder = true)`; thêm `List<String> releasedOrderCodes` (chỉ có giá trị ở response của confirm, các response khác là `null`). |
| `backend/.../service/approval/impl/CreditRequestServiceImpl.java` | UC-AC-07 duyệt RAISE_LIMIT: gọi `releaseHeldOrders` sau khi lưu hạn mức mới. |
| `backend/.../service/dealer/impl/DealerServiceImpl.java` | UC-AC-03 `updateCreditTerms`: gọi `releaseHeldOrders` khi hạn mức **tăng**. |
| `docs/business/04-accountant.md:517` | "báo" thành "tự gỡ (GBR-AC-16)". |
| `docs/api-catalog.md:219` | Response confirm thêm `releasedOrderCodes[]`, ghi chú GBR-AC-16. |

Đơn được gỡ giữ trạng thái Pending. Đơn còn `hold_discount` không vào hàng CS vì hàng CS đã lọc theo cả hai cờ (`OrderOperationServiceImpl:65`, `RxOrderServiceImpl:402`, `LabOrderServiceImpl:996`), nên không cần sửa thêm.

**Test** (`./mvnw test`: 114 test, 0 lỗi):
- `CreditReleaseHeldOrdersTest` (mới, 6 case):
  - thanh toán 3tr thì gỡ cả 2 đơn;
  - thanh toán 0,5tr thì gỡ đơn cũ rồi dừng (10,5 không < 10);
  - đơn cũ nhất không vừa (6 + 4 = 10, không < 10) thì không gỡ đơn sau, dù đơn sau nhỏ hơn;
  - đơn có cả hold_discount: gỡ hold_credit, giữ hold_discount và Pending;
  - credit request chuyển CLOSED, `decided_by` NULL, có note;
  - không có đơn hold thì không tính.
- `PaymentRequestServiceImplTest.overpaymentConfirmsOnceAndKeepsTheUnallocatedAmount`: thêm kiểm tra `releasedOrderCodes` và thứ tự flush phân bổ trước, gỡ hold sau.

**FE (đã sửa sau khi người dùng đồng ý):**
- `frontend/src/types/finance.ts`: `PaymentRequestResponse.releasedOrderCodes?: string[] | null`.
- `frontend/src/domains/finance/components/ReconcilePaymentDialogs.tsx`: `onSuccess` ghép MSG-AC-27 (`reconcile.confirmed`) với MSG-AC-42 (`reconcile.heldOrdersReleased`, danh sách mã đơn) khi có đơn được gỡ.
- `frontend/src/locales/{en,vi}/finance.json`: thêm key `reconcile.heldOrdersReleased`. FE không có file message chung; message theo namespace i18n `finance`, cạnh `reconcile.confirmed`.
- `frontend/src/services/mock/mockDealerFinance.ts`: `confirmPayment` gọi `releaseHeldOrders` (cùng thuật toán với BE) và trả `releasedOrderCodes`. Mock của `updateCreditTerms` / duyệt RAISE_LIMIT chưa gỡ tự động (ngoài 3 chỗ đã duyệt).
- Kiểm tra: `npm run typecheck` sạch, `npm run lint` sạch, `npm test` 71/71.
- MSG-AC-42 theo nguyên văn Report 3 v1.7 (dòng 10981): Toast (info), "{n} held order(s) of {dealer} were released automatically: {order codes}." vi: "{n} đơn đang bị giữ của {dealer} đã được tự động gỡ: {mã đơn}." Store toast của FE chỉ có một ô, loại `success | danger`, chưa có `info`, nên MSG-AC-42 ghép cùng toast của MSG-AC-27 (Report 3: "shows MSG-AC-42 together with MSG-AC-27").

**JOB-05:** không tạo job. Theo GBR-AC-16, việc gỡ chỉ chạy sau khi xác nhận thanh toán và khi tăng hạn mức (UC-AC-03, UC-AC-07). Xem thêm ghi chú JOB-05 ở phần đối chiếu.

## Mục B – Ghi chuyến giao On Delivering (UC-CS-08, DR-13, GBR-AC-03) – XONG

| File | Thay đổi |
|---|---|
| `backend/.../dto/request/delivery/CreateShipmentRequest.java` | Thêm `items: List<Item(orderItemId, pairQty ≥ 1)>`. Giữ `orderItemIds` (dạng cũ, FE đang gửi) với nghĩa "gửi hết cặp còn lại của dòng". `@AssertTrue` phải có ít nhất 1 dòng ở một trong hai dạng; `lines()` gộp hai dạng. |
| `backend/.../service/delivery/DeliveryService.java` | `createShipment(List<CreateShipmentRequest.Item> lines, …)` (đổi kiểu tham số đầu, giữ tên method). |
| `backend/.../service/delivery/impl/DeliveryServiceImpl.java` | Kiểm tra theo thứ tự spec: user đăng nhập (thiếu → 401 `UNAUTHORIZED`, bỏ fallback user 1); có ≥ 1 dòng; khoá dòng đơn (`findByIdAndDeletedFalseForUpdate`); trạng thái ∈ {READY_TO_DELIVERY, ON_DELIVERING, FAIL_DELIVERY}, khác → 409 `ORDER_STATE_CHANGED`; mỗi dòng thuộc đơn này và không lặp (→ 400); `1 ≤ pairQty ≤ còn lại` (< 1 → 400, vượt → 409). Lưu `delivery_item.pair_qty` theo giá trị gửi lên. `onFirstDelivery(orderId, DateTimeUtils.now())` (giờ `AppConstants.ZONE_ID`, thay `LocalDateTime.now()`). Chỉ gọi `transition` khi đơn chưa ON_DELIVERING. Method private mới: `shipmentLines`. |
| `backend/.../repository/delivery/DeliveryItemRepository.java` | Thêm `sumPairQtyByOrderItemIdAndDeliveryStatusIn(orderItemId, statuses)`. |
| `backend/.../service/delivery/impl/DeliveryServiceImpl.java` (DR-13, bổ sung theo người dùng) | Private `requireDeliverable(item, orderStatus)`: dòng có tròng CANCELLED (UC-LL-08 REJECTED) trên job đang hoạt động, hoặc không còn job hoạt động mà có tròng CANCELLED → 409 `ORDER_STATE_CHANGED`. Đơn không ở READY_TO_DELIVERY (ON_DELIVERING / FAIL_DELIVERY): mọi tròng của job đang hoạt động phải READY_TO_DELIVERY hoặc DELIVERED, khác → 409. Đơn READY_TO_DELIVERY thì không kiểm tra từng mắt. |
| `backend/.../repository/production/JobLensRepository.java` | Thêm `findByProductionJobOrderItemId(orderItemId)` (kèm `productionJob`). |
| `backend/.../controller/delivery/DeliveryController.java` | Truyền `request.lines()`. |
| `docs/api-catalog.md:206` | Ghi body mới và các mã lỗi. |

Bước 4 của spec (chuyến đầu ghi thời điểm giao và chốt payment term) đã có sẵn trong `PrepaymentAllocationServiceImpl.onFirstDelivery`: bỏ qua khi `deliveredDate` đã có; term lấy của đại lý, NULL thì lấy `DEFAULT_PAYMENT_TERM_DAYS`. Giữ nguyên, chỉ đổi nguồn giờ.

Thay đổi hành vi: một chuyến chỉ thuộc **một đơn** (trước đây nhận item của nhiều đơn). Hợp với UC-CS-08 (CS chọn một đơn rồi chọn cặp) và với FE (`deliveryApi.create(orderId, …)`).

**Test** (`./mvnw test`: 124 test, 0 lỗi). `CreateShipmentTest` (mới, 10 case, dùng `PrepaymentAllocationServiceImpl` thật):
- giao 2/3 cặp, rồi 1 cặp còn lại, rồi hết cặp thì bị chặn;
- vượt số còn lại thì bị chặn, không lưu gì;
- `pairQty` < 1 → 400;
- đơn PENDING / IN_PROCESS / SUCCESS_DELIVERY / CANCELLED bị chặn, không sinh mã SH-;
- Fail delivery rồi gửi lại được, query chỉ đếm ON_DELIVERING / SUCCESS;
- chuyến đầu ghi thời điểm giao và term 45 ngày; chuyến sau giữ nguyên dù term của đại lý đổi, không chuyển trạng thái lần hai;
- đại lý không có term thì lấy mặc định 30;
- dạng cũ (`pairQty` null) gửi hết số cặp còn lại;
- thiếu user → 401; `createdBy` = CS đăng nhập;
- dòng của đơn khác hoặc dòng lặp → 400.

Test bổ sung (DR-13), `CreateShipmentTest` tổng 12 case:
- dòng bị huỷ (2 tròng CANCELLED, job không hoạt động) → 409, kể cả khi đơn READY_TO_DELIVERY;
- đơn ON_DELIVERING có tròng WAITING_QC2 → 409; job cũ đã dừng không tính, job remake có tròng DELIVERED + READY_TO_DELIVERY thì giao được.

**FE (đã sửa sau khi người dùng đồng ý):**
- `frontend/src/types/order.ts`: `CreateDeliveryRequest.items: {orderItemId, pairQty}[]` (thay `itemIds`); `OrderItemProgress.remainingPairs`.
- `frontend/src/domains/delivery/api/deliveryApi.ts`: gửi `items` (dòng trạng thái cập nhật).
- `frontend/src/domains/order/mappers/orderMapper.ts` (`csExtras`): `remainingPairs` = `items[].quantity` − tổng `deliveries[].items[].pairQty` của chuyến không FAILED; dòng còn cặp thì gửi được, kể cả khi đã có chuyến đang giao.
- `frontend/src/domains/delivery/components/DeliveryDialogs.tsx` (`DispatchDialog`): mặc định chọn hết; dòng còn 1 cặp chỉ có checkbox; dòng còn nhiều cặp có thêm ô số (mặc định = số còn lại, kiểm tra 1..còn lại).
- `frontend/src/locales/{en,vi}/orders.json`: `cs.dispatch.pairsLeft`, `pairCount`, `pairCountRange`.
- `frontend/src/services/mock/mockProduction.ts`: đọc `items` (dòng mock luôn là 1 cặp).

## Mục C – Thời điểm giao dùng cho FIFO và hạn thanh toán – KIỂM TRA, KHÔNG SỬA

Theo quyết định Mục 0 (a): giữ `rx_order.delivered_date` (DATETIME); spec / brief ghi `delivered_at` của `rx_order` hiểu là cột này.

| Chỗ | Kết quả |
|---|---|
| Hạn nợ `CreditCalculationServiceImpl.summarize` | `order.getDeliveredDate().toLocalDate().plusDays(term)`, term = `rx_order.payment_term_days`, NULL thì `DEFAULT_PAYMENT_TERM_DAYS`. Đúng GBR-AC-03. |
| Hạn nợ `PaymentRequestServiceImpl.orderDebts` | Cùng công thức. Đúng. |
| FIFO lúc confirm / preview / tính công nợ | `findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc` (và bản `DealerIdIn`): giao sớm nhất trước (theo giờ phút), trùng thì mã đơn nhỏ hơn, rồi id. Đúng GBR-AC-09 ("earliest delivery time first, then lowest order code"). |
| Mốc giao lần đầu | Ghi một lần ở `PrepaymentAllocationServiceImpl.onFirstDelivery`, giờ VN (Mục B đổi sang `DateTimeUtils.now()`). |

Ghi nhận: mã đơn so sánh theo chuỗi; số thứ tự được đệm tối thiểu 3 chữ số (`CodeType.ORDER`), các tiền tố chi nhánh / nhân viên khác nhau sắp theo chữ. Chỉ ảnh hưởng khi hai đơn có cùng thời điểm giao tới từng giây. Không sửa.

**Test:** `DebtDueDateAndFifoTest` (mới): giao 23:30 vẫn tính hạn theo ngày giao; term của đơn 10 → hạn +10; đơn không có term → mặc định (tham số 20) → +20; phân bổ theo đúng thứ tự query (RX-001 rồi RX-002 cùng giờ, đơn giao sau không nhận tiền); service dùng đúng query FIFO.

## Mục D – transfer_date (GBR-SL-21: chứng từ chỉ là file) – XONG, KHÔNG MIGRATION

Mục 0.3: `chk_payment_request_evidence` không bắt `transfer_date`, nên không cần migration. Code SL-10 không ghi `transfer_date`, đúng Report 3.

| File | Thay đổi |
|---|---|
| `backend/.../repository/finance/PaymentRequestSpecification.java` | Bộ lọc ngày của Kế toán / đại lý đổi từ `transferDate` sang `evidenceSubmittedAt` (trọn ngày: `>= from 00:00`, `< to+1 00:00`). Sales vẫn lọc theo ngày tạo. Sắp xếp mặc định đã là `evidenceSubmittedAt ASC` (controller). |
| `backend/.../service/finance/impl/PaymentRequestServiceImpl.java` (`export`) | Cột "Transfer date" đổi thành "Evidence submitted at", giá trị `evidenceSubmittedAt`. |
| `frontend/src/domains/finance/components/ReconcilePaymentDialogs.tsx` | Ngày nhận thực tế mặc định để trống, bắt buộc nhập (Report 3: "required, read from the bank statement"); không lấy từ transferDate. |
| `frontend/src/services/mock/mockDealerFinance.ts` | Bộ lọc ngày của mock theo ngày nộp chứng từ. |
| `frontend/src/roles/accountant/pages/PaymentReviewListPage.tsx` | Sửa comment bộ lọc (evidence date). Cột và sắp xếp đã dùng `evidenceSubmittedAt`. |
| `docs/api-catalog.md` | Dòng `GET /payment-requests` + `/export` và dòng `POST /evidence` (chỉ nhận files). |

Giữ nguyên: cột `transfer_date` (nullable), field entity, `Evidence.transferDate` trong response (luôn null).

**Test:**
- `PaymentRequestEvidenceDateFilterTest` (mới): lọc theo `evidenceSubmittedAt` trọn ngày, không đọc `transferDate`.
- `PaymentRequestServiceImplTest.exportShowsEvidenceSubmittedAtInsteadOfTransferDate` (mới): cột 8 là "Evidence submitted at", có giá trị, không còn "Transfer date".

**Export UC-AC-11 (bổ sung theo người dùng):** thêm cột "Sales" (Sales tạo request, `employee.full_name` theo `created_by`) ngay sau "Dealer"; bỏ "Created at"; giữ "Requested amount" và "Actual amount" để đối chiếu sao kê. Report 3 v1.7 dòng 5950 sửa "amount" thành "request amount, actual amount received" cho khớp code (người dùng chỉ đạo). Test export kiểm tra đủ thứ tự 14 cột và giá trị Sales.

## Mục E – Lưu người huỷ và lý do huỷ payment request (GBR-SL-22) – XONG

| File | Thay đổi |
|---|---|
| `docker/init-db/11-set3-delivery-payment-fixes.sql` (mới) | WHY/WHAT theo từng mục (C, D: không đổi DB). E: thêm `cancelled_by` BIGINT (FK `user_account`), `cancel_reason` VARCHAR(255) ở `payment_request` và `payment_request_aud`; điền dữ liệu cũ đã CANCELLED từ revision CANCELLED đầu tiên (`audit_revision.user_id`, `reason`, `timestamp`), không có lý do thì `'(migrated)'`, thiếu `cancelled_at` thì lấy `created_at`; rồi thêm `chk_payment_request_cancelled` (`status <> 'CANCELLED' OR (cancelled_at IS NOT NULL AND cancel_reason IS NOT NULL)`). |
| `docs/db/workbench/11-set3-delivery-payment-fixes.sql` (mới) | Cùng nội dung, dạng procedure chạy lại được: dừng nếu chưa có `payment_request_aud` (chưa chạy 10) hoặc cột đã có với kiểu khác. |
| `docs/db/README.md` | Thêm dòng file 11; hướng dẫn chạy `02`…`11`. |
| `backend/.../entity/finance/PaymentRequest.java` | Thêm `User cancelledBy` (`cancelled_by`), `String cancelReason` (`cancel_reason`, 255). Test H2 create-drop thấy cột mới (cả bảng Envers). |
| `backend/.../service/finance/impl/PaymentRequestServiceImpl.java` | `cancelPaymentRequest` ghi `cancelledAt`, `cancelledBy`, `cancelReason`; vẫn gọi `PaymentCancellationAudit.record(reason)`. `getRequest` (UC-SL-09) đọc người huỷ / lý do từ cột (private `storedCancellation`), chỉ dùng audit cho dòng chưa có cột. `toSalesDetail` trả thêm 2 trường. Đại lý vẫn không thấy lý do (như cũ). |
| `backend/.../dto/response/finance/PaymentRequestDetailResponse.java` | Thêm `cancelledBy`, `cancelReason` (cạnh `cancelledAt`). `PaymentRequestResponse` (DTO của `GET /payment-requests/{id}`, màn UC-SL-09) vốn đã có đủ 3 trường. |
| `frontend/src/types/finance.ts` | Bỏ TODO(BE-V11) gap B9 ở `cancelReason`. Trang chi tiết Sales (`PaymentRequestDetailPage.tsx:94`) và Kế toán (`PaymentReviewDetailPage.tsx:36`) đã hiện người huỷ, thời điểm, lý do khi Cancelled; mock đã trả 3 trường. Không cần sửa màn. |
| `docs/api-catalog.md` | Dòng `POST /payment-requests/{id}/cancel`. |

**Test** (`./mvnw clean test`: 134 test, 0 lỗi). `PaymentCancellationStoredTest` (mới, 3 case):
- huỷ thì ghi đủ 3 cột (lý do đã trim), vẫn ghi audit, response trả 3 trường;
- chi tiết đọc từ cột, không đọc audit;
- dòng cũ chưa có cột thì lấy người huỷ và lý do từ audit.

FE: typecheck, lint sạch; `npm test` 71/71; `npm run build` thành công.

**Kiểm tra trên MySQL 8.4 (26/11, container tạm theo `docker-compose.dev.yml`, `docker/init-db` 01 → 11 chạy không lỗi):**
1. INSERT `EVIDENCE_SUBMITTED` có `evidence_submitted_at`, không có `transfer_date`: thành công.
2. UPDATE sang `CANCELLED` không có `cancel_reason`: bị `chk_payment_request_cancelled` chặn (ERROR 3819).
3. UPDATE sang `CANCELLED` có đủ 3 cột: thành công; `cancelled_by` không tồn tại bị FK chặn.
4. Workbench `11` trên DB đã có dữ liệu đến file 10: request cũ có revision được điền người huỷ + lý do từ audit; request không có audit được điền `(migrated)` và `cancelled_at` = `created_at`; chạy lại lần 2, 3 không lỗi.
5. BE profile `dev` trên DB này, `POST /payment-requests/{id}/confirm` (hạn mức 50tr, nợ 48tr, đơn hold 5tr, trả 10tr): response `releasedOrderCodes` có đơn hold; DB: `hold_credit = 0`, đơn vẫn PENDING; credit_request `CLOSED`, `decided_by` NULL, note "Auto-released: back within the credit limit".

Ghi nhận ngoài phạm vi: hash mật khẩu seed trong `01-init.sql` không khớp comment "Ipoms@2026 (or password123)" (dòng 1404); khi test phải đặt tạm mật khẩu cho `accountant` trên DB tạm.

## Mục F – Trạng thái đơn khi có dòng huỷ và nhiều chuyến (UC-CS-03, DR-13) – XONG

Commit `ca34de4`. Nguồn: lệch B1, B2 trong `deviations.md` bản 26/11 sáng; người dùng chốt sửa.

Trước đó:
- `countItemsWithUndeliveredPairs` đếm cả dòng đã huỷ (UC-LL-08 chỉ đổi `lens_status`, giữ `quantity`), nên đơn có một dòng huỷ không bao giờ sang Success Delivery và không có phiếu bảo hành.
- Một chuyến Fail làm đơn sang Fail Delivery dù chuyến khác còn đang đi. Sau đó không ghi được kết quả chuyến kia (409, vì chỉ nhận đơn ON_DELIVERING).

| File | Thay đổi |
|---|---|
| `backend/.../service/production/CancelledOrderLine.java` (mới) | Static `isCancelled(List<JobLens>)`: tròng CANCELLED trên job đang hoạt động, hoặc không còn job hoạt động mà có tròng CANCELLED. Cùng luật cũ của `requireDeliverable`, gom một chỗ để giao hàng và bảo hành dùng chung. |
| `backend/.../service/delivery/impl/DeliveryServiceImpl.java` | `requireDeliverable` dùng `CancelledOrderLine`. Private mới `settleOrderStatus(orderId, deliveredReason, notDeliveredReason, actorUserId)`: giao đủ (không tính dòng huỷ) → SUCCESS_DELIVERY; còn chuyến ON_DELIVERING → ON_DELIVERING; ngược lại → FAIL_DELIVERY; đổi qua `OrderStateMachineService.transition` (cùng trạng thái thì không ghi lịch sử). Private mới `undeliveredLineIds(orderId)`. `recordSuccess` và `recordFailure` gọi `settleOrderStatus`; `recordFailure` lưu chuyến bằng `saveAndFlush` trước khi đếm chuyến đang đi. Phiếu bảo hành chỉ tạo khi kết quả là SUCCESS_DELIVERY. (Commit `ca34de4` cho `lockDeliveringOrders` nhận cả FAIL_DELIVERY; Mục H trả lại chỉ ON_DELIVERING.) |
| `backend/.../repository/delivery/DeliveryItemRepository.java` | `countItemsWithUndeliveredPairs` → `findItemIdsWithUndeliveredPairs` (trả id dòng để lọc dòng huỷ trong Java, tránh tham số danh sách rỗng trong JPQL). Thêm `countDeliveriesByOrderIdAndStatus`. |
| `backend/.../service/order/impl/OrderStateMachineServiceImpl.java` | (Commit `ca34de4` thêm FAIL_DELIVERY → SUCCESS_DELIVERY; đã bỏ ở Mục H.) |
| `backend/.../service/warranty/impl/WarrantyTicketServiceImpl.java` | `getCoveredItems` bỏ dòng đã huỷ (phiếu tính dòng được bảo hành khi đọc, không lưu). |
| `frontend/src/services/mock/mockProduction.ts` | `settleDeliveredOrder`: mock dùng cùng luật sau mỗi kết quả giao (mock không có khái niệm dòng huỷ). |
| `docs/api-catalog.md` | Dòng `POST /deliveries/{id}/success` và `/fail`. |

**Test** (`./mvnw test`: 140 test, 0 lỗi):
- `DeliveryResultTest` (mới, 5 case):
  - đơn 2 dòng, 1 dòng huỷ, giao hết dòng còn lại → Success + tạo phiếu bảo hành;
  - (a) A fail khi B đang đi → giữ On Delivering (không đổi trạng thái); B success → Fail Delivery, không tạo phiếu;
  - (b) A fail, B success (→ Fail Delivery), gửi lại cặp của A (giả lập UC-CS-08: chuyến mới, đơn về On Delivering), chuyến gửi lại success → Success Delivery + phiếu;
  - (thay ở Mục H) đơn Fail Delivery gọi ghi kết quả → 409;
  - chuyến cuối cùng fail → Fail Delivery với lý do của chuyến.
- `WarrantyTicketCoveredItemsTest` (mới): phiếu của đơn 2 dòng chỉ có dòng không huỷ.
- `CreateShipmentTest` (12 case) vẫn qua.

FE: typecheck, lint sạch; `npm test` 71/71; `npm run build` thành công.

## Mục G – Giờ VN cho quyết định thanh toán / export; quyền 2 API đọc giao hàng – XONG

Commit `e178ecf`.

| File | Thay đổi |
|---|---|
| `backend/.../service/finance/impl/PaymentRequestServiceImpl.java` | `confirm` / `reject`: `decidedAt = DateTimeUtils.now()` (trước: `LocalDateTime.now()` giờ JVM). Export: "Exported at" theo `DateTimeUtils.now()`. |
| `backend/.../controller/finance/PaymentRequestController.java` | Tên file export theo `DateTimeUtils.now()`. |
| `backend/.../controller/delivery/DeliveryController.java` | `GET /deliveries` và `GET /deliveries/{id}`: `@PreAuthorize("hasRole('CS')")` (trước: chỉ cần đăng nhập, mọi role thấy mọi chuyến). |

Kiểm tra FE trước khi cấp quyền: không màn nào gọi 2 API này (`deliveryApi` chỉ có create / recordSuccess / recordFail; lượt giao đọc qua chi tiết đơn `GET /rx-orders/{id}`). Bảng `permission` không có quyền xem giao hàng. Vì vậy cấp CS như các API ghi; Dealer / Sales nhận 403, nên không cần lọc phạm vi dữ liệu.

Không sửa (người dùng chốt bỏ qua mục thấp): `@PastOrPresent receivedDate` dùng múi giờ JVM; vòng lặp nhiều đơn trong `recordSuccess` / `recordFailure`; response Confirm không báo đơn quá hạn đã trả hết.

A1 (thông báo Kế toán ở UC-SL-10) và A2 (ghi chú đối soát ở UC-AC-10): không sửa code, sẽ sửa Report 3.

Test: như Mục F (cùng lượt chạy, 140 test BE; FE 71/71).

## Mục H – Giữ vòng đời đơn theo Table 2.7 (không có Fail → Success) – XONG

Commit `6b0c1d6`. Người dùng chốt: bỏ bước chuyển FAIL_DELIVERY → SUCCESS_DELIVERY đã thêm ở Mục F; ghi kết quả giao (UC-CS-03) chỉ khi đơn On Delivering, đúng Precondition Report 3. Luật `settleOrderStatus` của Mục F bảo đảm đơn không Fail Delivery khi còn chuyến đang giao, nên không cần nhánh riêng.

| File | Thay đổi |
|---|---|
| `backend/.../service/order/impl/OrderStateMachineServiceImpl.java` | FAIL_DELIVERY chỉ còn → ON_DELIVERING, CANCELLED (như trước Mục F). |
| `backend/.../service/delivery/impl/DeliveryServiceImpl.java` | `lockDeliveringOrders`: đơn phải ON_DELIVERING, khác → 409 `ORDER_STATE_CHANGED`; bỏ hằng `RESULT_ORDER_STATUSES`. |
| `frontend/src/services/mock/mockProduction.ts` | Ghi kết quả khi đơn không On delivering → 409 như BE. |
| `docs/api-catalog.md` | Dòng `POST /deliveries/{id}/success`. |

**Test** (`./mvnw test`: 140 test, 0 lỗi): `DeliveryResultTest` bỏ case "đơn Fail Delivery còn chuyến chưa có kết quả vẫn ghi được", thay bằng `resultOnAFailDeliveryOrderIsRejectedWithConflict`: đơn Fail Delivery gọi `recordSuccess` / `recordFailure` → 409, không đổi trạng thái, chuyến vẫn ON_DELIVERING. FE: typecheck, lint sạch; `npm test` 71/71; build thành công.

## Khác docs/business

| Chỗ | docs/business | Theo (Report 3 v1.7 / spec) |
|---|---|---|
| `04-accountant.md:517` | Đại lý về trong hạn mức mà còn đơn bị giữ thì **báo**. | **Tự gỡ** theo GBR-AC-16 (đã sửa doc). |
| `04-accountant.md:538` (UC-AC-10 Step 8.1) | "Dealer back within the credit limit": hiện MSG-AC-29, đơn giữ vẫn chờ quyết định ở Credit Requests. | "Held orders released": tự gỡ, hiện MSG-AC-42 cùng MSG-AC-27 (theo spec trích Report 3; đã sửa doc). |
| `04-accountant.md` UC-AC-03 | Không có bước re-check đơn hold sau khi tăng hạn mức; hậu điều kiện ghi "orders on hold are not changed". | Report 3 UC-AC-03 Step 7.1: tự gỡ, MSG-AC-42 cùng MSG-AC-03. **Đã sửa doc:** thêm ý trong khối ⚠, Step 7.1 và hậu điều kiện. |

## Ghi chú

### Đối chiếu Mục A với Report 3 v1.7 (26/11)

| Nguồn (dòng trong `Report3_v1.7.txt`) | Yêu cầu | Code | Kết quả |
|---|---|---|---|
| GBR-AC-16 (10037) | Sau khi confirm payment hoặc **tăng** hạn mức; đơn hold credit theo submission cũ nhất; credit used không tính đơn đang hold + đơn này **<** hạn mức thì gỡ; credit request CLOSED, decider "System", lý do "Auto-released: back within the credit limit"; dừng ở đơn đầu tiên không vừa; vào hàng CS khi không còn cờ khác (GBR-CM-20). | `CreditCalculationServiceImpl.releaseHeldOrders` | Khớp. |
| GBR-AC-08 (9997) | Request có đơn bị gỡ tự động thì thành Closed; duyệt release thì bỏ cờ, đơn giữ Pending. | `closeReleaseRequest`; `CreditRequestServiceImpl.approve` (đơn không còn hold thì `StaleRequestCloser` đóng request và trả `CREDIT_REQUEST_STATE_CHANGED`, MSG-AC-24) | Khớp. |
| UC-AC-10 Step 8.1 (5903-5906) | Gỡ đơn vừa hạn mức, hiện MSG-AC-42 cùng MSG-AC-27. | `confirm` trả `releasedOrderCodes`; `ReconcilePaymentDialogs` | Khớp. |
| UC-AC-03 bước lưu (5532) + Step 7.1 (5545-5547) | Tăng hạn mức thì re-check đơn hold; hiện MSG-AC-42 cùng MSG-AC-03. | Trước: có gỡ nhưng **không trả mã đơn** nên FE không hiện MSG-AC-42. | **Lệch, đã sửa:** `DealerResponse.releasedOrderCodes` (`DealerServiceImpl.updateCreditTerms`; `DealerMapper` ignore field này); FE `DealerActionDialogs` ghép MSG-AC-42 vào toast MSG-AC-03; mapper `toDealerDetail`; mock `updateCreditTerms` gỡ khi tăng hạn mức. Test `UpdateCreditTermsReleaseTest` (2 case). |
| UC-AC-07 bước lưu (5732), Postcondition (5772) | Duyệt raise: cập nhật hạn mức, re-check đơn hold. Thông báo chỉ là MSG-AC-20 (không nêu MSG-AC-42). | `CreditRequestServiceImpl.approve` gọi `releaseHeldOrders` | Khớp (không cần trả mã đơn). |
| UC-AC-07 Step 5.2 (5765) | Đơn đã được gỡ tự động thì request Closed, MSG-AC-24. | Như GBR-AC-08 ở trên. | Khớp. |

JOB-05 (bảng job, dòng 3360) ghi "releases held orders that fit (GBR-AC-16)" sau nhiều sự kiện hơn (submission, delivery, return, cancel…). Theo chỉ đạo của người dùng: làm theo GBR-AC-16, chỉ sau confirm payment và tăng hạn mức; không tạo job.
