# Kiểm tra FE theo DB V11 bản cập nhật 15/11/2026

Đối chiếu `docs/db/Migrate_V11.sql` bản mới (trenpt gửi 15/11) với bản cũ `c2e7b77` và với FE nhánh `longht`, entity BE trên `origin/develop` `748362c`.
Chỉ kiểm, chưa sửa code. Lần rà trước theo V11 cũ: [fe-db-v11-gap.md](fe-db-v11-gap.md); ở đây chỉ ghi chỗ mới lệch hoặc còn lệch.

## 0. DB đổi gì (diff có cấu trúc, bỏ qua khác biệt định dạng)

| Nhóm | Bản cũ | Bản mới |
|---|---|---|
| Tuyến sản xuất | `production_route` (seed `HC_AR` 1-2-3-4-5, `COAT_ONE` 1-2-3-5), `route_stage`, `coating.production_route_id`, `production_job.production_route_id` | Xoá cả 4. Thêm `rx_order_stage (rx_order_id, stage_id, set_by, set_at)`, PK (`rx_order_id`, `stage_id`): Lab Leader chọn công đoạn cho cả đơn; stage 1, 2, 3, 5 bắt buộc, stage 4 tuỳ chọn (server kiểm) |
| Lớp phủ | `coating.production_route_id` | `coating.has_ar_coat` TINYINT(1) (Coat One = 0): tick sẵn stage 4 |
| Bộ đếm mã | `order_code_sequence (yymm, last_seq)` chỉ cho đơn | `code_sequence (code_type, period, last_seq)`, `code_type` ∈ ORDER, CR, AP, PR, WT, WR, SH, HC, AR; `period` = YYMM, riêng HC / AR = YYMMDD |
| CHECK định dạng mã (mới) | không có | `credit_request.request_code` `^CR-[0-9]{4}-[0-9]{3,}$`; `approval_request` `^AP-…`; `payment_request` `^PR-…`; `transfer_content` `^PR[0-9]{7,} [A-Za-z0-9]+$`; `delivery.shipment_no` `^SH-…`; `warranty_ticket.ticket_code` `^WT-…`; `warranty_request.request_code` `^WR-…`; `coating_batch.batch_code` `^(HC\|AR)-[0-9]{6}-[0-9]{2,}$` |
| Đơn | | `rx_order.lw_code` VARCHAR(100) NULL: snapshot `lens_product.lw_name`, "shown to the order checker" |
| Tổng | 61 + 4 bảng, 144 FK, 107 CHECK | 60 + 4 bảng, 142 FK, 117 CHECK |

Không đổi: các bảng còn lại, enum trong CHECK, NOT NULL / NULL, độ dài VARCHAR, DECIMAL, seed role / trạng thái / tham số / công đoạn / nhóm lỗi. Seed `coating` giữ 5 dòng (đổi cột route → `has_ar_coat`).

## A. FE phải sửa

Mức: **Blocker** = màn chính sai mô hình / BE sẽ từ chối; **Should** = lệch dữ liệu, BE trả lỗi hoặc thiếu thông tin; **Nice** = mock / tài liệu / FE chặt hơn DB.

### A1. Tuyến → công đoạn theo đơn

