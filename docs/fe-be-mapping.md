# Đối chiếu FE ↔ BE develop

Bảng sinh từ dòng comment trạng thái trên mỗi hàm service (`frontend/src/domains/*/api`), là nguồn duy nhất: sửa trạng thái
ở comment rồi sinh lại bảng (cách làm: [api-wiring-guide.md](api-wiring-guide.md) § Quy trình). BE đối chiếu: `origin/develop`
`a8b3ccf` (AuthController, DealerController, CatalogController). Ví dụ JSON từng endpoint: [api-examples/](api-examples/README.md).
Việc còn chờ BE: [be-missing-for-review.md](be-missing-for-review.md).

## Tóm tắt (14/11/2026, sau Bước 2)

| | Số hàm |
|---|---|
| Hàm service (`domains/*/api`, mỗi endpoint một hàm) | 137 |
| KHỚP BE | 3 |
| BE THIẾU FIELD (endpoint có, FE giữ field optional) | 5 |
| BE-MISSING (chưa có endpoint; FE chạy mock) | 129 |

Trước Bước 2 có 143 hàm, trong đó 6 endpoint có 2–3 hàm. Nay đã gộp: `GET /rx-orders` → `orderApi.getOrders`
(Lab Leader / đóng gói đọc qua mapper), `GET /catalog/defect-codes`, `GET /employees`, và 3 endpoint catalog dùng chung cho
form đơn và màn Admin (tham số filter).

## Bảng theo domain

### account

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `accountApi.getUsers` | `GET /api/v1/users` | BE-MISSING | UC-SA-02 |
| `accountApi.createUser` | `POST /api/v1/users` | BE-MISSING | UC-SA-02 |
| `accountApi.updateUser` | `PUT /api/v1/users/{id}` | BE-MISSING | UC-SA-02 |
| `accountApi.assignRoles` | `PUT /api/v1/users/{id}/roles` | BE-MISSING | UC-SA-03, GBR-SA-02 |
| `accountApi.activateUser` | `POST /api/v1/users/{id}/activate` | BE-MISSING | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource) |
| `accountApi.deactivateUser` | `POST /api/v1/users/{id}/deactivate` | BE-MISSING | UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource) |
| `accountApi.resetPassword` | `POST /api/v1/users/{id}/reset-password` | BE-MISSING | UC-SA-05, GBR-SA-04 |
| `accountApi.resetPin` | `POST /api/v1/users/{id}/reset-pin` | BE-MISSING | UC-SA-05 |
| `accountApi.getRoles` | `GET /api/v1/roles` | BE-MISSING | UC-SA-01 |
| `accountApi.createRole` | `POST /api/v1/roles` | BE-MISSING | UC-SA-01 (theo resource) |
| `accountApi.updateRole` | `PUT /api/v1/roles/{id}` | BE-MISSING | chưa tìm thấy nguồn |
| `accountApi.deleteRole` | `DELETE /api/v1/roles/{id}` | BE-MISSING | chưa tìm thấy nguồn |
| `accountApi.getPermissions` | `GET /api/v1/permissions` | BE-MISSING | chưa tìm thấy nguồn |
| `accountApi.getEmployees` | `GET /api/v1/employees` | BE-MISSING | UC-SA-06 |
| `accountApi.createEmployee` | `POST /api/v1/employees` | BE-MISSING | UC-SA-06 |
| `accountApi.updateEmployee` | `PUT /api/v1/employees/{id}` | BE-MISSING | chưa tìm thấy nguồn |

### auth

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `authApi.getPersonalProfile` | `- (no HTTP)` | BE-MISSING | chưa tìm thấy nguồn |
| `authApi.savePersonalProfile` | `- (no HTTP)` | BE-MISSING | chưa tìm thấy nguồn |
| `authApi.changeOwnPassword` | `- (no HTTP)` | BE-MISSING | chưa tìm thấy nguồn |
| `authApi.requestPasswordReset` | `- (no HTTP)` | BE-MISSING | chưa tìm thấy nguồn |
| `authApi.validateResetToken` | `- (no HTTP)` | BE-MISSING | chưa tìm thấy nguồn |
| `authApi.resetPassword` | `- (no HTTP)` | BE-MISSING | chưa tìm thấy nguồn |
| `authApi.login` | `POST /api/v1/auth/login` | KHỚP BE | UC-AU-01 |
| `authApi.employeeLogin` | `POST /api/v1/auth/pin-login` | KHỚP BE | UC-AU-01, GBR-WK-02 |

