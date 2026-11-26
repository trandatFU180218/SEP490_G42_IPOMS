# IPOMS – Brief cho Report 4, Part II "Detailed Code Design"

File này dành cho Claude Code. Đọc hết file trước khi làm. Ảnh mẫu nằm trong `docs/report4/samples/`, hãy mở xem bằng Read tool.

Code backend: `backend/src/main/java/vn/ipoms/` (repo là monorepo; brief đặt ở `docs/report4/`).

Ảnh mẫu:
- `samples/class_1.1_order_sample.jpg` – class diagram Set 1 (order)
- `samples/class_2.1_production_sample.png` – class diagram Set 2 (production)
- `samples/class_3.1_qc_sample.png` – class diagram QC/defect
- `samples/seq_1.3_submit_rx_order_sample.jpg` – sequence Submit RX Order
- `samples/seq_cs01_process_pending_order_sample.png` – sequence CS-01 Process Pending Order (mẫu chi tiết, có Database, alt/opt)

## 0. Mục tiêu
Từ **code backend thật** trong repo, tạo:
1. **Method inventory** cho từng design set (bảng markdown): class nào, method nào với chữ ký đúng như trong code, phục vụ UC nào.
2. **Class diagram** cho mỗi set (1 file `.puml`).
3. **Sequence diagram** cho từng luồng trong danh sách ở mục 3 (mỗi luồng 1 file `.puml`).
4. **Báo cáo lệch** (`deviations.md`): những chỗ code khác với nghiệp vụ ở mục 4, hoặc khác với tên trong Report 4.

Thư mục output: `docs/report4/out/set1/`, `set2/`, `set3/`.

## 1. Nguyên tắc bắt buộc
- **Code là nguồn sự thật cho diagram.** Tên class, method, tham số, kiểu trả về phải chép đúng từ code (cả lỗi chính tả nếu có, rồi ghi vào `deviations.md`). Không tự đặt tên method mới.
- **Không bịa.** Nếu một bước nghiệp vụ ở mục 4 không có method tương ứng trong code: KHÔNG vẽ method giả. Ghi vào `deviations.md` mục "Thiếu trong code" và hỏi lại.
- Mỗi message trong sequence phải truy được về một dòng code: ghi trong inventory cột `file:line`.
- Chỉ vẽ class tham gia vào các UC của set. Bỏ DTO, mapper, exception, util khỏi class diagram (chỉ dùng tên DTO trong kiểu trả về của method).
- Không sửa code nghiệp vụ trong lúc làm việc này. Nếu thấy bug, ghi vào `deviations.md`.
- Nhãn trên diagram viết bằng tiếng Anh.

## 2. Quy ước hình vẽ (giống ảnh mẫu Report 4)

### 2.1 Class diagram (xem `samples/class_1.1_order_sample.jpg`)
- Trên cùng là `<<boundary>> IPOMS`, nối xuống các `<<RestController>>`.
- Tầng 2: `<<RestController>> XxxController` liệt kê method public: `+name(params) : ReturnType`.
- Tầng 3: `<<Interface>> XxxService` liệt kê method public. Nếu code có `XxxServiceImpl`, vẽ **interface** như mẫu; chỉ vẽ thêm Impl khi Impl có method private quan trọng cho sequence (ghi `-name(...)`).
- Tầng 4: `<<Interface>> XxxRepository`, chỉ liệt kê các method **tự khai báo** (bỏ method kế thừa từ JpaRepository như save, findById).
- Tầng 5: entity (tên class JPA), **không** liệt kê thuộc tính; vẽ quan hệ giữa entity có multiplicity (`1`, `0..1`, `0..*`), composition khi là cha–con (RxOrder ◆— OrderItem).
- Controller—Service, Service—Repository: đường liền không mũi tên. Repository → Entity: nét đứt `<<use>>`.
- Màu nền xanh nhạt, chữ đen, giống mẫu.