| file:line | Hiện tại | DB mới | Cách sửa | Mức |
|---|---|---|---|---|
| `frontend/src/types/production.ts:108-118` `ProductionSetupItemDraft.stageIds` | Công đoạn chọn **theo từng cặp tròng (JOB)** | `rx_order_stage` theo **đơn** | Bỏ `stageIds` khỏi item; thêm `stageIds: number[]` cấp đơn vào `SaveProductionSetupRequest` (`:143`) và `ProductionSetupResponse` (`:128`, kèm `draft`). Thêm `hasArCoat` theo item để tính gợi ý | Blocker |
| `frontend/src/types/production.ts:94`, `:329` `skipArCoat` | Suy từ tên lớp phủ | `coating.has_ar_coat` | Đổi thành `hasArCoat: boolean` (ngược nghĩa) trong `ProductionSetupItemResponse`, `JobDetailResponse` | Should |
| `frontend/src/types/production.ts:186-200` `ProductionRouteResponse`, `SaveProductionRouteRequest` | Mẫu tuyến (code, name, stageIds, coatings) | Không còn bảng | Xoá 2 type | Blocker |
| `frontend/src/types/production.ts:334` `JobDetailResponse.routeStageIds` | Tuyến của JOB | Công đoạn của đơn chứa JOB | Đổi tên `orderStageIds` (hoặc theo DTO BE); nghĩa: `rx_order_stage` của đơn | Should |
| `frontend/src/types/quality.ts:150`, `:158` `skipArCoat`, `routeStageIds` (báo lỗi cho Lab Leader) | Như trên | Như trên | Như trên | Should |
| `frontend/src/types/quality.ts:196-197` `DispositionRequest.stageIds` (REMAKE) | Lab Leader chọn tuyến cho JOB làm lại | `lab_disposition` không có cột công đoạn; JOB làm lại theo `rx_order_stage` của đơn | Bỏ `stageIds` khỏi request REMAKE | Blocker |
| `frontend/src/types/catalog.ts:20` `coatings: (NamedRef & { routeId })[]` | Lớp phủ gắn tuyến | `has_ar_coat` | Đổi `routeId` → `hasArCoat: boolean` | Should |
| `frontend/src/domains/production/api/productionApi.ts:73-80` `getRoutes`, `createRoute`, `updateRoute`, `setRouteActive` | 4 endpoint `/production-routes` (BE-MISSING) | Không còn dữ liệu | Xoá 4 hàm + dòng trạng thái. Nếu Admin cần sửa `has_ar_coat` thì thêm hàm theo endpoint BE (xem D2) | Blocker |
| `frontend/src/domains/production/hooks/useProductionConfig.ts:8-34` | `useProductionRoutes`, `useSaveRoute`, `useSetRouteActive` | | Xoá | Blocker |
| `frontend/src/domains/production/pages/ProductionConfigPage.tsx:21-93`, `:140-180` (UC-SA-15) | Tab "Tuyến sản xuất": bảng tuyến, `RouteDialog` (mã, tên, công đoạn, lớp phủ dùng tuyến), bật / tắt | Không còn tuyến | Bỏ tab và `RouteDialog`; màn còn "Công đoạn và bước". Tuỳ D2: thêm khối "Lớp phủ có AR" (bật / tắt `has_ar_coat`) | Blocker |
| `frontend/src/domains/production/components/RouteEditor.tsx` (cả file) | Chọn công đoạn cho một JOB, gợi ý theo lớp phủ | Chọn cho cả đơn | Đổi thành `OrderStageEditor`: 5 công đoạn, 1/2/3/5 khoá tick (bắt buộc), chỉ 4 bật / tắt; gợi ý stage 4 = có item `hasArCoat` (xem D1); nhãn "Công đoạn của đơn" | Blocker |
| `frontend/src/domains/production/constants/productionRoute.ts:19-35` `suggestRoute`, `sameRoute` | Gợi ý tuyến theo `skipArCoat` | | Đổi tên file `orderStages.ts`; `REQUIRED_STAGE_CODES = [PREPARATION, SURFACE, HARD_COAT, PRINTING_PACKING]`, `OPTIONAL_STAGE_CODES = [AR_COAT]`; `suggestStages(stages, items)` | Should |
| `frontend/src/roles/lab-lead/components/SetupItemCard.tsx:123` | `RouteEditor` trong từng thẻ cặp tròng | | Bỏ khỏi thẻ item; đặt một `OrderStageEditor` ở đầu trang thiết lập | Blocker |
| `frontend/src/roles/lab-lead/pages/OrderSetupPage.tsx:26`, `:73` | Khởi tạo `stageIds` mỗi item bằng `suggestRoute` | | Khởi tạo `stageIds` cấp đơn một lần | Blocker |
| `frontend/src/domains/production/utils/setupValidation.ts:47`, `:81` | Lỗi `stageIds` theo item, key `routeRequired` / `routeInvalid` | | Kiểm cấp đơn: đủ 1, 2, 3, 5; map lỗi field `stageIds` của server | Should |
| `frontend/src/roles/lab-lead/components/DispositionDialog.tsx:9-10`, `:58-71`, `:138-139` | REMAKE: chọn tuyến cho JOB mới | JOB làm lại theo công đoạn đơn | Bỏ `RouteEditor` và lỗi `route`; REWORK vẫn chọn `return_stage_id` (`:52` lọc theo `orderStageIds`) | Blocker |
| `frontend/src/roles/qc/pages/QcStationPage.tsx:100` | Lọc công đoạn chịu trách nhiệm theo `routeStageIds` | | Theo `orderStageIds` | Should |
| `frontend/src/domains/production/components/JobDetailPanel.tsx:13-54` | "Tuyến công đoạn" của JOB | | Đổi nhãn "Công đoạn của đơn"; dữ liệu `orderStageIds` | Should |
| `frontend/src/services/mock/mockProduction.ts:67` `coatingSkipsAr` (so tên "coat one") | | `has_ar_coat` | Mock đọc cờ `hasArCoat` của lớp phủ (seed), bỏ so tên | Should |
| `frontend/src/services/mock/mockProduction.ts:379-389`, `:399` | `SETUP_INCOMPLETE`, lỗi "Select a valid route." theo item, JOB đi theo tuyến riêng | | Kiểm `stageIds` cấp đơn (đủ 1, 2, 3, 5; 4 tuỳ chọn); lưu `order.stageIds`; mọi JOB dùng chung | Blocker |
| `frontend/src/services/mock/mockProduction.ts:716`, `:783`, `:873`, `:920-922`, `:942` | Remake / bảo hành tự gợi ý tuyến; `routeStageIds: job.stageIds` | | JOB lấy công đoạn từ đơn; bỏ lỗi "Select a valid route." của REMAKE | Should |
| `frontend/src/services/mock/mockAdmin.ts:780-872` | CRUD `/production-routes`, `ROUTE_IN_USE`, gắn lớp phủ vào tuyến | | Xoá phần route; giữ stage / step | Should |
| `frontend/src/services/mock/mockAdminSeed.ts:118-121` `COATING_SEED` | `routeId`; tên `Hydro Crystal` | Seed `has_ar_coat`; tên `HYD Crystal` | `{ id, name, hasArCoat }`, tên theo seed DB | Should |
| `frontend/src/services/mock/mockAdminSeed.ts:225-232` `MockRoute`, `ROUTE_SEED` | | | Xoá | Should |
| `frontend/src/services/mockDomains.ts:25`, `services/mockDomains.cases.json` | `production-routes` trong regex domain và ca test | | Bỏ `production-routes` | Nice |
| `frontend/src/constants/queryKeys.ts:54` `production.routes` | | | Xoá | Nice |
| `frontend/src/locales/{vi,en}/common.json:50` `SETUP_INCOMPLETE` | "…số JOB, phôi và tuyến…" | | "…số JOB, phôi cho mọi cặp tròng và công đoạn của đơn" | Should |
| `frontend/src/locales/{vi,en}/common.json:87` `ROUTE_IN_USE` | Mã lỗi tuyến | Không còn | Xoá key | Nice |
| `frontend/src/locales/vi/admin.json:183-184`, `:463-489` (+ en), `locales/vi/navigation.json:37` | "Công đoạn và tuyến", tab / form tuyến | | Đổi "Công đoạn sản xuất"; xoá key `routes*`, `addRoute`, `editRoute`, `coatings`, `coatingHint` | Should |
| `frontend/src/locales/{vi,en}/production.json:116`, `:139-…` (`route.*`), `:199`, `:367`, `:426-433`; `locales/{vi,en}/quality.json:131` | "Tuyến công đoạn", "Dùng tuyến gợi ý", `routeRequired` | | Đổi sang "công đoạn của đơn"; bỏ khoá REMAKE `routeRequired` | Should |
| `docs/api-catalog.md:136-139` | 4 dòng `/production-routes` | | Xoá; sửa dòng `production-setup` / `release` (`stageIds` cấp đơn), dòng disposition (REMAKE không gửi `stageIds`), `GET /jobs/{id}` (`orderStageIds`, `hasArCoat`) | Should |
| `docs/api-examples/production.md:135`, `:1115-1300`, `:1325`; `quality.md:261`, `:358`, `:466`, `:568`, `:628`; `report.md:69` | Ví dụ route, `routeStageIds` | | Sinh lại sau khi sửa mock (script `examples.mjs`) | Nice |
| `docs/fe-db-v11-gap.md:129` (C13), `docs/business/00-quyet-dinh-moi-nhat.md`, `docs/architecture.md` | Nhắc `route_stage`, `production_route_id` | | Cập nhật theo mô hình mới | Nice |