### catalog

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `catalogApi.getAttributes` | `GET /api/v1/catalog/attributes` | BE-MISSING | chưa tìm thấy nguồn |
| `catalogApi.getLensProducts` | `GET /api/v1/catalog/lens-products` | BE THIẾU FIELD: lwName,materialName,visionZoneName,colorName; bản Admin (filter: phân trang, includeUnavailable, trường quản trị) BE-MISSING | UC-DE-01, GBR-CM-14, UC-SA-11 |
| `catalogApi.createLensProduct` | `POST /api/v1/catalog/lens-products` | BE-MISSING | UC-SA-11 |
| `catalogApi.updateLensProduct` | `PUT /api/v1/catalog/lens-products/{id}` | BE-MISSING | UC-SA-11 |
| `catalogApi.getImports` | `GET /api/v1/catalog/{lens\|blank}-imports` | BE-MISSING | chưa tìm thấy nguồn |
| `catalogApi.getBlankImport` | `GET /api/v1/catalog/blank-imports/{id}` | BE-MISSING | UC-SA-14 |
| `catalogApi.importFile` | `POST /api/v1/catalog/{lens\|blank}-imports` | BE-MISSING | chưa tìm thấy nguồn |
| `catalogApi.getPriceLists` | `GET /api/v1/price-lists` | BE-MISSING | UC-SA-07 |
| `catalogApi.getPriceList` | `GET /api/v1/price-lists/{id}` | BE-MISSING | UC-SA-08 (theo resource) |
| `catalogApi.createPriceList` | `POST /api/v1/price-lists` | BE-MISSING | UC-SA-07, UC-SA-08 (theo resource) |
| `catalogApi.updatePriceList` | `PUT /api/v1/price-lists/{id}` | BE-MISSING | UC-SA-08 (theo resource) |
| `catalogApi.publishPriceList` | `POST /api/v1/price-lists/{id}/publish` | BE-MISSING | UC-SA-08 |
| `catalogApi.getTechnicalLimits` | `GET /api/v1/catalog/technical-limits` | KHỚP BE (list); bản Admin (filter: admin=true, phân trang, id, isActive, version) BE-MISSING | GBR-CM-02, UC-SA-09 |
| `catalogApi.createTechnicalLimit` | `POST /api/v1/catalog/technical-limits` | BE-MISSING | UC-SA-09 |
| `catalogApi.updateTechnicalLimit` | `PUT /api/v1/catalog/technical-limits/{id}` | BE-MISSING | GBR-CM-02, UC-SA-09 (theo resource) |
| `catalogApi.deleteTechnicalLimit` | `DELETE /api/v1/catalog/technical-limits/{id}` | BE-MISSING | GBR-CM-02, UC-SA-09 (theo resource) |
| `catalogApi.getServices` | `GET /api/v1/catalog/additional-services` | BE THIẾU FIELD: serviceCode; bản Admin (filter: includeInactive, phân trang, trường quản trị) BE-MISSING | UC-DE-01, UC-SA-10 |
| `catalogApi.createService` | `POST /api/v1/catalog/additional-services` | BE-MISSING | UC-SA-10 |
| `catalogApi.updateService` | `PUT /api/v1/catalog/additional-services/{id}` | BE-MISSING | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) |
| `catalogApi.deleteService` | `DELETE /api/v1/catalog/additional-services/{id}` | BE-MISSING | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) |

