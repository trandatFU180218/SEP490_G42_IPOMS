# Việc chờ BE và cần review (sau Bước 2, 14/11/2026)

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
| `DealerResponse` (`GET /dealers`) | tierCode | string \| null | Đại lý của tôi | TODO(BE-V11): DB V11 không có tier (gap B20) | Nice |
| `DealerResponse` (`GET /dealers/me`) | salesName, address | string \| null | Đầu đơn RX (Dealer / Branch) | GBR-CM-11, UC-DE-01 | Should |
| `BranchResponse` của BE (`GET /dealers/{id}/branches`, FE gọi `BranchOptionResponse`) | branchCode, address | string | Đầu đơn RX: địa chỉ nhận hàng theo chi nhánh | UC-DE-01 | Should |
| `LensProductResponse` (`GET /catalog/lens-products`) | materialName, visionZoneName, colorName | string \| null | Form RX bước 2: các cấp chọn tròng (vật liệu, vùng nhìn, màu); Danh mục tròng của đại lý | UC-DE-01 step 2, DB V11 `lens_product` | Blocker |
| `LensProductResponse` | lwName | string \| null | Form RX (đơn tham chiếu), chi tiết đơn | DB V11 `lens_product.lw_name` | Should |
| `AdditionalServiceResponse` (`GET /catalog/additional-services`) | serviceCode | string | Form RX bước 3: luật dịch vụ (vượt giới hạn, SMART_MCOMP, BLUE_RELAX) và nhãn dịch | DB V11 `additional_service.service_code` | Blocker |
| `RxOrderSummaryResponse` (`GET /rx-orders`, BE chưa có endpoint) | priority, dueDate, itemCount, onHold, expectedBlankDate, waitingBlankNote, cannotProduce, changeRequestState, cancellation, jobCount, finishedJobCount, canMarkReady | xem type | Lab Leader (duyệt, chờ phôi, huỷ), Worker (đóng gói) | UC-LL-01/02/03/07/09, UC-WK-05 | Blocker (khi làm endpoint) |
| `AuthResponse` | avatarUrl | string? | Header, trang Tài khoản | chưa tìm thấy nguồn (xem D) | Nice |

## B. Endpoint BE chưa có, FE đang mock (132)

Request / response giả định: bấm link để tới ví dụ JSON. Role suy từ UC ở cột Nguồn.