### A2. Định dạng mã (mock / seed / api-examples)

| file:line | Hiện tại | DB mới | Cách sửa | Mức |
|---|---|---|---|---|
| `frontend/src/services/mock/mockDealerFinance.ts:464`, `:711`; `mockFinanceSeed.ts:162-183` | Credit request `HM-2611-005` | `CR-YYMM-Seq` | `code('CR', …)`; seed `CR-2611-005`… | Should |
| `frontend/src/services/mock/mockDealerFinance.ts:292`, `:485`, `:679`; `mockFinanceSeed.ts:192-249` | Approval request `CK-2611-002` | `AP-YYMM-Seq` (CHECK). BE `CodeType.AP` đang in `AR-` (xem C1) | `code('AP', …)`; seed `AP-…` | Should |
| `frontend/src/services/mock/mockDealerFinance.ts:383`; `mockFinanceSeed.ts:138-143` | Payment request `YC-2611-016` | `PR-YYMM-Seq` | `code('PR', …)`; seed `PR-…` | Should |
| `frontend/src/services/mock/mockDealerFinance.ts:386`; `mockFinanceSeed.ts:130` | `transferContent` = `YC-2611-016 41001 THANH TOAN CONG NO` | `PR{YYMM}{Seq} {DealerCode}`, chỉ chữ / số / 1 khoảng trắng, vd `PR2611016 41001` | Sinh `PR${yymm}${seq} ${dealerCode}`; bỏ "THANH TOAN CONG NO" | Should |
| `frontend/src/services/mock/mockWarrantySeed.ts:77-82`; `mockWarranty.ts:274`; `mockFinanceSeed.ts:214`, `:220`, `:251` | Ticket `TK-0115` (theo id đơn) | `WT-YYMM-Seq` | Sinh `WT-${yymm}-${seq3}`; seed `WT-2611-001`… | Should |
| `frontend/src/services/mock/mockProduction.ts:295`; `types/order.ts:327` `deliveryCode` | `GH-{orderCode}` | `delivery.shipment_no` `SH-YYMM-Seq` | Mock sinh `SH-…`; ghi `deliveryCode` ↔ `shipment_no` trong mapper khi nối BE | Should |
| `frontend/src/services/mock/mockWarranty.ts:561`, seed `WR-2611-…` | `WR-YYMM-Seq` | Khớp | - | - |
| Mẻ phủ (`jobApi.batchStart` / `batchComplete`) | FE không hiển thị mã mẻ | `HC-YYMMDD-NN`, `AR-YYMMDD-NN` | Không có gì sai; nếu BE trả `batchCode` thì hiện ở trạm (xem D5) | Nice |
| `docs/api-examples/finance.md:36`, `:90`, `:198`, `:211`, `:256`, `:269`, `:457-517`; `dealer.md:390`; `warranty.md:42`, `:103`, `:442`, `:475` | `HM-`, `CK-`, `YC-`, `TK-` | | Sinh lại sau khi sửa mock | Nice |
| `frontend/src/roles/director/README.md:17-19` | Ví dụ `CK-2611-…` | | Đổi `AP-…` | Nice |
| `docs/code-rules.md:11`, `:29-30` | Phiếu duyệt in `AR-{YYMM}-{Seq}` | CHECK `^AP-` | Sửa thành `AP-` sau khi trenpt sửa `CodeType` (C1); file này của BE, báo trenpt | Should |

