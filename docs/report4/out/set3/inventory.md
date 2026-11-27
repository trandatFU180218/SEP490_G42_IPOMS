# Set 3 – Delivery & FIFO Payment Reconciliation: Method inventory

Nguồn: code nhánh `thanglm`, commit `6b0c1d6` (sau Mục A–H của `fix_log.md`), đọc ngày 26/11/2026. Class diagram 3.1 bỏ 3 Impl ngày 26/11/2026. **Cập nhật 27/11/2026** (commit `12b01b5`, `0a9593d`: export UC-AC-11, đóng warranty request khi giao remake UC-CS-03 Step 10.2): số dòng PRSI / DSI / WTSI đã ánh xạ lại theo code mới; thêm WarrantyRequestRepository, WarrantyRequest, 2 method mới trên class 3.1.
Đường dẫn tính từ `backend/src/main/java/vn/ipoms/`. Cột `file:line` trỏ tới dòng khai báo method; với lời gọi thì ghi dòng gọi trong cột "Gọi tới".
`rx_order.delivered_date` (DATETIME, field `RxOrder.deliveredDate`) là `delivered_at` trong brief.

Viết tắt file:
- `DC` = `controller/delivery/DeliveryController.java`
- `PRC` = `controller/finance/PaymentRequestController.java`
- `DS` / `DSI` = `service/delivery/DeliveryService.java` / `service/delivery/impl/DeliveryServiceImpl.java`
- `PRS` / `PRSI` = `service/finance/PaymentRequestService.java` / `service/finance/impl/PaymentRequestServiceImpl.java`
- `PAS` / `PASI` = `service/finance/PrepaymentAllocationService.java` / `service/finance/impl/PrepaymentAllocationServiceImpl.java`
- `CCS` / `CCSI` = `service/finance/CreditCalculationService.java` / `service/finance/impl/CreditCalculationServiceImpl.java`
- `OSM` / `OSMI` = `service/order/OrderStateMachineService.java` / `service/order/impl/OrderStateMachineServiceImpl.java`
- `CGS` / `CGSI` = `service/common/CodeGeneratorService.java` / `service/common/impl/CodeGeneratorServiceImpl.java`
- `WTS` / `WTSI` = `service/warranty/WarrantyTicketService.java` / `service/warranty/impl/WarrantyTicketServiceImpl.java`
- `FSS` = `infrastructure/storage/FileStorageService.java` (class `@Service`, không có interface)
- `EXE` = `infrastructure/excel/ExcelExporter.java` (class `@Component`, không có interface)
- `PCA` = `audit/PaymentCancellationAudit.java` (class, không có interface)
- Repository: `repository/<module>/<Tên>.java` (ghi tên class).

## 1. Tổng quan class

| Layer | Class | Số | Ghi chú |
|---|---|---|---|
| Boundary | `IPOMS` | 1 | |
| RestController | `DeliveryController`, `PaymentRequestController` | 2 | |
| Service (interface) | `DeliveryService`, `PaymentRequestService`, `PrepaymentAllocationService`, `CreditCalculationService`, `OrderStateMachineService`, `CodeGeneratorService`, `WarrantyTicketService` | 7 | |
| Service Impl (**không vẽ**) | `DeliveryServiceImpl`, `PaymentRequestServiceImpl`, `CreditCalculationServiceImpl` | 0 | Đã bỏ khỏi class diagram 3.1 (26/11). Method private của 3 Impl (mục 2.3) không có trên diagram, sequence không self-call chúng: vẽ thẳng lời gọi repository / service mà chúng dùng, quy tắc ghi bằng note. |
| Component (không có interface) | `FileStorageService`, `ExcelExporter`, `PaymentCancellationAudit` | 3 | stereotype `<<Component>>` |
| Repository – chính | `DeliveryRepository`, `DeliveryItemRepository`, `OrderItemRepository`, `RxOrderRepository`, `JobLensRepository`, `AttachmentRepository`, `WarrantyTicketRepository`, `PaymentRequestRepository`, `PaymentAllocationRepository`, `DealerRepository`, `CreditRequestRepository`, `OrderStatusHistoryRepository` | 12 | vẽ trên class diagram |
| Repository – phụ (tra cứu) | `UserRepository`, `SalesAssignmentRepository`, `SystemParameterRepository`, `EmployeeRepository`, `AuthEventRepository`, `CodeSequenceRepository`, `OrderStatusRepository` | 7 | đã chốt: không vẽ trên class diagram; sequence chỉ vẽ tới service gọi chúng, không vẽ lifeline |
| Entity – chính | `Delivery`, `DeliveryItem`, `RxOrder`, `OrderItem`, `ProductionJob`, `JobLens`, `Attachment`, `WarrantyTicket`, `PaymentRequest`, `PaymentAllocation`, `Dealer`, `CreditRequest`, `OrderStatusHistory` | 13 | |

Tổng trên class diagram 3.1: 1 boundary + 2 controller + 7 interface + 3 component + 12 repository + 13 entity = **38 class**, **66 cạnh** (`docs/report4/tools/compare_drawio_puml.py` so `class_3.1.drawio` với `class_3.1.puml`: 0 lệch).
Method trên class diagram: controller 15, service interface 26, component 6, repository chính 32 = **79 method**. Không vẽ: 16 method private của 3 Impl (mục 2.3) và 6 method của repository phụ; hai nhóm này chỉ liệt kê để truy nguồn.
`service/production/CancelledOrderLine` (class tiện ích static `isCancelled(List<JobLens>)`, mới ở Mục F) không vẽ trên class diagram (brief: bỏ util); trên sequence ghi trong note.

**Class diagram 3.1 tách 2 hình (27/11, để chèn Word, mỗi hình ≤ 2200 px):** `class_3.1a_delivery.drawio` (DeliveryController, DeliveryService và các service / repository / entity nó dùng; 27 class, 40 liên kết) và `class_3.1b_payment.drawio` (PaymentRequestController, PaymentRequestService, PrepaymentAllocationService, CreditCalculationService…; 21 class, 33 liên kết). Thành phần dùng chung vẽ ở cả hai. Sinh từ `class_3.1.puml` bằng `docs/report4/tools/split_class_drawio.py`; hai hình gộp lại đủ 40/40 class, 82 method, 70/70 liên kết của puml. `class_3.1.drawio` (một hình) giữ nguyên. Cập nhật 27/11 chiều: hộp rộng theo chữ khi draw.io xuất (12 px, 7,2 px/ký tự + 20 px); service, repository và entity xếp nhiều hàng (3.1a 10 hàng, 2022 px; 3.1b 9 hàng, 2042 px); entity cách nhau ≥ 140 px; cạnh lưu dạng đường gấp khúc qua các góc vuông đã tính (không dùng bộ định tuyến orthogonal của draw.io).

## 2. Inventory method

### 2.1 Controller