### dealer

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `dealerApi.getDealers` | `GET /api/v1/dealers` | BE THIẾU FIELD: codeStatus,contactPerson,phone,branchCount,status,salesEmployeeId,salesName,creditLimit,paymentTermDays,currentDebt,openOrders,creditUsed,availableCredit,prepayment,pendingPayments,overdueCount,overdueAmount,creditStatus; filter creditStatus,codeStatus,salesEmployeeId,sort | UC-SL-01, UC-SL-05, file 00 §6 |
| `dealerApi.getMyDealer` | `GET /api/v1/dealers/me` | BE THIẾU FIELD: salesName,address | UC-DE-01, GBR-CM-11 |
| `dealerApi.getDealerBranches` | `GET /api/v1/dealers/{dealerId}/branches` | BE THIẾU FIELD: branchCode,address | UC-DE-01, GBR-CM-11 |
| `dealerApi.getDealer` | `GET /api/v1/dealers/{id}` | BE-MISSING | UC-SL-02, file 00 §6 |
| `dealerApi.getCreationDefaults` | `GET /api/v1/dealers/creation-defaults` | BE-MISSING | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12 |
| `dealerApi.createDealer` | `POST /api/v1/dealers` | BE-MISSING | UC-SL-03, GBR-SL-08 |
| `dealerApi.getTiers` | `GET /api/v1/catalog/dealer-tiers` | BE-MISSING | file 00 §6, UC-SL-12 |
| `dealerApi.getBranches` | `GET /api/v1/branches` | BE-MISSING | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02 |
| `dealerApi.getBranch` | `GET /api/v1/branches/{id}` | BE-MISSING | UC-DE-07 |
| `dealerApi.getBranchOrderSummary` | `GET /api/v1/branches/{id}/order-summary` | BE-MISSING | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6 |
| `dealerApi.createBranch` | `POST /api/v1/branches` | BE-MISSING | UC-SL-04 |
| `dealerApi.getCreditStatus` | `GET /api/v1/dealers/{dealerId}/credit-status` | BE-MISSING | UC-DE-05, file 00 §6 |

### finance

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `approvalRequestApi.getCreditRequests` | `GET /api/v1/credit-requests` | BE-MISSING | UC-SL-02, file 00 §6 |
| `approvalRequestApi.getCreditRequest` | `GET /api/v1/credit-requests/{id}` | BE-MISSING | UC-SL-13 |
| `approvalRequestApi.createTierRequest` | `POST /api/v1/credit-requests` | BE-MISSING | UC-SL-12 |
| `approvalRequestApi.getDiscountRequests` | `GET /api/v1/approval-requests` | BE-MISSING | UC-SL-15, UC-SL-14, GBR-SL-32 (theo resource) |
| `approvalRequestApi.getDiscountRequest` | `GET /api/v1/approval-requests/{id}` | BE-MISSING | UC-SL-15 |
| `approvalRequestApi.createDiscountRequest` | `POST /api/v1/approval-requests` | BE-MISSING | UC-SL-14, GBR-SL-32 |
| `approvalRequestApi.approveApprovalRequest` | `POST /api/v1/approval-requests/{id}/approve` | BE-MISSING | UC-SL-15 (theo resource) |
| `approvalRequestApi.rejectApprovalRequest` | `POST /api/v1/approval-requests/{id}/reject` | BE-MISSING | UC-SL-15 (theo resource) |
| `paymentApi.getRequests` | `GET /api/v1/payment-requests` | BE-MISSING | UC-SL-08, UC-DE-09, GBR-SL-18, GBR-SL-01 |
| `paymentApi.getRequest` | `GET /api/v1/payment-requests/{id}` | BE-MISSING | UC-SL-09, UC-DE-10 |
| `paymentApi.createRequest` | `POST /api/v1/payment-requests` | BE-MISSING | UC-SL-07 |
| `paymentApi.submitEvidence` | `POST /api/v1/payment-requests/{id}/evidence` | BE-MISSING | UC-SL-10 |
| `paymentApi.cancelRequest` | `POST /api/v1/payment-requests/{id}/cancel` | BE-MISSING | UC-SL-17, GBR-SL-22 |
| `paymentApi.getFactoryBankAccount` | `GET /api/v1/settings/factory-bank-account` | BE-MISSING | GBR-SL-14 |

### order

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `orderApi.getOrders` | `GET /api/v1/rx-orders` | BE-MISSING | file 00 §2, UC-LL-10, file 00 §6 |
| `orderApi.getOrder` | `GET /api/v1/rx-orders/{id}` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 |
| `orderApi.createDraft` | `POST /api/v1/rx-orders` | BE-MISSING | UC-DE-01, GBR-CM-15, GBR-CM-16 |
| `orderApi.updateDraft` | `PUT /api/v1/rx-orders/{id}` | BE-MISSING | UC-DE-13, GBR-DE-12 |
| `orderApi.submit` | `POST /api/v1/rx-orders/{id}/submit` | BE-MISSING | file 00 §6, GBR-CM-20 |
| `orderApi.resubmit` | `POST /api/v1/rx-orders/{id}/resubmit` | BE-MISSING | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13 |
| `orderApi.requestChange` | `POST /api/v1/rx-orders/{id}/change-requests` | BE-MISSING | UC-DE-03, file 00 §2 |
| `orderFormApi.getPriorities` | `GET /api/v1/catalog/order-priorities` | BE-MISSING | chưa tìm thấy nguồn (DB V11 chỉ có rx_order.is_urgent, gap B3) |