### A3. `rx_order.lw_code`

| file:line | Hiện tại | DB mới | Cách sửa | Mức |
|---|---|---|---|---|
| `frontend/src/types/order.ts:261` `RxOrderResponse` | Không có `lwCode` | `rx_order.lw_code` VARCHAR(100) NULL | Thêm `lwCode?: string \| null` (optional tới khi BE trả) | Should |
| `frontend/src/domains/order/pages/OrderDetailPage.tsx` (CS dùng màn này, `roles/cs/routes.ts:13`) | Không hiển thị | "shown to the order checker" (CS duyệt đơn, UC-CS-01) | Hiện "Mã LensWare" ở khối thông tin đơn, chỉ cho role nhà máy (CS, Lab Leader); đại lý không thấy | Should |
| `frontend/src/types/production.ts:128` `ProductionSetupResponse` (Lab Leader: chi tiết đơn + thiết lập dùng chung type này) | Không có | | Thêm `lwCode`; hiện ở `LabOrderDetailPage` và `OrderSetupPage` | Should |
| Mock `mockProduction` / `mockRxOrder` | Không có | | Điền từ `lens.lwName` của item đầu (xem D3) | Nice |

### A4. Rà lại theo DB (chỉ chỗ lệch)

Enum (đối chiếu CHECK), 14 trạng thái đơn (`ORDER_STATUS_ID`, `constants/orderRules.ts:12-15`), 10 role, tiền số nguyên, DATE / DATETIME, bước 0.25, axis 0–180 (axis rỗng khi CYL = 0), prism + base đi cặp, PD bước 0.5, MST 10 / 13 số (`dealerPolicy.ts:5`), file ≤ 10 MB (`systemParams.ts:26`, `catalogPolicy.ts:17`), lý do không sản xuất ≥ 20 ký tự (`productionRules.ts:82`): **khớp**, không đổi so với lần rà trước.