| Layer | Class (file) | Method (chữ ký đúng như code) | UC | Gọi tới | file:line |
|---|---|---|---|---|---|
| Controller | DeliveryController (DC) | `+searchDeliveries(DeliveryStatus status, String deliveryMethod, String waybillNo, String keyword, Pageable pageable) : ApiResponse<Page<DeliveryResponse>>` — `GET /api/v1/deliveries` | CS-08 (danh sách) | `DS.searchDeliveries` (DC:73) | DC:46 |
| Controller | DeliveryController (DC) | `+createShipment(CreateShipmentRequest request) : ApiResponse<DeliveryResponse>` — `POST /api/v1/deliveries`, `hasRole('CS')` | CS-08 | `request.lines()`, `DS.createShipment` (DC:82) | DC:80 |
| Controller | DeliveryController (DC) | `+updateResult(Long id, DeliveryResultRequest request) : ApiResponse<DeliveryResponse>` — `POST /{id}/result` (cũ) | CS-03 (cũ) | `DS.updateDeliveryResult` (DC:98) | DC:94 |
| Controller | DeliveryController (DC) | `+recordSuccess(Long id, DeliverySuccessRequest request, List<MultipartFile> files) : ApiResponse<DeliveryResponse>` — `POST /{id}/success` multipart | CS-03 | `DS.recordSuccess` (DC:117) | DC:109 |
| Controller | DeliveryController (DC) | `+recordFailure(Long id, DeliveryFailRequest request) : ApiResponse<DeliveryResponse>` — `POST /{id}/fail` | CS-03 | `DS.recordFailure` (DC:129) | DC:122 |
| Controller | DeliveryController (DC) | `+getDeliveryDetail(Long id) : ApiResponse<DeliveryResponse>` — `GET /{id}` | CS-03 (xem) | `DS.getDeliveryDetail` (DC:135) | DC:134 |
| Controller | PaymentRequestController (PRC) | `+createPaymentRequest(CreatePaymentRequest request) : ApiResponse<PaymentRequestCreatedResponse>` — `POST /api/v1/payment-requests`, `hasRole('SALES')` | SL-07 | `PRS.createPaymentRequest` (PRC:54) | PRC:52 |
| Controller | PaymentRequestController (PRC) | `+submitEvidence(Long id, List<MultipartFile> files) : ApiResponse<PaymentRequestDetailResponse>` — `POST /{id}/evidence` multipart | SL-10 | `PRS.submitEvidence` (PRC:62) | PRC:59 |
| Controller | PaymentRequestController (PRC) | `+cancelPaymentRequest(Long id, CancelPaymentRequest request) : ApiResponse<PaymentRequestResponse>` — `POST /{id}/cancel` | SL-17 | `PRS.cancelPaymentRequest` (PRC:69) | PRC:67 |
| Controller | PaymentRequestController (PRC) | `+list(PaymentRequestFilter filter, Pageable pageable) : ApiResponse<PaymentRequestPageResponse>` — `GET` | AC-10 (danh sách), AC-11 | `PRS.getRequests` (PRC:75) | PRC:73 |
| Controller | PaymentRequestController (PRC) | `+detail(Long id) : ApiResponse<PaymentRequestResponse>` — `GET /{id}` | AC-10, SL-10 | `PRS.getRequest` (PRC:80) | PRC:79 |
| Controller | PaymentRequestController (PRC) | `+preview(Long id, BigDecimal actualAmount) : ApiResponse<PaymentAllocationPreview>` — `GET /{id}/allocation-preview`, `PAYMENT_RECONCILE` | AC-10 | `PRS.preview` (PRC:87) | PRC:85 |
| Controller | PaymentRequestController (PRC) | `+confirm(Long id, ConfirmPaymentRequest request) : ApiResponse<PaymentRequestResponse>` — `POST /{id}/confirm`, `PAYMENT_RECONCILE` | AC-10 | `PRS.confirm` (PRC:94) | PRC:92 |
| Controller | PaymentRequestController (PRC) | `+reject(Long id, RejectPaymentRequest request) : ApiResponse<PaymentRequestResponse>` — `POST /{id}/reject`, `PAYMENT_RECONCILE` | AC-10 | `PRS.reject` (PRC:101) | PRC:99 |
| Controller | PaymentRequestController (PRC) | `+export(PaymentRequestFilter filter) : ResponseEntity<byte[]>` — `GET /export`, `PAYMENT_EXPORT` | AC-11 | `PRS.export` (PRC:114) | PRC:107 |

### 2.2 Service interface (dòng impl ở cột cuối sau dấu `/`)

