# Đối chiếu FE với DB V11 (Migrate_V11.sql, MySQL 8.4, chốt 13/11/2026)

Phạm vi: `frontend/src` (types, mock, seed, `constants/*Rules.ts`, `domains/*/constants/*Policy.ts`, i18n, validation form) và
`docs/api-catalog.md`. Audit ngày 14/11/2026, chưa sửa code.

- **Nguồn DB:** [docs/db/Migrate_V11.sql](db/Migrate_V11.sql) (thêm ở commit c2e7b77).
- **BE hiện tại cũng lệch V11:** `backend/.../entity/enums/OrderStatusCode.java` còn `WAITING`, `RETURN`, `REJECT`, `WAITING_FOR_PROCESS`, id 1–13. V11 có 14 mã với id khác. Khi BE cập nhật enum theo V11 thì FE đổi cùng lúc.
- **Mức độ:** **Blocker** = nối BE sẽ lỗi (sai mã, sai giá trị CHECK → 400 / hiển thị sai). **Should** = nên sửa trước khi nối. **Nice** = làm sau được.
- **"DB chốt"** = giá trị có trong CHECK / seed V11. **"PENDING"** = DB chưa có hoặc nghĩa chưa rõ, cần hỏi BE / nhóm.

Quy ước tên: DB snake_case, FE camelCase; api-catalog giả định BE trả camelCase (Jackson mặc định). Tên khác nghĩa ở mục 17 (cuối bảng A).

---

## A. FE lệch DB, FE phải sửa