### production

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `jobApi.getJobs` | `GET /api/v1/jobs` | BE-MISSING | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `jobApi.getJob` | `GET /api/v1/jobs/{jobId}` | BE-MISSING | UC-LL-07, UC-QC-03 |
| `jobApi.start` | `POST /api/v1/jobs/{jobId}/start` | BE-MISSING | UC-WK-02 |
| `jobApi.complete` | `POST /api/v1/jobs/{jobId}/complete` | BE-MISSING | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) |
| `jobApi.batchStart` | `POST /api/v1/jobs/batch-start` | BE-MISSING | chưa tìm thấy nguồn |
| `jobApi.batchComplete` | `POST /api/v1/jobs/batch-complete` | BE-MISSING | chưa tìm thấy nguồn |
| `jobApi.qcPass` | `POST /api/v1/jobs/{jobId}/qc-pass` | BE-MISSING | UC-QC-01 |
| `productionApi.getSetup` | `GET /api/v1/rx-orders/{orderId}/production-setup` | BE-MISSING | UC-LL-01, GBR-CM-02, UC-LL-02 |
| `productionApi.saveSetup` | `PUT /api/v1/rx-orders/{orderId}/production-setup` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `productionApi.release` | `POST /api/v1/rx-orders/{orderId}/release` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `productionApi.recordWaitingBlank` | `POST /api/v1/rx-orders/{orderId}/waiting-blank` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `productionApi.reportCannotProduce` | `POST /api/v1/rx-orders/{orderId}/cannot-produce` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `productionApi.cancel` | `POST /api/v1/rx-orders/{orderId}/cancel` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `productionApi.restore` | `POST /api/v1/rx-orders/{orderId}/restore` | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource) |
| `productionApi.getBlankSuggestions` | `GET /api/v1/blanks` | BE-MISSING | chưa tìm thấy nguồn |
| `productionApi.getReasonCategories` | `GET /api/v1/catalog/reason-categories` | BE-MISSING | GBR-LL-20 |
| `productionApi.getStages` | `GET /api/v1/catalog/production-stages` | BE-MISSING | UC-SA-15 |
| `productionApi.getSystemParameter` | `GET /api/v1/system-parameters/{key}` | BE-MISSING | UC-SA-13 (theo resource) |
| `productionApi.getSystemParameters` | `GET /api/v1/system-parameters` | BE-MISSING | UC-SA-13 |
| `productionApi.markReadyToDelivery` | `POST /api/v1/rx-orders/{orderId}/ready-to-delivery` | BE-MISSING | UC-WK-05 |
| `productionApi.getProcessLogs` | `GET /api/v1/process-logs` | BE-MISSING | file 00 §3, UC-LL-11, GBR-QC-07 |
| `productionApi.addStep` | `POST /api/v1/production-stages/{stageId}/steps` | BE-MISSING | UC-SA-15 |
| `productionApi.updateStep` | `PUT /api/v1/production-steps/{id}` | BE-MISSING | chưa tìm thấy nguồn |
| `productionApi.setStepActive` | `POST /api/v1/production-steps/{id}/{activate\|deactivate}` | BE-MISSING | chưa tìm thấy nguồn |
| `productionApi.getRoutes` | `GET /api/v1/production-routes` | BE-MISSING | GBR-SA-07 (theo resource) |
| `productionApi.createRoute` | `POST /api/v1/production-routes` | BE-MISSING | GBR-SA-07 |
| `productionApi.updateRoute` | `PUT /api/v1/production-routes/{id}` | BE-MISSING | chưa tìm thấy nguồn |
| `productionApi.setRouteActive` | `POST /api/v1/production-routes/{id}/{activate\|deactivate}` | BE-MISSING | chưa tìm thấy nguồn |
| `productionApi.updateSystemParameter` | `PUT /api/v1/system-parameters/{key}` | BE-MISSING | UC-SA-13 |