| Layer | Class (file) | Method (chữ ký đúng như code) | UC | Gọi tới | file:line |
|---|---|---|---|---|---|
| Service | DeliveryService (DS) | `+createShipment(List<CreateShipmentRequest.Item> lines, String deliveryMethod, String shipperName, String waybillNo, Long csUserId) : Delivery` | CS-08 | OrderItemRepository.findById (DSI:99), RxOrderRepository.findByIdAndDeletedFalseForUpdate (DSI:101), `shipmentLines` (DSI:108), CGS.generateShipmentNo (DSI:110), DeliveryRepository.save (DSI:111), DeliveryItemRepository.save (DSI:121), PAS.onFirstDelivery (DSI:130), OSM.transition (DSI:132) | DS:24 / DSI:89 |
| Service | DeliveryService (DS) | `+updateDeliveryResult(Long deliveryId, boolean success, String failReason, Long confirmedByUserId) : Delivery` | CS-03 (cũ) | `recordFailure` (DSI:197); success=true → 400 | DS:31 / DSI:192 |
| Service | DeliveryService (DS) | `+recordSuccess(Long deliveryId, Instant deliveredAt, List<MultipartFile> files, Long confirmedByUserId) : Delivery` | CS-03 | `invalidProofPhoto` (DSI:206), `lockPendingDelivery` (DSI:210), `lockDeliveringOrders` (DSI:211), `requireConfirmer` (DSI:212), `saveProofPhotos` (DSI:214), DeliveryRepository.saveAndFlush (DSI:218), `settleOrderStatus` (DSI:222), WarrantyTicketRepository.existsByRxOrderId (DSI:225), WTS.createWarrantyTicket (DSI:228) khi kết quả là SUCCESS_DELIVERY | DS:33 / DSI:202 |
| Service | DeliveryService (DS) | `+recordFailure(Long deliveryId, String reason, Long confirmedByUserId) : Delivery` | CS-03 | `lockPendingDelivery` (DSI:245), `lockDeliveringOrders` (DSI:246), `requireConfirmer` (DSI:247), DeliveryRepository.saveAndFlush (DSI:250), `settleOrderStatus` (DSI:253) | DS:39 / DSI:239 |
| Service | DeliveryService (DS) | `+searchDeliveries(Specification<Delivery> spec, Pageable pageable) : Page<Delivery>` | CS-08 | DeliveryRepository.findAll (DSI:369) | DS:47 / DSI:368 |
| Service | DeliveryService (DS) | `+getDeliveryDetail(Long deliveryId) : Delivery` | CS-03 | DeliveryRepository.findWithDetailsById (DSI:375) | DS:52 / DSI:374 |
| Service | PaymentRequestService (PRS) | `+createPaymentRequest(CreatePaymentRequest request) : PaymentRequestCreatedResponse` | SL-07 | `currentUserId` (PRSI:110), DealerRepository.findByIdForUpdate (PRSI:111), `requireAssignedDealer` (PRSI:113), CCS.calculate (PRSI:118), `findFactoryBankAccount` (PRSI:123), CGS.nextCode(CodeType.PR) (PRSI:126), PaymentRequestRepository.save (PRSI:130) | PRS:22 / PRSI:109 |
| Service | PaymentRequestService (PRS) | `+cancelPaymentRequest(Long id, CancelPaymentRequest request) : PaymentRequestResponse` | SL-17 | `currentUserId` (PRSI:345), PaymentRequestRepository.findDealerIdByRequestId (PRSI:346), `requireAssignedDealer` (PRSI:348, 350), DealerRepository.findByIdForUpdate (PRSI:349), PaymentRequestRepository.findByIdForUpdate (PRSI:352), UserRepository.getReferenceById (PRSI:361), PCA.record (PRSI:364), PaymentRequestRepository.saveAndFlush + `toResponse` (PRSI:365) | PRS:24 / PRSI:344 |
| Service | PaymentRequestService (PRS) | `+submitEvidence(Long id, List<MultipartFile> files) : PaymentRequestDetailResponse` (impl đặt tên tham số `paymentRequestId`) | SL-10 | `currentUserId` (PRSI:155), PaymentRequestRepository.findDealerIdByRequestId (PRSI:156), `requireAssignedDealer` (PRSI:158, 160), DealerRepository.findByIdForUpdate (PRSI:159), PaymentRequestRepository.findByIdForUpdate (PRSI:162), `validateEvidenceFile` (PRSI:178), UserRepository.getReferenceById (PRSI:179), `registerEvidenceCleanup` (PRSI:181), FSS.store (PRSI:185), AttachmentRepository.save (PRSI:189), `toSalesDetail` (PRSI:203) | PRS:26 / PRSI:153 |
| Service | PaymentRequestService (PRS) | `+getRequests(PaymentRequestFilter filter, Pageable pageable) : PaymentRequestPageResponse` | AC-10, SL-08 | `visibleRequests` (PRSI:372), PaymentRequestRepository.findAll (PRSI:371, 374) | PRS:28 / PRSI:370 |
| Service | PaymentRequestService (PRS) | `+getRequest(Long id) : PaymentRequestResponse` | AC-09, SL-09 | `find` (PRSI:389), SalesAssignmentRepository.existsBy… (PRSI:392), `storedCancellation` (PRSI:402), `toResponse` (PRSI:404) | PRS:29 / PRSI:388 |
| Service | PaymentRequestService (PRS) | `+preview(Long id, BigDecimal actualAmount) : PaymentAllocationPreview` | AC-10 | `find` (PRSI:409), `checkReconcilable` (PRSI:410), CCS.calculate (PRSI:414), `allocationRows` (PRSI:415) | PRS:30 / PRSI:408 |
| Service | PaymentRequestService (PRS) | `+confirm(Long id, ConfirmPaymentRequest request) : PaymentRequestResponse` (`@Auditable CONFIRM`) | AC-10 | `find` (PRSI:438), DealerRepository.findByIdForUpdate (PRSI:440), `checkReconcilable` (PRSI:441), PaymentRequestRepository.existsByBankRefIgnoreCaseAndStatusAndIdNot (PRSI:442), `allocationRows` (PRSI:446), PaymentAllocationRepository.save (PRSI:448), PaymentRequestRepository.saveAndFlush (PRSI:459), PaymentAllocationRepository.flush (PRSI:460), CCS.releaseHeldOrders (PRSI:462), `toResponse` (PRSI:464) | PRS:31 / PRSI:437 |
| Service | PaymentRequestService (PRS) | `+reject(Long id, RejectPaymentRequest request) : PaymentRequestResponse` (`@Auditable REJECT`) | AC-10 | `find` (PRSI:471), `checkReconcilable` (PRSI:472), PaymentRequestRepository.saveAndFlush (PRSI:477) | PRS:32 / PRSI:470 |
| Service | PaymentRequestService (PRS) | `+findFactoryBankAccount() : Optional<BankAccount>` | SL-07 | SystemParameterRepository.findByParamKey (qua `findBankSetting`, PRSI:329) | PRS:33 / PRSI:316 |
| Service | PaymentRequestService (PRS) | `+export(PaymentRequestFilter filter) : byte[]` | AC-11 | `visibleRequests` + PaymentRequestRepository.findAll (PRSI:483), rỗng → `EXPORT_NO_DATA` (PRSI:485-487), > 10 000 → `EXPORT_LIMIT_EXCEEDED` (PRSI:488-490), EmployeeRepository.findByUserId (PRSI:495), AuthEventRepository.save (PRSI:506), `exportFilterRows` (PRSI:519, 544) → DealerRepository.findById / EmployeeRepository.findById, PaymentAllocationRepository.findByPaymentRequestIdInOrderByIdAsc (PRSI:522), EXE.export (PRSI:536), lỗi → `EXPORT_FILE_CREATION_FAILED` (PRSI:537-540) | PRS:35 / PRSI:482 |
| Service | PrepaymentAllocationService (PAS) | `+onFirstDelivery(Long orderId, LocalDateTime deliveredAt) : void` | CS-08 | RxOrderRepository.findByIdForFinanceUpdate (PASI:29), RxOrderRepository.save (PASI:36), PaymentRequestRepository.findConfirmedForAllocation (PASI:39), PaymentAllocationRepository.sumByPaymentRequestId (PASI:41), PaymentAllocationRepository.save (PASI:45) | PAS:7 / PASI:28 |
| Service | CreditCalculationService (CCS) | `+calculate(Long dealerId, boolean includeBreakdown) : CreditStatusResponse` | SL-07, AC-10 | DealerRepository.findById (CCSI:64), RxOrderRepository.findByDealerIdAndDeliveredDateIsNotNull… (CCSI:68), RxOrderRepository.findByDealerIdAndSubmittedAtIsNotNullAndDeliveredDateIsNull… (CCSI:70), PaymentRequestRepository.findByDealerIdAndStatusOrderByReceivedDateAscIdAsc (CCSI:72), PaymentAllocationRepository.sumConfirmedByOrderIds / sumByPaymentRequestIds (CCSI:206, 214), PaymentRequestRepository.sumRequestedAmount (CCSI:88) | CCS:12 / CCSI:63 |
| Service | CreditCalculationService (CCS) | `+calculateSummaries(Collection<Long> dealerIds) : Map<Long, CreditStatusResponse>` | (AC-01 danh sách, ngoài set; public nên có trên class diagram) | – | CCS:18 / CCSI:93 |
| Service | CreditCalculationService (CCS) | `+releaseHeldOrders(Long dealerId) : List<RxOrder>` | AC-10 (GBR-AC-16) | DealerRepository.findByIdForUpdate (CCSI:143), RxOrderRepository.findByDealerIdAndHoldCreditTrue… (CCSI:146), `calculate` (CCSI:152), `isOpenStatus` (CCSI:155), RxOrderRepository.save (CCSI:163), `closeReleaseRequest` (CCSI:164) | CCS:27 / CCSI:141 |
| Service | OrderStateMachineService (OSM) | `+transition(Long orderId, OrderStatusCode targetStatus, String reason, Long actorUserId) : OrderStatusHistory` | CS-08, CS-03 | RxOrderRepository.findByIdAndDeletedFalse (OSMI:100), OrderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtAsc (OSMI:106, cùng trạng thái), `canTransition` (OSMI:111), OrderStatusRepository.findByCode (OSMI:115), RxOrderRepository.save (OSMI:120), UserRepository.findById (OSMI:124), OrderStatusHistoryRepository.save (OSMI:135) | OSM:20 / OSMI:99 |
| Service | OrderStateMachineService (OSM) | `+canTransition(OrderStatusCode currentStatus, OrderStatusCode targetStatus) : boolean` | CS-08, CS-03 | – | OSM:25 / OSMI:139 |
| Service | CodeGeneratorService (CGS) | `+nextCode(CodeType type) : String` | SL-07 (PR-) | `nextPeriodSeq` → CodeSequenceRepository.findForUpdate (CGSI:35) | CGS:18 / CGSI:48 |
| Service | CodeGeneratorService (CGS) | `+generateShipmentNo() : String` | CS-08 (SH-) | `nextCode(CodeType.SH)` (CGSI:55) | CGS:23 / CGSI:54 |
| Service | CodeGeneratorService (CGS) | `+generateWarrantyTicketCode() : String` | CS-03 (WT-) | `nextCode` (CGSI:67) | CGS:33 / CGSI:67 |
| Service | WarrantyTicketService (WTS) | `+createWarrantyTicket(Long rxOrderId, WarrantyTicketSource source, Long createdByUserId) : WarrantyTicket` | CS-03 | `lockOrderWithoutTicket` (WTSI:76) → RxOrderRepository.findByIdAndDeletedFalseForUpdate (WTSI:138), WarrantyTicketRepository.existsByRxOrderId (WTSI:141); `saveTicket` (WTSI:77) → CGS.generateWarrantyTicketCode (WTSI:150), WarrantyTicketRepository.save (WTSI:149) | WTS:20 / WTSI:70 |
| Service | WarrantyTicketService (WTS) | `+closeRequestsForDeliveredRemake(Long rxOrderId) : List<WarrantyRequest>` | CS-03 (Step 10.2) | RxOrderRepository.findByIdAndDeletedFalse (WTSI:83), đơn gốc: WarrantyRequestRepository.findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc (WTSI:88) lọc IN_PRODUCTION; đơn "-BH": `RxOrder.warrantyRequest`; gán CLOSED, closed_at, close_reason (WTSI:91-102) | WTS:27 / WTSI:82 |

