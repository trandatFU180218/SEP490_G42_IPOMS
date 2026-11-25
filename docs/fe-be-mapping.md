# Đối chiếu FE ↔ BE develop

Bảng sinh từ dòng comment trạng thái trên mỗi hàm service (`frontend/src/domains/*/api`), là nguồn duy nhất: sửa trạng thái
ở comment rồi sinh lại bảng (cách làm: [api-wiring-guide.md](api-wiring-guide.md) § Quy trình). BE đối chiếu: `origin/develop`
`5a81511` (AuthController, DealerController, LensProductController, AdditionalServiceController). Ví dụ JSON từng endpoint: [api-examples/](api-examples/README.md).
BE thiết kế API; type FE chỉ để tham khảo. Gợi ý cho BE (dữ liệu màn hình FE cần): [be-missing-for-review.md](be-missing-for-review.md).

## Tóm tắt (21/11/2026, longht sau merge develop 3abe8a3, DB từ docker/init-db 01→09)

| | Số hàm |
|---|---|
| Hàm service (`domains/*/api`, mỗi endpoint một hàm) | 149 |
| KHỚP BE | 105 |
| BE THIẾU FIELD (endpoint có, FE giữ field optional) | 11 |
| LỆCH BE (BE có endpoint nhưng path / field khác; chờ nối theo wire-api) | 0 |
| BE-MISSING (chưa có endpoint; FE chạy mock) | 33 |

24/11 (longht, BE develop `98fecdc`): `jobApi.getJobs`, `jobApi.getJob` → KHỚP BE (`lenses[]`, `blankCode` của dattt fea4a17; FE không đổi type / mapper). `/employees/lookup?department=PRODUCTION`, QC `request-physical-lens` do dattt nối (fea4a17, 9742d5a); `/catalog/attributes`, `/roles` (`assignedUsers`) do thanglm nối (91239a1). Bảng đếm ở trên chưa tính lại.

21/11 (longht, BE develop `3abe8a3`): nối account, finance (thanh toán, yêu cầu tín dụng, đổi Sales phụ trách), report (dashboard, thống kê sản xuất), catalog Admin (bảng giá, giới hạn kỹ thuật, dịch vụ thêm, sản phẩm tròng), thêm bước công đoạn, QC xác nhận / bác báo lỗi. Mapper trong `domains/*/mappers`; lỗi BE thấy khi chạy thử ở [be-missing-for-review.md](be-missing-for-review.md) § G.

17/11 (longht, nối thêm theo BE develop `634b9c8`): `reportApi.getWorkerStatistics`, `productionApi.updateStep`, `setStepActive`,
`updateSystemParameter` → KHỚP BE; `accountApi.getEmployees` → BE THIẾU FIELD (`linkedUser`; lọc keyword / position / role và chia trang
ở mapper `domains/account/mappers/employeeMapper.ts`). Domain `account`, `report` thôi mock; path BE chưa có nằm trong `BE_MISSING`
(dòng có method: `POST /employees`, `PUT /employees/{id}`). Nghiệp vụ BE còn thiếu (phân quyền, version, validate): `TODO(BE-BUSINESS)`.

17/11 (longht, nối production / quality với BE develop `4ace2cb`, chạy demo local, xem `docs/demo-data-setup.md`): 28 hàm từ BE-MISSING sang KHỚP BE /
BE THIẾU FIELD. Bộ API dùng: `/jobs/*`, `/defect-reports/*`, `/rx-orders/{id}/production-setup|release|waiting-blank|cannot-produce|ready-to-delivery`,
`/catalog/*`. Không dùng `/station/*`, `/qc/*`, `/coating-batches/*`, `/production-jobs/*`. Nghiệp vụ BE còn lệch: `TODO(BE-BUSINESS)` trên hàm
và `docs/notes-for-trenpt-be-local.md`.

17/11 (longht, LL / Thợ / QC / Giám đốc / Kế toán theo DB V11 bản gộp + V12): thêm `productionApi.getLabOrders` (KHỚP BE),
`productionApi.getPackingOrders` (BE THIẾU FIELD `pendingLenses`); `orderApi.getPhoto` (minhpd) dùng chung cho Lab, BE chưa cho LAB_LEADER / QC.
Body đổi (vẫn BE-MISSING, chưa nối): `jobApi.complete` không body (server tự tính NG), `jobApi.batchComplete` chỉ `jobIds[]`,
`jobApi.qcPass` nhận `QcInspectionRequest` (kết quả từng mắt), `defectApi.reportDefect` của QC kèm `inspection`. BE còn bộ API
song song `/qc/inspections`, `/qc/dispositions`, `/station/*`: chờ BE chọn bộ chính (be-missing § G mục 23 (a)).