### 2.2 Sequence diagram (xem `samples/seq_1.3_submit_rx_order_sample.jpg`)
- Lifeline theo thứ tự: Actor → `IPOMS` (boundary) → `XxxController` (control) → các Service → các Repository → `Database`.
- Đánh số phân cấp viết tay trong nhãn: `1: Submit order`, `1.1: submitOrderRx`, `1.1.1: submitRxOrder`, `1.1.1.1: checkDiscount`… Message gọi method phải dùng **đúng tên method trong code**.
- Message trả về: nét đứt, nhãn là giá trị/DTO trả về.
- Gọi nội bộ (self-call) cho method private của Service.
- Rẽ nhánh dùng khung `alt` với điều kiện trong `[ ]`, vòng lặp dùng `loop`, có thể dùng `opt`.
- Có thể thêm `note` ngắn giải thích quy tắc nghiệp vụ (ghi mã GBR nếu có).
- Lỗi/validation: chỉ vẽ nhánh chính và 1–2 nhánh lỗi quan trọng (ghi mã MSG nếu code có).

### 2.3 Template PlantUML (dùng cho mọi file)
Class diagram:
```
@startuml
!pragma layout smetana
hide circle
hide empty members
skinparam classAttributeIconSize 0
skinparam linetype ortho
skinparam shadowing false
skinparam defaultFontName Arial
skinparam class {
  BackgroundColor #7FD0F5
  BorderColor #1B1B1B
  ArrowColor #1B1B1B
  StereotypeFontSize 10
}
class IPOMS <<boundary>>
class RxOrderController <<RestController>> {
  +submit(request, photos) : ApiResponse<SubmitRxOrderResponse>
}
interface RxOrderService <<Interface>> {
  +submit(request) : ApiResponse<SubmitRxOrderResponse>
}
interface RxOrderRepository <<Interface>> {
  +findByIdAndDeletedFalseForUpd(id) : Optional<RxOrder>
}
class RxOrder
class OrderItem
IPOMS -- RxOrderController
RxOrderController -- RxOrderService
RxOrderService -- RxOrderRepository
RxOrderRepository ..> RxOrder : <<use>>
RxOrder "1" *-- "0..*" OrderItem
@enduml
```
Sequence diagram:
```
@startuml
skinparam shadowing false
skinparam defaultFontName Arial
skinparam sequence {
  ParticipantBackgroundColor #7FD0F5
  ActorBackgroundColor #7FD0F5
  LifeLineBorderColor #555555
  LifeLineBackgroundColor #7FD0F5
}
skinparam note { BackgroundColor #7FD0F5 }
actor "Sales, Branch, Dealer" as A
boundary IPOMS as UI
control RxOrderController as C
participant RxOrderService as S
participant RxOrderRepository as R
participant Database as DB
A -> UI : 1: Submit order
activate UI
UI -> C : 1.1: submit(request, photos)
activate C
C -> S : 1.1.1: submit(request)
activate S
S -> S : 1.1.1.1: checkDiscount(...)
alt discount > permitted maximum
  S -> S : 1.1.1.2: setFlagDiscount(...)
else
  S -> S : 1.1.1.3: ...
end
S -> R : 1.1.1.4: save(order)
activate R
R -> DB : 1.1.1.4.1: save(order)
R --> S : 1.1.1.4.2: order
deactivate R
S --> C : 1.1.1.5: SubmitRxOrderResponse
deactivate S
C --> UI : 1.1.2: ApiResponse<SubmitRxOrderResponse>
deactivate C
@enduml
```
(Tên method trong 2 mẫu trên chỉ minh hoạ. Khi làm thật phải thay bằng tên trong code.)

## 3. Phạm vi 3 design set

Thứ tự mục trong Report 4: `N.1 Class Diagram`, sau đó `N.2, N.3…` là các sequence.

### Set 1 – RX Order Intake, Commercial Checks & Recall Lifecycle
UC: DE-01 Create RX Order (Draft & Submit), DE-02 View Order Detail, DE-04 View Order List, DE-03 Recall Order, CS-02 Process Recall Request, DE-13 Edit & Resubmit / Withdraw Returned Order, CS-01 Process Pending Order, CS-13 Export Order List, DR-08 Review Approval Request (order discount), AC-07 Review Credit Request.
Class chính (tìm tên thật trong code): RxOrderController, RxOrderService(Impl), OrderStateMachineService(Impl), CreditCalculationService / CreditCheckService, PricingService, TechnicalLimitService, ApprovalRequestService(Impl), CreditRequestService(Impl), CodeGeneratorService, FileStorageService, ExcelExporter, DataScopeService + các Repository và entity liên quan.
Sequence cần vẽ:
- 1.2 Load Create RX Order form (DE-01, phần tải form)
- 1.3 Submit RX Order (DE-01)
- 1.4 Recall Order (DE-03)
- 1.5 Process Recall Request (CS-02)
- 1.6 Process Pending Order (CS-01)
- 1.7 Review Credit Request (AC-07) và Review Approval Request (DR-08): 1 sequence có `alt` theo loại, hoặc 2 sequence
- 1.8 Edit & Resubmit / Withdraw Returned Order (DE-13)
- (tuỳ chọn) 1.9 Export Order List (CS-13)

