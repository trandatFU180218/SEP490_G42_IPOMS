# Gợi ý cho BE: dữ liệu màn hình FE cần

Tên field / path trong file chỉ là tên FE đang dùng; BE đặt tên theo thiết kế của BE. Cột nguồn (UC / GBR / DB V11) cho biết
vì sao màn hình cần dữ liệu đó. Cập nhật 15/11/2026 (sau Bước 2 và review nghiệp vụ 14/11).

Sinh từ code (`frontend/src/domains/*/api`, mock, i18n) cộng phần viết tay. Quy trình nối API và quy ước:
[api-wiring-guide.md](api-wiring-guide.md). Bảng trạng thái từng hàm: [fe-be-mapping.md](fe-be-mapping.md).

## A. Field BE thiếu, FE đang giữ

Mức: **Blocker**: màn chính không chạy đúng nếu thiếu. **Should**: thiếu thì màn vẫn chạy nhưng thiếu thông tin nghiệp vụ.
**Nice**: hiển thị phụ.

| DTO (endpoint) | Field | Kiểu | Màn / role | Nguồn | Mức |
|---|---|---|---|---|---|
| `DealerResponse` (`GET /dealers`) | creditLimit, paymentTermDays, currentDebt, openOrders, creditUsed, availableCredit, prepayment, pendingPayments, overdueCount, overdueAmount, creditStatus | number / number \| null / `CreditStatus` | Công nợ đại lý (Sales), Đại lý của tôi, danh sách đại lý (Kế toán / Giám đốc) | UC-SL-01, UC-SL-05, file 00 §6, GBR-AC-04…07 | Blocker |
| `DealerResponse` (`GET /dealers`) | codeStatus, contactPerson, phone, branchCount, status, salesEmployeeId, salesName | enum / string / number | Đại lý của tôi (Sales), danh sách đại lý | UC-SL-01, DB V11 `dealer` | Should |
| `DealerFilter` (`GET /dealers`) | creditStatus, codeStatus, salesEmployeeId, sort=availableCredit | enum / number / string | Lọc danh sách đại lý, công nợ | UC-SL-05, View Dealer List | Should |
| `DealerResponse` (`GET /dealers/me`) | salesName, address | string \| null | Đầu đơn RX (Dealer / Branch) | GBR-CM-11, UC-DE-01 | Should |
| `BranchResponse` của BE (`GET /dealers/{id}/branches`, FE gọi `BranchOptionResponse`) | branchCode, address | string | Đầu đơn RX: địa chỉ nhận hàng theo chi nhánh | UC-DE-01 | Should |
| `LensProductResponse` (`GET /lens-products`, 5a81511) | refractiveIndexValue (BE vừa bỏ) | number | So với `min_index_value` của luật dịch vụ; hiển thị chiết suất (FE dùng `refractiveIndexName` trước) | DB V11 `refractive_index.index_value` | Nice |
| `LensProductResponse` | lwCode | string | null | Form RX (đơn tham chiếu), chi tiết đơn, Admin | DB V11 16/11 `lens_product.lw_code` VARCHAR(20) | Should |\| null | Form RX (đơn tham chiếu), chi tiết đơn | DB V11 `lens_product.lw_name` | Should |
| `AdditionalServiceResponse` (`GET /additional-services`, 5a81511) | serviceCode | string | Form RX bước 3: luật dịch vụ (vượt giới hạn, SMART_MCOMP, BLUE_RELAX) và nhãn dịch | DB V11 `additional_service.service_code` | Blocker |
| `AdditionalServiceResponse` (`GET /additional-services`, 5a81511) | mandatoryOverLimit (BE vừa bỏ) | boolean | Form RX: nhận ra dịch vụ vượt giới hạn trong danh sách không lọc (BE chỉ loại nó khi có `lensProductId`) | DB V11 `is_mandatory_over_limit` | Should |
| `RxOrderSummaryResponse` (`GET /rx-orders`, BE chưa có endpoint) | isUrgent, dueDate, itemCount, onHold, expectedBlankDate, waitingBlankNote, cannotProduce, recallStatus, cancellation, jobCount, finishedJobCount, canMarkReady | xem type | Lab Leader (duyệt, chờ phôi, huỷ), Worker (đóng gói) | UC-LL-01/02/03/07/09, UC-WK-05 | Blocker (khi làm endpoint) |
| `RxOrderResponse` (`GET /rx-orders/{id}`) | additionalServices (cấp đơn, không set; FE gộp từ `items[].services`), warningCodes (không set) | list / string[] | Chi tiết đơn | UC-DE-02 | Nice |
| `SaveRxOrderRequest` (`POST /rx-orders…`) | serviceCode (mã dịch vụ Daisy khi cắt tròng); taxCode của đơn (BE dùng mã số thuế của đại lý) | string | Form RX bước 3: BE bỏ qua mã Daisy | UC-DE-01 bước 6 | Should |
| `ProductionSetupResponse` (`GET /rx-orders/{id}/production-setup`) | contactAddress (rx_order.contact_address), photos[] (id, fileName, mimeType, fileSize, uploadedAt; attachment.rx_order_id), items[].mirrorColor (order_item.mirror_color); items[].hasArCoat (BE gửi `skipArCoat`, nghĩa ngược) | string / list / boolean | Lab Leader duyệt đơn: địa chỉ giao, ảnh sản phẩm, màu tráng gương; gợi ý công đoạn 4 | UC-LL-01, DB V12 | Should |
| `JobResponse` (`GET /jobs`, `/jobs/{id}`) | lenses[] {eye, lensStatus} (mọi `job_lens` của JOB; BE chỉ gửi `lensStatus` của tròng đầu) | list | Trạm thợ (cổng G3 / G5), QC theo từng mắt, Lab | UC-WK-02, UC-QC-01/02, phương án C 16/11 | Blocker |
| `AuthResponse` | avatarUrl | string? | Header, trang Tài khoản | chưa tìm thấy nguồn (xem D) | Nice |
| `UserResponse` (`GET /users`, develop 3abe8a3) | lastLoginAt; department của nhân viên | string | null | Danh sách tài khoản (System Admin) | UC-SA-02 | Nice |
| `UserFilter` (`GET /users`) | employeeId | number | Lọc tài khoản theo nhân viên | UC-SA-02 | Nice |
| `RoleResponse` (`GET /roles`) | assignedUsers (FE đếm từ `GET /users`), dataScope (FE suy từ vai trò gốc); BE trả `List`, không phân trang / lọc keyword, type, baseRoleId | number / enum | Quản lý vai trò | UC-SA-01 | Should |
| `EmployeeResponse` (`GET /employees`) | linkedUser {id, username, status} (FE ghép từ `GET /users`, chỉ Admin đọc được) | object | null | Nhân viên, chọn nhân viên khi tạo tài khoản | UC-SA-06, UC-SA-02 | Should |
| `PaymentRequestResponse` (`GET /payment-requests/{id}`, develop 3abe8a3) | bankAccount (chỉ `POST /payment-requests` trả) | object | null | Chi tiết yêu cầu thanh toán (Sales, đại lý) | GBR-SL-14, UC-SL-09 | Should |
| `POST /payment-requests/{id}/evidence` | phần `request` (transferDate, bankReference, note): BE chỉ nhận `files`, chứng từ lưu `transferDate`, `bankReference` = null | multipart | Nộp chứng từ (Sales); Kế toán không thấy mã giao dịch Sales khai | UC-SL-10, GBR-SL-21 | Blocker |
| `PaymentRequestResponse.evidences[].files[].url` | URL tải được: BE trả đường dẫn lưu trữ nội bộ (`payment-evidence/1/….pdf`), không có endpoint tải file | string | Xem chứng từ (Kế toán đối soát) | UC-AC-10 | Blocker |
| `CreditRequestResponse` (`GET /credit-requests`) | closedReason | string | null | Chi tiết yêu cầu tín dụng đã đóng | UC-AC-07 | Nice |
| `GET /catalog/attributes` (chưa có) | brands, lensTypes{code}, designs, visionZones, materials, colors, colorFeatures, refractiveIndexes{value}, coatings{hasArCoat}, serviceGroups | list | Ô chọn của form Admin (tròng, giới hạn kỹ thuật, dịch vụ), tra cứu tròng / phôi; FE đang ghép từ dữ liệu đang dùng nên không chọn được giá trị mới | UC-SA-09…11, UC-DR-09 | Blocker |
| `LensProductResponse`, `TechnicalLimitResponse` | refractiveIndexValue (FE đọc số từ tên) | number | Chiết suất, luật dịch vụ min index | GBR-CM-14 | Should |
| `AdditionalServiceResponse` / `SaveAdditionalServiceRequest` | rules[] {lensTypeId, minIndexValue} (service_rule); kích hoạt lại dịch vụ đã ngừng | list / endpoint | Admin dịch vụ thêm | UC-SA-10, GBR-CM-08 | Should |
| `PriceListResponse` | createdBy (tên; BE trả id) | string | Danh sách bảng giá | UC-SA-07 | Nice |
| `WarrantyRequestResponse` (`GET /warranty-requests/{id}`, develop 3abe8a3) | physicalLensRequest, quoteBasis, quote, preferentialProposal, finalAmount, release.productionMode | object | null | Chi tiết yêu cầu bảo hành (QC, Lab Leader, CS) | UC-QC-05, UC-LL-12, UC-CS-14 | Should |
| `QcInspectClaimRequest` (`POST /warranty-requests/{id}/qc-verification`) | reworkEyes, rejectReason, measurements (BE bỏ qua) | list / string | QC kiểm tra bảo hành: mắt cần làm lại, lý do từ chối, số đo | UC-QC-05, GBR-QC-12 | Blocker |

## B. Endpoint BE chưa có, FE đang mock (141)

Request / response giả định: bấm link để tới ví dụ JSON. Role suy từ UC ở cột Nguồn.