`WarrantyTicketServiceImpl.getCoveredItems` (private, WTSI:282): bỏ dòng đã huỷ (`CancelledOrderLine.isCancelled`, JobLensRepository.findByProductionJobOrderItemId, WTSI:293-294). Dùng khi xem phiếu, không nằm trong sequence Set 3.

Ghi chú: `OrderStateMachineService.getValidTransitions` (OSM:30), `CodeGeneratorService` các method khác (`nextPeriodSeq`, `generateCoatingBatchCode`…), `WarrantyTicketService` các method khác không dùng trong Set 3, không đưa lên class diagram set này (chỉ liệt kê method mà set dùng).

### 2.3 Method private của Impl (KHÔNG có trên class diagram 3.1; chỉ để truy nguồn)

| Layer | Class (file) | Method (chữ ký đúng như code) | UC | Gọi tới | file:line |
|---|---|---|---|---|---|
| Service Impl | DeliveryServiceImpl (DSI) | `-shipmentLines(Long orderId, OrderStatusCode orderStatus, List<CreateShipmentRequest.Item> lines) : List<ShipmentLine>` | CS-08 | OrderItemRepository.findById (DSI:170), `requireDeliverable` (DSI:175), DeliveryItemRepository.sumPairQtyByOrderItemIdAndDeliveryStatusIn (DSI:177) | DSI:162 |
| Service Impl | DeliveryServiceImpl (DSI) | `-requireDeliverable(OrderItem item, OrderStatusCode orderStatus) : void` | CS-08 (DR-13) | JobLensRepository.findByProductionJobOrderItemId (DSI:147) | DSI:146 |
| Service Impl | DeliveryServiceImpl (DSI) | `-lockPendingDelivery(Long deliveryId) : Delivery` | CS-03 | DeliveryRepository.findByIdForUpdate (DSI:289) | DSI:288 |
| Service Impl | DeliveryServiceImpl (DSI) | `-lockDeliveringOrders(Long deliveryId) : List<RxOrder>` | CS-03 | DeliveryItemRepository.findOrderIdsByDeliveryId (DSI:298), RxOrderRepository.findByIdAndDeletedFalseForUpdate (DSI:305) | DSI:297 |
| Service Impl | DeliveryServiceImpl (DSI) | `-requireConfirmer(Long confirmedByUserId) : User` | CS-03 | UserRepository.findById (DSI:321) | DSI:317 |
| Service Impl | DeliveryServiceImpl (DSI) | `-invalidProofPhoto(MultipartFile file) : boolean` | CS-03 | – | DSI:325 |
| Service Impl | DeliveryServiceImpl (DSI) | `-saveProofPhotos(Delivery delivery, User confirmedBy, List<MultipartFile> files) : void` | CS-03 | FSS.store (DSI:348), AttachmentRepository.save (DSI:355), FSS.delete khi rollback (DSI:338) | DSI:330 |
| Service Impl | DeliveryServiceImpl (DSI) | `-settleOrderStatus(Long orderId, String deliveredReason, String notDeliveredReason, Long actorUserId) : OrderStatusCode` (mới, Mục F) | CS-03 (DR-13) | `undeliveredLineIds` (DSI:267), DeliveryItemRepository.countDeliveriesByOrderIdAndStatus (DSI:270), OSM.transition (DSI:277) | DSI:263 |
| Service Impl | DeliveryServiceImpl (DSI) | `-undeliveredLineIds(Long orderId) : List<Long>` (mới, Mục F) | CS-03 (DR-13) | DeliveryItemRepository.findItemIdsWithUndeliveredPairs (DSI:283), JobLensRepository.findByProductionJobOrderItemId + `CancelledOrderLine.isCancelled` (DSI:284) | DSI:282 |
| Service Impl | PaymentRequestServiceImpl (PRSI) | `-allocationRows(Long dealerId, BigDecimal amount) : List<PaymentAllocationPreview.Row>` | AC-10 (FIFO) | `orderDebts` (PRSI:565) | PRSI:563 |
| Service Impl | PaymentRequestServiceImpl (PRSI) | `-orderDebts(Long dealerId) : List<OrderDebt>` | AC-10 (FIFO) | `intParameter("DEFAULT_PAYMENT_TERM_DAYS")` (PRSI:584), RxOrderRepository.findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc (PRSI:586), PaymentAllocationRepository.sumByOrderId (PRSI:587) | PRSI:582 |
| Service Impl | PaymentRequestServiceImpl (PRSI) | `-checkReconcilable(PaymentRequest payment, Integer version) : void` | AC-10 | `currentUserId` (PRSI:712) | PRSI:707 |
| Service Impl | PaymentRequestServiceImpl (PRSI) | `-requireAssignedDealer(Long dealerId, Long salesUserId) : void` | SL-07, SL-10, SL-17 | SalesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull (PRSI:336) | PRSI:334 |
| Service Impl | PaymentRequestServiceImpl (PRSI) | `-validateEvidenceFile(MultipartFile file) : String` | SL-10 | – | PRSI:206 |
| Service Impl | CreditCalculationServiceImpl (CCSI) | `-isOpenStatus(RxOrder order) : boolean` | AC-10 (GBR-AC-16) | – | CCSI:171 |
| Service Impl | CreditCalculationServiceImpl (CCSI) | `-closeReleaseRequest(RxOrder order) : void` | AC-10 (GBR-AC-16) | CreditRequestRepository.findFirstByRxOrderIdAndStatus (CCSI:181), CreditRequestRepository.save (CCSI:188) | CCSI:180 |

Private khác của `PaymentRequestServiceImpl` không đưa lên diagram (chỉ dựng response / tra cứu): `toSalesDetail` (256), `findBankSetting` (325), `registerEvidenceCleanup` (235), `toResponse` ×3 (550, 563, 568), `storedCancellation` (555), `evidence` (611), `visibleRequests` (638), `isDealerAccount` (652), `find` (656), `snapshot` (672), `currentUserId` (677), `intParameter` (681), `copyWithoutStatus` (688), `decimalParameter` (698). `CreditCalculationServiceImpl`: `creditParameters` (192), `allocatedByOrder` (201), `allocatedByPayment` (210), `summarize` (219). `PrepaymentAllocationServiceImpl.defaultPaymentTerm` (52).

### 2.4 Component (class cụ thể, không có interface)