### Set 2 – Production Orchestration, Shop-floor Execution & QC/Defect Lifecycle
UC: LL-10 order queue, LL-02 technical review, LL-01 approve & release (blank, JOB number, production stages; Waiting Blank), LL-03 Cannot Produce report + CS-12 Return Order (Cannot Produce), WK-01 View JOB List, WK-02 Record Stage Status (Start/Complete, coating batch), WK-03 Report Defective Lens, WK-05 Record Ready to Delivery, QC-01 Confirm QC Pass, QC-02 Create QC Defect Report, LL-04 View Remake Request, LL-05 Approve Remake, LL-08 Decide Rework / Remake / Cancelled.
(Kiểm tra tên UC trong Report 3. LL-06 là xem lịch sử Rework, LL-07 là xem tiến độ item, QC-03 là màn xem item: không cần sequence.)
Class chính: LabOrderController / LabOrderOperationController, JobOperationController, QcDefectController, LabOrderService, ProductionJobService, JobOperationService / StageExecutionService, WorkerStationService, CoatingBatchService, QcInspectionService, DefectReportService, LabDispositionService, OrderStateMachineService + repository/entity.
Sequence cần vẽ:
- 2.2 Approve & Release to Production (LL-01), có `alt` Waiting Blank
- 2.3 Record Cannot Produce + Return Order (LL-03 → CS-12)
- 2.4 View JOB List / station sign-in (WK-01)
- 2.5 Record Stage Status: Start/Complete, coating batch (WK-02)
- 2.6 Confirm QC Pass (QC-01)
- 2.7 Create QC Defect Report (QC-02) / Report Defective Lens (WK-03)
- 2.8 Lab Disposition: Rework / Remake / Cancelled (LL-08, LL-05)
- 2.9 Record Ready to Delivery (WK-05)

### Set 3 – Delivery & FIFO Payment Reconciliation (phương án 3B)
UC: CS-08 Record On Delivering, CS-03 Record Delivery Result (POD), SL-07 Create Payment Request, SL-10 Submit Payment Evidence, SL-17 Cancel Payment Request, AC-10 Reconcile Payment Request (Confirm/Reject + FIFO), AC-11 Export Payment Requests.
Class chính: DeliveryController/Service, PaymentRequestController/Service, PaymentAllocation / PrepaymentAllocationService, CreditCalculationService, FileStorageService, ExcelExporter, CodeGeneratorService, OrderStateMachineService + repository/entity.
Sequence cần vẽ:
- 3.2 Record On Delivering (CS-08)
- 3.3 Record Delivery Result with POD (CS-03)
- 3.4 Create Payment Request (SL-07)
- 3.5 Submit Payment Evidence (SL-10)
- 3.6 Reconcile Payment Request with FIFO allocation (AC-10)
- (tuỳ chọn) 3.7 Export Payment Requests (AC-11)

## 4. Nghiệp vụ cần đối chiếu với code (DB V15, Report 3 v1.7)
Code khớp thì vẽ theo code. Code khác thì vẫn vẽ theo code, nhưng ghi vào `deviations.md`.

Chung
- Trạng thái đơn (13): Draft, Pending, Returned, Received, Waiting Blank, Ready for Production, In Process, Ready to Delivery, On Delivering, Success Delivery, Fail Delivery, Warranty In Progress, Cancelled. Không còn Rejected.
- Mọi đổi trạng thái đơn đi qua OrderStateMachineService, ghi `order_status_history` (lý do ở `reason`).
- Mã nghiệp vụ sinh từ bảng `code_sequence` (ORDER, CR, AP, PR, WT, WR, SH, HC, AR).
- File (ảnh sản phẩm của đơn, ảnh POD, ảnh lỗi, chứng từ thanh toán) lưu qua FileStorageService + bảng `attachment` (đúng 1 chủ sở hữu).