17/11 (tối): theo BE 5266d7f / a367ec6 / 7e13e69: lăng kính 4 cột đáy, Sales phụ trách từ `/dealers/me`, địa chỉ, màu tráng gương (cờ `mirrorCoating`, 422 `MIRROR_COLOR_REQUIRED`), ảnh đơn (3 hàm mới); danh sách đơn KHỚP BE.

17/11: nối đơn RX (tạo nháp, sửa nháp, gửi nháp, gửi đơn mới, xoá nháp, chi tiết: KHỚP BE, chi tiết đủ trường từ BE `3cd1131`; danh sách: BE THIẾU FIELD). Các path đơn BE chưa có (CS nhận / trả / từ chối, thu hồi, gửi lại đơn bị trả, xuất file, giao hàng của đơn) vẫn chạy mock qua `BE_MISSING` trong `services/mockDomains.ts`.

16/11: catalog nối `GET /lens-products`, `GET /additional-services` theo BE (2 hàm LỆCH → BE THIẾU FIELD); bản Admin tách thành
`getLensProductsAdmin`, `getServicesAdmin` (giữ path `/catalog/...`, BE-MISSING); thêm 5 hàm `dashboardApi` (UC-DR-01…04, BE-MISSING).

Trước Bước 2 có 143 hàm, trong đó 6 endpoint có 2–3 hàm. Nay đã gộp: `GET /rx-orders` → `orderApi.getOrders`
(Lab Leader / đóng gói đọc qua mapper), `GET /catalog/defect-codes`, `GET /employees`, và 3 endpoint catalog dùng chung cho
form đơn và màn Admin (tham số filter).

## Bảng theo domain

### account

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `accountApi.getUsers` | `GET /api/v1/users` | BE THIẾU FIELD: lastLoginAt, employee.department; filter employeeId | UC-SA-02 |
| `accountApi.getUser` | `GET /api/v1/users/{id}` | KHỚP BE (BE THIẾU FIELD: lastLoginAt, employee.department) | UC-SA-02 |
| `accountApi.createUser` | `POST /api/v1/users` | KHỚP BE (BE THIẾU FIELD: temporaryPassword; nhóm chốt 25/11 không gửi email, mật khẩu tạm hiện một lần cho Admin) | UC-SA-02 |
| `accountApi.updateUser` | `PUT /api/v1/users/{id}` | KHỚP BE (BE bắt buộc reason: gửi lý do cố định, TODO(CHECK)) | UC-SA-02 |
| `accountApi.assignRoles` | `PUT /api/v1/users/{id}/roles` | KHỚP BE (BE bắt buộc reason: gửi lý do cố định, TODO(CHECK)) | UC-SA-03, GBR-SA-02 |
| `accountApi.activateUser` | `POST /api/v1/users/{id}/activate` | KHỚP BE | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource) |
| `accountApi.deactivateUser` | `POST /api/v1/users/{id}/deactivate` | KHỚP BE | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource) |
| `accountApi.resetPassword` | `POST /api/v1/users/{id}/reset-password` | BE THIẾU FIELD: temporaryPassword (BE trả data rỗng và gửi email; nhóm chốt 25/11 không có email, mật khẩu tạm hiện một lần cho Admin như PIN) | UC-SA-05, GBR-SA-04 |
| `accountApi.resetPin` | `POST /api/v1/users/{id}/reset-pin` | KHỚP BE | UC-SA-05 |
| `accountApi.getRoles` | `GET /api/v1/roles` | KHỚP BE (BE trả cả danh sách, không phân trang / lọc: lọc ở mapper; BE THIẾU FIELD: assignedUsers, dataScope) | UC-SA-01 |
| `accountApi.createRole` | `POST /api/v1/roles` | KHỚP BE (permissionIds lấy từ GET /permissions; reason cố định, TODO(CHECK)) | UC-SA-01 |
| `accountApi.updateRole` | `PUT /api/v1/roles/{id}` | KHỚP BE (permissionIds lấy từ GET /permissions; reason cố định, TODO(CHECK)) | UC-SA-01 |
| `accountApi.deleteRole` | `DELETE /api/v1/roles/{id}?version=&reason=` | KHỚP BE (xoá mềm; version đọc lại từ GET /roles, reason cố định, TODO(CHECK)) | UC-SA-01 |
| `accountApi.getPermissions` | `GET /api/v1/permissions` | KHỚP BE (permissionGroup → group) | UC-SA-01 |
| `accountApi.getEmployees` | `GET /api/v1/employees` | KHỚP BE (BE THIẾU FIELD: linkedUser, ghép từ GET /users khi đọc được) | UC-SA-06 |
| `accountApi.createEmployee` | `POST /api/v1/employees` | KHỚP BE | UC-SA-06 |
| `accountApi.updateEmployee` | `PUT /api/v1/employees/{id}` | KHỚP BE (BE bắt buộc employeeCode: đọc lại từ GET /employees) | UC-SA-06 (theo resource) |