| Layer | Class (file) | Method (chữ ký đúng như code) | UC | Gọi tới | file:line |
|---|---|---|---|---|---|
| Component | FileStorageService (FSS) | `+store(MultipartFile file, String subDir) : String` | CS-03 (POD), SL-10 (chứng từ) | file system | FSS:34 |
| Component | FileStorageService (FSS) | `+delete(String relativePath) : void` | CS-03, SL-10 (rollback) | file system | FSS:68 |
| Component | FileStorageService (FSS) | `+load(String relativePath) : Resource` | xem file (ngoài sequence) | file system | FSS:55 |
| Component | ExcelExporter (EXE) | `+export(List<WorkbookSheet> sheets) : byte[]` | AC-11 | Apache POI | EXE:32 |
| Component | PaymentCancellationAudit (PCA) | `+record(String reason) : void` | SL-17 | Envers revision | PCA:20 |
| Component | PaymentCancellationAudit (PCA) | `+find(Long paymentRequestId) : Optional<Cancellation>` | SL-09 (dòng cũ chưa có cột) | Envers | PCA:26 |

`ExcelExporter.export(String sheetName, List<String> headers, List<List<Object>> rows)` (EXE:27) là overload không dùng trong Set 3.

### 2.5 Repository (chỉ method tự khai báo mà Set 3 dùng)

| Layer | Class (file) | Method (chữ ký đúng như code) | UC | Gọi từ | file:line |
|---|---|---|---|---|---|
| Repository | DeliveryRepository | `+findByIdForUpdate(Long id) : Optional<Delivery>` (PESSIMISTIC_WRITE) | CS-03 | DSI:289 | delivery/DeliveryRepository:22 |
| Repository | DeliveryRepository | `+findWithDetailsById(Long id) : Optional<Delivery>` | CS-03 (xem) | DSI:375 | delivery/DeliveryRepository:28 |
| Repository | DeliveryRepository | `+findAll(Specification<Delivery> spec, Pageable pageable) : Page<Delivery>` (khai báo lại, `@EntityGraph`) | CS-08 | DSI:369 | delivery/DeliveryRepository:35 |
| Repository | DeliveryItemRepository | `+sumPairQtyByOrderItemIdAndDeliveryStatusIn(Long orderItemId, Collection<DeliveryStatus> statuses) : long` | CS-08 | DSI:177 | delivery/DeliveryItemRepository:59 |
| Repository | DeliveryItemRepository | `+findItemIdsWithUndeliveredPairs(Long orderId, DeliveryStatus successfulStatus) : List<Long>` (thay `countItemsWithUndeliveredPairs`, Mục F) | CS-03 | DSI:283 | delivery/DeliveryItemRepository:37 |
| Repository | DeliveryItemRepository | `+countDeliveriesByOrderIdAndStatus(Long orderId, DeliveryStatus status) : long` (mới, Mục F) | CS-03 | DSI:270 | delivery/DeliveryItemRepository:48 |
| Repository | DeliveryItemRepository | `+findOrderIdsByDeliveryId(Long deliveryId) : List<Long>` | CS-03 | DSI:298 | delivery/DeliveryItemRepository:69 |
| Repository | OrderItemRepository | (không có method tự khai báo dùng trong set; `findById` kế thừa) | CS-08 | DSI:99, 170 | order/OrderItemRepository:10 |
| Repository | RxOrderRepository | `+findByIdAndDeletedFalseForUpdate(Long id) : Optional<RxOrder>` | CS-08, CS-03 | DSI:101, 305; WTSI:138 | order/RxOrderRepository:71 |
| Repository | RxOrderRepository | `+findByIdAndDeletedFalse(Long id) : Optional<RxOrder>` | CS-08, CS-03 | OSMI:100 | order/RxOrderRepository:66 |
| Repository | RxOrderRepository | `+findByIdForFinanceUpdate(Long id) : Optional<RxOrder>` | CS-08 | PASI:29 | order/RxOrderRepository:54 |
| Repository | RxOrderRepository | `+findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc(Long dealerId) : List<RxOrder>` | AC-10 (FIFO), SL-07 | PRSI:586; CCSI:68 | order/RxOrderRepository:134 |
| Repository | RxOrderRepository | `+findByDealerIdAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(Long dealerId) : List<RxOrder>` | SL-07, AC-10 | CCSI:70 | order/RxOrderRepository:141 |
| Repository | RxOrderRepository | `+findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc(Long dealerId) : List<RxOrder>` | AC-10 (GBR-AC-16) | CCSI:146 | order/RxOrderRepository:153 |
| Repository | JobLensRepository | `+findByProductionJobOrderItemId(Long orderItemId) : List<JobLens>` | CS-08 (DR-13), CS-03 | DSI:147, 284; WTSI:294 | production/JobLensRepository:23 |
| Repository | AttachmentRepository | `+findByPaymentRequestId(Long paymentRequestId) : List<Attachment>` | SL-10, AC-10 (xem chứng từ) | PRSI:278, 661 | common/AttachmentRepository:24 |
| Repository | WarrantyTicketRepository | `+existsByRxOrderId(Long rxOrderId) : boolean` | CS-03 | DSI:227; WTSI:141 | warranty/WarrantyTicketRepository:23 |
| Repository | WarrantyRequestRepository | `+findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(Long orderId) : List<WarrantyRequest>` | CS-03 (Step 10.2) | WTSI:88 | warranty/WarrantyRequestRepository:53 |
| Repository | PaymentRequestRepository | `+findById(Long id) : Optional<PaymentRequest>` (khai báo lại, `@EntityGraph`) | AC-10 | PRSI:704 (`find`) | finance/PaymentRequestRepository:30 |
| Repository | PaymentRequestRepository | `+findAll(Specification<PaymentRequest> spec, Pageable pageable) : Page<PaymentRequest>` (khai báo lại, `@Override` + `@EntityGraph`) | AC-10, AC-11 | PRSI:371, 483 | finance/PaymentRequestRepository:26 |
| Repository | PaymentRequestRepository | `+findByIdForUpdate(Long id) : Optional<PaymentRequest>` | SL-10, SL-17 | PRSI:162, 352 | finance/PaymentRequestRepository:35 |
| Repository | PaymentRequestRepository | `+findDealerIdByRequestId(Long id) : Optional<Long>` | SL-10, SL-17 | PRSI:156, 346 | finance/PaymentRequestRepository:38 |
| Repository | PaymentRequestRepository | `+existsByBankRefIgnoreCaseAndStatusAndIdNot(String bankRef, PaymentRequestStatus status, Long id) : boolean` | AC-10 | PRSI:442 | finance/PaymentRequestRepository:40 |
| Repository | PaymentRequestRepository | `+findByDealerIdAndStatusOrderByReceivedDateAscIdAsc(Long dealerId, PaymentRequestStatus status) : List<PaymentRequest>` | SL-07, AC-10 | CCSI:72 | finance/PaymentRequestRepository:44 |
| Repository | PaymentRequestRepository | `+findConfirmedForAllocation(Long dealerId) : List<PaymentRequest>` (PESSIMISTIC_WRITE) | CS-08 (trả trước) | PASI:39 | finance/PaymentRequestRepository:57 |
| Repository | PaymentRequestRepository | `+sumRequestedAmount(Long dealerId, Collection<PaymentRequestStatus> statuses) : BigDecimal` | SL-07, AC-10 | CCSI:88 | finance/PaymentRequestRepository:63 |
| Repository | PaymentAllocationRepository | `+sumByOrderId(Long orderId) : BigDecimal` | AC-10 (FIFO) | PRSI:587 | finance/PaymentAllocationRepository:20 |
| Repository | PaymentAllocationRepository | `+sumByPaymentRequestId(Long paymentRequestId) : BigDecimal` | CS-08 (trả trước) | PASI:41 | finance/PaymentAllocationRepository:33 |
| Repository | PaymentAllocationRepository | `+findByPaymentRequestIdOrderByIdAsc(Long paymentRequestId) : List<PaymentAllocation>` | AC-10 (response) | PRSI:620 | finance/PaymentAllocationRepository:23 |
| Repository | PaymentAllocationRepository | `+findByPaymentRequestIdInOrderByIdAsc(Collection<Long> paymentRequestIds) : List<PaymentAllocation>` (có `@EntityGraph` rxOrder, paymentRequest) | AC-11 (sheet Allocations) | PRSI:522 | finance/PaymentAllocationRepository:26 |
| Repository | PaymentAllocationRepository | `+sumConfirmedByOrderIds(Collection<Long> orderIds) : List<OrderAllocationTotal>` | SL-07, AC-10 | CCSI:206 | finance/PaymentAllocationRepository:42 |
| Repository | PaymentAllocationRepository | `+sumByPaymentRequestIds(Collection<Long> paymentRequestIds) : List<PaymentAllocationTotal>` | SL-07, AC-10 | CCSI:214 | finance/PaymentAllocationRepository:51 |
| Repository | DealerRepository | `+findByIdForUpdate(Long id) : Optional<Dealer>` | SL-07, SL-10, SL-17, AC-10 | PRSI:111, 159, 349, 440; CCSI:143 | dealer/DealerRepository:38 |
| Repository | CreditRequestRepository | `+findFirstByRxOrderIdAndStatus(Long rxOrderId, ApprovalStatus status) : Optional<CreditRequest>` | AC-10 (GBR-AC-16) | CCSI:181 | approval/CreditRequestRepository:27 |
| Repository | OrderStatusHistoryRepository | `+findByRxOrderIdOrderByChangedAtAsc(Long rxOrderId) : List<OrderStatusHistory>` | CS-08 (transition cùng trạng thái) | OSMI:106 | order/OrderStatusHistoryRepository:14 |
| Repository (phụ) | UserRepository | `+findById(Long id) : Optional<User>` (khai báo lại) | CS-03, CS-08 | DSI:321; OSMI:124 | account/UserRepository:27 |
| Repository (phụ) | SalesAssignmentRepository | `+existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(Long dealerId, Long userId) : boolean` | SL-07, SL-10, SL-17 | PRSI:336, 392 | dealer/SalesAssignmentRepository:16 |
| Repository (phụ) | SystemParameterRepository | `+findByParamKey(String paramKey) : Optional<SystemParameter>` | SL-07, AC-10, CS-08 | PRSI:329, 729; PASI:53; CCSI:330 | common/SystemParameterRepository:12 |
| Repository (phụ) | EmployeeRepository | `+findByUserId(Long userId) : Optional<Employee>` | AC-11, SL-10 | PRSI:265, 498 | account/EmployeeRepository:28 |
| Repository (phụ) | CodeSequenceRepository | `+findForUpdate(CodeSequenceId id) : Optional<CodeSequence>` | SL-07, CS-08, CS-03 | CGSI:35 | common/CodeSequenceRepository:23 |
| Repository (phụ) | OrderStatusRepository | `+findByCode(String code) : Optional<OrderStatus>` | CS-08, CS-03 | OSMI:115 | order/OrderStatusRepository:14 |
| Repository (phụ) | AuthEventRepository | (không có method tự khai báo; `save` kế thừa) | AC-11 | PRSI:510 | account/AuthEventRepository:6 |