Lệch độ dài chuỗi (maxLength form ↔ VARCHAR):

| file:line | Hiện tại | DB | Cách sửa | Mức |
|---|---|---|---|---|
| `frontend/src/domains/order/pages/RxOrderFormPage.tsx:213` tên khách | `maxLength={255}` | `rx_order.customer_name` VARCHAR(100) | 100 | Should |
| `frontend/src/domains/order/pages/RxOrderFormPage.tsx:261` ghi chú đơn | Không giới hạn | `rx_order.note` VARCHAR(500) | `maxLength={500}` | Should |
| `frontend/src/domains/order/pages/RxOrderFormPage.tsx:221` SĐT (báo lỗi field `customer_phone`) | `maxLength={20}` | `customer_phone` VARCHAR(15) | 15 | Nice |
| `frontend/src/domains/order/components/RxAdditionalServices.tsx:34` màu tráng | `maxLength={100}` | `order_item.tint_color` VARCHAR(50) | 50 | Should |
| `frontend/src/domains/dealer/utils/accountValidation.ts:19` (`DEALER_TEXT_MAX = 255` cho mọi ô) | 255 | `dealer.name` / `branch.name` 150, `contact_person` / `receiver_name` / `email` 100, `phone` 15, `address` 255 | Giới hạn theo từng field (map `FIELD_MAX`) | Should |
| `frontend/src/roles/lab-lead/components/DispositionDialog.tsx:134` số JOB làm lại | `maxLength={30}` | `production_job.job_no` VARCHAR(20) | 20 | Nice |
| `frontend/src/constants/orderRules.ts:44` `DISCOUNT_REASON_MAX = 255` | 255 | `rx_order.hold_reason` VARCHAR(500) | FE chặt hơn DB; giữ hoặc nâng 500 | Nice |
| `frontend/src/domains/production/constants/labLeaderPolicy.ts:13` `REASON_MAX_LENGTH = 255` (giải thích không sản xuất) | 255 | `cannot_produce_report.explanation` VARCHAR(500) | FE chặt hơn; giữ (`// PENDING` B0) | Nice |
| `frontend/src/domains/quality/constants/qcPolicy.ts:21` `MEASUREMENTS_MAX_LENGTH = 255` | 255 | `qc_inspection.remarks` VARCHAR(500) | FE chặt hơn | Nice |
| `frontend/src/constants/warrantyRules.ts:42` `WARRANTY_TEXT_MAX = 255` cho mô tả | 255 | `warranty_request.description` / `qc_conclusion` VARCHAR(500) | FE chặt hơn | Nice |

Còn mở từ lần trước, DB mới vẫn không có (không tính là mới): `corridor_mm` TINYINT (form nhập chữ, gap A31); `discount_input` GIFT; `approval_request.request_type` DEALER_DISCOUNT; xoá mềm `warranty_ticket` (G14 cũ).

## B. Màn hình / luồng bị ảnh hưởng nghiệp vụ