| # | Mức | file:line | FE hiện tại | DB V11 | Cách sửa | Trạng thái |
|---|---|---|---|---|---|---|
| A1 | Blocker | `types/order.ts:13`, `:24`, `:17`; `types/production.ts:11` | `RETURN`, `REJECT`, `WAITING_FOR_PROCESS` | `order_status.code`: `RETURNED`, `REJECTED`, `READY_FOR_PRODUCTION` | Đổi mã trong `ORDER_STATUS` / `LAB_ORDER_STATUS` và mọi chỗ dùng: `constants/creditRules.ts:27,29`, `constants/orderRules.ts:18`, `OrderStatusBadge.tsx:8,17`, `LabOrderStatusChip`, `productionRules.ts`, mock (`mockRxOrder`, `mockProduction`, `mockDealerFinance.ts:133`), `mock-data.json`, i18n `orders` / `production` (khoá `status.*`). Nhãn vẫn lấy từ i18n theo code | DB chốt |
| A2 | Blocker | `constants/permissions.ts:5` | Role `LAB_LEAD` | `role.code = 'LAB_LEADER'` | Đổi khoá role (routes, `requireRole` trong mock, `mock-data.json`) | DB chốt |
| A3 | Blocker | `constants/permissions.ts:14`; mock accounts | Một role `DEALER`; Branch phân biệt bằng `branchId` | Hai role `DEALER` (id 1, Head Office) và `BRANCH` (id 2) | Thêm `BRANCH`; tài khoản chi nhánh mang role `BRANCH`. Giữ `branchId` cho phạm vi dữ liệu. Sửa guard / menu Dealer nhận cả 2 role | DB chốt |
| A4 | Blocker | `types/finance.ts:188` | `WARRANTY_REMAKE_PRICE` | `approval_request.request_type = 'WARRANTY_PRICE'` | Đổi mã (type, `approvalRules.ts` `APPROVAL_TYPES`, seed, i18n `requestType.*`, `approvals.*`) | DB chốt |
| A5 | Blocker | `types/finance.ts:153` | `RAISE_CREDIT_LIMIT` | `credit_request.request_type = 'RAISE_LIMIT'` | Đổi mã; field `requestedLimit` ↔ `proposed_limit` (xem mục 17) | DB chốt |
| A6 | Blocker | `types/finance.ts:12` | `WAITING_FOR_EVIDENCE` (cả `DealerPaymentStatus` dòng 13) | `payment_request.status = 'WAITING_EVIDENCE'` | Đổi mã (type, `paymentPolicy`, mock, seed, i18n) | DB chốt |
| A7 | Blocker | `types/order.ts:278` | `OrderDeliveryResponse.status`: `'FAIL'` | `delivery.status`: `ON_DELIVERING / SUCCESS / FAILED` | Đổi `FAIL` → `FAILED`; FAILED bắt buộc `failReason` | DB chốt |
| A8 | Blocker | `types/order.ts:98`; `RxLensItemCard.tsx:67` | `FrameType`: `FULL_RIM / HALF_RIM / RIMLESS / WRAP` | `order_item.frame_type`: `FULL_RIM / DRILLED / NYLON / SPORT` | Đổi danh sách + i18n `form.frame.*`. `HALF_RIM` ≈ `NYLON`, `RIMLESS` ≈ `DRILLED`, `WRAP` ≈ `SPORT` là **đoán**, cần nhóm xác nhận nhãn tiếng Việt | DB chốt (giá trị); nhãn PENDING |
| A9 | Blocker | `types/order.ts:71,89-94`; validation `orderValidation.mjs:122-124` | `prismBase`: `IN/OUT/UP/DOWN`, thêm `prismText` và 4 ô `prismBaseIn/Out/Up/Down` | `order_eye.prism` DECIMAL(4,2) + `prism_base` `BI/BO/BU/BD`; CHECK prism và prism_base cùng có hoặc cùng NULL | Đổi mã `BI/BO/BU/BD`; validate cặp prism + base. 4 ô độc lập không lưu được: xem B11 | DB chốt |
| A10 | Blocker | `types/warranty.ts:131`, `:280` | `defectEyes: EyeSide[]` (`['R','L']`) | `warranty_request.eye`: `R / L / BOTH` (một cột) | Map mảng → `R` / `L` / `BOTH` ở API; giữ UI chọn mắt | DB chốt |
| A11 | Blocker | `types/warranty.ts:37` | `OldLensStatus`: `NOT_REQUIRED / WAITING_RETURN / SENT_BACK / RECEIVED_AT_LAB` | `NOT_SENT / WILL_BE_SENT / WAITING_RETURN / SENT_BACK / RECEIVED_AT_LAB` | `NOT_REQUIRED` → `NOT_SENT`. `WILL_BE_SENT` chưa có trong FE: hỏi nghĩa (B14) | Giá trị DB chốt; nghĩa WILL_BE_SENT PENDING |
| A12 | Blocker | `types/warranty.ts:135,249,342` | `defectGroup: string` (chữ tự do: "Optical", "Coating") | `warranty_request.defect_group_id` → `defect_group` G1–G8 | Đổi sang `defectGroupId` + chọn từ danh mục G1–G8; seed bảo hành dùng nhóm G1–G8 | DB chốt |
| A13 | Blocker | `data/mock-data.json` `quality.defectCodes`; `types/quality.ts:4-9` | Mã lỗi `SCR`, `PWR`... với `category` chữ tự do | `defect_code` (`code` `^[A-Za-z0-9-]{1,10}$`, `defect_group_id` NOT NULL) + `defect_group` G1–G8 (Design, Wrong design, Wrong order entry, Wrong blank, Surface, Hard coat, AR coat, Other) | `DefectCodeResponse` thêm `defectGroupId` / `groupCode`, `isActive`; seed theo G1–G8 (DC01…DC07, OTHER) | DB chốt |
| A14 | Blocker | `types/quality.ts:83-87` | Quyết định Lab: `NEW_BLANK / SAME_LENS / REJECT_ITEM` | `lab_disposition.decision`: `REMAKE / REWORK / REJECTED`; REWORK bắt buộc `return_stage_id`, REJECTED bắt buộc `reason` | Map tại `domains/quality/constants/disposition.ts` (đã có một chỗ ánh xạ): NEW_BLANK=REMAKE, SAME_LENS=REWORK, REJECT_ITEM=REJECTED. Mock / API gửi mã DB | DB chốt |
| A15 | Should | `types/quality.ts:74` | `DefectSource`: `SELF_CHECK / QC1 / QC2` | `defect_report.source`: `QC / WORKER` + `qc_inspection.checkpoint` QC1/QC2; source QC bắt buộc `qc_inspection_id` | Tách `source` (QC/WORKER) và `checkpoint`; FE suy nhãn từ 2 trường | DB chốt |
| A16 | Blocker | `types/order.ts:55,251,279`; `constants/creditRules.ts:42,65,108`; mock | `deliveredAt` (datetime ISO) | `rx_order.delivered_date` DATE | Đổi tên + kiểu `deliveredDate: string` (yyyy-MM-dd). `dueDateOf` nhận DATE. Hạn = delivered_date + payment_term_days: FE tự tính hay BE trả là **PENDING** (B19) | DB chốt; hạn nợ PENDING |
| A17 | Should | `constants/creditRules.ts:155` | `order.paymentTermDays ?? input.paymentTermDays` (fallback sang kỳ hạn hiện tại của đại lý) | `rx_order.payment_term_days` đóng băng ở lần giao đầu | Bỏ fallback với đơn đã giao; thiếu kỳ hạn thì báo lỗi dữ liệu / dùng mặc định tham số, không lấy kỳ hạn mới của đại lý | DB chốt |
| A18 | Should | `constants/creditRules.ts:18` | `CREDIT_LIMIT_MAX = 100_000_000_000` | `system_parameter MAX_CREDIT_LIMIT = 500000000` | Đọc từ tham số (A25); mock seed 500.000.000 | DB chốt |
| A19 | Should | `constants/creditRules.ts:15` | `NEAR_LIMIT_RATIO = 0.8` hardcode | `CREDIT_WARNING_PERCENT = 80` | Lấy từ tham số (A25) | DB chốt |
| A20 | Should | `constants/productionRules.ts:11` | `DUE_SOON_DAYS = 2` | `DUE_SOON_DAYS = 1` | Lấy từ tham số; mock seed 1 | DB chốt |
| A21 | Should | `domains/production/constants/workerPolicy.ts:18`; `mock-data.json production.parameters.IDLE` | Khoá tham số `IDLE` | `STATION_IDLE_MINUTES` | Đổi khoá | DB chốt |
| A22 | Should | `constants/orderRules.ts:30`; `mock-data.json settings.maxDiscountPercent`; `types/dealer.ts:173,191` | Ngưỡng chiết khấu ở 2 nơi (hằng 65 + settings mock) | `MAX_DISCOUNT_PERCENT = 65` | Một nguồn: tham số hệ thống | DB chốt |
| A23 | Should | `constants/creditRules.ts:11` | `DEFAULT_PAYMENT_TERM_DAYS = 30` hardcode | `DEFAULT_PAYMENT_TERM_DAYS = 30` | Giá trị đúng; chuyển sang đọc tham số | DB chốt |
| A24 | Should | `utils/zenoptic/orderValidation.mjs:9-10,115-118`; `RxLensItemCard.tsx:62` | SPH / CYL / ADD chỉ kiểm định dạng 2 số lẻ (`-1.10` vẫn qua); AXIS 0–180 nhưng không ràng buộc với CYL; PD chỉ 0–999.9 | CHECK: SPH, CYL bước 0.25; ADD ≥ 0 bước 0.25; AXIS 0–180 và **NULL khi CYL = 0**; PD bước 0.5 | Thêm kiểm bước 0.25 (đã có `onDiopterStep` ở `warrantyRules.ts:69`, chuyển sang rule chung), AXIS bỏ trống khi CYL = 0, PD bước 0.5. Câu lỗi i18n | DB chốt |
| A25 | Should | rải rác (A18–A23, `IDLE_DEFAULT_MINUTES`, dashboard) | Không có nơi chung cho tham số | `system_parameter` 16 khoá | Thêm `useSystemParams()` (domain dùng chung) + mock seed 16 khoá V11; hằng số trong `*Rules.ts` thành giá trị mặc định khi chưa tải | DB chốt |
| A26 | Should | `utils/format.ts:30-45`; `constants/creditRules.ts` `factoryDate`; `warrantyRules.ts:56-59` | `new Date(value)` với chuỗi DATETIME không có múi giờ → trình duyệt hiểu theo giờ máy | DATETIME lưu giờ Asia/Ho_Chi_Minh, không kèm offset | Helper chung `parseFactoryDateTime(value)`: chuỗi không có offset thì gắn `+07:00`. Dùng trong `formatDateTime`, `factoryDate`, `factoryDay` | DB chốt |
| A27 | Should | mock (`mockDealerFinance.ts:321`, `mockWarranty.ts:552`, `new Date().toISOString()` khắp mock) | Mock trả ISO UTC có `Z`; mã YYMM cắt theo UTC | BE trả DATETIME giờ VN không offset | Mock trả chuỗi giờ VN không offset (cùng helper A26); YYMM theo giờ VN | DB chốt |
| A28 | Should | `roles/sales/components/SubmitEvidenceDialog.tsx:33`; `domains/warranty/constants/warrantyPolicy.ts:98`; `labDate.ts:9` | `.slice(0, 10)` lấy ngày | DATETIME giờ VN | Dùng `factoryDate()` (an toàn cả khi có / không có offset) | DB chốt |
| A29 | Should | `types/order.ts:187`; `orderRules.ts` `salesOrderTotal` | `businessPriceMode`: `PERCENT / NET_AMOUNT / GIFT` | `rx_order.discount_input`: `PERCENT / AMOUNT` | `NET_AMOUNT` → `AMOUNT`. GIFT: xem B4 | DB chốt; GIFT PENDING |
| A30 | Should | `types/order.ts:245,238,239` (`total`, `discountPercent`, `discountAmount`) | Tên `total` | `rx_order.total_amount`, `discount_pct`, `discount_amount`, `retail_total` | Giữ tên FE nếu BE DTO dùng `total`; nếu DTO theo cột (`totalAmount`, `discountPct`) thì đổi. Hỏi BE (Q3). Ràng buộc `discount_amount = retail_total − total_amount` mock đã đúng | Tên PENDING |
| A31 | Should | `types/order.ts` `OrderItemRequest.corridor?: string` | Hành lang dạng chữ | `order_item.corridor_mm` TINYINT | Đổi sang số (mm); validate số nguyên | DB chốt |
| A32 | Should | `types/order.ts` `OrderFrame.fhR / fhL` | Chiều cao lắp ở mức gọng (R / L) | `order_eye.fitting_height` (theo từng mắt) | Map fhR → eye R, fhL → eye L khi gửi API | DB chốt |
| A33 | Should | `types/order.ts:120` `OrderTint.type?: string` | Chuỗi tự do | `tint_type`: `SOLID / GRADIENT / SAMPLE / PHOTO`; density 0–100 | Thu hẹp kiểu về 4 mã (FE đang dùng đúng 4 mã ở `referenceOrder.ts:13`) | DB chốt |
| A34 | Should | `constants/creditRules.ts:52,59` | `PaymentAllocation { paymentId, orderId, amount }` | `payment_allocation (payment_request_id, rx_order_id, amount, allocated_at)` | Đổi tên field theo DTO BE (`paymentRequestId`, `rxOrderId` hoặc theo api-catalog), thêm `allocatedAt`. Khi nối BE: hiển thị phân bổ từ API, không tính FIFO lại (mock vẫn tính nhưng trả đúng shape) | DB chốt |
| A35 | Should | `types/order.ts` (RxOrderResponse), `types/finance.ts` (Credit / Approval / Payment), `types/warranty.ts` | Thiếu `version` (chỉ `dealer`, `profile` có) | Cột `version` ở rx_order, credit_request, approval_request, payment_request, warranty_request, dealer, branch, employee, technical_limit, additional_service, system_parameter… | Thêm `version?: number`; PUT / POST hành động gửi kèm; 409 → câu chung "Dữ liệu đã thay đổi, tải lại trang" (mã lỗi BE: Q12) | DB chốt; mã lỗi PENDING |
| A36 | Nice | `types/dealer.ts:13-14,104-105` | `phone`, `email`, `contactPerson` nullable | `dealer.phone / email / contact_person` NOT NULL | Bỏ `| null` ở dealer (branch: `email` nullable đúng) | DB chốt |
| A37 | Nice | `domains/finance/constants/paymentPolicy.ts:31` (5MB); `warrantyPolicy.ts:55` (2MB); `DefectReportDialog.tsx:18`, `QcReportForm.tsx:20` (5MB) | Giới hạn file riêng từng màn | `attachment.file_size ≤ 10485760` (10MB), 1 owner / file | Các giới hạn FE đều nhỏ hơn 10MB, hợp lệ. Gom về một hằng `ATTACHMENT_MAX_BYTES = 10MB` làm trần; giới hạn riêng từng màn để nhóm chốt | DB chốt |
| A38 | Nice | `utils/zenoptic/orderValidation.mjs:78` | `discount_percent` kiểm trong khoảng 60–65 (luật form Zenoptic gốc) | `discount_pct` 0–100; >`MAX_DISCOUNT_PERCENT` cần duyệt | Kiểm lại: khoảng 60–65 có còn đúng nghiệp vụ không, hay chỉ đúng với form tham chiếu cũ | PENDING (hỏi nhóm) |