Đếm repository chính: DeliveryRepository 3, DeliveryItemRepository 4, OrderItemRepository 0, RxOrderRepository 6, JobLensRepository 1, AttachmentRepository 1, WarrantyTicketRepository 1, WarrantyRequestRepository 1, PaymentRequestRepository 8, PaymentAllocationRepository 6, DealerRepository 1, CreditRequestRepository 1, OrderStatusHistoryRepository 1 = 34. Repository phụ: 6.
Method kế thừa từ `JpaRepository` dùng trong sequence (không liệt kê trên class diagram): `save`, `saveAndFlush`, `flush`, `findById` (OrderItem, Dealer), `getReferenceById`.

### 2.6 Entity và quan hệ (cho class diagram)

| Entity | file | Quan hệ (multiplicity theo mapping JPA) | Bằng chứng |
|---|---|---|---|
| Delivery | entity/delivery/Delivery.java | `Delivery "1" *-- "1..*" DeliveryItem` (composition: `cascade = ALL, orphanRemoval`) | Delivery.java:90 |
| DeliveryItem | entity/delivery/DeliveryItem.java | `OrderItem "1" -- "0..*" DeliveryItem` (khoá ghép `@MapsId`, có `pair_qty`) | DeliveryItem.java:34-42 |
| RxOrder | entity/order/RxOrder.java | `RxOrder "1" *-- "0..*" OrderItem`; `Dealer "1" -- "0..*" RxOrder` | RxOrder.java:73, 210 |
| OrderItem | entity/order/OrderItem.java | `OrderItem "1" -- "0..*" ProductionJob` | ProductionJob.java:57 |
| ProductionJob | entity/production/ProductionJob.java | `ProductionJob "1" -- "0..*" JobLens` | JobLens.java:42-44 |
| JobLens | entity/production/JobLens.java | (đọc `lensStatus` cho DR-13) | JobLens.java:42 |
| Attachment | entity/common/Attachment.java | `Delivery "0..1" -- "0..*" Attachment` (ảnh POD); `PaymentRequest "0..1" -- "0..*" Attachment` (chứng từ); đúng 1 chủ sở hữu | Attachment.java:60-74 |
| WarrantyTicket | entity/warranty/WarrantyTicket.java | `RxOrder "1" -- "0..*" WarrantyTicket` (ManyToOne; mỗi đơn chỉ 1 ticket chưa xoá do service kiểm tra, ticket xoá mềm vẫn còn) | WarrantyTicket.java:51-53 |
| WarrantyRequest | entity/warranty/WarrantyRequest.java | `OrderItem "1" -- "0..*" WarrantyRequest` (order_item_id); `WarrantyRequest "0..1" -- "0..*" RxOrder` (rx_order.warranty_request_id, đơn "-BH") | WarrantyRequest.java:60-62; RxOrder.java:127-129 |
| PaymentRequest | entity/finance/PaymentRequest.java | `Dealer "1" -- "0..*" PaymentRequest` | PaymentRequest.java:62-64 |
| PaymentAllocation | entity/finance/PaymentAllocation.java | `PaymentRequest "1" -- "0..*" PaymentAllocation`; `RxOrder "1" -- "0..*" PaymentAllocation` | PaymentAllocation.java:46-52 |
| Dealer | entity/dealer/Dealer.java | (xem các dòng trên) | |
| CreditRequest | entity/approval/CreditRequest.java | `Dealer "1" -- "0..*" CreditRequest`; `RxOrder "0..1" -- "0..*" CreditRequest` (`rx_order_id` nullable) | CreditRequest.java:59-67 |
| OrderStatusHistory | entity/order/OrderStatusHistory.java | `RxOrder "1" -- "0..*" OrderStatusHistory` | OrderStatusHistory.java:41-43 |

Repository → Entity (`<<use>>`): DeliveryRepository→Delivery, DeliveryItemRepository→DeliveryItem, OrderItemRepository→OrderItem, RxOrderRepository→RxOrder, JobLensRepository→JobLens, AttachmentRepository→Attachment, WarrantyTicketRepository→WarrantyTicket, WarrantyRequestRepository→WarrantyRequest, PaymentRequestRepository→PaymentRequest, PaymentAllocationRepository→PaymentAllocation, DealerRepository→Dealer, CreditRequestRepository→CreditRequest, OrderStatusHistoryRepository→OrderStatusHistory. `ProductionJob` không có repository trong set (đến qua `JobLens.productionJob`).