### auth

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `authApi.getPersonalProfile` | `GET /api/v1/auth/profile` | KHỚP BE (develop ecb45be: PersonalProfileResponse; mọi role) | UC-AU, GBR-AU-01, auth_event |
| `authApi.savePersonalProfile` | `PATCH /api/v1/auth/profile` | KHỚP BE (develop e8f908d: {phone, version}; GBR-AU-02 chỉ sửa SĐT) | UC-AU, GBR-AU-01, auth_event |
| `authApi.changeOwnPassword` | `- (no HTTP)` | BE-MISSING | UC-AU, GBR-AU-01, auth_event |
| `authApi.login` | `POST /api/v1/auth/login` | KHỚP BE | UC-AU-01 |
| `authApi.employeeLogin` | `POST /api/v1/auth/pin-login` | KHỚP BE | UC-AU-01, GBR-WK-02 |

### catalog

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `catalogApi.getAttributes` | `GET /api/v1/catalog/attributes` | BE-MISSING (FE ghép từ GET /lens-products?page=, /technical-limits, /additional-services: chỉ có giá trị đang dùng) | bảng lookup DB V11 (brand, lens_type, lens_design, refractive_index, coating…), UC-DR-09 |
| `catalogApi.getLensProducts` | `GET /api/v1/lens-products` | BE THIẾU FIELD: lwCode | UC-DE-01, GBR-CM-14 |
| `catalogApi.getLensProductsAdmin` | `GET /api/v1/lens-products?page=` | KHỚP BE (lensDesignId / lensMaterialId / lensColorId → designId / materialId / colorId; BE THIẾU FIELD: giá trị chiết suất) | UC-SA-11, UC-DR-09 |
| `catalogApi.createLensProduct` | `POST /api/v1/lens-products` | KHỚP BE (reason cố định, TODO(CHECK)) | UC-SA-11 |
| `catalogApi.updateLensProduct` | `PUT /api/v1/lens-products/{id}` | KHỚP BE (reason cố định, TODO(CHECK)) | UC-SA-11 |
| `catalogApi.getImports` | `GET /api/v1/catalog/{lens\|blank}-imports` | BE-MISSING | UC-SA-12, UC-SA-14, catalog_import |
| `catalogApi.getBlankImport` | `GET /api/v1/catalog/blank-imports/{id}` | KHỚP BE | UC-SA-14 |
| `catalogApi.importFile` | `POST /api/v1/catalog/{lens\|blank}-imports` | BE-MISSING | UC-SA-12, UC-SA-14, catalog_import |
| `catalogApi.getPriceLists` | `GET /api/v1/price-lists` | KHỚP BE (BE THIẾU FIELD: tên người tạo, createdBy chỉ là id) | UC-SA-07 |
| `catalogApi.getPriceList` | `GET /api/v1/price-lists/{id}` | KHỚP BE | UC-SA-08 (theo resource) |
| `catalogApi.createPriceList` | `POST /api/v1/price-lists` | KHỚP BE | UC-SA-07, UC-SA-08 (theo resource) |
| `catalogApi.updatePriceList` | `PUT /api/v1/price-lists/{id}` | KHỚP BE | UC-SA-08 (theo resource) |
| `catalogApi.publishPriceList` | `POST /api/v1/price-lists/{id}/publish` | KHỚP BE | UC-SA-08 |
| `catalogApi.getTechnicalLimits` | `GET /api/v1/catalog/technical-limits` | BE-MISSING (đã bỏ ở 5a81511, đang hỏi trenpt); bản Admin (filter: admin=true, phân trang, id, isActive, version) BE-MISSING | GBR-CM-02, UC-SA-09 |
| `catalogApi.createTechnicalLimit` | `POST /api/v1/catalog/technical-limits` | KHỚP BE (reason cố định, TODO(CHECK)) | UC-SA-09 |
| `catalogApi.updateTechnicalLimit` | `PUT /api/v1/catalog/technical-limits/{id}` | KHỚP BE (reason cố định, TODO(CHECK)) | GBR-CM-02, UC-SA-09 (theo resource) |
| `catalogApi.deleteTechnicalLimit` | `DELETE /api/v1/catalog/technical-limits/{id}?version=&reason=` | KHỚP BE (version đọc lại từ danh sách, reason cố định, TODO(CHECK)) | GBR-CM-02, UC-SA-09 (theo resource) |
| `catalogApi.getServices` | `GET /api/v1/additional-services` | BE THIẾU FIELD: serviceCode | UC-DE-01, GBR-CM-08 |
| `catalogApi.getServicesAdmin` | `GET /api/v1/catalog/additional-services` | KHỚP BE (includeInactive=true, cả danh sách: lọc / chia trang ở mapper; BE THIẾU FIELD: rules) | UC-SA-10 |
| `catalogApi.createService` | `POST /api/v1/catalog/additional-services` | KHỚP BE (reason cố định, TODO(CHECK); BE không lưu rules) | UC-SA-10 |
| `catalogApi.updateService` | `PUT /api/v1/catalog/additional-services/{id}` | KHỚP BE (giữ mirrorCoating / mandatoryOverLimit đang lưu; INACTIVE gọi DELETE; BE không có kích hoạt lại) | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) |
| `catalogApi.deleteService` | `DELETE /api/v1/catalog/additional-services/{id}?version=&reason=` | KHỚP BE (version đọc lại từ danh sách, reason cố định, TODO(CHECK)) | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) |