| Màn | Role | Thay đổi |
|---|---|---|
| Thiết lập sản xuất (`OrderSetupPage`, `SetupItemCard`) UC-LL-01 | Lab Leader | Chọn công đoạn **một lần cho cả đơn** ở đầu trang (1, 2, 3, 5 khoá bắt buộc, 4 tick sẵn theo lớp phủ). Thẻ từng cặp tròng chỉ còn số JOB, phôi, base, DIA. Lưu nháp / phát lệnh gửi `stageIds` cấp đơn |
| Quyết định lỗi (`DispositionDialog`) UC-LL-08 | Lab Leader | REMAKE không chọn tuyến nữa: JOB mới đi theo công đoạn của đơn. REWORK vẫn chọn công đoạn quay lại (Surface / Hard Coat) trong công đoạn của đơn |
| Chi tiết đơn Lab (`LabOrderDetailPage`), chi tiết JOB (`JobDetailPanel`) UC-LL-07, UC-QC-03 | Lab Leader, QC | Tiến độ hiện theo "công đoạn của đơn"; thêm mã LensWare (`lw_code`) |
| Trạm QC (`QcStationPage`) UC-QC-02 | QC | Danh sách công đoạn chịu trách nhiệm lấy từ công đoạn của đơn |
| Trạm Worker (mẻ phủ stage 3, 4) | Worker | Đơn bỏ stage 4 thì JOB đi thẳng 3 → 5 (giống Coat One trước đây, nhưng nay do Lab Leader chọn cho cả đơn) |
| Công đoạn và tuyến (`ProductionConfigPage`) UC-SA-15 | Admin, Lab Leader | Bỏ tab "Tuyến sản xuất" (thêm / sửa / bật tắt tuyến, gắn lớp phủ). Còn "Công đoạn và bước". Cờ "Lớp phủ có AR" (`has_ar_coat`): chỗ sửa chưa rõ (D2). Menu đổi tên |
| Danh mục tròng Admin (`ProductCatalogPage`) | Admin | Thuộc tính lớp phủ không còn `routeId` |
| Chi tiết đơn (`OrderDetailPage`) UC-CS-01 | CS | Thêm "Mã LensWare" (`lw_code`) cho người kiểm đơn |
| Bảo hành làm lại (release) UC-CS-14 | CS, Lab Leader | JOB `WARRANTY_REMAKE` theo công đoạn của đơn nào (D4) |
| Công nợ, phiếu thanh toán, duyệt, bảo hành, giao hàng | Sales, Accountant, Director, CS, Dealer | Chỉ đổi định dạng mã trên mock (CR / AP / PR / WT / SH, nội dung chuyển khoản `PR2611016 41001`). Màn không đổi |

## C. Entity BE lệch SQL (develop `748362c`, để báo trenpt)

Develop đã theo SQL mới: có `RxOrderStage` + `RxOrderStageId`, `CodeSequence` + `CodeSequenceId`, `Coating.hasArCoat`, `RxOrder.lwCode`; đã xoá `ProductionRoute`, `RouteStage`, `ProductionJob.productionRoute`. Script so 64 bảng: tên bảng, tên cột, NOT NULL, độ dài VARCHAR, DECIMAL, enum Java ↔ CHECK đều khớp. Còn:

| # | Chỗ | Lệch | Đề xuất |
|---|---|---|---|
| C1 | `entity/enums/CodeType.java`: `AP("AR", "yyMM", 3)` | In tiền tố `AR-` cho phiếu duyệt, nhưng CHECK `chk_approval_request_code_format` = `^AP-[0-9]{4}-[0-9]{3,}$` → insert phiếu duyệt Giám đốc sẽ lỗi trên MySQL. `docs/code-rules.md:11`, `:29-30` cũng ghi `AR-` | Đổi prefix `AP` → `"AP"`, sửa code-rules (khoá `AP` và `AR` nay không trùng tiền tố) |
| C2 | Các cột GENERATED (`credit_request.pending_order_key`, `pending_raise_key`, `approval_request.target_key`, `payment_request.confirmed_ref_key`, `recall_request.pending_key`, `warranty_request.open_key`, `production_job.active_job_key`, `sales_assignment.current_flag`, `catalog_import.current_flag`, `technical_limit.design_key`, `active_key`, `additional_service.mandatory_flag`) | Không có trong entity: đúng (MySQL tự tính). Nhưng `./mvnw test` tạo bảng H2 từ entity nên **không có các UNIQUE "một bản ghi đang chờ"**; test không bắt được trùng | Service tự kiểm trùng trước khi lưu (409), không dựa vào UNIQUE; hoặc test chạy trên MySQL / Testcontainers |
| C3 | `rx_order_stage` | Luật "1, 2, 3, 5 bắt buộc, 4 tuỳ chọn" chỉ nằm trong comment (server kiểm) | Nhắc khi làm endpoint thiết lập / phát lệnh: kiểm ở service, trả lỗi field `stageIds` |
| C4 | `role_permission` | Không có entity riêng (dùng `@JoinTable` trong `Role.permissions`): đúng | - |