Controller/Service/Repository nối (đường liền):
- DeliveryController — DeliveryService; PaymentRequestController — PaymentRequestService.
- DeliveryService — CodeGeneratorService, OrderStateMachineService, PrepaymentAllocationService, WarrantyTicketService, FileStorageService; — DeliveryRepository, DeliveryItemRepository, OrderItemRepository, RxOrderRepository, JobLensRepository, AttachmentRepository, WarrantyTicketRepository (+ UserRepository).
- PaymentRequestService — CreditCalculationService, CodeGeneratorService, FileStorageService, ExcelExporter, PaymentCancellationAudit; — PaymentRequestRepository, PaymentAllocationRepository, RxOrderRepository, DealerRepository, AttachmentRepository (+ User, Employee, SalesAssignment, SystemParameter, AuthEvent).
- PrepaymentAllocationService — RxOrderRepository, PaymentRequestRepository, PaymentAllocationRepository (+ SystemParameter).
- CreditCalculationService — DealerRepository, RxOrderRepository, PaymentRequestRepository, PaymentAllocationRepository, CreditRequestRepository (+ SystemParameter).
- OrderStateMachineService — RxOrderRepository, OrderStatusHistoryRepository (+ OrderStatus, User).
- WarrantyTicketService — WarrantyTicketRepository, WarrantyRequestRepository, RxOrderRepository, CodeGeneratorService.

## 3. Bản đồ message cho sequence (để vẽ ở bước sau)

Mỗi dòng = 1 message gọi method, theo thứ tự; số thứ tự chính thức sẽ đánh khi vẽ.
Tiêu đề 3.2 → 3.7 dưới đây theo số của brief. Số mục trong Report 4 (deviations mục F): 3.2 Record On Delivering, 3.3 Record Delivery Result, 3.4 Reconcile; các mục còn lại (Create Payment Request, Submit Evidence, Export) nối tiếp 3.5… khi làm.
Quy tắc (26/11): lifeline là interface (không Impl); không self-call method private ở mục 2.3 — vẽ thẳng các lời gọi repository / service bên trong nó, quy tắc ghi bằng note. Các mục 3.3 → 3.7 dưới đây còn ghi "self" theo bản cũ, khi vẽ phải đổi theo quy tắc này. `ref` gọi theo tên interaction (deviations mục F).
Quy tắc đã chốt: không vẽ lifeline của 7 repository tra cứu (`User`, `SalesAssignment`, `SystemParameter`, `Employee`, `AuthEvent`, `CodeSequence`, `OrderStatus`); message dừng ở service gọi chúng (ví dụ `codeGeneratorService.generateShipmentNo`, `orderStateMachineService.transition`, self-call `requireAssignedDealer`).

### 3.2 Record On Delivering (CS-08) – ĐÃ VẼ
Bản chốt: `seq_3.2_record_on_delivering.puml` (13 lifeline, 36 message) + 2 hình phụ cùng mục 3.2: `seq_3.2b_allocate_prepayment.puml` ("sd Allocate prepayment (FIFO)", 6 lifeline, 17 message) và `seq_3.2c_change_order_status.puml` ("sd Change order status", 4 lifeline, 13 message, có break [transition not allowed] → AppException(BAD_REQUEST)); cùng nội dung 3 trang của `IPOMS_seq_3.2.drawio`. `file:line` từng message ghi ở cuối mỗi .puml.

### 3.3 Record Delivery Result (CS-03) – ĐÃ VẼ
**27/11 (UC-CS-03 Step 10.2):** hình chính nay 13 lifeline, 65 message. Sau ref "Settle order status after delivery result", `opt` [order is now Success Delivery]: `opt` [đơn gốc] WarrantyTicketRepository.`existsByRxOrderId` (DSI:227); `alt` [đơn gốc chưa có ticket] WTS.`createWarrantyTicket` (DSI:228) / [đơn "-BH" hoặc đơn gốc đã có ticket] WTS.`closeRequestsForDeliveredRemake(rxOrderId)` (DSI:231) → RxOrderRepository.`findByIdAndDeletedFalse` (WTSI:83), `opt` [đơn gốc] WarrantyRequestRepository.`findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc` (WTSI:88); note CLOSED (Table 2.12).
Bản chốt: `seq_3.3_record_delivery_result.puml` (12 lifeline, 57 message, `alt` Success / Fail, break 400 / 409 ở hình chính) + hình phụ cùng mục 3.3: `seq_3.3b_settle_order_status.puml` ("sd Settle order status after delivery result", 5 lifeline, 11 message, ref "Change order status"); cùng nội dung 2 trang của `IPOMS_seq_3.3.drawio` (sinh bằng `docs/report4/tools/puml_seq_to_drawio.py`). Ghi chú cũ bên dưới giữ để truy nguồn (còn "self" theo bản cũ).
- `alt` Success: IPOMS → DC.`recordSuccess(id, request, files)` (DC:109) → DS.`recordSuccess(...)` (DC:117). DSI: self `invalidProofPhoto` (206) [`alt` lỗi → 400 MSG-CM-02/03/04]; self `lockPendingDelivery` (210) → DeliveryRepository.`findByIdForUpdate` (284); self `lockDeliveringOrders` (211) → DeliveryItemRepository.`findOrderIdsByDeliveryId` (293), RxOrderRepository.`findByIdAndDeletedFalseForUpdate` (300) [`alt` đơn không On Delivering → 409, Precondition UC-CS-03]; self `requireConfirmer` (212); self `saveProofPhotos` (214) → `loop` FSS.`store` (343), AttachmentRepository.`save` (350); DeliveryRepository.`saveAndFlush` (218); self `settleOrderStatus` (222) (khối chung bên dưới); `opt` [kết quả SUCCESS_DELIVERY, đơn gốc, chưa có ticket] WarrantyTicketRepository.`existsByRxOrderId` (225), WTS.`createWarrantyTicket(orderId, AUTO, null)` (226) → CGS.`generateWarrantyTicketCode`, WarrantyTicketRepository.`save`.
- `else` Fail: IPOMS → DC.`recordFailure(id, request)` (DC:122) → DS.`recordFailure(...)` (DC:129). DSI: kiểm tra lý do 1..255 (236-237); `lockPendingDelivery` (240); `lockDeliveringOrders` (241); `requireConfirmer` (242); DeliveryRepository.`saveAndFlush` (245); self `settleOrderStatus` (248).
- Khối chung `settleOrderStatus` (DSI:263): self `undeliveredLineIds` (262) → DeliveryItemRepository.`findItemIdsWithUndeliveredPairs` (278), `loop` JobLensRepository.`findByProductionJobOrderItemId` (279) [note: bỏ dòng đã huỷ, UC-LL-08]; `alt` [không còn dòng chưa giao] → SUCCESS_DELIVERY / [DeliveryItemRepository.`countDeliveriesByOrderIdAndStatus(orderId, ON_DELIVERING)` (265) > 0] → ON_DELIVERING / `else` → FAIL_DELIVERY; OSM.`transition(orderId, target, reason, csUserId)` (272) (cùng trạng thái thì không đổi).