### dealer

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `dealerApi.getDealers` | `GET /api/v1/dealers` | KHỚP BE | UC-SL-01, UC-SL-05, file 00 §6 |
| `dealerApi.getMyDealer` | `GET /api/v1/dealers/me` | KHỚP BE (DealerResponse có salesName, address) | UC-DE-01, GBR-CM-11 |
| `dealerApi.getDealerBranches` | `GET /api/v1/dealers/{dealerId}/branches` | KHỚP BE (develop 20d264d: BranchResponse có branchCode, address) | UC-DE-01, GBR-CM-11 |
| `dealerApi.getDealer` | `GET /api/v1/dealers/{id}` | KHỚP BE | UC-SL-02, file 00 §6 |
| `dealerApi.getCreationDefaults` | `GET /api/v1/dealers/creation-defaults` | KHỚP BE (develop 20d264d: có dealerCode tạm; chỉ SALES) | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12 |
| `dealerApi.verifyCode` | `PUT /api/v1/dealers/{id}/verify-code` | KHỚP BE | UC-AC-14, GBR-AC-14 |
| `dealerApi.updateCreditTerms` | `PUT /api/v1/dealers/{id}/credit-terms` | KHỚP BE | UC-AC-03, GBR-AC-04 |
| `dealerApi.reassignSales` | `POST /api/v1/dealers/{id}/sales-assignment` | KHỚP BE (BE trả DealerResponse, đọc qua toDealerDetail như credit-terms) | UC-AC-04, GBR-AC-05 |
| `dealerApi.createDealer` | `POST /api/v1/dealers` | KHỚP BE (develop c3eb4d4: trùng mã số thuế / SĐT / email → 409 SIMILAR_DEALER chặn tạo; BE THIẾU FIELD: temporaryPassword, nhóm chốt 25/11 không gửi email) | UC-SL-03, GBR-SL-08 |
| `dealerApi.getBranches` | `GET /api/v1/branches` | KHỚP BE (develop 20d264d: BranchListItemResponse; DEALER, SALES) | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02 |
| `dealerApi.getBranch` | `GET /api/v1/branches/{id}` | KHỚP BE (develop 20d264d; chỉ DEALER) | UC-DE-07 |
| `dealerApi.getBranchOrderSummary` | `GET /api/v1/branches/{id}/order-summary` | KHỚP BE (develop 20d264d; chỉ DEALER) | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6 |
| `dealerApi.createBranch` | `POST /api/v1/branches` | KHỚP BE (develop 20d264d; chỉ SALES; BE THIẾU FIELD: temporaryPassword, nhóm chốt 25/11 không gửi email) | UC-SL-04 |
| `dealerApi.getCreditStatus` | `GET /api/v1/dealers/{dealerId}/credit-status` | KHỚP BE (breakdown qua toCreditStatus; allocatedAt từ develop 4d51b7d) | UC-DE-05, file 00 §6 |