Set 1
- Draft không có order_code; mã đơn sinh khi Submit.
- Submit: giá snapshot từ lens_product / additional_service; vượt technical limit thì **không chặn**: bật `over_limit`, thêm dịch vụ bắt buộc (`is_mandatory_over_limit`), ghi chú cho xưởng; chiết khấu > MAX_DISCOUNT_PERCENT thì `hold_discount` + approval_request ORDER_DISCOUNT; credit used ≥ limit thì `hold_credit` + credit_request RELEASE_HELD_ORDER. Không có hold thì đơn sang Pending.
- DR-08 / AC-07: duyệt thì gỡ cờ tương ứng, hết cờ thì sang Pending; từ chối thì đơn sang Returned (lý do), request còn lại → CLOSED.
- CS-02: chấp nhận recall thì đơn sang Returned.
- DE-13: sửa và gửi lại → Pending (kiểm tra lại hold); Withdraw → Cancelled (`close_reason`).
- Mỗi đơn chỉ có 1 recall/credit/approval request PENDING (unique key trong DB).

Set 2
- Lab Leader chọn phôi từ bảng quy đổi `lens_blank_conversion` (phiên bản hiện hành), nhập JOB number, chọn công đoạn (`rx_order_stage`: 1, 2, 3, 5 bắt buộc, 4 AR tuỳ chọn) → tạo `production_job` + `job_lens` + `stage_execution` NOT_STARTED công đoạn 1.
- QC không phải công đoạn: QC1 là bước cuối công đoạn 2, QC2 trong công đoạn 5. Kết thúc công đoạn 2/5 → tròng WAITING_QC1/WAITING_QC2. Không khoá công đoạn theo `is_qc_step`.
- QC PASS: lưu `qc_inspection`; QC1 pass hết JOB thì mở công đoạn kế tiếp; QC2 pass hết đơn thì vào hàng đóng gói.
- QC FAIL / thợ báo lỗi → `defect_report` (eye R/L/BOTH), tròng → chờ Lab Leader. Báo lỗi của thợ đi thẳng Lab Leader.
- Rework: `stage_execution` mới `is_rework = 1` ở công đoạn 2 hoặc 3; tròng đã phủ AR không được Rework.
- Remake: `production_job` mới, `attempt_no + 1`, `attempt_type = REMAKE`, `parent_job_id`; JOB cũ `job_active = 0`, STOPPED; tròng cũ REMADE.
- Cancelled: lý do ≥ 20 ký tự; đơn Cancelled khi không còn item.
- Công đoạn 3, 4 làm theo mẻ (`coating_batch`, mã HC-/AR-).
- WK-05: đóng gói → tròng READY_TO_DELIVERY, đơn → Ready to Delivery.

Set 3
- Giao theo cặp (`delivery`, `delivery_item.pair_qty`), mã SH-.
- Lần On Delivering đầu tiên ghi `rx_order.delivered_at` và chốt `payment_term_days`; công nợ tính từ đây; hạn = DATE(delivered_at) + payment term (đại lý hoặc mặc định 30).
- Success Delivery tạo warranty_ticket (WT-).
- Payment request: WAITING_EVIDENCE → EVIDENCE_SUBMITTED → CONFIRMED / REJECTED; CANCELLED chỉ khi WAITING_EVIDENCE hoặc REJECTED. Người tạo không được xác nhận (four-eyes).
- Confirm: nhập actual amount, received date, bank ref (không trùng request đã CONFIRMED) → phân bổ FIFO vào đơn đã giao còn nợ, `delivered_at` sớm nhất trước, trùng thì mã đơn nhỏ hơn; tiền thừa là trả trước, tự phân bổ cho đơn giao sau. Sau đó tính lại trạng thái tín dụng và tự gỡ đơn đang hold credit nếu đủ hạn mức.

## 5. Định dạng inventory (`docs/report4/out/setN/inventory.md`)
| Layer | Class (file) | Method (chữ ký đúng như code) | UC | Gọi tới | file:line |
|---|---|---|---|---|---|

## 6. Checklist trước khi báo xong
- [ ] Mọi method trên class diagram tồn tại trong code (grep lại từng cái).
- [ ] Mọi message gọi method trong sequence có trên class diagram của set đó.
- [ ] Số thứ tự message liên tục, đúng cấp.
- [ ] Không còn class/method "ví dụ" trong mục 2.3.
- [ ] Mỗi `.puml` render được (không lỗi cú pháp).
- [ ] `deviations.md` liệt kê đủ chỗ code lệch nghiệp vụ, thiếu method, sai chính tả.