## Báo trenpt

(a) **`CodeType.AP` in `AR-` thay vì `AP-`.** CHECK `chk_approval_request_code_format` = `^AP-[0-9]{4}-[0-9]{3,}$`, nên lưu phiếu duyệt Giám đốc sẽ lỗi trên MySQL. `docs/code-rules.md:11`, `:29-30` cũng ghi `AR-{YYMM}-{Seq}`. Đề xuất: `AP("AP", "yyMM", 3)` và sửa code-rules.

(b) **Quyết định 14/11: LW code là mã sản phẩm.** Đổi `lens_product.lw_name` → `lw_code` VARCHAR(20) (vd `PV5UWW`), bỏ `rx_order.lw_code`. Đơn nhiều dòng tròng thì mỗi dòng có LW code riêng (hiện cạnh độ R / L ở chi tiết đơn của Lab và CS). Nếu cần giữ snapshot lúc đặt thì đặt ở `order_item`, không ở `rx_order`.

(c) **Quyết định 15/11 (cô My): một đơn tối đa 3 cặp.** Bỏ `order_item.quantity` (mỗi dòng là 1 cặp hoặc 1 mắt theo `pair_type`), thêm CHECK `line_no BETWEEN 1 AND 3`. Server trả MSG-CM-41 khi vượt.

(d) **Công đoạn theo đơn khi đơn có nhiều loại lớp phủ.** `rx_order_stage` áp cho cả đơn; đơn có dòng Coat One lẫn dòng có AR thì không tách được công đoạn 4 theo dòng. FE tạm: tick sẵn stage 4 nếu có ≥ 1 dòng `has_ar_coat = 1` và hiện cảnh báo, `TODO(CHECK)` chờ chú Thế Anh. Nếu nhà máy cần tách thì phải đổi sang `order_item_stage`.

(e) **GBR-LL-10: đổi công đoạn của đơn đến khi chưa JOB nào bắt đầu công đoạn 1, kể cả sau khi phát lệnh.** BE kiểm ở service
(409 khi đã có JOB bắt đầu công đoạn 1) và cần endpoint sửa `rx_order_stage` cho đơn đã phát lệnh. FE hiện chỉ cho đổi trên màn
thiết lập, trước khi phát lệnh; màn đổi sau phát lệnh để sau, mức **Nice**.

(f) **Đề xuất: đơn "-BH" (và đơn bảo hành tính phí) chép công đoạn từ đơn gốc** khi phát lệnh bảo hành, thay vì Trưởng lab đặt lại.
`PENDING`, hỏi trenpt. Mock hiện gán công đoạn gợi ý theo lớp phủ cho đơn mới.

## Quyết định 15/11 (đã duyệt báo cáo)

- Công đoạn 1, 2, 3, 5 luôn có và khoá; công đoạn 4 tick sẵn nếu có ≥ 1 dòng `hasArCoat`, Trưởng lab đổi được (GBR-LL-10). Đơn lẫn lớp phủ: cảnh báo, `TODO(CHECK)`.
- Chỉ đổi công đoạn khi chưa JOB nào của đơn bắt đầu công đoạn 1.
- JOB làm lại / làm lại bảo hành trên đơn gốc theo công đoạn của đơn gốc; đơn "-BH" đặt công đoạn như đơn thường.
- `hasArCoat`: FE chỉ đọc.
- LW code theo từng dòng tròng (D3 ở trên đã trả lời bằng (b)).
- Đơn tối đa 3 cặp; bỏ số lượng theo dòng.