### finance

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `approvalRequestApi.getCreditRequests` | `GET /api/v1/credit-requests` | KHỚP BE (develop 8d681ef: có closedReason) | UC-AC-06, UC-SL-02, GBR-AC-08, file 00 §6 |
| `approvalRequestApi.getCreditRequest` | `GET /api/v1/credit-requests/{id}` | KHỚP BE (develop 8d681ef: có closedReason) | UC-AC-07, UC-SL-13 |
| `approvalRequestApi.createCreditLimitRequest` | `POST /api/v1/credit-requests` | KHỚP BE (develop 20d264d; chỉ SALES) | UC-SL-12 |
| `approvalRequestApi.approveCreditRequest` | `POST /api/v1/credit-requests/{id}/approve` | KHỚP BE | UC-AC-08, GBR-AC-04, GBR-AC-08, GBR-CM-20 |
| `approvalRequestApi.rejectCreditRequest` | `POST /api/v1/credit-requests/{id}/reject` | KHỚP BE | UC-AC-08, GBR-AC-08, GBR-CM-20 |
| `approvalRequestApi.getDiscountRequests` | `GET /api/v1/approval-requests` | KHỚP BE (develop 9bb6fe7: có closedReason) | UC-DR-06, UC-SL-15 |
| `approvalRequestApi.getDiscountRequest` | `GET /api/v1/approval-requests/{id}` | KHỚP BE (develop 9bb6fe7: có closedReason) | UC-DR-07, UC-SL-15 |
| `approvalRequestApi.createDiscountRequest` | `POST /api/v1/approval-requests` | KHỚP BE (develop 20d264d: CreateDealerDiscountRequest; chỉ SALES) | UC-SL-14, GBR-SL-32 |
| `approvalRequestApi.approveApprovalRequest` | `POST /api/v1/approval-requests/{id}/approve` | KHỚP BE | UC-DR-08 |
| `approvalRequestApi.rejectApprovalRequest` | `POST /api/v1/approval-requests/{id}/reject` | KHỚP BE | UC-DR-08 |
| `paymentApi.getRequests` | `GET /api/v1/payment-requests` | KHỚP BE (BE chưa đọc sort) | UC-SL-08, UC-DE-09, GBR-SL-18, GBR-SL-01 |
| `paymentApi.getRequest` | `GET /api/v1/payment-requests/{id}` | KHỚP BE (develop 9cb3aa6: có bankAccount) | UC-SL-09, UC-DE-10 |
| `paymentApi.createRequest` | `POST /api/v1/payment-requests` | KHỚP BE (BE trả bản rút gọn: id, requestCode, amount, status, transferContent, bankAccount) | UC-SL-07 |
| `paymentApi.submitEvidence` | `POST /api/v1/payment-requests/{id}/evidence` | BE THIẾU FIELD: phần "request" (transferDate, bankReference, note), BE chỉ nhận files | UC-SL-10 |
| `paymentApi.cancelRequest` | `POST /api/v1/payment-requests/{id}/cancel` | KHỚP BE (develop 20d264d: {reason}; chỉ SALES) | UC-SL-17, GBR-SL-22 |
| `paymentApi.confirmRequest` | `POST /api/v1/payment-requests/{id}/confirm` | KHỚP BE | UC-AC-10, GBR-AC-09 |
| `paymentApi.rejectRequest` | `POST /api/v1/payment-requests/{id}/reject` | KHỚP BE | UC-AC-10, GBR-AC-09 |
| `paymentApi.previewAllocation` | `GET /api/v1/payment-requests/{id}/allocation-preview` | KHỚP BE | UC-AC-10, GBR-AC-09 |
| `paymentApi.getFactoryBankAccount` | `GET /api/v1/settings/factory-bank-account` | KHỚP BE (Sales, Dealer, Accountant) | GBR-SL-14 |