### 17. Tên FE khác tên cột DB (khi BE DTO theo tên cột thì phải map)

| FE | DB | Ghi chú |
|---|---|---|
| `jobNumber` (`types/production.ts:107,233,298`), `lenswareJob` (body duyệt bảo hành) | `production_job.job_no` | |
| `deliveredAt` | `rx_order.delivered_date` (DATE) | A16 |
| `total` / `discountPercent` | `total_amount` / `discount_pct` | A30 |
| `businessPriceMode` / `netAmount` | `discount_input` / (không có cột riêng: total_amount) | A29 |
| `requestedLimit` / `approvedLimit` | `proposed_limit` / (không có) | A5, B7 |
| `confirmedAmount`, `bankReference`, `receivedDate` | `actual_amount`, `bank_ref`, `received_date` | |
| `evidences[]` | `evidence_submitted_at/by` + `attachment` | B9 |
| `requestedDiscount` / `maxDiscount` / `warranty.requestedPrice` | `requested_value` / `permitted_value` | A4, B6 |
| `defectEyes` / `defectGroup` | `eye` / `defect_group_id` | A10, A12 |
| `quote.standardTotal`, `preferential.proposedAmount` | `price_type` + `price_per_eye` | B13 |
| `priorityId` | `is_urgent` (boolean) | B3 |
| `paymentId`, `orderId` (allocation) | `payment_request_id`, `rx_order_id` | A34 |
| `fhR / fhL` | `order_eye.fitting_height` | A32 |