### 3.4 Create Payment Request (SL-07) – ĐÃ VẼ, là mục **3.5** trong Report 4
Bản vẽ (27/11, một UC một hình): `seq_3.5_create_payment_request.puml` ("sd 3.5 Create Payment Request (UC-SL-07)", 9 lifeline, 28 message). `requireAssignedDealer` là điều kiện `break` + note (không self-call); `findFactoryBankAccount` là method public của interface nên vẽ self-call; nội dung chuyển khoản dựng trong service (PRSI:127-128), không qua CodeGeneratorService. Mô tả gốc bên dưới (số dòng cũ, còn ghi "self", "alt").
IPOMS → PRC.`createPaymentRequest(request)` (PRC:52) → PRS.`createPaymentRequest(request)` (PRC:54). PRSI: DealerRepository.`findByIdForUpdate` (108); self `requireAssignedDealer` (110); `alt` dealer không ACTIVE → 403; CCS.`calculate(dealerId, false)` (115); `alt` amount > currentDebt và chưa xác nhận → `AMOUNT_ABOVE_DEBT`; self `findFactoryBankAccount` (120); `alt` chưa có tài khoản → `BANK_ACCOUNT_NOT_SET`; CGS.`nextCode(PR)` (123); PaymentRequestRepository.`save` (127); trả `PaymentRequestCreatedResponse`.

### 3.5 Submit Payment Evidence (SL-10) – ĐÃ VẼ, là mục **3.6** trong Report 4
Bản vẽ: `seq_3.6_submit_payment_evidence.puml` ("sd 3.6 Submit Payment Evidence (UC-SL-10)", 9 lifeline, 38 message, đánh số từ 1). Thêm so với mô tả: `break` FSS.`store` lỗi (`FILE_STORAGE_ERROR`, FSS:50, 64) → loop FSS.`delete` các file đã lưu sau rollback (PRSI:181, 238-257) → MSG-SL-60; AttachmentRepository.`findByPaymentRequestId` (PRSI:278, trong `toSalesDetail`) trước khi trả kết quả; cập nhật trạng thái không có lời gọi repository (flush khi commit) nên chỉ là note.
IPOMS → PRC.`submitEvidence(id, files)` (PRC:59) → PRS.`submitEvidence(id, files)` (PRC:62). PRSI: PaymentRequestRepository.`findDealerIdByRequestId` (153); self `requireAssignedDealer` (155); DealerRepository.`findByIdForUpdate` (156); self `requireAssignedDealer` (157); PaymentRequestRepository.`findByIdForUpdate` (159); `alt` status ∉ {WAITING_EVIDENCE, REJECTED} → `PAYMENT_REQUEST_STATE_CHANGED` (MSG-SL-59); `alt` không file / > 5 file → MSG-CM-02 / MSG-SL-58; `loop` self `validateEvidenceFile` (175); `loop` FSS.`store` (182), AttachmentRepository.`save` (186); gán EVIDENCE_SUBMITTED (196-198, lưu khi commit); trả `PaymentRequestDetailResponse` (200).

### 3.6 Reconcile Payment Request with FIFO (AC-10) – ĐÃ VẼ, là mục **3.4** trong Report 4
Bản vẽ: `seq_3.4_reconcile_payment_request.puml` (10 lifeline, 73 message; 1 = preview, 2 = `alt` Confirm / Reject; FIFO vẽ thẳng `findByDealerIdAndDeliveredDate…` + loop `sumByOrderId` + note GBR-AC-09) + hình phụ cùng mục 3.4: `seq_3.4b_release_held_orders.puml` ("sd Release held orders", 5 lifeline, 18 message, `break` khi đơn không vừa hạn mức); cùng nội dung 2 trang ("3.4 Reconcile Payment Request", "3.4b Release held orders") của `IPOMS_seq_3.4.drawio`. Ghi chú cũ bên dưới giữ để truy nguồn.
- Preview: IPOMS → PRC.`preview(id, actualAmount)` (PRC:85) → PRS.`preview` (PRC:87). PRSI: PaymentRequestRepository.`findById` (657); self `checkReconcilable` (407); CCS.`calculate(dealerId, false)` (411); FIFO (thân của `allocationRows` / `orderDebts`, không vẽ self-call): RxOrderRepository.`findByDealerIdAndDeliveredDateIsNotNullOrderByDeliveredDateAscOrderCodeAscIdAsc` (539), `loop` PaymentAllocationRepository.`sumByOrderId` (540) + note FIFO (đơn giao sớm nhất trừ trước, trùng thì mã đơn nhỏ hơn; hạn = ngày giao + term); trả `PaymentAllocationPreview`.
- `alt` Confirm: PRC.`confirm(id, request)` (PRC:92) → PRS.`confirm` (PRC:94). PRSI: `findById` (435); DealerRepository.`findByIdForUpdate` (437); self `checkReconcilable` (438) [`alt` version khác → `STALE_DATA`; status ≠ EVIDENCE_SUBMITTED → MSG-AC-22; người tạo / người nộp → `PAYMENT_SELF_DECISION` MSG-AC-28]; PaymentRequestRepository.`existsByBankRefIgnoreCaseAndStatusAndIdNot` (439) [`alt` trùng → 409 MSG-CM-16]; FIFO như preview (RxOrderRepository.`findByDealerIdAndDeliveredDate…` 539, `loop` PaymentAllocationRepository.`sumByOrderId` 540, note FIFO); `loop` PaymentAllocationRepository.`save` (445); `decidedAt = DateTimeUtils.now()` (453); PaymentRequestRepository.`saveAndFlush` (456); PaymentAllocationRepository.`flush` (457); CCS.`releaseHeldOrders(dealerId)` (459) → DealerRepository.`findByIdForUpdate` (CCSI:143), RxOrderRepository.`findByDealerIdAndHoldCreditTrue…` (146); `alt` [có đơn hold]: `calculate` (152), `loop` đơn hold: `alt` [creditUsed + total < limit] → RxOrderRepository.`save` (163), self `closeReleaseRequest` (164) → CreditRequestRepository.`findFirstByRxOrderIdAndStatus` (181) / `save` (188); `else` break (159-160). Trả `PaymentRequestResponse` có `releasedOrderCodes` (MSG-AC-27 + MSG-AC-42).
- `else` Reject: PRC.`reject(id, request)` (PRC:99) → PRS.`reject` (PRC:101). PRSI: `findById` (468); self `checkReconcilable` (469); `decidedAt = DateTimeUtils.now()` (472); PaymentRequestRepository.`saveAndFlush` (474); trả `PaymentRequestResponse`.

### 3.7 Export Payment Requests (AC-11, tuỳ chọn) – ĐÃ VẼ, là mục **3.7** trong Report 4
Bản vẽ: `seq_3.7_export_payment_requests.puml` ("sd 3.7 Export Payment Requests (UC-AC-11)", 8 lifeline, 26 message). Theo code 27/11: findAll (PRSI:483); `break` rỗng → `EXPORT_NO_DATA` MSG-AC-30 (485-487); `break` > 10 000 → `EXPORT_LIMIT_EXCEEDED` MSG-AC-31 (488-490); tra tên và AuthEvent là note (493-508); PaymentAllocationRepository.`findByPaymentRequestIdInOrderByIdAsc(paymentRequestIds)` (521-526, một query); EXE.`export(sheets)` (536) với `break` lỗi → `EXPORT_FILE_CREATION_FAILED` MSG-AC-32 (537-540). Mô tả gốc bên dưới (trước khi sửa).
IPOMS → PRC.`export(filter)` (PRC:107) → PRS.`export(filter)` (PRC:114). PRSI: PaymentRequestRepository.`findAll(visibleRequests(filter), unpaged)` (480); `alt` > 10 000 dòng → `EXPORT_LIMIT_EXCEEDED`; tên Sales và ghi AuthEvent dùng repository tra cứu (không vẽ lifeline); EXE.`export(sheets)` (508); PRC trả `ResponseEntity<byte[]>` (tên file theo `DateTimeUtils.now()`, PRC:108).

### SL-17 Cancel Payment Request
Chỉ có trên class diagram (`cancelPaymentRequest`, `PaymentCancellationAudit.record`), không vẽ sequence (quyết định đã chốt).