### order

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `orderApi.getOrders` | `GET /api/v1/rx-orders` | KHỚP BE (a367ec6: holdDiscount, holdCredit, deliveredDate, recallPending) | UC-DE-04, GBR-CM-23, GBR-CM-24, UC-CS-02 |
| `orderApi.getOrder` | `GET /api/v1/rx-orders/{id}` | KHỚP BE (3cd1131; additionalServices cấp đơn gộp từ items[].services, 4 số đáy prism không lưu) | UC-DE-02, GBR-CM-08 |
| `orderApi.submit` | `POST /api/v1/rx-orders/submit` | KHỚP BE (develop 3abe8a3: multipart "order" + "photos") | UC-DE-01, GBR-CM-13…GBR-CM-20 |
| `orderApi.getPhoto` | `GET /api/v1/rx-orders/{id}/photos/{photoId}` | KHỚP BE | UC-DE-02, UC-LL-01 |
| `orderApi.resubmit` | `POST /api/v1/rx-orders/{id}/resubmit` | KHỚP BE (develop 20d264d: ResubmitRxOrderRequest có version, 409 khi lệch) | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13 |
| `orderApi.requestRecall` | `POST /api/v1/rx-orders/{id}/recall-requests` | KHỚP BE (develop 20d264d: có requestedByName, decidedByName, decisionNote) | UC-DE-03, GBR-DE-01, GBR-DE-02 |
| `orderApi.reject` | `POST /api/v1/rx-orders/{id}/reject` | KHỚP BE (develop 3abe8a3: body closeReason, không trả về đơn) | UC-CS-12 |
| `orderApi.decideRecall` | `POST /api/v1/rx-orders/recall-requests/{requestId}/decide` | KHỚP BE (develop 20d264d: {approved, note}, note bắt buộc khi từ chối; chỉ CS) | UC-CS-02, GBR-DE-03 |
| `orderApi.receive` | `POST /api/v1/rx-orders/{id}/receive` | KHỚP BE (develop 20d264d, chỉ CS) | UC-CS-01, GBR-CM-20 |
| `orderApi.returnOrder` | `POST /api/v1/rx-orders/{id}/return` | KHỚP BE (develop 20d264d: {reason}; chỉ CS) | UC-CS-01 5.1, UC-DE-13 |
| `orderApi.getHistory` | `GET /api/v1/rx-orders/{id}/history` | KHỚP BE (develop 20d264d; LL, WORKER, QC, CS, ADMIN; changedByName là tên đăng nhập) | UC-CS-10, UC-DE-02 |
| `orderApi.exportOrders` | `GET /api/v1/rx-orders/export` | KHỚP BE (develop b384cb3: Excel theo RxOrderFilter; CS, SALES) | UC-CS-13, GBR-CS-04 |
| `deliveryApi.create` | `POST /api/v1/deliveries` | KHỚP BE (develop 6e8de22: orderItemIds; BE THIẾU FIELD: salesEmployeeId; chưa có @PreAuthorize) | UC-CS-08 |
| `deliveryApi.recordSuccess` | `POST /api/v1/deliveries/{id}/success` | KHỚP BE (multipart request {deliveredAt} + files; chỉ CS) | UC-CS-03 |
| `deliveryApi.recordFail` | `POST /api/v1/deliveries/{id}/fail` | KHỚP BE ({reason}; chỉ CS) | UC-CS-03 7.1 |
| `orderApi.getOrder` (CS) | `GET /api/v1/rx-orders/{id}` | KHỚP BE (develop edbb76d: deliveries[] cho Dealer, Branch, Sales, CS; cannotProduce, warrantyTicketId, jobNo / stageName mỗi cặp → itemProgress qua mapper; BE THIẾU FIELD: tên người báo không sản xuất được, salesName của lượt giao) | UC-CS-10, UC-CS-03 |