---

## B. FE có mà DB không có: cần hỏi BE / DB

| # | Mức | Field / enum / tính năng | Dùng ở đâu | Đề xuất | Trạng thái |
|---|---|---|---|---|---|
| B1 | Blocker | **Request Order Change** (thay Recall, file 00 §2): `changeRequests`, `OrderChangeRequestStatus PENDING/ACCEPTED/REJECTED` | `types/order.ts:284`, `mockOrderChange.ts`, `RxOrderFormPage` chế độ change, Lab Leader (`ChangeRequestState`) | DB chỉ có `recall_request` (PENDING/APPROVED/DECLINED, không lưu nội dung đơn đề xuất). Hỏi: dùng `recall_request` thay Request Order Change, hay thêm bảng `order_change_request`? | PENDING |
| B2 | Should | `OrderReturnSource` (`CS_RETURN / RECALL_ACCEPTED / DISCOUNT_REJECTED`), `returnInfo`, `returnedContent`, `lastResubmission.changedFields` (UC-DE-13, chốt 13/11) | `types/order.ts:175-185`, `mockRxOrder.ts`, form sửa đơn trả về, chi tiết đơn CS | DB chỉ có `order_status_history.reason`. Hỏi: lưu nguồn trả + bản chụp + changedFields ở đâu (thêm cột / bảng `order_resubmission`), hay suy từ history + Envers? | PENDING |
| B3 | Should | `priorityId` + danh mục ưu tiên (`/catalog/order-priorities`) | `types/order.ts:152,225`, form RX | DB: `rx_order.is_urgent` boolean, không có bảng priority | Đổi thành cờ gấp, hay BE thêm bảng? | PENDING |
| B4 | Should | `businessPriceMode = GIFT` (hàng tặng, tổng 0) | `orderRules.ts`, form Sales | DB: `discount_input` PERCENT / AMOUNT. GIFT ≈ PERCENT 100%? | Hỏi BE / nhóm | PENDING |
| B5 | Should | `DEALER_DISCOUNT` (Sales đề xuất đổi chiết khấu mặc định đại lý, UC-SL-14) | `types/finance.ts:188`, Director Approval Request, `DiscountRequestPage` (Sales) | DB không có type này. Gộp vào `NEW_DEALER_TERMS` (dealer_id) hay thêm type? | PENDING |
| B6 | Should | Approval: `currentDiscount` (chiết khấu mặc định hiện tại), `warranty.standardPrice`, `order.total`, `eyes`, `qcResult` | `types/finance.ts:200-215`, màn Director | DB chỉ có `requested_value`, `permitted_value`. Hỏi BE trả kèm các giá trị so sánh trong DTO (join), không cần cột | PENDING |
| B7 | Should | Credit request: `approvedLimit` (người duyệt đặt hạn mức khác đề xuất) | `types/finance.ts:177` | DB không có cột. Hỏi: duyệt chỉ áp `proposed_limit`, hay thêm `approved_limit`? | PENDING |
| B8 | Should | Snapshot credit: `openOrders`, `availableCredit`, `overdueCount`, `overdueAmount`, `tierCode`; `heldOrder.holdReasons`, `requestedTierCode` | `types/finance.ts:158-185` | DB chỉ có `snap_credit_limit`, `snap_current_debt`, `snap_credit_used`. Overdue count / amount vừa thêm theo review 12/11. Hỏi thêm cột hay bỏ; tier bỏ hẳn | PENDING |
| B9 | Should | `closedReason` của credit / approval request; payment `cancelReason`, `cancelledBy` | `types/finance.ts:76-78`, mock tự đóng request | DB: không có `closed_reason`; payment chỉ có `cancelled_at` | Hỏi thêm cột; nếu không: lý do đóng hiển thị chung theo trạng thái đơn | PENDING |
| B10 | Should | Payment `evidences[]` (nhiều lần nộp, mỗi lần có `bankReference`, `transferDate`, lý do từ chối riêng) | `types/finance.ts:30-80`, `SubmitEvidenceDialog` | DB: một bộ `evidence_submitted_at/by`, `bank_ref` trên phiếu; file ở `attachment`. Lịch sử nộp lại chỉ có trong Envers | Hỏi: FE chỉ hiện lần nộp mới nhất + file? | PENDING |
| B11 | Should | 4 ô prism độc lập `prismBaseIn/Out/Up/Down`, `prismText` | `types/order.ts:88-94`, form RX (Zenoptic) | DB: 1 `prism` + 1 `prism_base` mỗi mắt | Hỏi nhóm: đơn có cần nhiều hướng đáy cùng lúc không | PENDING |
| B12 | Should | Số lượng theo từng mắt (`OrderEye.quantity`) | `types/order.ts:95`, form RX | DB: `order_item.quantity` + `pair_type PAIR / SINGLE`; `order_eye` không có số lượng | Map: 2 mắt = PAIR, 1 mắt = SINGLE; quantity > 1 hỏi BE | PENDING |
| B13 | Should | Bảo hành: `quote` (giá chuẩn từng mắt), `preferential` (`discountPercent`, `proposedAmount`, `approval`), `dealerResponse AGREED / DECLINED`, `release.productionMode`, `closure.outcome` | `types/warranty.ts` | DB: `price_type`, `price_per_eye`, `dealer_agreed_at`, `released_by/at`, `close_reason`; đề xuất ưu đãi là `approval_request WARRANTY_PRICE`. Không có "đại lý từ chối", không có cột chế độ sản xuất | Hỏi: DECLINED lưu ở đâu (close_reason?); chế độ sản xuất suy từ `production_job.attempt_type` + `rx_order.warranty_request_id`? | PENDING |
| B14 | Should | `WILL_BE_SENT` (old_lens_status) | DB có, FE chưa có | Hỏi nghĩa khác `WAITING_RETURN` thế nào | PENDING |
| B15 | Should | QC bảo hành: `InspectionMode`, `SymptomGroup`, `measurements[]`, `rejectReason` | `types/warranty.ts:47-49`, `WarrantyVerifyDialog` | DB: `qc_conclusion`, `fault_attribution` (VARCHAR không CHECK), `warranty_result`, `qc_by/at` | Hỏi thêm cột hay gộp vào `qc_conclusion`; giá trị `fault_attribution` (FE: FACTORY / CUSTOMER_USE) | PENDING |
| B16 | Should | Trạng thái báo lỗi `DefectStatus` (`AWAITING_LAB_DECISION / DECIDED`) | `types/quality.ts` | DB không có cột trạng thái; suy từ `lab_disposition` (chưa có → `AWAITING_LAB_DECISION`, có → `DECIDED`). Đã loại bỏ `WAITING_QC_CONFIRMATION`, `DISMISSED` và `WAITING_DISPOSITION` (V16, cập nhật 21/11) | Đã chốt bỏ bước QC duyệt báo lỗi thợ | ĐÃ CHỐT (21/11) |
| B17 | Should | `JobStatus` (`NOT_STARTED / IN_PROGRESS / WAITING_QC / STOPPED / FAIL / FINISHED / REPLACED / REJECTED`) | `types/production.ts:195-206`, mọi màn sản xuất | DB tách: `production_job.status` (ACTIVE / COMPLETED / STOPPED), `job_lens.lens_status` (11 mã), `stage_execution.status` (NOT_STARTED / IN_PROCESS / FINISHED / STOPPED). Hỏi BE: DTO JOB trả trạng thái gộp (như FE) hay 3 trường? Lưu ý FE `IN_PROGRESS` ≠ DB `IN_PROCESS` | PENDING |
| B18 | Should | Role `MANAGER`, `TECHNICIAN`, `WAREHOUSE` | `constants/permissions.ts:6,9,12` | DB không có. Bỏ khỏi FE nếu không dùng | PENDING (xác nhận rồi xoá) |
| B19 | Should | Hạn thanh toán, số ngày quá hạn, credit status, open orders | `constants/creditRules.ts` (`creditFigures`) | DB không lưu (tính). Hỏi: BE trả sẵn trong DTO hay FE tự tính từ `delivered_date + payment_term_days` | PENDING |
| B20 | Should | Tier đại lý (`tierCode`, `/catalog/dealer-tiers`), `discountNote`, `businessLicenseUrl` | `types/dealer.ts:109,167,175`, Sales | DB không có. Tier đã bỏ (file 00 §6); giấy phép kinh doanh có thể là `attachment` (nhưng attachment không có owner dealer) | Hỏi | PENDING |
| B21 | Should | Thông báo: "Người gửi nhận được thông báo kèm lý do" (`locales/vi/warranty.json:209`), "CS has been notified" (`locales/en/warranty.json:255`); toast Director đã bỏ (PENDING(notification)) | i18n bảo hành | DB **không có bảng notification** | Sửa câu như toast Director, ghi `TODO(BE-V11)` | PENDING |
| B22 | Should | Thống kê / dashboard: `/reports/worker-statistics` (có trong catalog), Production Statistics, Dashboard Giám đốc (Đợt 2–4) | `domains/report` | DB không có bảng thống kê (query tổng hợp). Endpoint thống kê do BE viết; Đợt 2 sẽ liệt kê để duyệt | PENDING |
| B23 | Nice | `DIA_MAX` (tham số mock) | `mock-data.json production.parameters` | Không có trong `system_parameter` | Hỏi thêm khoá hay hardcode theo phôi | PENDING |
| B24 | Nice | Cờ hiển thị CS thấy tên đại lý (`CS_CAN_SEE_DEALER_CONTACT`) và các cờ PENDING khác trong `*Rules.ts` | `constants/warrantyRules.ts` | Không phải dữ liệu DB, là luật. Giữ, ghi PENDING như hiện tại | PENDING |
| B25 | Should | Vai trò tuỳ chỉnh kế thừa vai trò gốc, xoá mềm (UC-SA-01, 14/11) | `types/account.ts` RoleResponse.baseRole / type; mock `mockAdminSeed.ts` | `role` không có base_role_id, loại, deleted_at; `permission` chưa seed | BE thêm cột + seed quyền, hoặc nhóm bỏ vai trò tuỳ chỉnh | PENDING |
| B26 | Should | Xoá mềm dịch vụ bổ sung (UC-SA-10, 14/11) | `catalogApi.deleteService` | `additional_service` không có deleted_at (chỉ status) | Thêm deleted_at hoặc coi INACTIVE là xoá | PENDING |
| B27 | Nice | Tên nhóm lỗi đổi được (UC-SA-16, 14/11) | `defectApi.getDefectGroups`; các màn khác dùng `defectGroups.G1…G8` trong file dịch | `defect_group.name` | Khi BE có, các màn QC / bảo hành đọc tên nhóm từ API thay vì file dịch | PENDING |
| B28 | Nice | Thời gian chuẩn theo bước (UC-SA-15, 14/11) | `ProductionConfigPage` sửa `production_step.std_minutes`; cờ làm nhanh vẫn dùng `STANDARD_MINUTES` theo công đoạn | `production_step.std_minutes` (đa số NULL trong seed) | Chốt cách tính chuẩn công đoạn từ các bước (C13) | PENDING |