| Endpoint | Request / response FE giả định | Role (theo UC) | Nguồn |
|---|---|---|---|
| `GET /api/v1/users` | [accountApi.getUsers](api-examples/account.md#get-apiv1users) | System Admin | UC-SA-02 |
| `POST /api/v1/users` | [accountApi.createUser](api-examples/account.md#post-apiv1users) | System Admin | UC-SA-02 |
| `PUT /api/v1/users/{id}` | [accountApi.updateUser](api-examples/account.md#put-apiv1usersid) | System Admin | UC-SA-02 |
| `PUT /api/v1/users/{id}/roles` | [accountApi.assignRoles](api-examples/account.md#put-apiv1usersidroles) | System Admin | UC-SA-03, GBR-SA-02 |
| `POST /api/v1/users/{id}/activate` | [accountApi.activateUser](api-examples/account.md#post-apiv1usersidactivate) | System Admin | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource) |
| `POST /api/v1/users/{id}/deactivate` | [accountApi.deactivateUser](api-examples/account.md#post-apiv1usersiddeactivate) | System Admin | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource) |
| `POST /api/v1/users/{id}/reset-password` | [accountApi.resetPassword](api-examples/account.md#post-apiv1usersidreset-password) | System Admin | UC-SA-05, GBR-SA-04 |
| `POST /api/v1/users/{id}/reset-pin` | [accountApi.resetPin](api-examples/account.md#post-apiv1usersidreset-pin) | System Admin | UC-SA-05 |
| `GET /api/v1/roles` | [accountApi.getRoles](api-examples/account.md#get-apiv1roles) | System Admin | UC-SA-01 |
| `POST /api/v1/roles` | [accountApi.createRole](api-examples/account.md#post-apiv1roles) | System Admin | UC-SA-01 (theo resource) |
| `PUT /api/v1/roles/{id}` | [accountApi.updateRole](api-examples/account.md#put-apiv1rolesid) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `DELETE /api/v1/roles/{id}` | [accountApi.deleteRole](api-examples/account.md#delete-apiv1rolesid) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/permissions` | [accountApi.getPermissions](api-examples/account.md#get-apiv1permissions) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/employees` | [accountApi.getEmployees](api-examples/account.md#get-apiv1employees) | System Admin | UC-SA-06 |
| `POST /api/v1/employees` | [accountApi.createEmployee](api-examples/account.md#post-apiv1employees) | System Admin | UC-SA-06 |
| `PUT /api/v1/employees/{id}` | [accountApi.updateEmployee](api-examples/account.md#put-apiv1employeesid) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `- (no HTTP)` | chưa có endpoint (`authApi.getPersonalProfile` chỉ chạy mock) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `- (no HTTP)` | chưa có endpoint (`authApi.savePersonalProfile` chỉ chạy mock) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `- (no HTTP)` | chưa có endpoint (`authApi.changeOwnPassword` chỉ chạy mock) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `- (no HTTP)` | chưa có endpoint (`authApi.requestPasswordReset` chỉ chạy mock) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `- (no HTTP)` | chưa có endpoint (`authApi.validateResetToken` chỉ chạy mock) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `- (no HTTP)` | chưa có endpoint (`authApi.resetPassword` chỉ chạy mock) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/catalog/attributes` | [catalogApi.getAttributes](api-examples/catalog.md#get-apiv1catalogattributes) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/catalog/lens-products` (bản Admin (filter: phân trang, includeUnavailable, trường quản trị) BE-MISSING) | [catalogApi.getLensProducts](api-examples/catalog.md#get-apiv1cataloglens-products) | Dealer / Branch, System Admin | UC-DE-01, GBR-CM-14, UC-SA-11 |
| `POST /api/v1/catalog/lens-products` | [catalogApi.createLensProduct](api-examples/catalog.md#post-apiv1cataloglens-products) | System Admin | UC-SA-11 |
| `PUT /api/v1/catalog/lens-products/{id}` | [catalogApi.updateLensProduct](api-examples/catalog.md#put-apiv1cataloglens-productsid) | System Admin | UC-SA-11 |
| `GET /api/v1/catalog/{lens\|blank}-imports` | [catalogApi.getImports](api-examples/catalog.md#get-apiv1cataloglensblank-imports) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/catalog/blank-imports/{id}` | [catalogApi.getBlankImport](api-examples/catalog.md#get-apiv1catalogblank-importsid) | System Admin | UC-SA-14 |
| `POST /api/v1/catalog/{lens\|blank}-imports` | [catalogApi.importFile](api-examples/catalog.md#post-apiv1cataloglensblank-imports) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/price-lists` | [catalogApi.getPriceLists](api-examples/catalog.md#get-apiv1price-lists) | System Admin | UC-SA-07 |
| `GET /api/v1/price-lists/{id}` | [catalogApi.getPriceList](api-examples/catalog.md#get-apiv1price-listsid) | System Admin | UC-SA-08 (theo resource) |
| `POST /api/v1/price-lists` | [catalogApi.createPriceList](api-examples/catalog.md#post-apiv1price-lists) | System Admin | UC-SA-07, UC-SA-08 (theo resource) |
| `PUT /api/v1/price-lists/{id}` | [catalogApi.updatePriceList](api-examples/catalog.md#put-apiv1price-listsid) | System Admin | UC-SA-08 (theo resource) |
| `POST /api/v1/price-lists/{id}/publish` | [catalogApi.publishPriceList](api-examples/catalog.md#post-apiv1price-listsidpublish) | System Admin | UC-SA-08 |
| `GET /api/v1/catalog/technical-limits` (bản Admin (filter: admin=true, phân trang, id, isActive, version) BE-MISSING) | [catalogApi.getTechnicalLimits](api-examples/catalog.md#get-apiv1catalogtechnical-limits) | System Admin | GBR-CM-02, UC-SA-09 |
| `POST /api/v1/catalog/technical-limits` | [catalogApi.createTechnicalLimit](api-examples/catalog.md#post-apiv1catalogtechnical-limits) | System Admin | UC-SA-09 |
| `PUT /api/v1/catalog/technical-limits/{id}` | [catalogApi.updateTechnicalLimit](api-examples/catalog.md#put-apiv1catalogtechnical-limitsid) | System Admin | GBR-CM-02, UC-SA-09 (theo resource) |
| `DELETE /api/v1/catalog/technical-limits/{id}` | [catalogApi.deleteTechnicalLimit](api-examples/catalog.md#delete-apiv1catalogtechnical-limitsid) | System Admin | GBR-CM-02, UC-SA-09 (theo resource) |
| `GET /api/v1/catalog/additional-services` (bản Admin (filter: includeInactive, phân trang, trường quản trị) BE-MISSING) | [catalogApi.getServices](api-examples/catalog.md#get-apiv1catalogadditional-services) | Dealer / Branch, System Admin | UC-DE-01, UC-SA-10 |
| `POST /api/v1/catalog/additional-services` | [catalogApi.createService](api-examples/catalog.md#post-apiv1catalogadditional-services) | System Admin | UC-SA-10 |
| `PUT /api/v1/catalog/additional-services/{id}` | [catalogApi.updateService](api-examples/catalog.md#put-apiv1catalogadditional-servicesid) | System Admin | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) |
| `DELETE /api/v1/catalog/additional-services/{id}` | [catalogApi.deleteService](api-examples/catalog.md#delete-apiv1catalogadditional-servicesid) | System Admin | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) |
| `GET /api/v1/dealers/{id}` | [dealerApi.getDealer](api-examples/dealer.md#get-apiv1dealersid) | Sales | UC-SL-02, file 00 §6 |
| `GET /api/v1/dealers/creation-defaults` | [dealerApi.getCreationDefaults](api-examples/dealer.md#get-apiv1dealerscreation-defaults) | Sales | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12 |
| `POST /api/v1/dealers` | [dealerApi.createDealer](api-examples/dealer.md#post-apiv1dealers) | Sales | UC-SL-03, GBR-SL-08 |
| `GET /api/v1/catalog/dealer-tiers` | [dealerApi.getTiers](api-examples/dealer.md#get-apiv1catalogdealer-tiers) | Sales | file 00 §6, UC-SL-12 |
| `GET /api/v1/branches` | [dealerApi.getBranches](api-examples/dealer.md#get-apiv1branches) | Dealer / Branch, Sales | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02 |
| `GET /api/v1/branches/{id}` | [dealerApi.getBranch](api-examples/dealer.md#get-apiv1branchesid) | Dealer / Branch | UC-DE-07 |
| `GET /api/v1/branches/{id}/order-summary` | [dealerApi.getBranchOrderSummary](api-examples/dealer.md#get-apiv1branchesidorder-summary) | Dealer / Branch | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6 |
| `POST /api/v1/branches` | [dealerApi.createBranch](api-examples/dealer.md#post-apiv1branches) | Sales | UC-SL-04 |
| `GET /api/v1/dealers/{dealerId}/credit-status` | [dealerApi.getCreditStatus](api-examples/dealer.md#get-apiv1dealersdealeridcredit-status) | Dealer / Branch | UC-DE-05, file 00 §6 |
| `GET /api/v1/credit-requests` | [approvalRequestApi.getCreditRequests](api-examples/finance.md#get-apiv1credit-requests) | Sales | UC-SL-02, file 00 §6 |
| `GET /api/v1/credit-requests/{id}` | [approvalRequestApi.getCreditRequest](api-examples/finance.md#get-apiv1credit-requestsid) | Sales | UC-SL-13 |
| `POST /api/v1/credit-requests` | [approvalRequestApi.createTierRequest](api-examples/finance.md#post-apiv1credit-requests) | Sales | UC-SL-12 |
| `GET /api/v1/approval-requests` | [approvalRequestApi.getDiscountRequests](api-examples/finance.md#get-apiv1approval-requests) | Sales | UC-SL-15, UC-SL-14, GBR-SL-32 (theo resource) |
| `GET /api/v1/approval-requests/{id}` | [approvalRequestApi.getDiscountRequest](api-examples/finance.md#get-apiv1approval-requestsid) | Sales | UC-SL-15 |
| `POST /api/v1/approval-requests` | [approvalRequestApi.createDiscountRequest](api-examples/finance.md#post-apiv1approval-requests) | Sales | UC-SL-14, GBR-SL-32 |
| `POST /api/v1/approval-requests/{id}/approve` | [approvalRequestApi.approveApprovalRequest](api-examples/finance.md#post-apiv1approval-requestsidapprove) | Sales | UC-SL-15 (theo resource) |
| `POST /api/v1/approval-requests/{id}/reject` | [approvalRequestApi.rejectApprovalRequest](api-examples/finance.md#post-apiv1approval-requestsidreject) | Sales | UC-SL-15 (theo resource) |
| `GET /api/v1/payment-requests` | [paymentApi.getRequests](api-examples/finance.md#get-apiv1payment-requests) | Sales, Dealer / Branch | UC-SL-08, UC-DE-09, GBR-SL-18, GBR-SL-01 |
| `GET /api/v1/payment-requests/{id}` | [paymentApi.getRequest](api-examples/finance.md#get-apiv1payment-requestsid) | Sales, Dealer / Branch | UC-SL-09, UC-DE-10 |
| `POST /api/v1/payment-requests` | [paymentApi.createRequest](api-examples/finance.md#post-apiv1payment-requests) | Sales | UC-SL-07 |
| `POST /api/v1/payment-requests/{id}/evidence` | [paymentApi.submitEvidence](api-examples/finance.md#post-apiv1payment-requestsidevidence) | Sales | UC-SL-10 |
| `POST /api/v1/payment-requests/{id}/cancel` | [paymentApi.cancelRequest](api-examples/finance.md#post-apiv1payment-requestsidcancel) | Sales | UC-SL-17, GBR-SL-22 |
| `GET /api/v1/settings/factory-bank-account` | [paymentApi.getFactoryBankAccount](api-examples/finance.md#get-apiv1settingsfactory-bank-account) | chưa rõ (theo nguồn) | GBR-SL-14 |
| `GET /api/v1/rx-orders` | [orderApi.getOrders](api-examples/order.md#get-apiv1rx-orders) | Lab Leader | file 00 §2, UC-LL-10, file 00 §6 |
| `GET /api/v1/rx-orders/{id}` | [orderApi.getOrder](api-examples/order.md#get-apiv1rx-ordersid) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 |
| `POST /api/v1/rx-orders` | [orderApi.createDraft](api-examples/order.md#post-apiv1rx-orders) | Dealer / Branch | UC-DE-01, GBR-CM-15, GBR-CM-16 |
| `PUT /api/v1/rx-orders/{id}` | [orderApi.updateDraft](api-examples/order.md#put-apiv1rx-ordersid) | Dealer / Branch | UC-DE-13, GBR-DE-12 |
| `POST /api/v1/rx-orders/{id}/submit` | [orderApi.submit](api-examples/order.md#post-apiv1rx-ordersidsubmit) | chưa rõ (theo nguồn) | file 00 §6, GBR-CM-20 |
| `POST /api/v1/rx-orders/{id}/resubmit` | [orderApi.resubmit](api-examples/order.md#post-apiv1rx-ordersidresubmit) | Dealer / Branch | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13 |
| `POST /api/v1/rx-orders/{id}/change-requests` | [orderApi.requestChange](api-examples/order.md#post-apiv1rx-ordersidchange-requests) | Dealer / Branch | UC-DE-03, file 00 §2 |
| `GET /api/v1/catalog/order-priorities` | [orderFormApi.getPriorities](api-examples/order.md#get-apiv1catalogorder-priorities) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn (DB V11 chỉ có rx_order.is_urgent, gap B3) |
| `GET /api/v1/jobs` | [jobApi.getJobs](api-examples/production.md#get-apiv1jobs) | Lab Leader, QC, Worker | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `GET /api/v1/jobs/{jobId}` | [jobApi.getJob](api-examples/production.md#get-apiv1jobsjobid) | Lab Leader, QC | UC-LL-07, UC-QC-03 |
| `POST /api/v1/jobs/{jobId}/start` | [jobApi.start](api-examples/production.md#post-apiv1jobsjobidstart) | Worker | UC-WK-02 |
| `POST /api/v1/jobs/{jobId}/complete` | [jobApi.complete](api-examples/production.md#post-apiv1jobsjobidcomplete) | Lab Leader, QC, Worker | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `POST /api/v1/jobs/batch-start` | [jobApi.batchStart](api-examples/production.md#post-apiv1jobsbatch-start) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `POST /api/v1/jobs/batch-complete` | [jobApi.batchComplete](api-examples/production.md#post-apiv1jobsbatch-complete) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `POST /api/v1/jobs/{jobId}/qc-pass` | [jobApi.qcPass](api-examples/production.md#post-apiv1jobsjobidqc-pass) | QC | UC-QC-01 |
| `GET /api/v1/rx-orders/{orderId}/production-setup` | [productionApi.getSetup](api-examples/production.md#get-apiv1rx-ordersorderidproduction-setup) | Lab Leader | UC-LL-01, GBR-CM-02, UC-LL-02 |
| `PUT /api/v1/rx-orders/{orderId}/production-setup` | [productionApi.saveSetup](api-examples/production.md#put-apiv1rx-ordersorderidproduction-setup) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `POST /api/v1/rx-orders/{orderId}/release` | [productionApi.release](api-examples/production.md#post-apiv1rx-ordersorderidrelease) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `POST /api/v1/rx-orders/{orderId}/waiting-blank` | [productionApi.recordWaitingBlank](api-examples/production.md#post-apiv1rx-ordersorderidwaiting-blank) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `POST /api/v1/rx-orders/{orderId}/cannot-produce` | [productionApi.reportCannotProduce](api-examples/production.md#post-apiv1rx-ordersorderidcannot-produce) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `POST /api/v1/rx-orders/{orderId}/cancel` | [productionApi.cancel](api-examples/production.md#post-apiv1rx-ordersorderidcancel) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `POST /api/v1/rx-orders/{orderId}/restore` | [productionApi.restore](api-examples/production.md#post-apiv1rx-ordersorderidrestore) | Dealer / Branch | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `GET /api/v1/blanks` | [productionApi.getBlankSuggestions](api-examples/production.md#get-apiv1blanks) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/catalog/reason-categories` | [productionApi.getReasonCategories](api-examples/production.md#get-apiv1catalogreason-categories) | chưa rõ (theo nguồn) | GBR-LL-20 |
| `GET /api/v1/catalog/production-stages` | [productionApi.getStages](api-examples/production.md#get-apiv1catalogproduction-stages) | System Admin | UC-SA-15 |
| `GET /api/v1/system-parameters/{key}` | [productionApi.getSystemParameter](api-examples/production.md#get-apiv1system-parameterskey) | System Admin | UC-SA-13 (theo resource) |
| `GET /api/v1/system-parameters` | [productionApi.getSystemParameters](api-examples/production.md#get-apiv1system-parameters) | System Admin | UC-SA-13 |
| `POST /api/v1/rx-orders/{orderId}/ready-to-delivery` | [productionApi.markReadyToDelivery](api-examples/production.md#post-apiv1rx-ordersorderidready-to-delivery) | Worker | UC-WK-05 |
| `GET /api/v1/process-logs` | [productionApi.getProcessLogs](api-examples/production.md#get-apiv1process-logs) | Lab Leader | file 00 §3, UC-LL-11, GBR-QC-07 |
| `POST /api/v1/production-stages/{stageId}/steps` | [productionApi.addStep](api-examples/production.md#post-apiv1production-stagesstageidsteps) | System Admin | UC-SA-15 |
| `PUT /api/v1/production-steps/{id}` | [productionApi.updateStep](api-examples/production.md#put-apiv1production-stepsid) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `POST /api/v1/production-steps/{id}/{activate\|deactivate}` | [productionApi.setStepActive](api-examples/production.md#post-apiv1production-stepsidactivatedeactivate) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `GET /api/v1/production-routes` | [productionApi.getRoutes](api-examples/production.md#get-apiv1production-routes) | chưa rõ (theo nguồn) | GBR-SA-07 (theo resource) |
| `POST /api/v1/production-routes` | [productionApi.createRoute](api-examples/production.md#post-apiv1production-routes) | chưa rõ (theo nguồn) | GBR-SA-07 |
| `PUT /api/v1/production-routes/{id}` | [productionApi.updateRoute](api-examples/production.md#put-apiv1production-routesid) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `POST /api/v1/production-routes/{id}/{activate\|deactivate}` | [productionApi.setRouteActive](api-examples/production.md#post-apiv1production-routesidactivatedeactivate) | chưa rõ (theo nguồn) | chưa tìm thấy nguồn |
| `PUT /api/v1/system-parameters/{key}` | [productionApi.updateSystemParameter](api-examples/production.md#put-apiv1system-parameterskey) | System Admin | UC-SA-13 |
| `GET /api/v1/catalog/defect-codes` | [defectApi.getDefectCodes](api-examples/quality.md#get-apiv1catalogdefect-codes) | System Admin, QC | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `GET /api/v1/catalog/defect-groups` | [defectApi.getDefectGroups](api-examples/quality.md#get-apiv1catalogdefect-groups) | chưa rõ (theo nguồn) | GBR-QC-11 |
| `PUT /api/v1/catalog/defect-groups/{id}` | [defectApi.renameDefectGroup](api-examples/quality.md#put-apiv1catalogdefect-groupsid) | System Admin | UC-SA-16 |
| `POST /api/v1/catalog/defect-codes` | [defectApi.createDefectCode](api-examples/quality.md#post-apiv1catalogdefect-codes) | System Admin | UC-SA-16 |
| `PUT /api/v1/catalog/defect-codes/{id}` | [defectApi.updateDefectCode](api-examples/quality.md#put-apiv1catalogdefect-codesid) | chưa rõ (theo nguồn) | GBR-SA-08 |
| `POST /api/v1/catalog/defect-codes/{id}/{activate\|deactivate}` | [defectApi.setDefectCodeActive](api-examples/quality.md#post-apiv1catalogdefect-codesidactivatedeactivate) | System Admin, QC | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `POST /api/v1/jobs/{jobId}/defect-reports` | [defectApi.reportDefect](api-examples/quality.md#post-apiv1jobsjobiddefect-reports) | Worker, QC | UC-WK-03, UC-QC-02 |
| `GET /api/v1/defect-reports` | [defectApi.getDefectReports](api-examples/quality.md#get-apiv1defect-reports) | Lab Leader | UC-LL-04 |
| `POST /api/v1/defect-reports/{reportId}/disposition` | [defectApi.decide](api-examples/quality.md#post-apiv1defect-reportsreportiddisposition) | Lab Leader | UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21 |
| `POST /api/v1/defect-reports/{reportId}/confirm` | [defectApi.confirm](api-examples/quality.md#post-apiv1defect-reportsreportidconfirm) | Worker, QC | UC-WK-03, UC-QC-02 |
| `POST /api/v1/defect-reports/{reportId}/dismiss` | [defectApi.dismiss](api-examples/quality.md#post-apiv1defect-reportsreportiddismiss) | Lab Leader | UC-LL-05, GBR-LL-18, GBR-CM-26 (theo resource) |
| `GET /api/v1/reports/worker-statistics` | [reportApi.getWorkerStatistics](api-examples/report.md#get-apiv1reportsworker-statistics) | Lab Leader | UC-LL-11, UC-LL-09 |
| `GET /api/v1/warranty-requests` | [warrantyApi.getRequests](api-examples/warranty.md#get-apiv1warranty-requests) | chưa rõ (theo nguồn) | GBR-SL-36 |
| `GET /api/v1/warranty-requests/{requestId}` | [warrantyApi.getRequest](api-examples/warranty.md#get-apiv1warranty-requestsrequestid) | chưa rõ (theo nguồn) | GBR-SL-35 |
| `POST /api/v1/warranty-requests` | [warrantyApi.createRequest](api-examples/warranty.md#post-apiv1warranty-requests) | Sales | UC-SL-11 |
| `POST /api/v1/warranty-requests/{requestId}/cancel` | [warrantyApi.cancelRequest](api-examples/warranty.md#post-apiv1warranty-requestsrequestidcancel) | Sales | UC-SL-16 |
| `POST /api/v1/warranty-requests/{requestId}/accept` | [warrantyApi.accept](api-examples/warranty.md#post-apiv1warranty-requestsrequestidaccept) | CS | UC-CS-11 |
| `POST /api/v1/warranty-requests/{requestId}/reject` | [warrantyApi.reject](api-examples/warranty.md#post-apiv1warranty-requestsrequestidreject) | CS | UC-CS-11 |
| `PUT /api/v1/warranty-requests/{requestId}` | [warrantyApi.update](api-examples/warranty.md#put-apiv1warranty-requestsrequestid) | CS | UC-CS-06 |
| `POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back` | [warrantyApi.markOldLensSentBack](api-examples/warranty.md#post-apiv1warranty-requestsrequestidold-lenssent-back) | CS | UC-CS-06 |
| `POST /api/v1/warranty-requests/{requestId}/old-lens/received` | [warrantyApi.markOldLensReceived](api-examples/warranty.md#post-apiv1warranty-requestsrequestidold-lensreceived) | CS | UC-CS-06, GBR-CS-02 |
| `POST /api/v1/warranty-requests/{requestId}/quote` | [warrantyApi.quote](api-examples/warranty.md#post-apiv1warranty-requestsrequestidquote) | CS | UC-CS-14 |
| `POST /api/v1/warranty-requests/{requestId}/dealer-response` | [warrantyApi.dealerResponse](api-examples/warranty.md#post-apiv1warranty-requestsrequestiddealer-response) | CS | UC-CS-14 |
| `POST /api/v1/warranty-requests/{requestId}/qc-verification` | [warrantyApi.verify](api-examples/warranty.md#post-apiv1warranty-requestsrequestidqc-verification) | QC | UC-QC-05, GBR-QC-12 |
| `POST /api/v1/warranty-requests/{requestId}/request-physical-lens` | [warrantyApi.requestPhysicalLens](api-examples/warranty.md#post-apiv1warranty-requestsrequestidrequest-physical-lens) | QC | UC-QC-05 |
| `POST /api/v1/warranty-requests/{requestId}/release` | [warrantyApi.release](api-examples/warranty.md#post-apiv1warranty-requestsrequestidrelease) | Lab Leader | UC-LL-12 |
| `GET /api/v1/warranty-tickets` | [warrantyTicketApi.getTickets](api-examples/warranty.md#get-apiv1warranty-tickets) | CS | UC-CS-05, GBR-CS-01 |
| `GET /api/v1/warranty-tickets/{ticketId}` | [warrantyTicketApi.getTicket](api-examples/warranty.md#get-apiv1warranty-ticketsticketid) | CS, Director | UC-CS-07, DR-08 (theo resource) |
| `POST /api/v1/rx-orders/{orderId}/warranty-tickets` | [warrantyTicketApi.create](api-examples/warranty.md#post-apiv1rx-ordersorderidwarranty-tickets) | CS | UC-CS-04 |
| `DELETE /api/v1/warranty-tickets/{ticketId}` | [warrantyTicketApi.remove](api-examples/warranty.md#delete-apiv1warranty-ticketsticketid) | CS, Director | UC-CS-07, DR-08 |

## C. Enum / trạng thái BE khác nghĩa nghiệp vụ (hoặc FE có, BE không có)

| BE (develop) | FE / nghiệp vụ | Nguồn |
|---|---|---|
| JOB: `ProductionJobStatus` (ACTIVE, COMPLETED, STOPPED) + `StageExecutionStatus` + `LensStatus` (11 mã) | Trạm Worker / QC hiển thị 8 trạng thái (Chưa bắt đầu, Đang làm, Chờ QC, Dừng, Fail, Hoàn tất, Đã thay, Loại). FE suy ra bằng `jobDisplayStatus()` (PENDING); `GET /jobs` lọc `displayStatuses` | UC-WK-01…04, UC-QC-01/02, gap B16 |
| Không có trạng thái báo lỗi | `DEFECT_STATUS`: WAITING_QC_CONFIRMATION, AWAITING_LAB_DECISION, DECIDED (hàng chờ QC xác nhận, Lab quyết định) | UC-WK-03, UC-QC-02, UC-LL-04, gap B17 |
| `ApprovalRequestType`: NEW_DEALER_TERMS, ORDER_DISCOUNT, WARRANTY_PRICE | FE có thêm `DEALER_DISCOUNT` (Sales đề xuất đổi chiết khấu đại lý), giữ theo quyết định 14/11 | UC-SL-14, gap B5 |
| `OldLensStatus.WILL_BE_SENT` | FE đã thêm giá trị, nhưng nghĩa khác WAITING_RETURN thế nào chưa rõ; chưa màn nào đặt | gap B14 |
| `DiscountInput`: PERCENT, AMOUNT | FE có thêm GIFT (hàng tặng, tổng 0) | xem D |
| Không có bảng mức ưu tiên (chỉ `rx_order.is_urgent`) | FE gọi `GET /catalog/order-priorities` và hiển thị `priority` | gap B3 |
| Không có cột lý do trả đơn | FE `OrderReturnSource` (CS_RETURN, RECALL_ACCEPTED, DISCOUNT_REJECTED) | UC-DE-13, gap B2 |
| `dto.response.dealer.BranchResponse` = {id, name} (dropdown) | FE `BranchResponse` = chi nhánh đầy đủ (`GET /branches/{id}`, UC-DE-07); FE đặt tên DTO của BE là `BranchOptionResponse` | đề xuất BE đổi tên (G) |
| `RoleCode` 10 role | FE đã bỏ MANAGER, TECHNICIAN, WAREHOUSE (14/11) | DB V11 `role` |

## D. FE không có nguồn (TODO(CHECK))

**Trong code (9 chỗ):**

| Vị trí | Mô tả | Đề xuất |
|---|---|---|
| `frontend/src/constants/orderRules.ts:36` | - GIFT: free of charge (Zenoptic "hàng tặng"), total 0 = discount 100%. TODO(CHECK): no DB V11 value (discount_input is | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |
| `frontend/src/domains/order/constants/orderEnums.ts:18` | rx_order.discount_input (backend DiscountInput). GIFT of BUSINESS_PRICE_MODES has no DB value: TODO(CHECK). */ | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |
| `frontend/src/types/api/catalog.ts:40` | TODO(CHECK): row of the Zenoptic import file; no source in DB V11 or Report 3. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:56` | FE keeps, TODO(CHECK): the Zenoptic reference compares signed SPH + CYL to -mcomp; no source in DB V11. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:87` | TODO(CHECK): service name of the Zenoptic reference form; no source in DB V11. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:89` | TODO(CHECK): 'eye' \| 'order' of the Zenoptic reference; DB V11 has price_unit only. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/api/catalog.ts:91` | TODO(CHECK): tinting service flag of the Zenoptic reference; DB V11 has the rules' tint_allowed only. */ | Hỏi nhóm; giữ ở mock đến khi chốt |
| `frontend/src/types/order.ts:233` | rx_order.discount_input (DB V11): PERCENT \| AMOUNT. TODO(CHECK): GIFT (hàng tặng, total 0) has no DB value; ask whether it is | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |
| `frontend/src/utils/zenoptic/businessPricing.mjs:4` | TODO(CHECK): 'gift' (hàng tặng) has no DB V11 value nor Report 3 source (docs/be-missing-for-review.md § D). | Hỏi nhóm: giữ thì BE thêm giá trị vào discount_input; bỏ thì xoá chế độ "Hàng tặng" ở form Sales |

**GIFT (hàng tặng), các vị trí đang dùng:**
- `frontend/src/constants/orderRules.ts`: `BUSINESS_PRICE_MODES`, `salesOrderTotal`.
- `frontend/src/types/order.ts`: `BusinessPriceMode`.
- `frontend/src/utils/zenoptic/businessPricing.mjs`, `orderValidation.mjs`.
- `frontend/src/domains/order/pages/RxOrderFormPage.tsx`: ô "Hàng tặng" trong form Sales.

Đề xuất: hỏi nhóm / cô có giữ không.

**Hàm service chưa tìm thấy nguồn (21):**

| Hàm | Endpoint | Đề xuất |
|---|---|---|
| `accountApi.updateRole` | `PUT /api/v1/roles/{id}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `accountApi.deleteRole` | `DELETE /api/v1/roles/{id}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `accountApi.getPermissions` | `GET /api/v1/permissions` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `accountApi.updateEmployee` | `PUT /api/v1/employees/{id}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `authApi.getPersonalProfile` | `- (no HTTP)` | Giữ (hồ sơ / mật khẩu cần có); BE thiết kế endpoint, nhóm bổ sung UC |
| `authApi.savePersonalProfile` | `- (no HTTP)` | Giữ (hồ sơ / mật khẩu cần có); BE thiết kế endpoint, nhóm bổ sung UC |
| `authApi.changeOwnPassword` | `- (no HTTP)` | Giữ (hồ sơ / mật khẩu cần có); BE thiết kế endpoint, nhóm bổ sung UC |
| `authApi.requestPasswordReset` | `- (no HTTP)` | Giữ (hồ sơ / mật khẩu cần có); BE thiết kế endpoint, nhóm bổ sung UC |
| `authApi.validateResetToken` | `- (no HTTP)` | Giữ (hồ sơ / mật khẩu cần có); BE thiết kế endpoint, nhóm bổ sung UC |
| `authApi.resetPassword` | `- (no HTTP)` | Giữ (hồ sơ / mật khẩu cần có); BE thiết kế endpoint, nhóm bổ sung UC |
| `catalogApi.getAttributes` | `GET /api/v1/catalog/attributes` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `catalogApi.getImports` | `GET /api/v1/catalog/{lens\|blank}-imports` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `catalogApi.importFile` | `POST /api/v1/catalog/{lens\|blank}-imports` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `orderFormApi.getPriorities` | `GET /api/v1/catalog/order-priorities` | Bỏ khi chốt dùng is_urgent (gap B3) |
| `jobApi.batchStart` | `POST /api/v1/jobs/batch-start` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `jobApi.batchComplete` | `POST /api/v1/jobs/batch-complete` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `productionApi.getBlankSuggestions` | `GET /api/v1/blanks` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `productionApi.updateStep` | `PUT /api/v1/production-steps/{id}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `productionApi.setStepActive` | `POST /api/v1/production-steps/{id}/{activate\|deactivate}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `productionApi.updateRoute` | `PUT /api/v1/production-routes/{id}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |
| `productionApi.setRouteActive` | `POST /api/v1/production-routes/{id}/{activate\|deactivate}` | Giữ (màn Admin / Lab của minhpd); bổ sung UC hoặc ghi nguồn |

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
  - thêm câu tiếng Việt cho 9 mã BE.
- **Khác:**
  - xoá `legacyStatusMap.ts` (BE develop đã dùng mã V11);
  - gộp 6 endpoint đang có nhiều hàm;
  - mock bật / tắt theo domain;
  - sửa route BRANCH (`alsoFor`).

## F. Mã lỗi đề xuất cho BE (mock đang trả, `ErrorCode` chưa có, 64 mã)

Câu tiếng Việt FE đã có trong `frontend/src/locales/vi/common.json` → `errors`. Nguồn lấy từ dòng api-catalog nhắc đến mã.
Mã 400 chi tiết của màn Admin (`REQUIRED`, `INVALID_FORMAT`, `RULE_VIOLATION`, `INVALID_REFERENCE`, `OUT_OF_RANGE`,
`DUPLICATE` trong danh sách) BE nên trả là `VALIDATION_FAILED` + `errors[]` (xem G1).

| Mã | HTTP | Khi nào (câu FE) | UC / GBR | Mock |
|---|---|---|---|---|
| `AMOUNT_ABOVE_DEBT` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-07, MSG-SL-18, MSG-SL-21 | mockDealerFinance |
| `APPROVAL_REQUEST_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockDealerFinance |
| `AR_COATED_ONCE` | 409 | Tròng đã phủ AR, không phủ lại lần hai. | UC-WK-02, UC-LL-05, GBR-LL-18 | mockProduction |
| `BANK_ACCOUNT_NOT_SET` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-07, MSG-SL-18, MSG-SL-21 | mockDealerFinance |
| `BATCH_NOT_ALLOWED` | 400 | Các JOB đã chọn không thể xử lý cùng một lô. | chưa tìm thấy nguồn | mockProduction |
| `CHANGE_REQUEST_PENDING` | 409 | Đơn đang có yêu cầu thay đổi chờ CS quyết định, chưa được bắt đầu sản xuất. | UC-WK-02 | mockProduction |
| `DEALER_NOT_ACTIVE` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-12, MSG-SL-32 | mockDealerFinance |
| `DEALER_STATUS_NOT_ALLOWED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-04, MSG-SL-13 | mockDealerFinance |
| `DEFECT_ALREADY_OPEN` | 409 | JOB này đã có báo lỗi đang chờ QC xác nhận. | UC-WK-03, UC-QC-02 | mockProduction |
| `DEFECT_CODE_USED` | 409 | Mã lỗi đã được dùng: chỉ sửa được tên. Hãy ngừng dùng mã này và thêm mã mới. | GBR-SA-08 | mockAdmin |
| `DEFECT_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-LL-05, GBR-LL-18, GBR-CM-26 | mockProduction |
| `DISCOUNT_NEEDS_SALES` | 422 | Chiết khấu của đơn vượt mức cho phép. Sales phụ trách cần sửa chiết khấu trước khi gửi lại. | UC-DE-13, GBR-CM-23, MSG-DE-23 | mockRxOrder |
| `DISCOUNT_REASON_REQUIRED` | 422 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockDealerFinance |
| `DISCOUNT_REQUEST_PENDING` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-14, GBR-SL-32, MSG-SL-37 | mockDealerFinance |
| `DUPLICATE` | 400 | Giá trị đã tồn tại. | UC-SA-02, UC-SL-03, MSG-CM-16 | mockAdmin |
| `EMPLOYEE_NOT_ELIGIBLE` | 400 | Nhân viên đã ngừng làm hoặc đã có tài khoản. | UC-SA-02 | mockAdmin |
| `FILE_UNSUPPORTED` | 400 | Chỉ nhận file .xlsx. | chưa tìm thấy nguồn | mockAdmin |
| `IMPORT_NOTHING_TO_SAVE` | 409 | File không có thay đổi hợp lệ để nhập. | chưa tìm thấy nguồn | mockAdmin |
| `INVALID_FORMAT` | 400 | Dữ liệu không đúng định dạng. | chưa tìm thấy nguồn | mockAdmin |
| `INVALID_REFERENCE` | 400 | Giá trị chọn không còn tồn tại. | chưa tìm thấy nguồn | mockAdmin |
| `ITEM_HAS_NO_JOB` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockWarranty |
| `JOB_NUMBER_IN_USE` | 409 | Số JOB này đang được dùng cho một JOB chưa đóng. | UC-LL-05, GBR-LL-18, GBR-CM-26 | mockProduction |
| `JOB_OWNER_ONLY` | 403 | Chỉ người đã bắt đầu công đoạn mới được hoàn thành. | chưa tìm thấy nguồn | mockProduction |
| `JOB_QTY_MISMATCH` | 400 | OK + NG phải bằng số tròng của JOB. | chưa tìm thấy nguồn | mockProduction |
| `JOB_STATE_CHANGED` | 409 | Trạng thái JOB đã thay đổi. Danh sách đã được tải lại, vui lòng thử lại. | UC-WK-02, UC-QC-01, UC-WK-03 | mockProduction |
| `LAST_ADMIN` | 409 | Phải còn ít nhất một System Admin đang hoạt động. | UC-SA-03, GBR-SA-02, UC-SA-04 | mockAdmin |
| `OLD_LENS_ALREADY_REQUESTED` | 409 | Tròng cũ đã được yêu cầu gửi về hoặc Lab đã nhận. | UC-QC-05 | mockWarranty |
| `OLD_LENS_REQUIRED` | 400 | Claim lặp: Lab phải nhận được tròng cũ trước khi Rework miễn phí. | UC-QC-05, GBR-QC-12, MSG-QC-07 | mockWarranty |
| `OLD_LENS_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-CS-06 | mockWarranty |
| `OPTIMISTIC_LOCK` | 409 | Dữ liệu đã thay đổi, vui lòng tải lại. | UC-DE-13, GBR-DE-12 | mockAdmin, mockDealerFinance, mockRxOrder |
| `ORDER_CHANGE_EMPTY` | 400 | câu riêng của màn (namespace khác, không ở common.errors) | UC-DE-03 | mockOrderChange |
| `ORDER_CHANGE_NOT_ALLOWED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | chưa tìm thấy nguồn | mockOrderChange |
| `ORDER_CHANGE_PENDING` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-DE-03 | mockOrderChange |
| `ORDER_NOT_DELIVERED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-11, MSG-SL-51, MSG-SL-47 | mockWarranty |
| `ORDER_NOT_READY` | 409 | Đơn phải đang sản xuất và mọi JOB đã hoàn tất mới ghi nhận sẵn sàng giao được. | UC-WK-05 | mockProduction |
| `ORDER_STATE_CHANGED` | 409 | Trạng thái đơn đã thay đổi. Tải lại trang rồi thử lại. | UC-DE-13, GBR-CM-23, MSG-DE-23 | mockProduction, mockRxOrder |
| `ORDER_STATUS_CHANGED` | 409 | Trạng thái đơn đã thay đổi. Màn hình đã được tải lại. | UC-CS-04, MSG-CS-04, MSG-CS-06 | mockWarranty |
| `OUT_OF_RANGE` | 400 | Giá trị nằm ngoài khoảng hợp lệ. | chưa tìm thấy nguồn | mockAdmin |
| `PARAMETER_AFFECTS_DEALERS` | 409 | Có đại lý nằm ngoài hạn mức mới. | UC-SA-13 | mockAdmin |
| `PAYMENT_REQUEST_STATE_CHANGED` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-10, MSG-SL-59 | mockDealerFinance |
| `PIN_NOT_SUPPORTED` | 409 | Tài khoản không gắn với nhân viên nên không có PIN. | UC-SA-05 | mockAdmin |
| `PRICE_LIST_DATE_CONFLICT` | 409 | Đã có bảng giá khác hiệu lực cùng ngày. | UC-SA-08 | mockAdmin |
| `PRICE_LIST_INCOMPLETE` | 409 | Bảng giá còn dòng chưa có giá. | UC-SA-08 | mockAdmin |
| `PRICE_LIST_NOT_DRAFT` | 409 | Chỉ sửa hoặc phát hành được bản nháp. | chưa tìm thấy nguồn | mockAdmin |
| `PRICE_NOT_APPROVED` | 409 | Giá ưu đãi đang chờ duyệt hoặc đã bị từ chối. | UC-CS-14 | mockWarranty |
| `QC_STEP_REQUIRED` | 409 | Bước QC là bắt buộc, không ngừng dùng được. | chưa tìm thấy nguồn | mockAdmin |
| `REQUIRED` | 400 | Thiếu thông tin bắt buộc. | UC-DE-13, GBR-CM-23, MSG-DE-23 | mockAdmin |
| `ROLE_INCOMPATIBLE` | 400 | Không gán vai trò đại lý cho tài khoản nội bộ. | UC-SA-02, UC-SA-03, GBR-SA-02 | mockAdmin |
| `ROLE_IN_USE` | 409 | Vai trò đang được gán cho tài khoản (kể cả tài khoản đã vô hiệu), không xoá được. | chưa tìm thấy nguồn | mockAdmin |
| `ROLE_PROTECTED` | 409 | Vai trò mặc định chỉ xem. | chưa tìm thấy nguồn | mockAdmin |
| `ROUTE_IN_USE` | 409 | Tuyến đang là tuyến duy nhất của một lớp phủ. Chuyển lớp phủ sang tuyến khác trước. | chưa tìm thấy nguồn | mockAdmin |
| `RULE_VIOLATION` | 400 | Dữ liệu vi phạm quy tắc nghiệp vụ. | chưa tìm thấy nguồn | mockAdmin |
| `SERVICE_PROTECTED` | 409 | Dịch vụ gia công vượt giới hạn là bắt buộc, không ngừng dùng hay xoá được. | chưa tìm thấy nguồn | mockAdmin |
| `SETUP_INCOMPLETE` | 400 | Cần nhập đủ số JOB, phôi và tuyến cho mọi cặp tròng. | chưa tìm thấy nguồn | mockProduction |
| `SETUP_LOCKED` | 409 | Đang có yêu cầu đổi đơn; thiết lập bị khóa. | chưa tìm thấy nguồn | mockProduction |
| `SIMILAR_DEALER` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-03, MSG-CM-16, GBR-SL-08 | mockDealerFinance |
| `TIER_REQUEST_PENDING` | 409 | câu riêng của màn (namespace khác, không ở common.errors) | UC-SL-12, MSG-SL-32 | mockDealerFinance |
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
   - Hỏi: thêm tham số vào `GET /catalog/lens-products` | `technical-limits` | `additional-services`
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