### production

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `jobApi.getJobs` | `GET /api/v1/jobs` | KHỚP BE (develop fea4a17: lenses[] = {eye, lensStatus} từng mắt, xếp R → L) | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `jobApi.getJob` | `GET /api/v1/jobs/{jobId}` | KHỚP BE (develop fea4a17: lenses[]; blankCode từ job_lens.blank, 2 phôi khác nhau nối bằng ", ", chưa có phôi → null) | UC-LL-07, UC-QC-03 |
| `jobApi.start` | `POST /api/v1/jobs/{jobId}/start` | KHỚP BE | UC-WK-02 |
| `jobApi.complete` | `POST /api/v1/jobs/{jobId}/complete` | KHỚP BE | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `jobApi.batchStart` | `POST /api/v1/jobs/batch-start` | KHỚP BE | GBR-WK-01, coating_batch, production_stage.is_batch |
| `jobApi.batchComplete` | `POST /api/v1/jobs/batch-complete` | KHỚP BE | GBR-WK-01, coating_batch, production_stage.is_batch |
| `jobApi.qcPass` | `POST /api/v1/jobs/{jobId}/qc-pass` | KHỚP BE | UC-QC-01 |
| `productionApi.getLabOrders` | `GET /api/v1/lab-orders` | KHỚP BE | UC-LL-01, UC-LL-02, UC-LL-10 |
| `productionApi.getPackingOrders` | `GET /api/v1/packing-orders` | KHỚP BE (có pendingLenses, develop 3abe8a3) | UC-WK-05 |
| `productionApi.getSetup` | `GET /api/v1/rx-orders/{orderId}/production-setup` | KHỚP BE | UC-LL-01, GBR-CM-02, UC-LL-02, GBR-LL-10 |
| `productionApi.saveSetup` | `PUT /api/v1/rx-orders/{orderId}/production-setup` | KHỚP BE | UC-LL-01, GBR-LL-10 |
| `productionApi.release` | `POST /api/v1/rx-orders/{orderId}/release` | KHỚP BE | UC-LL-01, GBR-LL-10 |
| `productionApi.recordWaitingBlank` | `POST /api/v1/rx-orders/{orderId}/waiting-blank` | KHỚP BE | UC-LL-13 |
| `productionApi.reportCannotProduce` | `POST /api/v1/rx-orders/{orderId}/cannot-produce` | KHỚP BE (body CannotProduceRequest: reasonCategoryId, explanation) | UC-LL-03, GBR-LL-20 |
| `productionApi.cancel` | `POST /api/v1/rx-orders/{orderId}/cancel` | KHỚP BE | UC-LL-14 |
| `productionApi.restore` | `POST /api/v1/rx-orders/{orderId}/restore` | KHỚP BE | UC-LL-14 |
| `productionApi.getBlanks` | `GET /api/v1/blanks` | KHỚP BE (BE THIẾU FIELD: material, brand) | GBR-SA-01, UC-LL-01, UC-DR-09 |
| `productionApi.getReasonCategories` | `GET /api/v1/catalog/reason-categories` | KHỚP BE | GBR-LL-20 |
| `productionApi.getStages` | `GET /api/v1/catalog/production-stages` | KHỚP BE | UC-SA-15 |
| `productionApi.getSystemParameter` | `GET /api/v1/system-parameters/{key}` | KHỚP BE | UC-SA-13 (theo resource) |
| `productionApi.getSystemParameters` | `GET /api/v1/system-parameters` | KHỚP BE | UC-SA-13 |
| `productionApi.markReadyToDelivery` | `POST /api/v1/rx-orders/{orderId}/ready-to-delivery` | KHỚP BE | UC-WK-05 |
| `productionApi.getProcessLogs` | `GET /api/v1/process-logs` | KHỚP BE | file 00 §3, UC-LL-11, GBR-QC-07 |
| `productionApi.addStep` | `POST /api/v1/production-stages/{stageId}/steps` | KHỚP BE | UC-SA-15 |
| `productionApi.updateStep` | `PUT /api/v1/production-steps/{id}` | KHỚP BE | UC-SA-15, GBR-SA-07 |
| `productionApi.setStepActive` | `POST /api/v1/production-steps/{id}/{activate|deactivate}` | KHỚP BE (body { version } bắt buộc) | UC-SA-15, GBR-SA-07 |
| `productionApi.updateSystemParameter` | `PUT /api/v1/system-parameters/{key}` | KHỚP BE (confirmAffected → confirmAffectedDealers; BE THIẾU FIELD: updatedBy là id, không có tên) | UC-SA-13 |

### quality

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `defectApi.getDefectCodes` | `GET /api/v1/catalog/defect-codes` | KHỚP BE | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `defectApi.getDefectGroups` | `GET /api/v1/catalog/defect-groups` | KHỚP BE | GBR-QC-11 |
| `defectApi.renameDefectGroup` | `PUT /api/v1/catalog/defect-groups/{id}` | KHỚP BE | UC-SA-16 |
| `defectApi.createDefectCode` | `POST /api/v1/catalog/defect-codes` | KHỚP BE | UC-SA-16 |
| `defectApi.updateDefectCode` | `PUT /api/v1/catalog/defect-codes/{id}` | KHỚP BE | GBR-SA-08 |
| `defectApi.setDefectCodeActive` | `POST /api/v1/catalog/defect-codes/{id}/{activate|deactivate}` | KHỚP BE | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `defectApi.reportDefect` | `POST /api/v1/jobs/{jobId}/defect-reports` | KHỚP BE | UC-WK-03, UC-QC-02 |
| `defectApi.getDefectReports` | `GET /api/v1/defect-reports` | KHỚP BE | UC-LL-04 |
| `defectApi.decide` | `POST /api/v1/defect-reports/{reportId}/disposition` | KHỚP BE | UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21 |

### report

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `dashboardApi.getOverview` | `GET /api/v1/dashboard/overview` | KHỚP BE (BE lỗi 500 only_full_group_by, đã báo) | UC-DR-01, GBR-DR-02, GBR-DR-03, GBR-DR-04 |
| `dashboardApi.getProducts` | `GET /api/v1/dashboard/products` | KHỚP BE | UC-DR-02, GBR-DR-04, GBR-DR-05 |
| `dashboardApi.getBlanks` | `GET /api/v1/dashboard/blanks` | KHỚP BE | UC-DR-03, GBR-DR-06 |
| `dashboardApi.getRxTechnical` | `GET /api/v1/dashboard/rx-technical` | KHỚP BE | UC-DR-04, GBR-DR-07 |
| `dashboardApi.getSources` | `GET /api/v1/dashboard/sources` | KHỚP BE | UC-DR-01 6.1, UC-DR-02 8.1, UC-DR-03 5.1, UC-DR-04 5.1 |
| `reportApi.getProductionStatistics` | `GET /api/v1/reports/production-statistics` | KHỚP BE | AC-13 bản 15, GBR-AC-12 |
| `reportApi.getProductionSources` | `GET /api/v1/reports/production-statistics/sources` | KHỚP BE | AC-13 bước 6.1 |
| `reportApi.getWorkerStatistics` | `GET /api/v1/reports/worker-statistics` | KHỚP BE | UC-LL-11, UC-LL-09 |