---

## C. DB có mà FE chưa dùng hoặc chưa hiển thị

| # | Mức | bảng.cột | Role / màn hình nên dùng | Trạng thái |
|---|---|---|---|---|
| C1 | Should | `rx_order.hold_reason` (lý do chiết khấu vượt mức, bắt buộc khi `hold_discount = 1`) | Chi tiết đơn (Sales, Director, CS). FE đang để lý do trong approval request | DB chốt |
| C2 | Should | `rx_order.order_source` (DEALER / BRANCH / SALES), `sales_employee_id`, `created_by` | Danh sách / chi tiết đơn; FE đang suy từ `sourceCode` | DB chốt |
| C3 | Should | `rx_order.requested_date`, `expected_blank_date`, `customer_phone`, `close_reason` | Chi tiết đơn (CS, Lab Leader); `expected_blank_date` FE đã có ở Lab | DB chốt |
| C4 | Should | `order_status_history` (from → to, ai, lúc nào, lý do) | Chi tiết đơn: dòng thời gian trạng thái (CS, Dealer, Lab Leader) | DB chốt |
| C5 | Should | `payment_request` four-eyes: CHECK `decided_by <> created_by` | Accountant xác nhận / từ chối (Đợt 6+): ẩn / khoá nút với người tạo phiếu; xử lý 400 / 409. Mock đã có seed "Kế toán nộp hộ" để thử | DB chốt |
| C6 | Should | `payment_request.transfer_content` UNIQUE, `bank_ref` UNIQUE khi CONFIRMED | Sales tạo phiếu, Accountant xác nhận: báo lỗi trùng | DB chốt |
| C7 | Should | `credit_request` UNIQUE 1 PENDING / đơn, 1 RAISE_LIMIT PENDING / đại lý; `approval_request` 1 PENDING / target | FE đã chặn trước RAISE và DEALER_DISCOUNT (409 `TIER_REQUEST_PENDING`, `DISCOUNT_REQUEST_PENDING`); cần mã lỗi BE (Q12) | DB chốt |
| C8 | Should | `lab_disposition.dealer_confirmed_at`, `dealer_confirm_note` | CS / Lab Leader: xác nhận đại lý đồng ý ngày giao mới sau Remake | DB chốt |
| C9 | Should | `coating_batch` (stage 3, 4: một thợ bắt đầu và kết thúc cả mẻ) | Trạm Worker: FE có "hoàn thành cả lô" (`CompleteJobDialog` batch) nhưng chưa có mã mẻ / model mẻ | DB chốt |
| C10 | Should | `stage_execution.ng_qty` (0–2), `stop_reason`, `is_rework` (dòng mới, không ghi đè) | Worker / Lab Leader stage log; FE có `ngQty`, `fastFlag` (= `is_flagged`) | DB chốt |
| C11 | Should | `qc_inspection.measured_sph / cyl / axis`, `remarks`; lịch sử không ghi đè | QC station, chi tiết JOB | DB chốt |
| C12 | Should | `production_job.attempt_no`, `attempt_type` (ORIGINAL / REMAKE / WARRANTY_REMAKE), `parent_job_id` | Chi tiết JOB (FE có `replacesJob` / `replacedBy`) | DB chốt |
| C13 | Should | **Đổi 15/11: DB bỏ `route_stage`, `production_route_id`; công đoạn theo đơn `rx_order_stage` + `coating.has_ar_coat`, xem db-v11-update-check.md.** `production_step` (bước + `std_minutes`), `route_stage`, route HC_AR (1-2-3-4-5) / COAT_ONE (1-2-3-5) | FE hardcode `STANDARD_MINUTES` theo công đoạn và luật bỏ AR theo tên lớp phủ (`coatingSkipsAr`); nên đọc từ route của `coating.production_route_id` | DB chốt |
| C14 | Should | `warranty_request.agreed_with_lab_leader`, `warranty_ticket.source` (AUTO / MANUAL) | QC bảo hành, CS ticket | DB chốt |
| C15 | Nice | `user_account.status` LOCKED, `must_change_password`, `locked_until`, `failed_login_count`; `employee.status` | System Admin (chưa làm), màn đăng nhập (đổi mật khẩu lần đầu) | DB chốt |
| C16 | Nice | `lens_product.status` (ACTIVE / HIDDEN / INACTIVE), giá NULL hiển thị "x" | Danh mục tròng, form RX | DB chốt |
| C17 | Nice | `price_list` (DRAFT / PUBLISHED / ARCHIVED), `catalog_import`, `technical_limit` | System Admin | DB chốt |
| C18 | Nice | `cannot_produce_report.suggestion`, `reason_category` (5 lý do seed) | Lab Leader "Không sản xuất được" | DB chốt |
| C19 | Nice | `auth_event` (đăng nhập, khoá, xuất file), `refresh_token` | System Admin / bảo mật | DB chốt |
| C20 | Nice | Soft delete: `rx_order.is_deleted` (chỉ Draft), `user_account.deleted_at` | FE không gọi DELETE cứng ngoài xoá nháp (hiện chưa có nút xoá nháp) | DB chốt |