## D. Câu hỏi

0. **Hỏi DN (chú Thế Anh):** thực tế có đơn lẫn dòng Coat One (không AR) và dòng có AR không? Nếu có thì một bộ công đoạn cho cả
   đơn không đủ, cần `order_item_stage` (công đoạn theo từng dòng) thay `rx_order_stage`. FE đang cảnh báo và để `TODO(CHECK)`.

1. **Gợi ý stage 4 khi đơn có nhiều lớp phủ:** một đơn có thể có nhiều dòng tròng khác lớp phủ (vd 1 dòng Coat One, 1 dòng HYD Crystal). `rx_order_stage` theo đơn nên mọi JOB cùng công đoạn. Gợi ý: tick stage 4 nếu **có ít nhất một** item `has_ar_coat = 1`? Khi đó tròng Coat One có đi qua AR không, hay Lab phải tách đơn?
2. **Ai sửa `coating.has_ar_coat`:** Admin ở màn nào (danh mục tròng / UC-SA-15) và endpoint nào? Hay chỉ seed + import FILE-01?
3. **`rx_order.lw_code` một giá trị cho cả đơn:** đơn nhiều dòng tròng khác sản phẩm thì `lw_code` lấy của dòng nào? Có cần `order_item.lw_code` thay vì `rx_order`? Ai thấy (CS, Lab Leader; đại lý không)?
4. **JOB bảo hành / làm lại:** `WARRANTY_REMAKE` và đơn "-BH" đi theo `rx_order_stage` của đơn gốc hay của đơn "-BH"? Lab Leader có được đổi công đoạn khi phát lệnh bảo hành không?
5. **Mã mẻ phủ:** API batch-start trả `batchCode` (`HC-261115-01`) để trạm hiển thị không?
6. **Sửa công đoạn sau khi phát lệnh:** `rx_order_stage` có được sửa khi đơn đã In Process (vd bỏ AR giữa chừng) không, hay khoá sau release?
7. **Lỗi mới:** BE trả mã gì khi thiếu stage bắt buộc (`VALIDATION_FAILED` với field `stageIds`, hay mã riêng)? FE sẽ bỏ `ROUTE_IN_USE`; `SETUP_INCOMPLETE` còn dùng không?

## Trạng thái sau khi sửa (15/11/2026)

| Nhóm | Commit | Đã làm | Còn lại |
|---|---|---|---|
| A1 Công đoạn theo đơn | `2053458` | Type thiết lập (`stageIds` cấp đơn, `hasArCoat`, `orderStageIds`), `OrderStageEditor` (1, 2, 3, 5 khoá; 4 tick sẵn; cảnh báo lẫn lớp phủ), REMAKE không chọn tuyến, bỏ tab Tuyến + 4 hàm `/production-routes` + `ROUTE_IN_USE`, mock, i18n, docs | Đổi công đoạn sau khi phát lệnh (GBR-LL-10, xem (e)): chưa có màn, mức Nice. Đơn "-BH" trong mock được tạo thẳng Ready for production nên nhận công đoạn gợi ý (`PENDING`, đề xuất chép từ đơn gốc, xem (f)) |
| A2 Mã | `0c1a2ca` | CR / AP / PR / WT / SH, nội dung chuyển khoản, mẻ phủ HC / AR (`batchCode`, PENDING BE DTO); sinh lại api-examples | Trạm Worker chưa hiển thị `batchCode` |
| A3 LW code | `2695da2` | Theo từng dòng tròng (`lwCode`), chi tiết đơn CS và Lab; đại lý không nhận | TODO(BE): (b) ở mục Báo trenpt |
| Đơn ≤ 3 cặp | `d03a177` | Nút Thêm cặp chặn ở 3 + toast MSG-CM-41; mock 400; mỗi mắt 0 / 1, gửi `pairType` | Cột "SL" vẫn hiện (0 / 1) ở form và bảng mắt |
| A4 Độ dài | `91718d4` | Tên khách 100, SĐT 15, ghi chú 500, màu nhuộm 50, đại lý / chi nhánh theo cột, số JOB 20 | Các ô FE chặt hơn DB (lý do 255 so với 500) giữ nguyên |