### quality

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `defectApi.getDefectCodes` | `GET /api/v1/catalog/defect-codes` | BE-MISSING | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `defectApi.getDefectGroups` | `GET /api/v1/catalog/defect-groups` | BE-MISSING | GBR-QC-11 |
| `defectApi.renameDefectGroup` | `PUT /api/v1/catalog/defect-groups/{id}` | BE-MISSING | UC-SA-16 |
| `defectApi.createDefectCode` | `POST /api/v1/catalog/defect-codes` | BE-MISSING | UC-SA-16 |
| `defectApi.updateDefectCode` | `PUT /api/v1/catalog/defect-codes/{id}` | BE-MISSING | GBR-SA-08 |
| `defectApi.setDefectCodeActive` | `POST /api/v1/catalog/defect-codes/{id}/{activate\|deactivate}` | BE-MISSING | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) |
| `defectApi.reportDefect` | `POST /api/v1/jobs/{jobId}/defect-reports` | BE-MISSING | UC-WK-03, UC-QC-02 |
| `defectApi.getDefectReports` | `GET /api/v1/defect-reports` | BE-MISSING | UC-LL-04 |
| `defectApi.decide` | `POST /api/v1/defect-reports/{reportId}/disposition` | BE-MISSING | UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21 |
| `defectApi.confirm` | `POST /api/v1/defect-reports/{reportId}/confirm` | BE-MISSING | UC-WK-03, UC-QC-02 |
| `defectApi.dismiss` | `POST /api/v1/defect-reports/{reportId}/dismiss` | BE-MISSING | UC-LL-05, GBR-LL-18, GBR-CM-26 (theo resource) |

### report

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `reportApi.getWorkerStatistics` | `GET /api/v1/reports/worker-statistics` | BE-MISSING | UC-LL-11, UC-LL-09 |

### warranty

| Hàm FE | Endpoint | Trạng thái | Nguồn |
|---|---|---|---|
| `warrantyApi.getRequests` | `GET /api/v1/warranty-requests` | BE-MISSING | GBR-SL-36 |
| `warrantyApi.getRequest` | `GET /api/v1/warranty-requests/{requestId}` | BE-MISSING | GBR-SL-35 |
| `warrantyApi.createRequest` | `POST /api/v1/warranty-requests` | BE-MISSING | UC-SL-11 |
| `warrantyApi.cancelRequest` | `POST /api/v1/warranty-requests/{requestId}/cancel` | BE-MISSING | UC-SL-16 |
| `warrantyApi.accept` | `POST /api/v1/warranty-requests/{requestId}/accept` | BE-MISSING | UC-CS-11 |
| `warrantyApi.reject` | `POST /api/v1/warranty-requests/{requestId}/reject` | BE-MISSING | UC-CS-11 |
| `warrantyApi.update` | `PUT /api/v1/warranty-requests/{requestId}` | BE-MISSING | UC-CS-06 |
| `warrantyApi.markOldLensSentBack` | `POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back` | BE-MISSING | UC-CS-06 |
| `warrantyApi.markOldLensReceived` | `POST /api/v1/warranty-requests/{requestId}/old-lens/received` | BE-MISSING | UC-CS-06, GBR-CS-02 |
| `warrantyApi.quote` | `POST /api/v1/warranty-requests/{requestId}/quote` | BE-MISSING | UC-CS-14 |
| `warrantyApi.dealerResponse` | `POST /api/v1/warranty-requests/{requestId}/dealer-response` | BE-MISSING | UC-CS-14 |
| `warrantyApi.verify` | `POST /api/v1/warranty-requests/{requestId}/qc-verification` | BE-MISSING | UC-QC-05, GBR-QC-12 |
| `warrantyApi.requestPhysicalLens` | `POST /api/v1/warranty-requests/{requestId}/request-physical-lens` | BE-MISSING | UC-QC-05 |
| `warrantyApi.release` | `POST /api/v1/warranty-requests/{requestId}/release` | BE-MISSING | UC-LL-12 |
| `warrantyTicketApi.getTickets` | `GET /api/v1/warranty-tickets` | BE-MISSING | UC-CS-05, GBR-CS-01 |
| `warrantyTicketApi.getTicket` | `GET /api/v1/warranty-tickets/{ticketId}` | BE-MISSING | UC-CS-07, DR-08 (theo resource) |
| `warrantyTicketApi.create` | `POST /api/v1/rx-orders/{orderId}/warranty-tickets` | BE-MISSING | UC-CS-04 |
| `warrantyTicketApi.remove` | `DELETE /api/v1/warranty-tickets/{ticketId}` | BE-MISSING | UC-CS-07, DR-08 |