**Đã khớp, không cần sửa:** id dạng number; route / key dùng `id` (đơn Draft có `orderCode = null`); tiền là số nguyên VND (mock làm tròn); `discountPercent` 2 số lẻ; `credit_limit` mặc định và `MIN_CREDIT_LIMIT` = 5.000.000 (sửa 12/11); `dealer.status`, `code_status`; MST 10 / 13 số; `branch.status`; `warranty_request.request_status` và `processing_status` (6 mã, chỉ có khi ACCEPTED); `warranty_result`; `price_type`; ngày hết bảo hành FE tự tính = ngày giao + 12 tháng; đơn bảo hành tính phí có tổng = giá chốt (sửa 12/11); `ApprovalRequestStatus`; `EyeSide` R / L; `QcGate` QC1 / QC2; ON_DELIVERING / SUCCESS.

---

## Tóm tắt

| Mức | A (FE sửa) | B (hỏi BE) | C (chưa dùng) |
|---|---|---|---|
| Blocker | 15 (A1–A14, A16) | 1 (B1) | 0 |
| Should fix | 20 | 21 | 14 |
| Nice to have | 3 | 2 | 6 |

### Câu hỏi gửi BE / nhóm

1. **Enum trạng thái đơn:** BE đổi `OrderStatusCode` theo V11 (14 mã, id theo seed V11) khi nào? FE đổi cùng commit để không lệch.
2. **Role:** BE trả role `LAB_LEADER` và tách `DEALER` / `BRANCH` đúng như seed V11? Response login có `branchId` không?
3. **Tên field DTO:** theo tên cột (`totalAmount`, `discountPct`, `jobNo`, `deliveredDate`, `proposedLimit`, `actualAmount`, `bankRef`) hay giữ tên trong api-catalog (`total`, `jobNumber`...)?
4. **Request Order Change:** dùng `recall_request` hay thêm bảng? (B1)
5. **UC-DE-13:** lưu nguồn trả đơn, bản chụp lúc trả, `changedFields` ở đâu? (B2)
6. **Ưu tiên đơn:** `is_urgent` thay danh mục ưu tiên? (B3). **GIFT:** = PERCENT 100%? (B4)
7. **DEALER_DISCOUNT:** gộp vào `NEW_DEALER_TERMS` hay thêm type? (B5)
8. **Credit / approval:** `approved_limit`, snapshot overdue / open orders, `closed_reason` có thêm cột không? (B7–B9)
9. **Payment:** chỉ lưu lần nộp chứng từ mới nhất? Lịch sử từ chối lấy từ Envers? (B10)
10. **RX:** nhiều hướng đáy prism; số lượng theo mắt; nhãn `DRILLED / NYLON / SPORT` (A8, B11, B12)
11. **Bảo hành:** lưu "đại lý từ chối giá", chế độ sản xuất, các trường QC bảo hành, nghĩa `WILL_BE_SENT`, giá trị `fault_attribution` (B13–B15)
12. **Lỗi:** mã lỗi cho optimistic lock (version lệch) và cho vi phạm UNIQUE "đã có request PENDING" là gì (409 + `code`)?
13. **Sản xuất:** DTO JOB trả trạng thái gộp hay 3 trường (job / lens / stage)? (B17; B16 đã chốt bỏ bước QC duyệt báo lỗi thợ ngày 21/11)
14. **Công nợ:** hạn nợ, số ngày quá hạn, credit status do BE tính sẵn hay FE tính? (B19)
15. **DATETIME:** Jackson trả `LocalDateTime` dạng `2026-11-13T10:20:00` (không offset) đúng không? FE sẽ hiểu là giờ VN.
16. **Tham số hệ thống:** endpoint đọc `system_parameter` cho FE (chỉ khoá cần cho UI) là gì? `DIA_MAX` có thêm không? (A25, B23)