| Endpoint | Request / response FE giả định | Role (theo UC) | Nguồn |
|---|---|---|---|
| `- (no HTTP)` | chưa có endpoint (`authApi.getPersonalProfile` chỉ chạy mock) | Mọi tài khoản | UC-AU, GBR-AU-01, auth_event |
| `- (no HTTP)` | chưa có endpoint (`authApi.savePersonalProfile` chỉ chạy mock) | Mọi tài khoản | UC-AU, GBR-AU-01, auth_event |
| `- (no HTTP)` | chưa có endpoint (`authApi.changeOwnPassword` chỉ chạy mock) | Mọi tài khoản | UC-AU, GBR-AU-01, auth_event |
| `GET /api/v1/catalog/attributes` | [catalogApi.getAttributes](api-examples/catalog.md#get-apiv1catalogattributes) | System Admin | bảng lookup DB V11 (brand, lens_type, lens_design, refractive_index, coating…) |
| `GET /api/v1/lens-products` (BE THIẾU FIELD: lwCode) | [catalogApi.getLensProducts](api-examples/catalog.md#get-apiv1cataloglens-products) | Dealer / Branch, Sales | UC-DE-01, GBR-CM-14 |
| `GET /api/v1/catalog/lens-products` (BE-MISSING: bản Admin phân trang, includeUnavailable, trường quản trị; bản tra cứu UC-DR-09 thêm lọc materialId, colorId, colorFeatureId, designId, hasBlank, priced) | [catalogApi.getLensProductsAdmin](api-examples/catalog.md#get-apiv1cataloglens-products) | System Admin; Giám đốc, Kế toán, CS, Trưởng lab (tra cứu) | UC-SA-11, UC-DR-09, GBR-DR-12 |
| `GET /api/v1/catalog/{lens\|blank}-imports` | [catalogApi.getImports](api-examples/catalog.md#get-apiv1cataloglensblank-imports) | System Admin | UC-SA-12, UC-SA-14, catalog_import |
| `GET /api/v1/catalog/blank-imports/{id}` | [catalogApi.getBlankImport](api-examples/catalog.md#get-apiv1catalogblank-importsid) | System Admin | UC-SA-14 |
| `POST /api/v1/catalog/{lens\|blank}-imports` | [catalogApi.importFile](api-examples/catalog.md#post-apiv1cataloglensblank-imports) | System Admin | UC-SA-12, UC-SA-14, catalog_import |
| `GET /api/v1/catalog/technical-limits` (bản Admin (filter: admin=true, phân trang, id, isActive, version) BE-MISSING) | [catalogApi.getTechnicalLimits](api-examples/catalog.md#get-apiv1catalogtechnical-limits) | System Admin | GBR-CM-02, UC-SA-09 |
| `GET /api/v1/additional-services` (BE THIẾU FIELD: serviceCode) | [catalogApi.getServices](api-examples/catalog.md#get-apiv1catalogadditional-services) | Dealer / Branch, Sales | UC-DE-01, GBR-CM-08 |
| `GET /api/v1/catalog/additional-services` (BE-MISSING: bản Admin includeInactive, phân trang, trường quản trị) | [catalogApi.getServicesAdmin](api-examples/catalog.md#get-apiv1catalogadditional-services) | System Admin | UC-SA-10 |
| `GET /api/v1/dealers/{id}` | [dealerApi.getDealer](api-examples/dealer.md#get-apiv1dealersid) | Sales | UC-SL-02, file 00 §6 |
| `GET /api/v1/dealers/creation-defaults` | [dealerApi.getCreationDefaults](api-examples/dealer.md#get-apiv1dealerscreation-defaults) | Sales | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12 |
| `POST /api/v1/dealers` | [dealerApi.createDealer](api-examples/dealer.md#post-apiv1dealers) | Sales | UC-SL-03, GBR-SL-08 |
| `GET /api/v1/branches` | [dealerApi.getBranches](api-examples/dealer.md#get-apiv1branches) | Dealer / Branch, Sales | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02 |
| `GET /api/v1/branches/{id}` | [dealerApi.getBranch](api-examples/dealer.md#get-apiv1branchesid) | Dealer / Branch | UC-DE-07 |
| `GET /api/v1/branches/{id}/order-summary` | [dealerApi.getBranchOrderSummary](api-examples/dealer.md#get-apiv1branchesidorder-summary) | Dealer / Branch | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6 |
| `POST /api/v1/branches` | [dealerApi.createBranch](api-examples/dealer.md#post-apiv1branches) | Sales | UC-SL-04 |
| `GET /api/v1/dealers/{dealerId}/credit-status` | [dealerApi.getCreditStatus](api-examples/dealer.md#get-apiv1dealersdealeridcredit-status) | Dealer / Branch | UC-DE-05, file 00 §6 |
| `POST /api/v1/credit-requests` | [approvalRequestApi.createCreditLimitRequest](api-examples/finance.md#post-apiv1credit-requests) | Sales | UC-SL-12 |
| `GET /api/v1/approval-requests` | [approvalRequestApi.getDiscountRequests](api-examples/finance.md#get-apiv1approval-requests) | Sales, Director | UC-DR-06, UC-SL-15 |
| `GET /api/v1/approval-requests/{id}` | [approvalRequestApi.getDiscountRequest](api-examples/finance.md#get-apiv1approval-requestsid) | Sales, Director | UC-DR-07, UC-SL-15 |
| `POST /api/v1/approval-requests` | [approvalRequestApi.createDiscountRequest](api-examples/finance.md#post-apiv1approval-requests) | Sales | UC-SL-14, GBR-SL-32 |
| `POST /api/v1/approval-requests/{id}/approve` | [approvalRequestApi.approveApprovalRequest](api-examples/finance.md#post-apiv1approval-requestsidapprove) | Director | UC-DR-08 |
| `POST /api/v1/approval-requests/{id}/reject` | [approvalRequestApi.rejectApprovalRequest](api-examples/finance.md#post-apiv1approval-requestsidreject) | Director | UC-DR-08 |
| `POST /api/v1/payment-requests/{id}/cancel` | [paymentApi.cancelRequest](api-examples/finance.md#post-apiv1payment-requestsidcancel) | Sales | UC-SL-17, GBR-SL-22 |
| `PUT /api/v1/dealers/{id}/verify-code` | [dealerApi.verifyCode](api-catalog.md#dealer) | Kế toán | AC-14, GBR-AC-14 |
| `PUT /api/v1/dealers/{id}/credit-terms` | [dealerApi.updateCreditTerms](api-catalog.md#dealer) | Kế toán | AC-03, GBR-AC-04 |
| `GET /api/v1/rx-orders` | [orderApi.getOrders](api-examples/order.md#get-apiv1rx-orders) | Lab Leader | file 00 §2, UC-LL-10, file 00 §6 |
| `GET /api/v1/rx-orders/{id}` | [orderApi.getOrder](api-examples/order.md#get-apiv1rx-ordersid) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 |
| `POST /api/v1/rx-orders` | [orderApi.createDraft](api-examples/order.md#post-apiv1rx-orders) | Dealer / Branch | UC-DE-01, GBR-CM-15, GBR-CM-16 |
| `PUT /api/v1/rx-orders/{id}` | [orderApi.updateDraft](api-examples/order.md#put-apiv1rx-ordersid) | Dealer / Branch | UC-DE-13, GBR-DE-12 |
| `POST /api/v1/rx-orders/{id}/submit` | [orderApi.submit](api-examples/order.md#post-apiv1rx-ordersidsubmit) | chưa rõ (theo nguồn) | file 00 §6, GBR-CM-20 |
| `POST /api/v1/rx-orders/{id}/resubmit` | [orderApi.resubmit](api-examples/order.md#post-apiv1rx-ordersidresubmit) | Dealer / Branch | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13 |
| `POST /api/v1/rx-orders/{id}/recall-requests` | [orderApi.requestRecall](api-examples/order.md#post-apiv1rx-ordersidrecall-requests) | Dealer / Branch, CS | UC-DE-03, GBR-DE-01, GBR-DE-02, UC-CS-02 |
| `GET /api/v1/jobs` | [jobApi.getJobs](api-examples/production.md#get-apiv1jobs) | Lab Leader, QC, Worker | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `GET /api/v1/jobs/{jobId}` | [jobApi.getJob](api-examples/production.md#get-apiv1jobsjobid) | Lab Leader, QC | UC-LL-07, UC-QC-03 |
| `POST /api/v1/jobs/{jobId}/start` | [jobApi.start](api-examples/production.md#post-apiv1jobsjobidstart) | Worker | UC-WK-02 |
| `POST /api/v1/jobs/{jobId}/complete` | [jobApi.complete](api-examples/production.md#post-apiv1jobsjobidcomplete) | Lab Leader, QC, Worker | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `POST /api/v1/jobs/batch-start` | [jobApi.batchStart](api-examples/production.md#post-apiv1jobsbatch-start) | Worker | GBR-WK-01, coating_batch, production_stage.is_batch |
| `POST /api/v1/jobs/batch-complete` | [jobApi.batchComplete](api-examples/production.md#post-apiv1jobsbatch-complete) | Worker | GBR-WK-01, coating_batch, production_stage.is_batch |
| `POST /api/v1/jobs/{jobId}/qc-pass` | [jobApi.qcPass](api-examples/production.md#post-apiv1jobsjobidqc-pass) | QC | UC-QC-01 |
| `GET /api/v1/rx-orders/{orderId}/production-setup` | [productionApi.getSetup](api-examples/production.md#get-apiv1rx-ordersorderidproduction-setup) | Lab Leader | UC-LL-01, GBR-CM-02, UC-LL-02, GBR-LL-10 |
| `PUT /api/v1/rx-orders/{orderId}/production-setup` | [productionApi.saveSetup](api-examples/production.md#put-apiv1rx-ordersorderidproduction-setup) | Lab Leader | UC-LL-01, GBR-LL-10 |
| `POST /api/v1/rx-orders/{orderId}/release` | [productionApi.release](api-examples/production.md#post-apiv1rx-ordersorderidrelease) | Lab Leader | UC-LL-01, GBR-LL-10 |
| `POST /api/v1/rx-orders/{orderId}/waiting-blank` | [productionApi.recordWaitingBlank](api-examples/production.md#post-apiv1rx-ordersorderidwaiting-blank) | Lab Leader | UC-LL-13 |
| `POST /api/v1/rx-orders/{orderId}/cannot-produce` | [productionApi.reportCannotProduce](api-examples/production.md#post-apiv1rx-ordersorderidcannot-produce) | Lab Leader | UC-LL-03, GBR-LL-20 |
| `POST /api/v1/rx-orders/{orderId}/cancel` | [productionApi.cancel](api-examples/production.md#post-apiv1rx-ordersorderidcancel) | Lab Leader | UC-LL-14 |
| `POST /api/v1/rx-orders/{orderId}/restore` | [productionApi.restore](api-examples/production.md#post-apiv1rx-ordersorderidrestore) | Lab Leader | UC-LL-14 |
| `GET /api/v1/blanks` | [productionApi.getBlanks](api-examples/production.md#get-apiv1blanks) | Lab Leader; Giám đốc, Kế toán, CS (tra cứu UC-DR-09: trang + bộ lọc, addPower, blankType) | GBR-SA-01, UC-LL-01 |
| `GET /api/v1/catalog/reason-categories` | [productionApi.getReasonCategories](api-examples/production.md#get-apiv1catalogreason-categories) | Lab Leader | GBR-LL-20 |
| `GET /api/v1/catalog/production-stages` | [productionApi.getStages](api-examples/production.md#get-apiv1catalogproduction-stages) | System Admin | UC-SA-15 |
| `GET /api/v1/system-parameters/{key}` | [productionApi.getSystemParameter](api-examples/production.md#get-apiv1system-parameterskey) | System Admin | UC-SA-13 (theo resource) |
| `GET /api/v1/system-parameters` | [productionApi.getSystemParameters](api-examples/production.md#get-apiv1system-parameters) | System Admin | UC-SA-13 |
| `POST /api/v1/rx-orders/{orderId}/ready-to-delivery` | [productionApi.markReadyToDelivery](api-examples/production.md#post-apiv1rx-ordersorderidready-to-delivery) | Worker | UC-WK-05 |
| `GET /api/v1/process-logs` | [productionApi.getProcessLogs](api-examples/production.md#get-apiv1process-logs) | Lab Leader | file 00 §3, UC-LL-11, GBR-QC-07 |
| `PUT /api/v1/production-steps/{id}` | [productionApi.updateStep](api-examples/production.md#put-apiv1production-stepsid) | System Admin | UC-SA-15, GBR-SA-07 |
| `POST /api/v1/production-steps/{id}/{activate\|deactivate}` | [productionApi.setStepActive](api-examples/production.md#post-apiv1production-stepsidactivatedeactivate) | System Admin | UC-SA-15, GBR-SA-07 |
| `PUT /api/v1/system-parameters/{key}` | [productionApi.updateSystemParameter](api-examples/production.md#put-apiv1system-parameterskey) | System Admin | UC-SA-13 |
| `GET /api/v1/catalog/defect-codes` | [defectApi.getDefectCodes](api-examples/quality.md#get-apiv1catalogdefect-codes) | System Admin, QC | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `GET /api/v1/catalog/defect-groups` | [defectApi.getDefectGroups](api-examples/quality.md#get-apiv1catalogdefect-groups) | QC | GBR-QC-11 |
| `PUT /api/v1/catalog/defect-groups/{id}` | [defectApi.renameDefectGroup](api-examples/quality.md#put-apiv1catalogdefect-groupsid) | System Admin | UC-SA-16 |
| `POST /api/v1/catalog/defect-codes` | [defectApi.createDefectCode](api-examples/quality.md#post-apiv1catalogdefect-codes) | System Admin | UC-SA-16 |
| `PUT /api/v1/catalog/defect-codes/{id}` | [defectApi.updateDefectCode](api-examples/quality.md#put-apiv1catalogdefect-codesid) | System Admin | GBR-SA-08 |
| `POST /api/v1/catalog/defect-codes/{id}/{activate\|deactivate}` | [defectApi.setDefectCodeActive](api-examples/quality.md#post-apiv1catalogdefect-codesidactivatedeactivate) | System Admin, QC | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `POST /api/v1/jobs/{jobId}/defect-reports` | [defectApi.reportDefect](api-examples/quality.md#post-apiv1jobsjobiddefect-reports) | Worker, QC | UC-WK-03, UC-QC-02 |
| `GET /api/v1/defect-reports` | [defectApi.getDefectReports](api-examples/quality.md#get-apiv1defect-reports) | Lab Leader | UC-LL-04 |
| `POST /api/v1/defect-reports/{reportId}/disposition` | [defectApi.decide](api-examples/quality.md#post-apiv1defect-reportsreportiddisposition) | Lab Leader | UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21 |
| `GET /api/v1/reports/worker-statistics` | [reportApi.getWorkerStatistics](api-examples/report.md#get-apiv1reportsworker-statistics) | Lab Leader | UC-LL-11, UC-LL-09 |
| `POST /api/v1/warranty-requests/{requestId}/cancel` | [warrantyApi.cancelRequest](api-examples/warranty.md#post-apiv1warranty-requestsrequestidcancel) | Sales | UC-SL-16 |
| `POST /api/v1/warranty-requests/{requestId}/accept` | [warrantyApi.accept](api-examples/warranty.md#post-apiv1warranty-requestsrequestidaccept) | CS | UC-CS-11 |
| `POST /api/v1/warranty-requests/{requestId}/reject` | [warrantyApi.reject](api-examples/warranty.md#post-apiv1warranty-requestsrequestidreject) | CS | UC-CS-11 |
| `PUT /api/v1/warranty-requests/{requestId}` | [warrantyApi.update](api-examples/warranty.md#put-apiv1warranty-requestsrequestid) | CS | UC-CS-06 |
| `POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back` | [warrantyApi.markOldLensSentBack](api-examples/warranty.md#post-apiv1warranty-requestsrequestidold-lenssent-back) | CS | UC-CS-06 |
| `POST /api/v1/warranty-requests/{requestId}/old-lens/received` | [warrantyApi.markOldLensReceived](api-examples/warranty.md#post-apiv1warranty-requestsrequestidold-lensreceived) | CS | UC-CS-06, GBR-CS-02 |
| `POST /api/v1/warranty-requests/{requestId}/request-physical-lens` | [warrantyApi.requestPhysicalLens](api-examples/warranty.md#post-apiv1warranty-requestsrequestidrequest-physical-lens) | QC | UC-QC-05 |
| `GET /api/v1/warranty-tickets` | [warrantyTicketApi.getTickets](api-examples/warranty.md#get-apiv1warranty-tickets) | CS | UC-CS-05, GBR-CS-01 |
| `GET /api/v1/warranty-tickets/{ticketId}` | [warrantyTicketApi.getTicket](api-examples/warranty.md#get-apiv1warranty-ticketsticketid) | CS | UC-CS-07 |
| `POST /api/v1/rx-orders/{orderId}/warranty-tickets` | [warrantyTicketApi.create](api-examples/warranty.md#post-apiv1rx-ordersorderidwarranty-tickets) | CS | UC-CS-04 |
| `DELETE /api/v1/warranty-tickets/{ticketId}` | [warrantyTicketApi.remove](api-examples/warranty.md#delete-apiv1warranty-ticketsticketid) | CS | UC-CS-07 (chỉ CS; xoá mềm, DR-08) |

## C. Enum / trạng thái BE khác nghĩa nghiệp vụ (hoặc FE có, BE không có)

| BE (develop) | FE / nghiệp vụ | Nguồn |
|---|---|---|
| JOB: `ProductionJobStatus` (ACTIVE, COMPLETED, STOPPED) + `StageExecutionStatus` + `LensStatus` (12 mã) | Trạm Worker / QC hiển thị 8 trạng thái. FE suy ra bằng `jobDisplayStatus()`; `GET /jobs` lọc `displayStatuses` | UC-WK-01…04, UC-QC-01/02, gap B16 |
| Không có cột trạng thái báo lỗi trong DB | `DEFECT_STATUS`: AWAITING_LAB_DECISION, DECIDED (cập nhật 21/11: bỏ WAITING_QC_CONFIRMATION và DISMISSED vì báo cáo của thợ gửi thẳng Lab Leader) | UC-WK-03, UC-QC-02, UC-LL-04, gap B17 |
| `ApprovalRequestType`: NEW_DEALER_TERMS, ORDER_DISCOUNT, WARRANTY_PRICE | FE có thêm `DEALER_DISCOUNT` (Sales đề xuất đổi chiết khấu đại lý), giữ theo quyết định 14/11 | UC-SL-14, gap B5 |
| `OldLensStatus.WILL_BE_SENT` / `WAITING_RETURN` | FE đề xuất: WILL_BE_SENT = đại lý cam kết gửi tròng cũ khi tạo yêu cầu; WAITING_RETURN = QC đã yêu cầu gửi về, đang chờ (G7). Chưa màn nào đặt WILL_BE_SENT | gap B14 |
| `DiscountInput`: PERCENT, AMOUNT | FE có thêm GIFT (hàng tặng, tổng 0), chờ DN trả lời (G7) | xem D |
| `RecallRequestStatus`: PENDING, APPROVED, DECLINED | FE dùng đúng 3 giá trị (14/11, thay Request Order Change). CS duyệt (UC-CS-02) chưa có endpoint | UC-DE-03, UC-CS-02 |
| Không có cột lý do trả đơn | FE `OrderReturnSource` (CS_RETURN, RECALL_ACCEPTED, DISCOUNT_REJECTED) | UC-DE-13, gap B2 |
| `dto.response.dealer.BranchResponse` = {id, name} (dropdown) | FE `BranchResponse` = chi nhánh đầy đủ (`GET /branches/{id}`, UC-DE-07); FE đặt tên DTO của BE là `BranchOptionResponse` | đề xuất BE đổi tên (G) |
| `RoleCode` 10 role | FE đã bỏ MANAGER, TECHNICIAN, WAREHOUSE (14/11) | DB V11 `role` |

## D. FE không có nguồn (TODO(CHECK))

**Trong code (11 chỗ):**

| Vị trí | Mô tả | Đề xuất |
|---|---|---|
| `frontend/src/constants/orderRules.ts:49` | - GIFT: free of charge (Zenoptic "hàng tặng"), total 0 = discount 100%. TODO(CHECK): no DB V11 value (discount_input is | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |
| `frontend/src/constants/productionRules.ts:99` | TODO(CHECK): hỏi chú Thế Anh – đơn có dòng Coat One lẫn dòng có AR dùng chung công đoạn 4 (có thể cần order_item_stage). | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/domains/account/api/accountApi.ts:37` | TODO(CHECK): DB V11 seeds 10 fixed roles; proposal: no delete (docs/be-missing-for-review.md § D). | Không xoá role (DB seed 10 role cố định); bỏ nút xoá khi nhóm đồng ý |
| `frontend/src/domains/order/constants/orderEnums.ts:18` | rx_order.discount_input (backend DiscountInput). GIFT of BUSINESS_PRICE_MODES has no DB value: TODO(CHECK). */ | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |
| `frontend/src/types/api/catalog.ts:40` | TODO(CHECK): row of the Zenoptic import file; no source in DB V11 or Report 3. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:56` | FE keeps, TODO(CHECK): the Zenoptic reference compares signed SPH + CYL to -mcomp; no source in DB V11. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:87` | TODO(CHECK): service name of the Zenoptic reference form; no source in DB V11. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:89` | TODO(CHECK): 'eye' \| 'order' of the Zenoptic reference; DB V11 has price_unit only. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:91` | TODO(CHECK): tinting service flag of the Zenoptic reference; DB V11 has the rules' tint_allowed only. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/order.ts:241` | rx_order.discount_input (DB V11): PERCENT \| AMOUNT. TODO(CHECK): GIFT (hàng tặng, total 0) has no DB value; ask whether it is | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |
| `frontend/src/utils/zenoptic/businessPricing.mjs:4` | TODO(CHECK): 'gift' (hàng tặng) has no DB V11 value nor Report 3 source (docs/be-missing-for-review.md § D). | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |

**GIFT (hàng tặng), các vị trí đang dùng:**
- `frontend/src/constants/orderRules.ts`: `BUSINESS_PRICE_MODES`, `salesOrderTotal`.
- `frontend/src/types/order.ts`: `BusinessPriceMode`.
- `frontend/src/utils/zenoptic/businessPricing.mjs`, `orderValidation.mjs`.
- `frontend/src/domains/order/pages/RxOrderFormPage.tsx`: ô "Hàng tặng" trong form Sales.

Đề xuất: chờ DN trả lời (G7).

**Hàm service chưa tìm thấy nguồn (0):** không còn. 21 dòng ở bản trước đã được điền nguồn (review 14/11); `DELETE /roles/{id}` vẫn TODO(CHECK) ở bảng trên.

**Role bị bỏ (MANAGER, TECHNICIAN, WAREHOUSE):** không có màn nào chỉ dành cho 3 role này (không route, không menu), nên không còn gì để giữ hay bỏ.

**Khác:** `AuthResponse.avatarUrl` (ảnh đại diện trên header và trang Tài khoản): chưa tìm thấy nguồn. Đề xuất giữ (optional).

## E. Đã đổi theo BE

- **Path (3):**
  - `/catalog/lenses` → `/catalog/lens-products` (GET, POST, PUT);
  - thêm `GET /dealers/{id}/branches`;
  - `GET /dealers/me` không còn nhận `?dealerId` (Sales lấy đại lý qua `GET /dealers/{id}`, BE-MISSING).
- **Field:**
  - dealer: `dealerName` → `name`, thêm `defaultDiscountPct`; chi nhánh dropdown `nameBranch` → `name`;
  - tròng: 8 tên đổi (`brand` → `brandName`, `designName` → `lensDesignName`, `refractiveIndex` → `refractiveIndexValue`,
    `refractiveIndexLabel` → `refractiveIndexName`, `polarxName` → `colorFeatureName`, `unitPricePair` → `retailPricePair`,
    `unitPriceSingle` → `retailPricePiece`, + các *Id);
  - dịch vụ: `serviceName` → `name`, `groupName` → `serviceGroupName`, `chargeBasis` → `priceUnit`, + `serviceGroupId`,
    `mandatoryOverLimit`, `rules[]`;
  - giới hạn kỹ thuật: tra theo `lensTypeId` / `refractiveIndexId` / `lensDesignId` thay vì tên.
  - Màn hình không đổi: mapper chuyển sang view model cũ.
- **Enum:**
  - bỏ 3 role;
  - JOB: `status` gộp → `jobStatus` + `stageStatus` + `lensStatus`;
  - `OldLensStatus` + `WILL_BE_SENT`;
  - thêm file enum cho mỗi domain, và bảng `ORDER_STATUS_ID`.
- **Mã lỗi:**
  - `NOT_FOUND` / `ORDER_NOT_FOUND` / `JOB_NOT_FOUND` / `OUT_OF_SCOPE` (ngoài phạm vi) → `RESOURCE_NOT_FOUND`;
  - `DUPLICATE_TAX_CODE` / `EMAIL` / `BRANCH_NAME` / `BANK_REFERENCE` và `DUPLICATE` (409, Admin) → `DUPLICATE_RESOURCE` + `errors[{field}]`;
  - `INVALID_RX_DATA` → `VALIDATION_FAILED`;
  - `STALE_DATA` (Admin) → `OPTIMISTIC_LOCK`;
  - thêm câu tiếng Việt cho 9 mã BE;
  - `ORDER_STATUS_CHANGED` gộp vào `ORDER_STATE_CHANGED`.
- **Theo review nghiệp vụ 14/11:**
  - bỏ tier (ngoài v1, cô Thu 10/11): xoá `GET /catalog/dealer-tiers`, `tierCode`; UC-SL-12 = Create Credit Limit Request,
    `POST /credit-requests {requestType: "RAISE_LIMIT", dealerId, proposedLimit, reason}`; `TIER_REQUEST_PENDING` → `CREDIT_REQUEST_PENDING`;
  - Request Order Change → recall (quyết định 03/11): `POST /rx-orders/{id}/recall-requests {reason}`, bỏ nội dung đơn đề xuất đổi
    và form `/orders/:id/change`; `ORDER_CHANGE_*` / `CHANGE_REQUEST_PENDING` → `RECALL_PENDING` (riêng "đơn đã sản xuất" →
    `ORDER_STATE_CHANGED`); `changeRequestState` → `recallStatus`; `SETUP_LOCKED` giữ;
  - bỏ `GET /catalog/order-priorities` và `priority`; dùng `isUrgent: boolean` (`rx_order.is_urgent`);
  - `DELETE /warranty-tickets/{id}` chỉ CS (UC-CS-07).
- **Khác:**
  - xoá `legacyStatusMap.ts` (BE develop đã dùng mã V11);
  - gộp 6 endpoint đang có nhiều hàm;
  - mock bật / tắt theo domain;
  - sửa route BRANCH (`alsoFor`).

## F. Mã lỗi đề xuất cho BE (mock đang trả, `ErrorCode` chưa có, 60 mã)

Câu tiếng Việt FE đã có trong `frontend/src/locales/vi/common.json` → `errors`. Nguồn lấy từ dòng api-catalog nhắc đến mã.
Mã 400 chi tiết của màn Admin (`REQUIRED`, `INVALID_FORMAT`, `RULE_VIOLATION`, `INVALID_REFERENCE`, `OUT_OF_RANGE`,
`DUPLICATE` trong danh sách) BE nên trả là `VALIDATION_FAILED` + `errors[]` (xem G1).

| Mã | HTTP | Khi nào (câu FE) | UC / GBR | Mock |
|---|---|---|---|---|
| `AMOUNT_ABOVE_DEBT` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-07, MSG-SL-18, MSG-SL-21 | mockDealerFinance |
| `APPROVAL_REQUEST_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockDealerFinance |
| `AR_COATED_ONCE` | 409 | Tròng đã phủ AR, không phủ lại lần hai. | UC-WK-02, UC-LL-05, GBR-LL-18 | mockProduction |
| `BANK_ACCOUNT_NOT_SET` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-07, MSG-SL-18, MSG-SL-21 | mockDealerFinance |
| `BATCH_NOT_ALLOWED` | 400 | Các JOB đã chọn không thể xử lý cùng một lô. | GBR-WK-01, coating_batch, production_stage.is_batch | mockProduction |
| `CREDIT_REQUEST_PENDING` | 409 | Đại lý đang có đề xuất tăng hạn mức chờ duyệt. | UC-SL-12, MSG-SL-32 | mockDealerFinance |
| `CREDIT_REQUEST_STATE_CHANGED` | 409 | Yêu cầu tín dụng đã được xử lý hoặc không còn chờ duyệt (đơn không còn bị giữ). Màn hình đã tải lại. | UC-AC-08, MSG-AC-21 | mockDealerFinance |
| `DEALER_NOT_ACTIVE` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-12, GBR-SL-25, MSG-SL-32 | mockDealerFinance |
| `DEALER_STATUS_NOT_ALLOWED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-04, MSG-SL-13 | mockDealerFinance |
| `DEFECT_ALREADY_OPEN` | 409 | JOB này đã có báo lỗi đang chờ QC xác nhận. | UC-WK-03, UC-QC-02 | mockProduction |
| `DEFECT_CODE_USED` | 409 | Mã lỗi đã được dùng: chỉ sửa được tên. Hãy ngừng dùng mã này và thêm mã mới. | GBR-SA-08 | mockAdmin |
| `DEFECT_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-LL-05, GBR-LL-18, GBR-CM-26 | mockProduction |
| `DISCOUNT_NEEDS_SALES` | 422 | Chiết khấu của đơn vượt mức cho phép. Sales phụ trách cần sửa chiết khấu trước khi gửi lại. | UC-DE-13, GBR-CM-23, MSG-DE-23 | mockRxOrder |
| `DISCOUNT_REASON_REQUIRED` | 422 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockDealerFinance |
| `DISCOUNT_REQUEST_PENDING` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-14, GBR-SL-32, MSG-SL-37 | mockDealerFinance |
| `DUPLICATE` | 400 | Giá trị đã tồn tại. | UC-SA-02, UC-SL-03, MSG-CM-16 | mockAdmin |
| `EMPLOYEE_NOT_ELIGIBLE` | 400 | Nhân viên đã ngừng làm hoặc đã có tài khoản. | UC-SA-02 | mockAdmin |
| `FILE_UNSUPPORTED` | 400 | Chỉ nhận file .xlsx. | UC-SA-12, UC-SA-14, catalog_import | mockAdmin |
| `IMPORT_NOTHING_TO_SAVE` | 409 | File không có thay đổi hợp lệ để nhập. | UC-SA-12, UC-SA-14, catalog_import | mockAdmin |
| `INVALID_FORMAT` | 400 | Dữ liệu không đúng định dạng. | chưa tìm thấy nguồn | mockAdmin |
| `INVALID_REFERENCE` | 400 | Giá trị chọn không còn tồn tại. | chưa tìm thấy nguồn | mockAdmin |
| `ITEM_HAS_NO_JOB` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockWarranty |
| `JOB_NUMBER_IN_USE` | 409 | Số JOB này đang được dùng cho một JOB chưa đóng. | UC-LL-05, GBR-LL-18, GBR-CM-26 | mockProduction |
| `JOB_OWNER_ONLY` | 403 | Chỉ người đã bắt đầu công đoạn mới được hoàn thành. | GBR-WK-01, coating_batch, production_stage.is_batch | mockProduction |
| `JOB_QTY_MISMATCH` | 400 | OK + NG phải bằng số tròng của JOB. | stage_execution.ng_qty | mockProduction |
| `JOB_STATE_CHANGED` | 409 | Trạng thái JOB đã thay đổi. Danh sách đã được tải lại, vui lòng thử lại. | UC-WK-02, UC-QC-01, UC-WK-03 | mockProduction |
| `LAST_ADMIN` | 409 | Phải còn ít nhất một System Admin đang hoạt động. | UC-SA-03, GBR-SA-02, UC-SA-04 | mockAdmin |
| `OLD_LENS_ALREADY_REQUESTED` | 409 | Tròng cũ đã được yêu cầu gửi về hoặc Lab đã nhận. | UC-QC-05 | mockWarranty |
| `OLD_LENS_REQUIRED` | 400 | Claim lặp: Lab phải nhận được tròng cũ trước khi Rework miễn phí. | UC-QC-05, GBR-QC-12, MSG-QC-07 | mockWarranty |
| `OLD_LENS_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-CS-06 | mockWarranty |
| `OPTIMISTIC_LOCK` | 409 | Dữ liệu đã thay đổi, vui lòng tải lại. | UC-DE-13, GBR-DE-12, UC-AC-08 | mockAdmin, mockDealerFinance, mockRxOrder |
| `ORDER_NOT_DELIVERED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-11, MSG-SL-51, MSG-SL-47 | mockWarranty |
| `ORDER_NOT_READY` | 409 | Đơn phải đang sản xuất và mọi JOB đã hoàn tất mới ghi nhận sẵn sàng giao được. | UC-WK-05 | mockProduction |
| `ORDER_STATE_CHANGED` | 409 | Trạng thái đơn đã thay đổi. Tải lại trang rồi thử lại. | UC-DE-03 (MSG-DE-02), UC-DE-13, UC-CS-04 | mockProduction, mockRecall, mockRxOrder, mockWarranty |
| `OUT_OF_RANGE` | 400 | Giá trị nằm ngoài khoảng hợp lệ. | chưa tìm thấy nguồn | mockAdmin |
| `PARAMETER_AFFECTS_DEALERS` | 409 | Có đại lý nằm ngoài hạn mức mới. | UC-SA-13 | mockAdmin |
| `PAYMENT_REQUEST_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-10, MSG-SL-59 | mockDealerFinance |
| `PIN_NOT_SUPPORTED` | 409 | Tài khoản không gắn với nhân viên nên không có PIN. | UC-SA-05 | mockAdmin |
| `PRICE_LIST_DATE_CONFLICT` | 409 | Đã có bảng giá khác hiệu lực cùng ngày. | UC-SA-08 | mockAdmin |
| `PRICE_LIST_INCOMPLETE` | 409 | Bảng giá còn dòng chưa có giá. | UC-SA-08 | mockAdmin |
| `PRICE_LIST_NOT_DRAFT` | 409 | Chỉ sửa hoặc phát hành được bản nháp. | chưa tìm thấy nguồn | mockAdmin |
| `PRICE_NOT_APPROVED` | 409 | Giá ưu đãi đang chờ duyệt hoặc đã bị từ chối. | UC-CS-14 | mockWarranty |
| `QC_STEP_REQUIRED` | 409 | Bước QC là bắt buộc, không ngừng dùng được. | UC-SA-15, GBR-SA-07 | mockAdmin |
| `RECALL_PENDING` | 409 | Đơn đang có yêu cầu thu hồi chờ CS quyết định. | UC-DE-03, GBR-DE-02, MSG-DE-03 | mockProduction, mockRecall |
| `REQUIRED` | 400 | Thiếu thông tin bắt buộc. | UC-DE-13, GBR-CM-23, MSG-DE-23 | mockAdmin |
| `ROLE_INCOMPATIBLE` | 400 | Không gán vai trò đại lý cho tài khoản nội bộ. | UC-SA-02, UC-SA-03, GBR-SA-02 | mockAdmin |
| `ROLE_IN_USE` | 409 | Vai trò đang được gán cho tài khoản (kể cả tài khoản đã vô hiệu), không xoá được. | UC-SA-01 | mockAdmin |
| `ROLE_PROTECTED` | 409 | Vai trò mặc định chỉ xem. | UC-SA-01 | mockAdmin |
| `RULE_VIOLATION` | 400 | Dữ liệu vi phạm quy tắc nghiệp vụ. | chưa tìm thấy nguồn | mockAdmin |
| `SERVICE_PROTECTED` | 409 | Dịch vụ gia công vượt giới hạn là bắt buộc, không ngừng dùng hay xoá được. | GBR-02, additional_service.is_mandatory_over_limit | mockAdmin |
| `SETUP_INCOMPLETE` | 400 | Cần nhập đủ số JOB và phôi cho mọi cặp tròng, và công đoạn của đơn. | chưa tìm thấy nguồn | mockProduction |
| `SETUP_LOCKED` | 409 | Đang có yêu cầu thu hồi đơn; thiết lập bị khóa. | UC-DE-03 (recall chờ CS), UC-LL-01 | mockProduction |
| `SIMILAR_DEALER` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-03, MSG-CM-16, GBR-SL-08 | mockDealerFinance |
| `WARRANTY_NOT_RELEASABLE` | 409 | Đang chờ đại lý đồng ý và giá cuối. | UC-LL-12 | mockWarranty |
| `WARRANTY_REQUEST_LOCKED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-16, MSG-SL-54 | mockWarranty |
| `WARRANTY_REQUEST_OPEN` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-11, MSG-SL-51, MSG-SL-47 | mockWarranty |
| `WARRANTY_STATE_CHANGED` | 409 | Yêu cầu bảo hành đã thay đổi nên không cập nhật được nữa. Màn hình đã được tải lại. | MSG-CS-03 | mockWarranty |
| `WARRANTY_TICKET_EXISTS` | 409 | Đơn này đã có ticket bảo hành. | UC-CS-04, MSG-CS-04, MSG-CS-06 | mockWarranty |
| `WARRANTY_TICKET_HAS_REQUESTS` | 409 | Ticket đã có yêu cầu bảo hành nên không xóa được. | UC-CS-07, MSG-CS-07 | mockWarranty |
| `WARRANTY_VERIFICATION_INCOMPLETE` | 400 | Nhập số đo lensmeter và kết luận kỹ thuật ít nhất 20 ký tự. | UC-QC-05, GBR-QC-12, MSG-QC-07 | mockWarranty |

## G. Câu hỏi cho BE

1. **Lỗi theo ô:**
   - Bean Validation trả `VALIDATION_FAILED` + `errors[{field, message}]`; message lấy từ annotation (tiếng Anh).
   - Màn Admin đang phân biệt `REQUIRED` / `INVALID_FORMAT` / `RULE_VIOLATION`…
   - Hỏi: BE trả mã chi tiết ở `errors[].code` được không, hay FE chỉ hiện `errors[].message`? Message có tiếng Việt không?
2. **`GET /rx-orders` cho vai trò nhà máy:**
   - Hỏi: một DTO `RxOrderSummaryResponse` có thêm các field sản xuất (A), bỏ giá / đại lý (GBR-CM-08)? Hay BE muốn endpoint riêng?
   - FE hiện dùng 1 hàm + mapper.
3. **Lọc trạng thái đơn:**
   - `RxOrderFilter` mới nhận `statusIds` (số) hay mã (`statusCodes`)?
   - FE có `ORDER_STATUS_ID` nếu BE giữ id.
4. **JOB:**
   - DTO job trả cả 3 enum (`jobStatus`, `stageStatus`, `lensStatus`)?
   - Quy tắc suy ra trạng thái trạm (`jobDisplayStatus`, mục C) có đúng không?
   - `GET /jobs` lọc thế nào: `displayStatuses` (BE tự suy) hay 3 tham số theo 3 enum?
5. **Báo lỗi (`DEFECT_STATUS`):** suy từ `LensStatus` + `lab_disposition`, hay BE thêm cột?
6. **Bản Admin của catalog:**
   - Hỏi: thêm tham số vào `GET /lens-products` | `additional-services` (BE đổi path ở 5a81511; `technical-limits` BE đã bỏ, đang hỏi trenpt)
     (`includeUnavailable` / `admin` / `includeInactive` + phân trang, trả `PageResponse`) đúng như FE đang gọi? Hay tách path?
   - Chú ý: cùng path, có filter thì trả Page, không có thì trả List.
7. **Sales chọn đại lý cho form đơn:**
   - Sales cần `GET /dealers/{id}` (chi tiết, BE-MISSING) để lấy đầu đơn.
   - Hỏi: BE thêm endpoint này, hay `GET /dealers/me` nhận `dealerId` cho Sales?
8. **Tên DTO:** đổi `dto.response.dealer.BranchResponse` (dropdown) thành `BranchOptionResponse` để khỏi trùng với chi tiết chi nhánh?
9. **version:**
   - BE có bắt buộc `version` ở các thao tác sửa / duyệt không? Mã lỗi có đúng `OPTIMISTIC_LOCK` (409) không?
10. **Tham số hệ thống:**
    - `GET /system-parameters` (danh sách) và `PUT /system-parameters/{key}`; 409 `PARAMETER_AFFECTS_DEALERS`.
    - Khoá `DIA_MAX` không có trong seed V11 (gap B23).
11. **Hạn nợ:** `dueDate` có trong DTO đơn / công nợ không, hay FE tự tính?
12. **Nhóm lỗi bảo hành:** DTO dùng mã `G1`–`G8` hay `defectGroupId`? Dữ liệu chữ tự do cũ có được migrate không?
13. **DB V11.2:** khi nào có file SQL (seed trạng thái, role, nhóm lỗi, tham số) trong repo để FE đối chiếu?
14. **Ticket bảo hành:** `warranty_ticket` cần cột xoá mềm (DR-08: deleted_at / deleted_by / delete_reason); `DELETE /warranty-tickets/{id}` chỉ CS (UC-CS-07).
15. **Mã lỗi trạng thái:** đề xuất BE dùng chung `INVALID_STATE` (409) thay cho các `*_STATE_CHANGED` (`ORDER_STATE_CHANGED`,
    `JOB_STATE_CHANGED`, `DEFECT_STATE_CHANGED`, `WARRANTY_STATE_CHANGED`, `OLD_LENS_STATE_CHANGED`, `PAYMENT_REQUEST_STATE_CHANGED`,
    `APPROVAL_REQUEST_STATE_CHANGED`), `message` nói rõ trạng thái hiện tại. FE đổi một chỗ (`common.errors`) khi BE chốt.
16. **Recall:** CS duyệt / từ chối (UC-CS-02) cần endpoint (vd `POST /recall-requests/{id}/approve` | `decline` + `decisionNote`); APPROVED trả đơn về RETURNED?
17. **Chờ trả lời / chưa có đặc tả:**
    - (a) `OldLensStatus` (đề xuất): `WILL_BE_SENT` = đại lý cam kết gửi tròng cũ khi tạo yêu cầu bảo hành; `WAITING_RETURN` = QC đã yêu cầu gửi về, đang chờ.
    - (b) GIFT (hàng tặng, tổng 0): chờ DN trả lời; nếu giữ thì `discount_input` cần thêm giá trị.
    - (c) UC-LL-14 (Cancel / Restore Order) chưa có đặc tả trong Report 3; FE đang làm theo docs/business/01-lab-leader.md.
18. **Catalog / tra cứu / dashboard (16/11):**
    - (a) Bản Admin `GET /catalog/lens-products`, `/catalog/additional-services`: FE giữ path cũ (BE-MISSING). BE muốn thêm tham số vào `/lens-products`, `/additional-services` hay giữ `/catalog/...`?
    - (b) `LensProductResponse` không có chiết suất dạng số; FE đọc từ `refractiveIndexName` ("1.60 MR-8" → 1.60). Thêm `refractiveIndexValue`? Thêm `lwCode` (DB V11 16/11), `serviceCode` cho dịch vụ?
    - (c) Tra cứu UC-DR-09: mở rộng `GET /blanks` (trang + lọc chiết suất, chất liệu, thương hiệu, dia, base, ADD, blankType; trả addPower, blankType) và `GET /catalog/lens-products` (lọc designId, materialId, colorId, colorFeatureId; ACTIVE gồm chưa có giá / chưa có phôi). Bảng `blank` không có màu / tính năng: GBR-DR-12 nói bộ lọc chung áp cho cả hai danh sách — thêm cột hay chỉ lọc tròng?
    - (d) Trưởng lab là actor UC-DR-09 (có cột giá lẻ) nhưng file 00 §2 cấm role nhà máy thấy giá: FE ẩn cột giá, mock trả giá null cho LAB_LEADER. BE xác nhận bỏ giá trong response cho LAB_LEADER?
    - (e) Dashboard: 5 endpoint `/dashboard/*` (api-catalog § report). GBR-DR-01 cấp quyền dashboard theo tài khoản nhưng DB V11 chỉ có `role_permission`: hiện theo role (Giám đốc 4 tab; Trưởng lab Phôi + Kỹ thuật RX; Kế toán chưa). Cần permission riêng (vd `DASHBOARD_OVERVIEW`…) không?
    - (f) GBR-DR-07 ghi dải độ / CYL / độ đậm nhuộm là tham số hệ thống nhưng seed `system_parameter` không có: thêm key hay giữ hằng số?
    - (g) GBR-DR-02 Report 3 còn kỳ "tuần"; DN A23 chỉ ngày / tháng / quý / 6 tháng / năm: FE bỏ "tuần", đề nghị sửa Report 3.
    - (h) Nhận biết "Smart Thin", "Blue Relax trên đổi màu", "tráng gương", "phân cực" trong đơn bằng cột nào (liên quan câu dịch vụ 6 số ở db-v11-recheck.md D3)?
19. **Công đoạn / thống kê sản xuất (16/11, cập nhật 17/11):**
    - (a) ~~8 công đoạn~~ **Đã chốt (17/11, cập nhật 19/11):** DB V11 bản gộp (develop 4ace2cb) giữ 5 công đoạn (1 Preparation, 2 Surface, 3 Hard Coat, 4 AR Coat, 5 Printing & Packing); QC1 / QC2 là bước kiểm (`production_step.is_qc_step`) của công đoạn 2 / 4 (QC2 nằm ở bước 2 của công đoạn 4 AR Coat). FE theo 5 công đoạn, mã công đoạn 5 = `PRINTING_PACKING` như `ProductionStageResponse`. `JobOperationController` vẫn còn nhánh tên "QC1" / "QC2" / "Printing" / "Packing" của mô hình 8 công đoạn: BE dọn lại.
    - (b) `production_stage` không có cột mã; BE suy `stageCode` từ `stage_no` (`case 1 -> "PREPARATION"`… ở `JobOperationController`, `ProcessLogController`) còn `/reports/worker-statistics` trả `"STAGE_" + stageNo`. Thêm cột `stage_code` để mọi endpoint trả cùng mã?
    - (c) ~~sửa test thành công đoạn 8~~: với 5 công đoạn, đóng gói là Ready to delivery của đơn (UC-WK-05, cổng G5), không phải một công đoạn của JOB.
    - (d) AC-13: thêm `GET /reports/production-statistics` và `/sources` (api-catalog § report). Kỳ có "tuần" theo bản 15 (khác dashboard). Mặc định = tháng trước; FE hiểu "ngày / tuần / quý / năm" là kỳ đầy đủ gần nhất (hôm qua, tuần trước…) — BE xác nhận?
    - (e) Đạt QC lần đầu tính cho thợ của công đoạn ngay trước QC (Surface → QC1, in tròng ở công đoạn 5 → QC2)? Các công đoạn khác không có tỷ lệ.
    - (f) **17/11, theo DB V11:** thống kê theo 5 công đoạn; sản lượng chỉ từ `stage_execution` FINISHED; `ngQty` cộng mọi lần ghi (cả STOPPED); `finishedLenses` (mẫu số tỷ lệ lỗi); `produced` = tròng QC2 PASS; `qcInspectors` từ `qc_inspection` (qc1, qc2, passed, failed theo `inspected_by`); nguồn thêm metric `ng`, `produced` và field `status`, `ngQty`.
20. **Kế toán: Yêu cầu thanh toán (16/11, quyết định theo DB V11):**
    - (a) FIFO phân bổ theo **hạn trả cũ nhất trước** (comment DB `payment_allocation`), trùng hạn thì đơn giao trước; ghi chú ⚠ AC-09/10 ghi "giao sớm nhất trước" → đề nghị sửa Report 3. BE lưu `payment_allocation` lúc confirm (mock FE tính lại).
    - (b) Lý do từ chối ≤ 255 (DB `reject_reason` VARCHAR(255)); ghi chú ⚠ ghi ≤ 500.
    - (c) PENDING: ghi chú khi xác nhận (⚠ AC-09/10 có) – `payment_request` không có cột; thêm cột hay bỏ khỏi spec?
    - (d) `bank_ref` chỉ 1 cột: Sales khai khi nộp chứng từ (UC-SL-10), Kế toán sửa / xác nhận lúc confirm. BE lưu cả hai hay ghi đè?
    - (e) Lịch sử trạng thái dựng từ `created_at`, `evidence_submitted_at`, `decided_at`, `cancelled_at`; chứng từ cũ của lần bị từ chối (nộp lại) không còn chỗ lưu (gap B10). Cần bảng lịch sử?
    - (f) Mã lỗi mới: `PAYMENT_REQUEST_STATE_CHANGED` (409), `PAYMENT_SELF_DECISION` (403, four-eyes). BE thêm vào `ErrorCode` + messages.properties.
21. **Kế toán: Xác minh mã đại lý (16/11):**
    - (a) PENDING: ảnh giấy phép kinh doanh – `attachment` không có owner `dealer_id` (chỉ delivery / defect_report / warranty_request / payment_request). Thêm cột hay bảng riêng? FE chưa hiển thị.
    - (b) PENDING: người / thời điểm xác minh – không có cột riêng, chỉ trong audit (Envers `audit_revision`). Cần API đọc lịch sử đại lý từ audit, hoặc thêm `code_verified_by / _at`?
    - (c) Mã chính thức theo GBR-AC-14: chỉ chữ số, ≤ 10 (DB `dealer_code` VARCHAR(20) chứa được). Mã lỗi mới `DEALER_CODE_VERIFIED` (409) khi mã đã xác minh.
22. **Kế toán: điều khoản tín dụng / đổi Sales (16/11):**
    - (a) Lý do đổi Sales ≤ 255 theo DB `sales_assignment.reason` (GBR-AC-05 ghi ≤ 500). Lý do sửa điều khoản ≤ 500 (GBR-AC-04): `dealer` không có cột lý do → chỉ lưu trong audit; BE xác nhận?
    - (b) Danh sách Sales cho Kế toán: mở rộng `GET /employees` với `role=SALES&status=ACTIVE` (hiện chỉ Admin / nhà máy được gọi). BE muốn endpoint riêng không?
    - (c) Mã lỗi `DEALER_STATUS_NOT_ALLOWED` (409) khi đại lý không còn ở trạng thái cho phép (MSG-CM-24).
23. **Đồng bộ DB V11 bản gộp + V12 cho LL / Thợ / QC / Giám đốc / Kế toán (17/11):**
    - (a) **Bộ API chính:** BE đang có hai bộ song song: `/jobs/*` (start, complete, qc-pass, defect-reports; FE đang dùng) và `/qc/inspections/pass|fail`, `/qc/worker-defects`, `/qc/dispositions/rework|remake|reject`, `/station/*` (dùng `jobLensId`, `responsibleStageId`, `responsibleWorkerId`, số đo `sph` / `cyl` / `axis`; khớp `qc_inspection` / `defect_report` của DB hơn). Bộ nào là chính? FE sẽ nối theo bộ BE chọn.
    - (b) Cổng QC (phương án C, chốt 16/11): G1 bắt đầu công đoạn N khi công đoạn trước trong bộ của đơn FINISHED; G2 ghi QC1 khi công đoạn 2 FINISHED (tròng → `WAITING_QC1`); G3 bắt đầu công đoạn 3 khi mọi tròng của JOB `PASS_1`; G4 ghi QC2 khi công đoạn 5 FINISHED (tròng → `WAITING_QC2`); G5 Ready to delivery khi mọi tròng của đơn `PASS_2`. Mã lỗi đề xuất khi chưa qua cổng: `QC_GATE_NOT_PASSED` (409).
    - (c) `GET /rx-orders/{id}/photos/{photoId}` chưa cho LAB_LEADER (và QC): Lab Leader cần xem ảnh sản phẩm khi duyệt đơn (UC-LL-01). FE gọi qua `orderApi.getPhoto`; mock chỉ hiện tên file.
    - (d) `ProductionSetupItemResponse.skipArCoat` ngược nghĩa với `coating.has_ar_coat`; FE dùng `hasArCoat` (mapper sẽ đảo khi nối).
    - (e) QC cũng cần quyền `GET /rx-orders/{id}/photos/{photoId}` (đối chiếu ảnh sản phẩm khi kiểm QC1 / QC2), cùng với LAB_LEADER ở (c).
    - (f) **BE tự tính `ng_qty`, không nhận từ request** (chốt 17/11, sửa lần 2): NG ghi ngay lúc thợ báo lỗi: thợ báo lỗi khi công đoạn đang IN_PROCESS thì lần ghi công đoạn đó chuyển `STOPPED`, `ng_qty` = số mắt báo lỗi (BOTH = 2), `stop_reason` = "Defect reported"; lần ghi `FINISHED` có OK = số tròng của JOB, NG = 0. KPI: sản lượng chỉ tính lần ghi FINISHED; NG cộng từ mọi lần ghi (cả STOPPED). `ProcessLogResponse` cần `status` (FINISHED / STOPPED) và `stopReason`; `/reports/worker-statistics` và `/reports/production-statistics` tính theo luật KPI này. `CompleteJobRequest` / `BatchCompleteRequest` của BE còn okQty, ngQty, machine, note: đề nghị bỏ; FE gửi `complete` không body và `batch-complete` chỉ `jobIds[]`. `stage_execution` không có cột máy / ghi chú (DB V11). **Tài liệu:** Report 3 UC-WK-02 bỏ bước nhập OK / NG (8.1, 8.2, 11.1).
    - (g) Mẻ phủ (`coating_batch`, GBR-WK-01): một thợ bắt đầu và hoàn thành cả mẻ; thợ khác hoàn thành → 403 `JOB_OWNER_ONLY`; `batch-complete` thiếu JOB của mẻ hoặc trộn mẻ → 400 `BATCH_NOT_ALLOWED`. Công đoạn 1 / 2 / 5: người bắt đầu JOB mới hoàn thành.
    - (i) **QC theo từng mắt** (chốt 17/11): `qc_inspection` một dòng mỗi `job_lens` (PASS / FAIL, measured_sph / _cyl / _axis, remarks). FE gửi `QcInspectionRequest` {checkpoint, eyes[]} trong `POST /jobs/{id}/qc-pass` (mọi mắt đạt) và trong báo cáo lỗi của QC (`inspection`; `eye` = các mắt FAIL). BE `/jobs/{id}/qc-pass` không nhận body; `/qc/inspections/pass|fail` nhận từng `jobLensId` + `sph` / `cyl` / `axis`: chọn một kiểu. `DefectReportDetailResponse` cần `inspections[]` để Lab xem số đo. Lọc hàng chờ theo cổng: thêm `qcGate` vào `GET /jobs` (FE đang tách QC1 / QC2 / thợ báo ở client).
    - (j) `GET /jobs/{id}` trả `routeStageIds` ở bản develop, FE dùng `orderStageIds` (mapper `domains/production/mappers/jobMapper.ts` đọc cả hai): thống nhất một tên.
    - (k) Lab xử lý lỗi (`lab_disposition`): REWORK bắt buộc `return_stage_id` = công đoạn 2 / 3 và tạo lần ghi công đoạn mới `is_rework = 1`; `ProcessLogResponse` cần `isRework`. REMAKE ghi `remake_job_id`; REJECTED bắt buộc `reason`. Tròng đã phủ AR chỉ REMAKE / REJECTED (GBR-CM-26). `DefectReportDetailResponse` cần `qcRecommendation` (đã có ở BE) và `inspections[]`.
    - (h) Báo lỗi của thợ: `defect_report` gắn JOB + `eye`; `responsible_stage_id` bắt buộc, `responsible_worker_id` và `description` (≤ 500) tuỳ chọn. Tên field lệch: FE `originStageId` / `responsibleEmployeeId` – BE `responsibleStageId` / `responsibleWorkerId` (`WorkerDefectRequest` còn dùng `jobLensId`, DB không còn `job_lens_id`). PENDING: luồng thợ báo → QC xác nhận / bác (DB không có trạng thái báo cáo).
24. **`GET /employees` chặn QC / Lab Leader / thợ (21/11, develop 3abe8a3):**
   - BE chỉ cho `EMPLOYEE_MANAGE` / `DEALER_FINANCE_MANAGE`; form báo lỗi (ô "người chịu trách nhiệm", UC-QC, UC-WK) nhận 403.
   - Hỏi: mở `GET /employees` cho `DEFECT_REPORT` / QC / LAB_LEADER / WORKER (chỉ `department=PRODUCTION`), hay thêm `/employees/lookup` cho sản xuất như CS?
25. **`reason` bắt buộc ở API Admin:**
   - `PUT /users/{id}`, `PUT /users/{id}/roles`, `POST/PUT /roles`, `DELETE /roles/{id}` bắt buộc `reason`; UC-SA không có ô lý do.
   - FE đang gửi lý do cố định theo thao tác (`ADMIN_REASON` trong `domains/account/mappers/accountMapper.ts`). Hỏi: cho phép rỗng như `AccountActionRequest`, hay nhóm thêm ô nhập?
26. **Lỗi BE thấy khi chạy thử trên DB từ `docker/init-db` (21/11, develop 3abe8a3):**
   - `POST /payment-requests` trả 500: `transfer_content` = mã yêu cầu + mã đại lý (`PR2611001 DLR-HN-001`), mà CHECK `chk_payment_request_transfer_format` chỉ cho `[A-Za-z0-9]+` sau dấu cách. Mã đại lý seed đều có `-`, nên Sales không tạo được yêu cầu nào. Sửa: bỏ `-` khỏi mã đại lý khi ghép, hoặc nới CHECK.
   - `PUT /system-parameters/{key}` trả 500 với tham số kiểu STRING (`FACTORY_BANK_NAME`, `FACTORY_BANK_ACCOUNT_NAME`): `AdminSystemParameterServiceImpl.validateAffectedDealers` đổi mọi giá trị sang `BigDecimal`. Admin không đặt được tài khoản ngân hàng nhà máy (GBR-SL-14).
   - `GET /dashboard/overview` trả 500: câu SQL theo tháng (`DATE_FORMAT(qi.inspected_at,'%Y-%m')`) vi phạm `only_full_group_by` (mặc định của MySQL 8.4, Docker cũng vậy).
   - `GET /catalog/order-statuses` trả 404: chưa có API danh mục trạng thái đơn (docs/conventions.md § Trạng thái).
27. **`WarrantyController` không kiểm tra role (develop 3abe8a3):** mọi tài khoản đăng nhập gọi được QC kiểm tra (`qc-verification`), Lab Leader cho làm lại (`release`), CS nhận / từ chối. Cần `@PreAuthorize` theo UC (QC: UC-QC-05; Lab Leader: UC-LL-12; CS: UC-CS-11). BE cũng chưa có: huỷ yêu cầu (UC-SL-16), sửa yêu cầu / trả tròng cũ (UC-CS-06), báo giá / phản hồi đại lý (UC-CS-14), QC yêu cầu gửi tròng (UC-QC-05).
28. **Cập nhật 23/11 (develop 20d264d, Trên 22/11): FE đã nối, còn thiếu:**
   - Đã nối: CS nhận / trả đơn, gửi lại đơn có `version`, thu hồi có tên và ghi chú, lịch sử đơn; tạo đại lý / chi nhánh, chi nhánh, tổng hợp đơn chi nhánh, tình trạng tín dụng; Sales huỷ phiếu thanh toán, đề xuất tăng hạn mức, đề xuất chiết khấu; gửi / huỷ yêu cầu bảo hành, CS nhận / từ chối; danh sách, chi tiết, tạo phiếu bảo hành. Mục 27 phần role đã xong (trừ huỷ phiếu).
   - **Giao hàng:** đã nối (develop 6e8de22, edbb76d: chi tiết đơn có `deliveries[]` cho Dealer, Branch, Sales, CS, kèm `items`, `proofPhotos`, tên người gửi / ghi nhận). Còn thiếu: `POST /deliveries` không có `salesEmployeeId` (Sales tự giao, UC-CS-08) và chưa có `@PreAuthorize`; `cannotProduce` chỉ có `createdById`, thiếu tên người báo.
   - **Bảo hành:** chi tiết phiếu thiếu `history`; CS sửa yêu cầu (`PUT /warranty-requests/{id}`, develop e64bb85) không nhận `appendNote` (ghi chú bổ sung khi QC chưa kết luận). Đã có từ f4acbc7: huỷ phiếu `DELETE` + `reason`, phân quyền CS; tròng cũ gửi về / đã nhận.
   - **Tên người:** `changedByName`, `requestedByName`, `decidedByName` đang là tên đăng nhập, không phải họ tên nhân viên.
   - **Thanh toán / tín dụng:** đã có `bankAccount` ở chi tiết phiếu (9cb3aa6), `allocatedAt` (4d51b7d), `closedReason` của yêu cầu tín dụng (8d681ef) và đề xuất chiết khấu (9bb6fe7). Còn thiếu: nộp chứng từ chỉ nhận file (không có ngày chuyển khoản, mã giao dịch, ghi chú, UC-SL-10).
   - Còn mock: bảo hành báo giá / phản hồi đại lý (UC-CS-14). Develop 88e5e74 có `POST /warranty-requests/{id}/warranty-order` (CS tạo đơn có phí, tự nhập chiết khấu), khác UC-CS-14 ⚠ 10/11 và file 00 (CS chỉ ghi giá tiêu chuẩn theo mắt, giá ưu đãi do Sales đề xuất / Giám đốc duyệt, CS ghi phản hồi đại lý): cần nhóm chốt. Đã có từ 98fecdc: xuất danh sách đơn, `GET /employees/{id}`, `reason` không bắt buộc ở API Admin, QC yêu cầu tròng thật. Chưa có: quên mật khẩu, hồ sơ cá nhân.
   - Recall (UC-DE-03 / UC-CS-02): nhóm chốt 25/11 giữ Recall theo SRS; bỏ Request Order Change (develop 59c1cf0 đã gỡ endpoint thu hồi trùng).
29. **Cập nhật 25/11 (develop fb1b5d3, Trên 25/11; đối chiếu SRS 23/11):**
   - Đã có: hồ sơ cá nhân `GET/PATCH /auth/profile` (UC-AU-04/05), `appendNote` khi sửa yêu cầu bảo hành (UC-CS-06), tên người báo không sản xuất được (UC-CS-10), họ tên người xử lý thu hồi (UC-CS-02), `@PreAuthorize` CS cho `POST /deliveries` (UC-CS-08), tạo đại lý chặn trùng mã số thuế / SĐT / email (UC-SL-03 bước 8.1 bản mới, GBR-SL-06). FE đã nối.
   - UC-CS-14 (26/11): BE có `warranty-order` (88e5e74) + `decline-chargeable` (4286f96), khớp Report 3 bản 23/11; FE đã nối, gỡ `quote` / `dealer-response`. **BE THIẾU FIELD** ở `WarrantyRequestResponse`: giá gốc từng mắt làm lại (CS không xem được giá trên đơn gốc nên form không hiện được giá gốc / tổng sau chiết khấu) và đơn bảo hành đang gắn (`warrantyOrder {id, orderCode}`) để ẩn nút tạo đơn.
   - Còn thiếu: `changedByName` của lịch sử đơn vẫn là tên đăng nhập (UC-CS-10); người yêu cầu thu hồi là tài khoản đại lý thì tên trả `null`.
   - Migration `Migrate_Dealer_Phone_Unique.sql` lỗi nếu DB đang có hai đại lý trùng SĐT: dọn dữ liệu trùng trước khi chạy.
30. **Quên mật khẩu qua link email — khôi phục 26/11** (25/11 đã bỏ; Admin không đặt lại được mật khẩu đại lý nên đại lý quên mật khẩu không có đường nào). Chỉ tài khoản DEALER / BRANCH đang hoạt động; nhân viên nội bộ nhờ Admin (UC-SA-05). FE đã có lại màn và chạy mock (`BE_MISSING`). Cần BE:
   - `POST /auth/password-reset/request` {email}: public, luôn 200 cùng một câu (không lộ email có tồn tại); tài khoản hợp lệ thì tạo token, gửi link `{FE}/reset-password?token=…` qua `EmailService`; link mới thay link cũ; giới hạn số lần gửi.
   - `GET /auth/password-reset/validate?token=` → `{valid}`.
   - `POST /auth/password-reset/confirm` {token, newPassword}: 8–64 ký tự, có chữ và số, khác mật khẩu cũ; lỗi 400 `RESET_LINK_INVALID` / `RESET_PASSWORD_INVALID` / `RESET_PASSWORD_UNCHANGED`. Thành công: đổi mật khẩu, bỏ cờ `must_change_password`, huỷ token, huỷ các phiên (`authValidAfter`); không tự đăng nhập.
   - Bảng token: chỉ lưu băm của token, `expires_at` (15 phút, PENDING), `used_at`. Cấu hình SMTP (`MAIL_USERNAME` / `MAIL_PASSWORD`).
   - SRS: Report 3 để ở backlog ("Reset Password (e-mail link)"); nhóm viết UC (đề xuất UC-AU-06).
31. **Không gửi email: mật khẩu tạm hiện một lần (nhóm chốt 25/11):** IPOMS không có hệ thống email. Mật khẩu tạm không gửi qua mail mà trả về cho người thao tác, hiện **một lần** để giao trực tiếp, giống PIN (BE đã trả PIN). Tài khoản vẫn bị đánh dấu `must_change_password` và phải đổi ở lần đăng nhập đầu (UC-AU-03 luồng 1.1). Cần BE:
   - **Admin — đã có (develop 5dd11ca, 26/11):** `POST /users` trả `temporaryPassword` cạnh `pin`; `POST /users/{id}/reset-password` trả `{ temporaryPassword }`; bỏ gửi email. Nguyên tắc giao mật khẩu nhóm chốt 26/11 (file 00 §10.10).
   - **Còn cần BE:** bỏ điều kiện "chưa đổi mật khẩu lần đầu" ở `POST /dealers|branches/{id}/temporary-password` (dự phòng khi email sai); API sửa email liên hệ đại lý / chi nhánh (đồng bộ `user_account.email`); quên mật khẩu (mục 30).
   - **Đã có (develop 3a0b706, 25/11):** `POST /dealers`, `POST /branches` trả `temporaryPassword` (null khi đại lý chờ duyệt), không gửi email; `POST /dealers/{id}/temporary-password`, `POST /branches/{id}/temporary-password` (Sales, đại lý Active được giao, tài khoản chưa đổi mật khẩu lần đầu, khác → 409 `DEALER_STATUS_NOT_ALLOWED`) cấp mật khẩu tạm mới (UC-SL-03 bước 11.1). Đại lý được Giám đốc duyệt: BE đặt mật khẩu ngẫu nhiên không gửi ai, **Sales cấp bằng nút "Cấp mật khẩu tạm"** ở chi tiết đại lý. FE đã nối.
   - Lệch SRS: GBR-SA-04 / UC-SA-05, UC-SA-02, UC-SL-03/04 ghi "gửi tới email"; nhóm cần sửa SRS theo quyết định này.
32. **PIN trạm 4 chữ số (nhóm chốt 25/11) — BE đã sửa (develop d5d5a3b, `PIN_LENGTH = 4`).** Ghi chú cũ: `UserAccountServiceImpl` sinh PIN bằng `generateSecret(6, "0123456789")` ở 2 chỗ (tạo tài khoản, đặt lại PIN, UC-SA-02/05): đổi thành 4 chữ số. `PinLoginRequest` giữ `d{4,6}` để các PIN 6 số đã cấp vẫn đăng nhập được tới khi Admin đặt lại; nếu muốn chỉ còn 4 số thì đổi thành `d{4}` sau khi đã đặt lại hết. Ghi luật này vào SRS (hiện không nêu độ dài PIN).

33. **Validate: BE sửa theo FE (người dùng chốt 26/11) — BE đã làm phần lớn (develop PR #22, đã thử 26/11 với BE thật):** ngày hẹn trả, độ đậm nhuộm, SĐT hồ sơ / tài khoản / nhân viên, mã nhân viên, quy tắc mật khẩu đều trả 400 `VALIDATION_FAILED` theo field. **Còn thiếu:** chi nhánh bắt buộc mới áp cho tài khoản trụ sở đại lý; **Sales đặt hộ vẫn gửi được đơn không có chi nhánh** (đã thử: tạo được đơn `DLR-HN-001-sales-2611-005` trên DB local) → áp cùng luật ở nhánh Sales của `RxOrderServiceImpl`. Mã role, luật đại lý 41001, mã Daisy dịch vụ cắt tròng: **FE đã sửa theo BE (26/11)** — mã role theo `^[A-Z][A-Z0-9_]{2,29}$`; bỏ 2 luật Zenoptic không có trong SRS. FE hiện lỗi 400 của BE dưới từng ô của form đặt đơn. Ghi chú cũ: Đối chiếu Request DTO / service của BE với luật kiểm tra trên các màn Dealer, Branch, Sales, CS, Admin. FE giữ nguyên; BE bổ sung / sửa để khớp, trả 400 `VALIDATION_FAILED` kèm `errors[]` theo field.
   - **Đặt đơn RX** (`SaveRxOrderRequest`, UC-DE-01 / UC-DE-13):
     - `requestedDate` (ngày hẹn trả): FE **bắt buộc**, không trước hôm nay; BE chỉ `@FutureOrPresent`, cho null → thêm `@NotNull`.
     - `branchId`: FE bắt buộc khi tài khoản trụ sở có chi nhánh; BE cho null (`findBranch` trả null) → bắt buộc cho trụ sở có chi nhánh (Branch tự lấy chi nhánh của mình).
     - `storeStaffName`: FE bắt buộc khi tài khoản đại lý `41001` tự đặt (luật Zenoptic, không áp cho Sales); BE không bắt. **Nhóm xác nhận** luật riêng cho một mã đại lý trước khi BE làm.
     - `items[].tintDensity`: FE bắt buộc khi nhuộm Solid / Gradient; BE không bắt.
     - Mã dịch vụ Daisy khi chọn dịch vụ cắt tròng: FE bắt buộc; BE không có trường này. **Nhóm xác nhận** có giữ không.
     - Đã khớp: tên khách ≤ 100, SĐT `^[0-9+ ]{8,15}$`, ghi chú ≤ 500, SPH / CYL bắt buộc bước 0.25, AXIS khi CYL ≠ 0, PD bước 0.5, prism / cột đáy.
   - **Hồ sơ cá nhân** (`UpdatePersonalProfileRequest.phone`, UC-AU-05): FE `^0[0-9]{9}$` (10 số, đầu 0); BE `^(?=.*[0-9])[0-9+() .-]{1,15}$`.
   - **Đổi mật khẩu** (`ChangePasswordRequest`, UC-AU-03, màn Tài khoản): FE 8–64 ký tự, có ít nhất một chữ cái và một chữ số, khác mật khẩu cũ; BE 8–72, không bắt chữ / số.
   - **Admin tạo / sửa tài khoản** (`CreateUserRequest`, `UpdateUserRequest`, UC-SA-02): `phone` FE **bắt buộc**, `^0[0-9]{9}$`; BE không bắt buộc, `^[0-9+() .-]{0,15}$`.
   - **Admin nhân viên** (`SaveEmployeeRequest`, UC-SA-06): `phone` FE `^0[0-9]{9}$` (BE `^$|^[0-9+ -]{8,15}$`); `employeeCode` FE `^[A-Za-z0-9_-]{1,20}$` (BE chỉ `@Size(max = 20)`).
   - **Admin vai trò** (`CreateRoleRequest.code`, UC-SA-01): FE `^[A-Z0-9_]{1,30}$`, BE `^[A-Z][A-Z0-9_]{2,29}$` (bắt đầu bằng chữ, ≥ 3 ký tự) → **BE chặt hơn FE**; nhóm chốt một luật (FE đang cho mã như `1A` mà BE trả 400).
   - Đã khớp: tạo đại lý / chi nhánh (mã số thuế 10 / 13 số, SĐT `^0[0-9]{9}$`, email, độ dài), phiếu thanh toán, đề xuất hạn mức / chiết khấu, yêu cầu bảo hành, UC-CS-14, username, tham số hệ thống.
   - FE còn thiếu: form đặt đơn chưa gắn `errors[]` của BE vào từng ô (chỉ hiện thông báo chung) — làm khi BE đã trả đúng field.

34. **Chi tiết đơn thiếu mã Daisy của tròng (26/11) — BE đã thêm `OrderItemResponse.daisyCode` (develop aaf3f69), FE đã đọc.** Ghi chú cũ: `OrderItemResponse` (`GET /rx-orders/{id}`) có `lensId`, `lensName` (nameDaisy), `lwCode` nhưng không có `daisyCode`. Cần thêm `daisyCode` (từ `lens_product.daisy_code`). FE đang tra tạm theo `lensId` trong `GET /lens-products` (chỉ có tròng đang bán: tròng đã ngừng bán sẽ không hiện mã).

35. **Refresh token khi deploy khác tên miền (28/11):** FE đã nối `POST /auth/refresh` (develop 9f4d54b): gia hạn phiên 1 phút trước khi token hết hạn và thử lại một lần khi gặp 401; các lời gọi đăng nhập / refresh / đăng xuất / đổi mật khẩu gửi `withCredentials`. Cookie `refresh_token` đang `SameSite=Strict`: khi FE (Vercel) và BE (Railway) khác tên miền, trình duyệt không gửi cookie → refresh luôn thất bại (người dùng vẫn đăng nhập lại như trước). Cần BE: `SameSite=None` + `Secure` trên môi trường deploy và CORS `allowCredentials(true)` với origin cụ thể. Đăng nhập trạm bằng PIN chưa có cookie (chỉ web).

36. **Chi tiết đại lý của Sales thiếu "Người tạo" (28/11) — BE đã sửa (develop c4045bbe: `DealerResponse.createdBy`, họ tên, chỉ trả cho SALES); FE đã bỏ lời gọi `/sales-detail` (30/11).** Ghi chú cũ: `GET /dealers/{id}` (`DealerResponse`, FE `dealerApi.getDealer`) không có `createdBy` → màn Sales → Chi tiết đại lý (UC-SL-02, nhóm "Tài khoản & hồ sơ") hiện "Người tạo: Không có". `createdBy` chỉ có ở `GET /dealers/{id}/sales-detail` (`DealerDetailResponse`), nhưng endpoint này thiếu hạn mức / công nợ chi tiết, lịch sử phân công, `version` nên không thay thế được. Đề xuất: **thêm `createdBy` (họ tên người tạo) vào `DealerResponse`** của `GET /dealers/{id}`, rồi bỏ `/sales-detail` (conventions.md §3: mở rộng DTO có sẵn, không tạo endpoint chỉ để thêm field). FE (28/11) tạm gọi thêm `GET /dealers/{id}/sales-detail` (`dealerApi.getDealerCreator`) chỉ để lấy người tạo; BE thêm `createdBy` vào `DealerResponse` thì FE bỏ lời gọi thứ hai.

37. **Endpoint trùng việc, FE không dùng (28/11) — đề nghị xoá hoặc ghi rõ không dùng** (conventions.md §3: không có hai đường cho cùng một việc):
   - `GET /sales/approval-requests?dealerId=` (`ApprovalRequestController`): đề xuất chiết khấu của một đại lý. FE dùng `GET /approval-requests` (lọc theo đại lý) và `GET /credit-requests` cho tab "Đề xuất" (UC-SL-02).
   - `POST /deliveries/{id}/result` (`DeliveryController`): gộp kết quả giao. FE dùng `POST /deliveries/{id}/success` (kèm ảnh) và `POST /deliveries/{id}/fail` (kèm lý do) (UC-CS-03).
   - `GET /deliveries/{id}` (`DeliveryController`): thông tin giao hàng đã có trong `GET /rx-orders/{id}`.
   - `GET /lens-products/admin`, `POST /lens-products/{id}/activate`, `POST /lens-products/{id}/deactivate` (`LensProductController`): FE lấy danh sách qua `GET /lens-products?page=`, đổi trạng thái qua trường `status` của `PUT /lens-products/{id}` (UC-SA-11).
   - `GET /dealers/{id}/sales-detail`: FE không gọi nữa (30/11, mục 36 đã xong); BE có thể xoá.

**Kiểm thử luồng chính trên BE thật (28–29/11).** Chạy trọn một đơn bằng các hàm `domains/*/api` của FE và mở màn từng role: đặt đơn
(Dealer, đơn `DLR-HN-001_CN-01-2611-006`) → CS nhận → Lab Leader phát lệnh → công đoạn 1–5 + QC1 / QC2 → đóng gói → CS giao → giao thành
công kèm ảnh: **chạy thông**, màn không lỗi. Luồng bảo hành trên cùng đơn: tự tạo ticket `WT-2611-001`, Dealer gửi yêu cầu, CS chấp nhận,
nhận tròng cũ, QC kết luận, Lab Leader phát lệnh, sản xuất lại: chạy được, nhưng **kẹt ở bước giao lại** (mục 43). Các mục dưới là phần BE cần sửa.

38. **RÚT LẠI (30/11) — ghi sai, cần BE hoàn tác `c3db32d0`.** GBR-CM-08 và GBR-CM-25 quy định màn đại lý chỉ có giá lẻ; chiết khấu và giá
    sau chiết khấu chỉ cho Sales, Kế toán, Giám đốc, nên BE trả `null` cho Dealer / Branch là **đúng**. Mục này ghi là lỗi mà không đối chiếu
    luật, câu "người dùng chốt" cũng không đúng. Commit `c3db32d0` đã làm theo: `GET /rx-orders/{id}` và `POST /rx-orders/submit` giờ trả
    `discountPercent`, `discountAmount`, `total` cho Dealer / Branch. FE không hiện, nhưng dữ liệu vẫn lộ trong phản hồi API. Cần BE ẩn lại
    như trước. ~~Ghi chú cũ: đơn của đại lý không có giá sau chiết khấu (UC-DE-01, GBR-CM-15):~~ `POST /rx-orders/submit` và `GET /rx-orders/{id}` của đơn do
    Dealer / Branch gửi trả `total = null`, `discountPercent = null`, `discountAmount = null` (chỉ có `retailTotal`). Màn chi tiết đơn chỉ hiện
    "Tổng giá lẻ". Cần BE áp chiết khấu mặc định của đại lý (`dealer.default_discount_pct`) khi gửi đơn và trả `discountPercent`,
    `discountAmount`, `total` (người dùng chốt: FE chờ BE).
39. **BE gửi `lwCode` cho Dealer / Branch / Sales (quyết định 14/11: mã LW chỉ cho CS / nhà máy) — BE đã sửa (develop c12f63bf: chỉ CS và LAB_LEADER nhận).** Câu hỏi: QC cũng là nhà máy nhưng không nhận `lwCode`; màn QC xem thông số đơn vì vậy không có mã LW. Ghi chú cũ: `OrderItemResponse.lwCode` của
    `GET /rx-orders/{id}` vẫn có giá trị khi người gọi là DEALER. FE đã tự ẩn (29/11, `OrderDetailPage`, chỉ hiện khi không phải tài khoản
    đại lý / Sales); BE nên bỏ field này theo role người gọi.
40. **Tên người giao / người ghi kết quả giao hàng — BE đã sửa (develop eba03db4: họ tên nhân viên).** Ghi chú cũ: trong `deliveries[]` của `GET /rx-orders/{id}`, `dispatchedByName` và `recordedByName`
    luôn `null`, còn `createdByName` là tên đăng nhập (`cs`) chứ không phải họ tên → màn chi tiết đơn hiện "Gửi lúc cs · 23:44". Cần trả
    họ tên nhân viên (`employee.full_name`) cho cả hai field.
41. **`deliveredAt` là `Instant`, lệch quy ước ngày giờ (api-wiring-guide: giờ VN không offset):** `DeliverySuccessRequest.deliveredAt`
    kiểu `java.time.Instant` nên `"2026-11-28T23:43:00"` bị 400 `BAD_REQUEST` ("Invalid request"); phải gửi `...Z`. FE hiện gửi
    `toISOString()` (có `Z`) nên vẫn chạy. Đề xuất đổi sang `LocalDateTime` (giờ VN) như các field khác, hoặc ghi rõ ngoại lệ này; khi đổi,
    báo FE để bỏ `toISOString()`.
42. **Thông báo lỗi theo ô nhập đang là tiếng Anh:** FE hiện nguyên văn `errors[].message` của 400 `VALIDATION_FAILED` dưới từng ô (theo
    hướng "validate theo BE"), mà `messages.properties` viết tiếng Anh, ví dụ Head Office gửi đơn không chọn chi nhánh → "Please select a
    receiving branch.". Cần thống nhất: BE trả message tiếng Việt (thêm `messages_vi.properties` / chọn theo `Accept-Language`), hoặc FE
    dịch theo mã lỗi của từng field (BE phải trả thêm mã, ví dụ `MSG-CM-02`).
43. **Bảo hành miễn phí làm trên đơn gốc không giao lại được (UC-LL-12, GBR-LL-32) — hết hiệu lực (develop ce42882e, luồng bảo hành thống nhất, file 00 §5 cập nhật 03/12):** mọi yêu cầu FREE làm trên đơn mới `-BH` 0đ do QC duyệt tạo ở Received, đơn gốc giữ Success Delivery; `release` không body. Ghi chú cũ:
    `POST /warranty-requests/{id}/release` (`WarrantyRequestServiceImpl.approveWarrantyRemake`) chỉ tạo JOB mới và đặt yêu cầu
    `IN_PRODUCTION`; **bỏ qua `productionMode` và `blankId`** FE gửi, và **không chuyển đơn gốc sang `WARRANTY_IN_PROGRESS`**. Đơn vẫn
    `SUCCESS_DELIVERY`, nên sau khi JOB bảo hành chạy xong 5 công đoạn + QC1 / QC2:
    - màn Sẵn sàng giao (`GET /packing-orders`) không có đơn;
    - `POST /rx-orders/{id}/ready-to-delivery` trả 400 "Đơn hàng phải ở trạng thái Đang sản xuất (IN_PROCESS)…";
    - `POST /deliveries` trả 409 `ORDER_STATE_CHANGED`;
    - yêu cầu kẹt ở `IN_PRODUCTION`, không bao giờ đóng (`closure` REWORK_DELIVERED).

    Cần BE: `REUSE_ORIGINAL` → đơn gốc chuyển `WARRANTY_IN_PROGRESS`; đóng gói nhận đơn ở `WARRANTY_IN_PROGRESS`; giao xong → đơn về
    `SUCCESS_DELIVERY` và yêu cầu `CLOSED` (REWORK_DELIVERED); dùng `blankId` Lab Leader chọn; trả `release.productionMode` (đã ghi ở bảng A).
    Đã thử: yêu cầu `WR-2611-001`, JOB `BH888043` trên đơn id 6 (DB local).
44. **Bảo hành miễn phí quá 1 tháng chưa có nhánh tạo đơn `-BH` (GBR-LL-32) — BE đã sửa (develop ce42882e, luồng bảo hành thống nhất, file 00 §5 cập nhật 03/12):** luôn tạo đơn `-BH`; quá 30 ngày Lab Leader nhập số JOB mới. Ghi chú cũ: `productionMode = NEW_BH_ORDER` bị bỏ qua, BE luôn tạo JOB
    trên đơn gốc. Cần tạo đơn mới `<mã gốc>-BH` giá 0 (không tính doanh thu / công nợ), JOB mới theo số LensWare Lab Leader nhập.
45. **JOB bảo hành làm cả hai mắt dù chỉ làm lại một mắt — BE đã sửa (develop ce42882e):** đơn `-BH` chỉ chép mắt của yêu cầu (`RxOrderServiceImpl.copyWarrantyItem`, theo `warranty_request.eye`). Ghi chú cũ: yêu cầu `WR-2611-001` có
    `eyesToRework = ["R"]`, nhưng JOB `BH888043` tạo `job_lens` cho cả L và R (`approveWarrantyRemake` lấy mọi `order_eye` của dòng). Cần chỉ
    tạo `job_lens` cho các mắt trong `eyesToRework`.
46. **Mã đơn làm lại tính phí cần đối chiếu (UC-CS-14) — nhóm đã chốt (file 00 §5 cập nhật 03/12):** cả FREE và CHARGEABLE dùng mã `<mã gốc>-BH`, `-BH2`…; giữ cách BE đang làm. Ghi chú cũ: `POST /warranty-requests/{id}/warranty-order` tạo đơn
    `DLR-HN-001_CN-01-2611-006-BH` (450.000 đ, Pending). File 00 ghi "đơn có phí mang mã như đơn thường"; hậu tố `-BH` dành cho đơn miễn phí
    quá 1 tháng, và ticket không tự tạo cho đơn `-BH` (đơn có phí giao xong sẽ không có ticket). Cần nhóm xác nhận theo Report 3 bản 23/11,
    rồi BE sửa mã (ví dụ sinh mã như đơn thường, liên kết yêu cầu qua `warranty_request`).
47. **`GET /blanks` thiếu `page` và `lensId` trả 500:** `UnsatisfiedServletRequestParameterException` rơi vào handler chung → 500
    `INTERNAL_ERROR`. Nên trả 400 (thêm exception này vào `handleBadRequest` của `GlobalExceptionHandler`). FE không gọi kiểu này (chỉ gặp
    khi thử tay). Ghi thêm: máy local chưa cấu hình SMTP nên mail báo yêu cầu bảo hành mới lỗi trong log (`MailAuthenticationException`),
    không ảnh hưởng luồng; liên quan mục 31 (IPOMS không gửi email).
48. **Nhật ký công đoạn hiện sai tên công đoạn (UC-LL-11):** `GET /process-logs` (`ProcessLogServiceImpl`, khoảng dòng 90) suy
    `stage.stageCode` từ `stage_no` theo bảng **8 công đoạn cũ** (3 → `QC1`, 4 → `HARD_COAT`, 5 → `AR_COAT`, 6 → `PRINTING`…), trong khi hệ thống
    đã dùng 5 công đoạn (1 PREPARATION, 2 SURFACE, 3 HARD_COAT, 4 AR_COAT, 5 PRINTING_PACKING, như `GET /jobs`). Đã thử: JOB `E2E2451491` (tuyến
    bỏ AR) có dòng công đoạn id 3 "Hard Coat" mang mã `QC1` và công đoạn id 5 "Printing & Packing" mang mã `AR_COAT` → màn Nhật ký công đoạn
    hiện "Hard Coat" (không có bản dịch cho `QC1`) và "Phủ chống phản quang" cho JOB không phủ AR. Cần BE dùng cùng ánh xạ 5 công đoạn với
    `GET /jobs` (nên lấy từ một chỗ chung).
49. **Dịch vụ cộng thêm thiếu cờ để FE áp luật (UC-DE-01, GBR-CM-08):** `GET /additional-services` giờ trả `serviceCode` là **mã Daisy dạng
    số** (`100001`, `100023`) thay cho mã chữ cũ (`TINT_SOLID`, `MIRROR`, `BLUE_RELAX`, `SMART_MCOMP`, `OVER_LIMIT`). FE đã chuyển sang cờ BE có
    sẵn: `mirrorCoating` (hỏi màu tráng gương) và `mandatoryOverLimit` (dịch vụ vượt thông số, server tự thêm) (29/11). Còn thiếu cờ cho các luật
    sau, hiện **không chạy** với dữ liệu BE:
    - dịch vụ nhuộm (`tinting`): khoá khi tròng đổi màu;
    - Blue Relax: chỉ cho chọn khi tròng đổi màu;
    - Smart Thin Mcomp: tự thêm theo số mắt vượt Mcomp.

    Đề xuất: thêm cột / field loại dịch vụ (ví dụ `serviceType`: `TINT` / `MIRROR` / `BLUE_RELAX` / `SMART_MCOMP` / `OVER_LIMIT` / `OTHER`), hoặc
    cờ `tinting`, `requiresPhotochromic`. Gợi ý dưới mỗi dịch vụ FE lấy từ `note` (Admin nhập) → cờ → không hiện.
50. **Dữ liệu seed tiếng Anh, BE so khớp theo tên:**
    - Tên / mô tả 10 vai trò mặc định, tên 21 quyền và nhóm quyền (`ACCOUNT`, `DEALER`, `APPROVAL`, `CATALOG`, `PRODUCTION_CONFIG`,
      `SYSTEM`, `REPORT`, `DASHBOARD`…) đang là tiếng Anh. FE (29/11) dịch theo mã (`roleLabel`, `permissionLabel`, `permissionGroupLabel`);
      quyền / nhóm mới phải thêm bản dịch FE, nếu không màn hiện mã. Có thể seed tiếng Việt hoặc giữ như hiện tại.
    - Nhóm lỗi, mã lỗi, bước sản xuất: đổi sang tiếng Việt bằng script `docker/init-db/13-vietnamese-seed-names.sql` (chỉ chạy trên DB local);
      BE cần đưa vào seed chính / migration của môi trường chung nếu nhóm đồng ý. Tên bước còn chờ nhà máy xác nhận.
    - Tên công đoạn ("Preparation", "Hard Coat", "QC1"…) **giữ tiếng Anh** vì BE so khớp theo tên (`JobOperationServiceImpl`:
      `"QC1".equalsIgnoreCase(stage.getName())`, `ProductionStageResponse`, `DefectReportServiceImpl`). Đổi tên hiển thị sẽ làm hỏng luồng QC.
      Đề xuất BE so theo `stage_no` / mã cố định (conventions.md: tham chiếu qua hằng số, không tra theo tên).
51. **Câu hỏi: ma trận quyền của vai trò (UC-SA-01):** bảng `permission` chỉ có 21 quyền chi tiết (công nợ, thanh toán, danh mục, dashboard, quản
    trị). Phần lớn chức năng nghiệp vụ mở theo **mã vai trò** (khoảng 145 chỗ `hasRole` / `hasAnyRole`), nên ví dụ CS chỉ có đúng 1 quyền
    `CATALOG_VIEW_INTERNAL` trên màn Vai trò và quyền. Vai trò tuỳ chỉnh vẫn mang mã vai trò gốc nên dùng được mọi chức năng nghiệp vụ của vai trò
    gốc, Admin chỉ bớt được quyền chi tiết. Cần nhóm chốt:
    - (a) giữ như hiện tại, FE thêm ghi chú trên màn;
    - (b) BE tách thêm quyền cho đơn hàng / bảo hành / sản xuất để Admin bật tắt được như UC-SA-01 mô tả.
52. **Giá tham chiếu làm lại tính phí lấy từ danh mục hiện tại (30/11, UC-CS-14) — không cần sửa (file 00 §5 cập nhật 03/12: đơn `-BH` CHARGEABLE "giá theo bảng giá hiện tại").** Ghi chú cũ:
    `WarrantyRequestServiceImpl.buildQuoteBasis` dùng `lens.retailPricePair` / `retailPricePiece` của danh mục. File 00 (§ bảo hành): giá tiêu
    chuẩn = giá mắt đó **trên đơn gốc** → phải lấy giá đã chốt trên đơn (`order_item.unit_price`); nếu không, đổi bảng giá sẽ làm giá tham
    chiếu lệch với đơn đại lý đã mua.
53. **API bảo hành còn gửi tên đại lý / người gửi cho QC và Lab Leader (30/11, file 00 §2):** FE đã ẩn (`requestParties`, `hideParties`,
    develop d18d92e1), nhưng `GET /warranty-requests/{id}` vẫn trả `dealerName`, `branchName`, `submittedBy` cho hai role này. BE nên bỏ các
    field đó theo role, như `hideCommercialParties` ở `GET /rx-orders/{id}`.
54. **Ngưỡng giữ đơn vì chiết khấu sai (30/11, UC-DE-01 luồng Sales, GBR-CM-19, file 00: > 65% mới cần Giám đốc duyệt, quyết định 29/10):**
    `RxOrderServiceImpl.checkDiscount` so `discountPct` với `dealer.defaultDiscountPct` (có từ commit 788fde9d) thay vì tham số
    `MAX_DISCOUNT_PERCENT` (65). Ví dụ đại lý mặc định 10%: Sales nhập 20% thì FE báo được chấp nhận ngay, nhưng BE đòi lý do
    (`DISCOUNT_APPROVAL_REASON_REQUIRED`) và giữ On Hold – Discount. Chú thích `SubmitRxOrderRequest.discountApprovalReason` cũng ghi
    `MAX_DISCOUNT_PERCENT`. Cần BE: so với `MAX_DISCOUNT_PERCENT`, và lưu `approval_request.permitted_value` theo tham số này. Kết luận từ
    đọc code, chưa tạo đơn thử. Ghi thêm: FE tạm ẩn chế độ Hàng tặng (30/11, `GIFT_ORDER_ENABLED`, mục D); Sales vẫn tạo được đơn 0 ₫ bằng
    chiết khấu 100% hoặc tổng tiền 0.
55. **Việc cần làm: mã dealer VERIFIED trong demo / seed chưa đúng GBR-AC-14 (02/12):** đổi mã dealer VERIFIED trong demo / seed
    sang mã số theo GBR-AC-14 (ví dụ 1001–1004, không dùng mã thật) khi sinh lại demo data, trước khi deploy bản demo. Hiện
    `ipoms-data-demo.sql` và `docker/init-db/01-init.sql` dùng `DLR-HN-001`, `DLR-HCM-002`, `DLR-DN-003`, `DLR-HP-004`; không gây lỗi
    (định dạng chỉ kiểm khi gọi `PUT /dealers/{id}/verify-code`, nay `officialCode` chỉ chữ số, ≤ 10), mã đơn demo sẽ đổi theo.
56. **Việc cần làm: 4 migration mới của develop chưa vào schema đầy đủ (02/12, develop 415d61e, aebf89f):**
    `Migrate_Rx_Order_Service.sql` (bảng `rx_order_service`), `Migrate_Additional_Service_Tint_Type.sql` (`tint_type`),
    `Migrate_Color_Feature_Photochromic.sql` (`is_photochromic`), `Migrate_Service_Rule_Photochromic_Required.sql`
    (`photochromic_required`) chưa có trong `ipoms-schema-full.sql`, `docker/init-db` và README `docs/db`. DB dựng theo README sẽ
    thiếu cột / bảng mà entity đang dùng (test BE vẫn qua vì H2 dựng bảng từ entity). Đưa vào cùng đợt sinh lại demo data.
57. **Phí đánh gấp (PR #36, develop aebf89f; đơn vị `ORDER`, cộng sau chiết khấu) chưa có nguồn chốt DN (02/12):** BE tính dịch vụ
    `price_unit = ORDER` một lần cho cả đơn (`rx_order_service.unit_price` = `additional_service.retail_price`) và cộng **sau** chiết
    khấu (`RxOrderServiceImpl.syncOrderServices`, tính tổng ~dòng 1466–1486). Trái công thức DN "(giá lẻ + dịch vụ) × (1 − CK)" và
    GBR-CM-15. Thêm lỗi: ở chế độ Sales nhập số tiền ròng (`DiscountInput.AMOUNT`), BE cộng phí vào số đã nhập (nhập 1.000.000 →
    tổng 1.500.000), FE không biết. Phí vẫn vào kiểm tra hạn mức và công nợ (dùng `total_amount`). **Tạm không bật**; bỏ dịch vụ
    `990107` khỏi demo data khi sinh lại; hỏi DN sau đồ án. Người xử lý: Trên.
58. **FE mất dịch vụ theo cặp khi đơn có dịch vụ `ORDER` (02/12, PR #36):** từ develop aebf89f, `GET /rx-orders/{id}` trả
    `additionalServices` = chỉ dịch vụ theo đơn (trước đó BE không trả, FE gộp từ `items[].services`). FE dùng `additionalServices`
    khi mảng có phần tử, nên đơn có phí gấp: màn chi tiết chỉ hiện phí gấp, dòng "Phí dịch vụ" thiếu dịch vụ cặp
    (`OrderDetailPage.tsx:199`); mở lại nháp / đơn bị trả về chỉ còn phí gấp, gửi lại mất dịch vụ của dòng tròng
    (`orderMapper.ts:145`, `rxOrderFormState.ts:123`). Hướng sửa: luôn gộp `items[].services` với `additionalServices`. Người xử lý: Trên.
59. **Rule dịch vụ tạo / sửa từ FE Admin có `photochromic_allowed = false` (02/12, PR #36, develop 415d61e):** FE Admin chỉ gửi
    `lensTypeId`, `minIndexValue`; BE `saveRules` để rule mới mặc định `photochromic_allowed = false`, mà `findSelectableForLens` nay
    loại rule không cho phép đổi màu khi tròng có `color_feature.is_photochromic` → dịch vụ bị ẩn với mọi tròng đổi màu. Đề xuất BE
    mặc định `photochromicAllowed = true`, `photochromicRequired = false` khi không gửi. **Cần sửa trước khi deploy demo.** Người xử lý: Trên.
60. **FE chưa hỗ trợ cấu hình mới của PR #36 (02/12, Backlog):** FE Admin chưa có đơn vị `ORDER` (`catalogEnums.ts` `PRICE_UNITS` chỉ
    PAIR / PIECE), ô `tint_type`, cờ `photochromic_required`; FE đặt đơn chưa gửi `orderServiceIds`. Demo cấu hình bằng data.
61. **Nhắc lại mục 56 (02/12):** 4 migration mới (`Migrate_Rx_Order_Service.sql`, `Migrate_Additional_Service_Tint_Type.sql`,
    `Migrate_Color_Feature_Photochromic.sql`, `Migrate_Service_Rule_Photochromic_Required.sql`) phải vào `ipoms-schema-full.sql`,
    `docker/init-db` và **chạy trên DB Railway trước lần deploy tới**; thiếu thì BE lỗi khi đọc danh mục dịch vụ / đơn RX.
62. **`GET /branches` kiểm quyền theo role, chi tiết đại lý kiểm theo permission (02/12, Backlog):** `BranchController#getBranches`
    dùng `hasAnyRole('DEALER','SALES','ACCOUNTANT','DIRECTOR')` (và `resolveBranchListDealerId` kiểm role), còn `GET /dealers/{id}`,
    `/credit-status` dùng `DEALER_FINANCE_VIEW` / `DEALER_COMMERCIAL_VIEW`. Role tuỳ chỉnh tạo sau này có `DEALER_FINANCE_VIEW` sẽ xem
    được chi tiết đại lý nhưng tab Chi nhánh bị 403. Hiện chỉ có role chuẩn nên chưa ảnh hưởng; khi mở role tuỳ chỉnh thì đổi sang
    kiểm theo permission.
63. **Thống kê sản xuất: first-pass QC yield chưa tính theo từng nhân viên / công đoạn (02/12, Backlog, UC-AC-12/13):** GBR-AC-12
    ghi "Production statistics are calculated per employee and main production stage", nhưng `ProductionStatisticsServiceImpl` chỉ
    lấy QC lần đầu cho dòng tổng (`withQc` + `analytics.qcFirstPass`); dòng nhân viên / công đoạn dựng bằng `figures(rows, 0)` nên
    `qcInspected = qcPassedFirst = 0`, màn AC-13 và file export hiện "–" ở cột yield (chỉ dòng TOTAL có). Tỉ lệ lỗi, sản lượng,
    Remake, thời gian đã tính theo từng dòng. Cần: gán kết quả QC lần đầu (QC1 sau Surface, QC2 sau AR Coat) cho người làm công
    đoạn ngay trước đó rồi cộng theo nhân viên × công đoạn.
64. **Xác minh mã đại lý không kiểm tra mã còn là mã tạm (03/12, UC-AC-14, GBR-AC-14):** `DealerServiceImpl.verifyDealerCode` chỉ chặn
    đại lý REJECTED và version cũ, không kiểm tra `code_status = TO_VERIFY`. Đã thử trên DB demo: xác minh xong `TMP00001` → `9084891`,
    gọi `PUT /dealers/{id}/verify-code` lần hai vẫn đổi thành `90848911`; theo code, mã đại lý đã xác minh từ trước (ví dụ `DLR-HN-001`)
    cũng bị đổi được. GBR-AC-14: Kế toán thay **mã tạm** bằng mã chính thức. FE đã khoá nút (`canVerifyDealerCode`), nhưng gọi thẳng API
    thì qua. Cần BE: trả 409 khi `code_status` khác `TO_VERIFY`.
65. **Màn Giao hàng của CS không có nút thao tác (03/12, UC-CS-08, UC-CS-03):** `DeliveryManagementPage` lấy nút "Ghi đang giao" /
    "Ghi kết quả giao" từ `lastDelivery` và `unsentItemCount` của từng dòng `GET /rx-orders`, nhưng `RxOrderSummaryResponse` của BE không
    có hai field này (đã thử trên DB demo: 4 đơn Đang giao và 4 đơn Sẵn sàng giao đều hiện "Chưa giao hàng", không dòng nào có nút).
    CS vẫn làm được từ chi tiết đơn (bấm vào dòng), nên luồng không bị chặn. Cần BE thêm vào dòng danh sách: `unsentItemCount` (số cặp
    chưa giao) và `lastDelivery` (mã, phương thức, vận đơn, trạng thái, thời điểm của chuyến giao gần nhất), hoặc FE bỏ nút khỏi danh sách.
66. **Màn Xác minh mã của Kế toán hiện "Sales tạo: -" (03/12, UC-AC-14):** `GET /dealers/{id}` chỉ trả `createdBy` cho SALES
    (develop c4045bbe, `isSales()`), nhưng màn Verify Dealer Code của Kế toán cần người tạo để đối chiếu. Cần BE trả `createdBy` cả cho
    Kế toán (và Giám đốc).
67. **Migration loại nhuộm thiếu cột ở bảng lịch sử: tạo / sửa dịch vụ lỗi 500 (03/12, develop 415d61e, liên quan mục 56, 61):**
    `AdditionalService` có `@Audited`, nên Envers ghi cả `tint_type` vào `additional_service_aud`, nhưng
    `Migrate_Additional_Service_Tint_Type.sql` chỉ thêm cột vào `additional_service`. Đã thử trên DB demo: `POST
    /catalog/additional-services` trả 500 "Unknown column 'tint_type'" ở `insert into additional_service_aud`; mọi lần Admin lưu dịch vụ
    (UC-SA-10) đều lỗi như vậy. Cần thêm `ALTER TABLE additional_service_aud ADD COLUMN tint_type VARCHAR(20) NULL;` vào migration và
    vào schema đầy đủ, **chạy trên Railway trước khi deploy**. Đã chạy trên DB dev và DB demo cục bộ (03/12); sau đó tạo, sửa, ngừng dùng
    dịch vụ đều chạy. Các entity khác đổi trong đợt này (`ServiceRule`, `ColorFeature`, `RxOrder`, `RxOrderAdditionalService`,
    `WarrantyRequest`) không có `@Audited` nên không bị.
68. **Danh sách đơn: nhãn "Sắp đến hạn thanh toán" tính sai nguồn (03/12, UC-DE-04, UC-SL-05/06, GBR-SL-27):** `OrderListPage`
    (dùng chung Sales / CS / Dealer) gắn nhãn này bằng hàm FE `isPaymentDueSoon`, lấy `dueDate` của dòng `GET /rx-orders` làm hạn thanh
    toán, không có thì lấy ngày giao + 30 ngày, rồi báo khi còn ≤ 5 ngày. Nhưng `RxOrderSummaryResponse.dueDate` là **ngày giao dự kiến**
    (`expected_date`, không có thì `requested_date`, `RxOrderServiceImpl` dòng 532), không phải hạn thanh toán. 30 và 5 cũng viết cứng thay
    cho tham số `DEFAULT_PAYMENT_TERM_DAYS` / `DUE_SOON_PAYMENT_DAYS` và kỳ hạn riêng của đại lý. Dòng danh sách cũng không biết đơn đã trả
    hết chưa, nên đơn đã thanh toán vẫn có thể bị gắn nhãn. Bên công nợ đã đúng: `CreditStatusResponse.DeliveredOrder.dueSoon` do BE tính.
    Cần BE thêm vào dòng danh sách `paymentDueDate` (yyyy-MM-dd) và `paymentDueSoon` (cùng luật với `DeliveredOrder.dueSoon`: đã giao,
    còn nợ, chưa quá hạn, hạn ≤ hôm nay + `DUE_SOON_PAYMENT_DAYS`); FE sẽ bỏ `isPaymentDueSoon` và đọc cờ. Hàm FE do TRAN TIEN DAT viết
    (11c101f6), chưa sửa logic, chỉ dịch nhãn (03/12).
69. **Đơn bảo hành "-BH": chiết khấu sai trả mã chung `BAD_REQUEST` (03/12, UC-CS-14 bước 5, ưu tiên thấp):** `POST
    /warranty-requests/{id}/warranty-order` kiểm tra đúng (phần trăm ≤ 100 ở `RxOrderServiceImpl` dòng 286, số tiền ≤ tổng tiền ở dòng
    1471) nhưng đều ném `ErrorCode.BAD_REQUEST`, nên FE chỉ hiện được "Yêu cầu không hợp lệ". FE đã chặn trước bằng `chargeableDiscount`
    (`domains/warranty/constants/warrantyPolicy.ts`), nên người dùng bình thường không gặp. Đề xuất mã riêng, ví dụ
    `WARRANTY_DISCOUNT_INVALID`, kèm message trong `messages.properties`.
    Đã đối chiếu 03/12: các luật FE chuyển về `domains/` cũng được BE kiểm lại, không cần làm thêm: hạn mức đề xuất lớn hơn hạn mức hiện tại
    và ≤ `MAX_CREDIT_LIMIT` (`CreditRequestServiceImpl` dòng 82), chiết khấu đại lý 0–100 / 2 số lẻ / khác mức hiện tại
    (`CreateDealerDiscountRequest`, `ApprovalRequestServiceImpl` dòng 139).
70. **Bộ file dựng DB thiếu 4 migration ngày 02/12: BE chạy trên DB dựng mới lỗi ở dịch vụ bổ sung (05/12, develop 415d61e9 /
    aebf89f1, nối tiếp mục 67):** `docs/db/Migrate_Additional_Service_Tint_Type.sql`, `Migrate_Color_Feature_Photochromic.sql`,
    `Migrate_Rx_Order_Service.sql`, `Migrate_Service_Rule_Photochromic_Required.sql` chỉ nằm ở dạng file rời. `docker/init-db` (01–16),
    `docs/db/workbench` và `docs/db/ipoms-schema-full.sql` (sinh lại 04/12, 7a5fba58) đều không có. Đã thử 05/12: DB demo dựng lại theo
    `docs/db/README.md` bước 5 thiếu `additional_service.tint_type`, `additional_service_aud.tint_type`, `color_feature.is_photochromic`,
    `service_rule.photochromic_required`, bảng `rx_order_service` và giá trị `ORDER` của `chk_additional_service_unit`; entity BE cần
    tất cả. Cần thêm `docker/init-db/17-…` và `docs/db/workbench/17-…` (viết dạng chạy lại được, kèm cột `tint_type` ở bảng `_aud`),
    rồi sinh lại `ipoms-schema-full.sql` / `ipoms-data-demo.sql` bằng `build_demo_data.py`. Trên máy đã vá DB dev và demo bằng một script
    tương đương (05/12); Railway cần chạy trước khi deploy.
    **Cập nhật 07/12 (develop a04a2eaa): phần lớn đã xử lý.** `docs/db/ipoms-data-demo7.sql` chạy lại được, gom đủ 4 migration trên (kể cả
    `additional_service_aud.tint_type`) cùng migration 14, 15, xoá mềm `warranty_ticket` và seed 8 dịch vụ; DB đang chạy (kể cả Railway) chỉ
    cần chạy file này. Đã chạy trên DB dev và demo ở máy 07/12, BE khởi động bình thường. Còn lại: `docker/init-db` vẫn dừng ở 16 (volume
    Docker mới vẫn thiếu cột, phải chạy tay demo7) và `docs/db/README.md` mới hướng dẫn tới demo5, chưa nhắc demo6 / demo7.
71. **Sửa yêu cầu bảo hành vẫn xoá được ảnh / video đã lưu (05/12, UC-CS-06, người dùng chốt 30/11: bằng chứng không xoá):** FE đã bỏ
    nút xoá và không gửi `removeMediaIds` (develop ce42882e, `editableFields` có `TODO(CHECK)`), nhưng `PUT /warranty-requests/{id}` vẫn
    xoá các file có trong `removeMediaIds` khi yêu cầu còn SUBMITTED. Gọi thẳng API thì xoá được. Cần BE từ chối `removeMediaIds` (400) hoặc
    bỏ field này khỏi request.
72. **Chi tiết đơn không có số lượng / thành tiền của dịch vụ bổ sung (05/12, UC-DE-02, GBR-CM-08, develop 090af1ce):**
    `OrderAdditionalServiceResponse` (cả `additionalServices` cấp đơn lẫn `items[].services`) chỉ có `additionalServiceId`, `serviceCode`,
    `serviceName`, `unitPrice`. Dịch vụ tính theo cặp (PAIR) trên đơn nhiều cặp, hay theo chiếc (PIECE) làm cho 2 mắt, bị tính nhiều lần ở
    `calculateTotal`, nhưng màn chi tiết đơn chỉ thấy đơn giá nên "Phí dịch vụ" (`OrderDetailPage`) cộng mỗi dịch vụ một lần, thấp hơn số
    BE đã tính. Cần thêm `quantity` và `lineTotal` (giá đã chốt × số lượng) vào `OrderAdditionalServiceResponse`; FE đã khai báo sẵn hai
    field này trong `OrderServiceDto` và dùng ngay khi có.
    **Đơn 67 (`/orders/67`, 08/12):** dialog xác minh bảo hành cho thấy tròng SV 1.60, mỗi mắt R/L đều SPH +2.00 và CYL +2.00.
    CYL của hai mắt vượt dải −6.00 đến 0.00. Theo `RxOrderServiceImpl`, dịch vụ `990106` được tính theo số mắt vượt, nên thành tiền
    là 275.000 ₫ × 2 = 550.000 ₫. **Tổng giá lẻ 2.750.000 ₫ khớp cách tính hiện tại.** Sai lệch nằm ở màn chi tiết: dòng dịch vụ
    chỉ hiện 275.000 ₫ và ô “Phí dịch vụ” hiện 1.275.000 ₫ thay vì 1.550.000 ₫. `GET /api/v1/rx-orders/67` cần trả
    `quantity: 2` và `lineTotal: 550000` cho dịch vụ `990106` trong `items[].services`. Đã đối chiếu mã và chạy kiểm tra cục bộ
    với thông số trên, gồm ca đối chứng một mắt vượt. Chưa gọi được API của bản ghi thật để đọc payload.
    **Mục D, Case 9 (08/12, UC-DE-13) – đơn `DLR-HN-001_CN-01-sales-2612-002` (`/orders/68`):** danh sách hiện đúng giá cặp
    800.000 ₫. Mở “Sửa đơn” mà chưa đổi gì, form hiện 900.000 ₫ (450.000 ₫ × 2 chiếc), lệch 100.000 ₫. Danh sách đọc
    `retailTotal` từ BE. Phần tạm tính trong `RxOrderFormPage` lấy giá chiếc nhân tổng số mắt; BE ghép mắt phải/trái thành cặp,
    dùng giá cặp cho phần ghép được và giá chiếc cho mắt còn dư (`RxOrderServiceImpl.buildItems` / `priceItem`). Case 9 là sai lệch
    ở giá tròng tạm tính trên form. Đơn 67 là sai lệch ở thành tiền dịch vụ hiển thị trên chi tiết. Khi kiểm tra Case 9, đối chiếu
    giá tạm tính với kết quả gửi lại cho cả đơn một cặp và đơn một mắt.
73. **OpenAPI (`/v3/api-docs`) gộp nhầm các record lồng cùng tên (05/12):** springdoc đặt tên schema theo tên class ngắn, nên
    `CreateShipmentRequest.Item`, `DeliveryResponse.Item`, `PriceListResponse.Item` chung một schema `Item` (mang field của bảng giá), và
    `PaymentAllocationPreview.Row`, `BlankImportResultResponse.Row` chung schema `Row`. Mã Java khớp FE, nhưng ai so hợp đồng theo
    `docs/prompts/check-contract.md` sẽ thấy lệch giả. Đề xuất `springdoc.use-fqn=true` hoặc đổi tên record (`ShipmentItem`, `PriceListItem`,
    `AllocationRow`…), hoặc `@Schema(name = …)`.
74. **Gửi yêu cầu bảo hành cho đơn chưa có phiếu: yêu cầu nằm ngoài phiếu (07/12, develop 7b96bbb6, UC-SL-11, UC-CS-04, file 00 §5):**
    commit "fix warranty ticket flow" bỏ đoạn tự tạo phiếu trong `WarrantyRequestServiceImpl` (tạo yêu cầu) nhưng không thêm bước chặn.
    Đơn Success Delivery chưa có phiếu (CS đã xoá mềm phiếu chưa có yêu cầu, hoặc đơn giao trước khi có phiếu tự tạo) vẫn nhận yêu cầu, và
    `WarrantyRequestResponse` trả `ticketId` / `ticketCode` = null. Màn CS dựa vào phiếu: hàng đợi yêu cầu mở `/tickets/null`
    (`WarrantyRequestQueuePage`), hộp thoại xử lý không tải được phiếu (`WarrantyRequestDialogs`). File 00: mỗi đơn 1 phiếu, request thuộc
    phiếu. Đề xuất BE từ chối khi đơn chưa có phiếu còn hiệu lực, mã lỗi riêng (ví dụ `WARRANTY_TICKET_NOT_FOUND`, message "Đơn chưa có phiếu
    bảo hành, liên hệ CS để tạo phiếu"); FE sẽ hiện lỗi này trên form gửi yêu cầu. Nếu cố ý cho tạo yêu cầu không có phiếu thì báo để FE cho
    `ticketId` null và mở thẳng trang yêu cầu.
75. **Lọc danh mục tròng theo khả dụng chạy sau phân trang (08/12, `LensProductServiceImpl.search`, UC-SA-11, UC-DR-09):** khi có
    `availability`, BE lấy trang 20 dòng trước rồi mới lọc `AVAILABLE` / `UNAVAILABLE` trên 20 dòng đó, và trả `totalElements` = số dòng
    còn lại, `totalPages` = 1. Admin lọc "Không bán được" chỉ thấy các dòng nằm trong trang đầu, không sang được trang sau. Đề xuất đưa
    điều kiện khả dụng vào `LensProductSpecification` (giá null / không có phôi) để lọc trong câu truy vấn, hoặc lọc trên toàn bộ rồi mới
    chia trang.
76. **Response chi tiết đơn không có `discountInput` (08/12, `RxOrderResponse`, GBR-CM-15, UC-DE-13):** Sales mở lại đơn nháp / đơn bị trả
    không biết lần trước nhập chiết khấu theo % hay theo số tiền; FE mở ở dạng % với `discountPercent` đã lưu. Tổng tiền **có lệch** do %
    làm tròn 2 số thập phân (nhập 666.667 → 33,33% → 666.700). **BE đã thêm (27/12):** `discountInput` và `netAmount` vào `RxOrderResponse`
    cho Sales và nội bộ. Còn FE: đơn AMOUNT mở lại ở dạng số tiền với `netAmount` (không dùng `total`, vì có phí theo đơn).
77. **Danh sách yêu cầu thanh toán của đại lý không lọc được "Đang xem xét" (08/12, `PaymentRequestFilter.status`, UC-DE-09, GBR-DE-08/09):**
    `status` là enum `PaymentRequestStatus` (trạng thái lưu), còn đại lý thấy trạng thái gộp `UNDER_REVIEW` = `EVIDENCE_SUBMITTED` +
    `REJECTED`. FE gửi `status=UNDER_REVIEW` sẽ bị 400, nên tạm bỏ "Đang xem xét" khỏi bộ lọc của đại lý (ô tổng vẫn hiện, FE tự cộng hai
    trạng thái). `summary` cũng tính theo trạng thái lưu. Đề xuất: với tài khoản đại lý, `status` nhận trạng thái theo góc nhìn đại lý
    (hoặc thêm `statuses` nhận nhiều giá trị) và `summary` trả theo `dealerStatus`.
78. **CS từ chối yêu cầu bảo hành không kiểm trạng thái (08/12, `WarrantyRequestServiceImpl.rejectClaim`, UC-CS-11):** khác `acceptClaim`
    (chỉ nhận SUBMITTED), `rejectClaim` không kiểm `requestStatus`, nên gọi thẳng API vẫn chuyển được yêu cầu đã chấp nhận / đã đóng
    sang REJECTED_BY_CS và ghi đè `closedAt`. FE chỉ hiện nút khi SUBMITTED. Đề xuất: chỉ nhận SUBMITTED, khác → 409
    `WARRANTY_REQUEST_LOCKED` (hoặc mã trạng thái đã đổi), kiểm cả `version` như các hành động khác.
    Thêm: `RejectClaimRequest.rejectReason` không có `@Size(max = 255)` trong khi cột `cs_reject_reason` dài 255: gọi API với lý do dài hơn
    sẽ lỗi DB (500) thay vì 400.
79. **Lỗi không trả tham số riêng, FE phải chèn câu tiếng Anh hoặc bỏ thông tin (08/12, `ErrorResponse`, nhiều UC):** `ErrorResponse` chỉ có
    `code` + `message` đã ghép sẵn (tiếng Anh), không có các tham số. Các màn cần tham số để hiện câu tiếng Việt:
    - `OVER_LIMIT_CONFIRMATION_REQUIRED` (MSG-CM-06, form RX và dialog sửa lại có tính phí của CS): mắt, |SPH| + |CYL|, giới hạn, loại
      tròng, chiết suất, dịch vụ. FE đang hiện câu tiếng Anh dạng chữ nhỏ dưới câu hỏi tiếng Việt.
    - `WARRANTY_REQUEST_OPEN` (MSG-SL-47): mã yêu cầu đang mở. FE bỏ mã khỏi câu báo.
    - `CREDIT_REQUEST_PENDING` (MSG-SL-32), `DISCOUNT_REQUEST_PENDING` (MSG-SL-37): BE ném không kèm mã đề xuất đang chờ, nên FE không
      nói được đó là đề xuất nào.
    - `PAYMENT_REQUEST_STATE_CHANGED`, `PAYMENT_EVIDENCE_NOT_ACCEPTED` (MSG-SL-59), `WARRANTY_REQUEST_LOCKED` (MSG-SL-54): trạng thái
      hiện tại. FE báo "trạng thái đã thay đổi" rồi tải lại bản ghi.
    Đề xuất: thêm `args` (danh sách tham số theo thứ tự trong messages.properties) vào `ErrorResponse`; FE dịch theo `code` và điền `args`.
80. **Message viết cứng trong service, trái quy ước error-handling (08/12):** khoảng 55 chỗ `new AppException(ErrorCode.X, "câu tiếng
    Anh")` trong `service/`, ví dụ `OrderOperationServiceImpl.rejectOrder` ("Close reason is required (max 255 characters).",
    `VALIDATION_FAILED`), `WarrantyRequestServiceImpl.acceptClaim` / `rejectClaim` ("Claim is not in submitted status", "Reject reason
    is required", `BAD_REQUEST`), xoá phiếu bảo hành (`BAD_REQUEST` khi thiếu lý do). Quy ước: message chỉ ở `messages.properties`, mỗi
    trường hợp một `ErrorCode` riêng. Do dùng mã chung `BAD_REQUEST`, FE chỉ hiện được câu chung "Yêu cầu không hợp lệ". Lệnh tìm:
    `grep -rn 'AppException(ErrorCode\.[A-Z_]*, "' backend/src/main/java/vn/ipoms/service`.
81. **Tạo yêu cầu thanh toán cho đại lý không Active trả `FORBIDDEN` (08/12, `PaymentRequestServiceImpl.createPaymentRequest`, UC-SL-07):**
    đề xuất tăng hạn mức / chiết khấu cùng trường hợp trả 409 `DEALER_NOT_ACTIVE`. Trả `FORBIDDEN` khiến FE báo "không có quyền" thay vì
    "đại lý không còn hoạt động". Đề xuất dùng `DEALER_NOT_ACTIVE` cho thống nhất.
82. **Ảnh chứng minh giao hàng không giới hạn số file (08/12, `DeliveryServiceImpl`, UC-CS-03, DR-14):** BE kiểm loại (JPG / PNG / WEBP)
    và dung lượng (≤ 10 MB / file) nhưng không kiểm số file; FE giới hạn 5. Cần chốt số tối đa và để BE kiểm giống FE (gọi thẳng API
    gửi được bao nhiêu file cũng nhận).
83. **Mục D, Case 10 (08/12, UC-CS-04) – dialog “Tạo ticket bảo hành” liệt kê đơn đã có ticket:** đơn có mã kết thúc
    `2612-001` vẫn chọn được dù đã có ticket `WT-2612-003`. Tiền điều kiện 3 của UC-CS-04 yêu cầu đơn không có ticket chưa xóa.
    `CreateTicketDialog` lấy `GET /api/v1/rx-orders?statusCodes=SUCCESS_DELIVERY` và hiển thị toàn bộ kết quả. Cần BE cung cấp
    bộ lọc hoặc danh sách đơn đủ điều kiện trước khi phân trang: đơn gốc đã giao thành công, có ngày giao và không có ticket chưa xóa.
    Giữ kiểm tra khi tạo để trả 409 `WARRANTY_TICKET_EXISTS` (MSG-CS-06) nếu ticket được tạo sau lúc tải danh sách. Nhánh hiện tại
    đã có kiểm tra 409 trong `WarrantyTicketServiceImpl.lockOrderWithoutTicket`.
84. **Mục D, bổ sung ca tái hiện cho Case 8 (08/12, UC-DE-01) – đơn `/orders/69` gửi được khi ADD trống:** theo ghi nhận,
    sản phẩm là tròng Progressive. Report 3 v1.7, bảng trường “IV. RX data (per item)”, yêu cầu ADD cho Bifocal và Progressive.
    `OrderEyeRequest.addPower` hiện cho phép `null`; kiểm tra bước 0,25 cũng chấp nhận `null`. Cần BE kiểm tra ADD theo loại tròng
    và từng mắt có số lượng > 0 trong cả `/rx-orders/submit` và `/rx-orders/{id}/resubmit`, trả lỗi tại ô ADD tương ứng khi thiếu.
    Kiểm tra lại Progressive/Bifocal thiếu ADD, cùng ca đối chứng Single Vision thiếu ADD và đơn chỉ đặt một mắt.
85. **Mục D, Case 12 (08/12, UC-DE-01/13) – CYL dương và phí vượt thông số:** GBR-CM-13 cho nhập giá trị có dấu `+`/`−`.
    GBR-CM-02 xét giới hạn kỹ thuật riêng. Với SV 1.60 có dải CYL −6.00 đến 0.00, `CYL +2.00` vượt cận trên ngay cả khi SPH
    và Mcomp còn trong dải. FE cảnh báo và tính tạm phí theo số mắt; BE so trực tiếp CYL có dấu với giới hạn cấu hình và yêu cầu
    xác nhận vượt thông số trước khi lưu. **PENDING nghiệp vụ:** nhà máy muốn chỉ nhận dạng CYL âm, nhận cả hai dạng và chuẩn hóa
    trước khi kiểm tra giới hạn/tính phí, hay nhận nguyên dạng và đánh giá theo dải cấu hình? Nếu chuẩn hóa, cần chốt cách xử lý
    đồng bộ SPH/CYL/AXIS ở cả luồng gửi mới và gửi lại trước khi sửa rule. Không tự đổi dấu CYL.