### warranty

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `warrantyApi.getRequests` | `GET /api/v1/warranty-requests` | KHỚP BE (Spring Page; requestStatus / processingStatus gửi dạng chuỗi phẩy) | GBR-SL-36 |
| `warrantyApi.getRequest` | `GET /api/v1/warranty-requests/{requestId}` | BE THIẾU FIELD: physicalLensRequest, quoteBasis, quote, preferentialProposal, finalAmount, release.productionMode | GBR-SL-35 |
| `warrantyApi.createRequest` | `POST /api/v1/warranty-requests` | KHỚP BE (develop 20d264d: multipart request + files; SALES, DEALER, BRANCH) | UC-SL-11 |
| `warrantyApi.cancelRequest` | `POST /api/v1/warranty-requests/{requestId}/cancel` | KHỚP BE (develop 20d264d; SALES, DEALER, BRANCH) | UC-SL-16 |
| `warrantyApi.accept` | `POST /api/v1/warranty-requests/{requestId}/accept` | KHỚP BE (develop 20d264d; chỉ CS) | UC-CS-11 |
| `warrantyApi.reject` | `POST /api/v1/warranty-requests/{requestId}/reject` | KHỚP BE (develop 20d264d: {rejectReason}; chỉ CS) | UC-CS-11 |
| `warrantyApi.update` | `PUT /api/v1/warranty-requests/{requestId}` | KHỚP BE (develop bc9c631: multipart request + files, removeMediaIds, appendNote; chỉ CS) | UC-CS-06 |
| `warrantyApi.markOldLensSentBack` | `POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back` | KHỚP BE (develop e64bb85; chỉ CS) | UC-CS-06 |
| `warrantyApi.markOldLensReceived` | `POST /api/v1/warranty-requests/{requestId}/old-lens/received` | KHỚP BE (develop e64bb85; chỉ CS) | UC-CS-06, GBR-CS-02 |
| `warrantyApi.quote` | `POST /api/v1/warranty-requests/{requestId}/quote` | BE-MISSING | UC-CS-14 |
| `warrantyApi.dealerResponse` | `POST /api/v1/warranty-requests/{requestId}/dealer-response` | BE-MISSING | UC-CS-14 |
| `warrantyApi.verify` | `POST /api/v1/warranty-requests/{requestId}/qc-verification` | BE THIẾU FIELD: reworkEyes, rejectReason, measurements (BE bỏ qua; conclusion đọc qua alias) | UC-QC-05, GBR-QC-12 |
| `warrantyApi.requestPhysicalLens` | `POST /api/v1/warranty-requests/{requestId}/request-physical-lens` | BE-MISSING | UC-QC-05 |
| `warrantyApi.release` | `POST /api/v1/warranty-requests/{requestId}/release` | KHỚP BE (lenswareJob đọc qua alias newJobNo) | UC-LL-12 |
| `warrantyTicketApi.getTickets` | `GET /api/v1/warranty-tickets` | KHỚP BE (develop 20d264d; chỉ CS; đủ bộ lọc keyword, ngày tạo, hạn, có yêu cầu mới, đang xử lý) | UC-CS-05, GBR-CS-01 |
| `warrantyTicketApi.getTicket` | `GET /api/v1/warranty-tickets/{ticketId}` | KHỚP BE (develop 20d264d: dòng yêu cầu rút gọn, qua toWarrantyTicketDetail; BE THIẾU FIELD: history) | UC-CS-07 |
| `warrantyTicketApi.create` | `POST /api/v1/rx-orders/{orderId}/warranty-tickets` | KHỚP BE (develop 20d264d: trả bản rút gọn, màn chỉ dùng id; 409 WARRANTY_TICKET_EXISTS) | UC-CS-04 |
| `warrantyTicketApi.remove` | `DELETE /api/v1/warranty-tickets/{ticketId}` | KHỚP BE (develop f4acbc7: {reason}; chỉ CS) | UC-CS-07 (chỉ CS; xoá mềm, DR-08) |