---

## Trạng thái sau Bước 2 (14/11/2026)

Quyết định của nhóm khi duyệt: FE theo V11, không sửa BE (map tạm `services/legacyStatusMap.ts`); loại gọng theo cô My;
bỏ kiểm chiết khấu 60–65%; hạn nợ = `dueDate` của BE nếu có, không thì `deliveredDate + paymentTermDays` của đơn;
Request Order Change giữ nguyên; bảng B chỉ ghi `TODO(BE-V11)` (38 chỗ trong code).

| Commit | Nhóm | Dòng A đã sửa |
|---|---|---|
| `c2e7b77` | docs(db) | thêm `docs/db/Migrate_V11.sql` |
| `4fcecf8` | mã trạng thái / role / enum đơn kính | A1 (+ map tạm BE cũ), A2, A3, A7, A8, A9 (mã BI/BO/BU/BD; 4 thành phần đáy prism → B11), A24, A33 |
| `88b6237` | ngày giờ / tiền | A16, A17, A26, A28, A29 (NET_AMOUNT → AMOUNT; GIFT → B4), A27 một phần (mã YYMM theo giờ VN; dấu thời gian mock vẫn ISO có `Z`, FE đọc được cả hai dạng) |
| `900c9f5` | công nợ / thanh toán / phê duyệt | A4, A5, A6, A34, A36 |
| `b668ebd` | sản xuất / QC | A13, A14, A15 |
| `46a3e39` | bảo hành | A10, A11, A12 |
| `d138ff5` | tham số hệ thống | A18, A19, A20, A21, A22, A23, A25, A37, A38 |
| `6940cf5` | version / 409 | A35 (mock kiểm version ở đơn RX và approval decision; các resource khác mới có trường `version`) |
| commit cuối | TODO(BE-V11) + tài liệu | ghi chú bảng B, A30–A32 |

**Chưa sửa (ghi `TODO(BE-V11)`, chờ BE / nhóm):**
- A30 tên `total` / `discountPercent` so với cột `total_amount` / `discount_pct` (chờ Q3).
- A31 `corridor_mm` là số: form đang nhập chữ, cần chốt cách nhập trước khi đổi kiểu.
- A32 `fitting_height` theo mắt: chỉ cần khi có lớp gọi API đơn RX thật.
- A28 `warrantyPolicy.ts:98`, `labDate.ts:9`: cắt chuỗi trên giá trị DATE (`yyyy-MM-dd`), đúng, không cần sửa.
- Toàn bộ bảng B (B1–B24) và 16 câu hỏi ở trên.

**Thay đổi hành vi cần biết:** "Sắp đến ngày giao" nay là ≤ 1 ngày (DUE_SOON_DAYS seed V11, trước là 2);
hạn mức tối đa 500.000.000; tài khoản chi nhánh mang role `BRANCH`; nhóm lỗi bảo hành chọn từ G1–G8;
form RX báo lỗi SPH / CYL / ADD không theo bước 0.25, PD không theo bước 0.5, AXIS khi CYL = 0.
Version localStorage của mock: rx-orders 8, production 21, dealer-finance 6 (dữ liệu mock cũ tự về mẫu).

## Rà soát trước push (14/11/2026)

`npm test` (frontend, `node:test` qua Vite, TZ=UTC): validate bước, `dateRules` / hạn nợ quanh nửa đêm VN,
`legacyStatusMap` hai chiều, map mắt bảo hành, mã nhóm lỗi.

| Commit | Sửa |
|---|---|
| `8f550fe` | Lọc `PENDING` gửi BE cũ cả `WAITING,PENDING` (trước sót đơn `WAITING`); `warrantyEyeOf([])` báo lỗi thay vì thành `R`; `isOnStep` so theo số nguyên phần trăm; tải system-parameters lỗi có `console.warn` |
| `5376f4d` | Nhóm lỗi bảo hành dạng chữ cũ: hiển thị nguyên chữ, CS phải chọn lại G1–G8 khi sửa |

**Map trạng thái BE cũ → V11** (theo code, không theo id):

| BE cũ | V11 | Lọc V11 gửi BE cũ |
|---|---|---|
| DRAFT | DRAFT | DRAFT |
| WAITING | PENDING | `PENDING` → `WAITING,PENDING` (cặp nhiều-một duy nhất) |
| PENDING | PENDING | (như trên) |
| RETURN | RETURNED | RETURN |
| RECEIVED | RECEIVED | RECEIVED |
| WAITING_BLANK | WAITING_BLANK | WAITING_BLANK |
| WAITING_FOR_PROCESS | READY_FOR_PRODUCTION | WAITING_FOR_PROCESS |
| IN_PROCESS, READY_TO_DELIVERY, ON_DELIVERING, SUCCESS_DELIVERY, FAIL_DELIVERY | giữ nguyên | giữ nguyên |
| REJECT | REJECTED | REJECT |
| (không có) | WARRANTY_IN_PROGRESS, CANCELLED | gửi nguyên, BE cũ không có đơn nào |

Lưu ý: BE cũ lọc `/rx-orders` bằng `statusIds` (số), FE gửi `statusCodes`; lệch này có từ trước V11, chờ BE V11 (Q1).

**Resource chưa gửi `version`** (V11 có cột `version`; nếu BE bắt buộc thì các thao tác này lỗi 400/409):
- `rx_order`: gửi đơn nháp (`POST /rx-orders/{id}/submit`, form RX Dealer / Sales), lưu nháp mới tạo (không cần),
  CS trả đơn (`/return`), Lab Leader lưu setup / release / waiting-blank / cannot-produce / cancel / restore,
  Worker đóng gói `ready-to-delivery`, Request Order Change.
- `payment_request`: Dealer gửi chứng từ (`/evidence`), huỷ yêu cầu (`/cancel`).
- `credit_request`: Sales tạo yêu cầu (tạo mới, không cần); duyệt / từ chối hạn mức nếu đi đường riêng.
- `production_job`: Worker start / complete / batch, QC pass, báo lỗi (Worker & QC gửi thẳng Lab Leader); Lab Leader disposition.
- `warranty_request`: CS accept / reject / sửa (`PUT`), tròng cũ, báo giá, Dealer đồng ý giá, QC xác minh, release.
- `dealer`, `branch`: FE chưa có màn sửa (chỉ tạo), không ảnh hưởng.
Đã gửi: lưu đơn trả về + gửi lại (UC-DE-13), Giám đốc duyệt / từ chối approval request.
