# Quy ước và phân công unit test tầng service

Dành cho 5 thành viên nhóm: DatTT, MinhPD, TrenPT, ThangLM, LongHT.

- Tài liệu test: `Report-5.1_Unit_Test.xlsx`. Nghiệp vụ: Report 3 (SRS) và `docs/business/`.
- Mục tiêu: mỗi class `*ServiceImpl` đạt 100% dòng và 100% nhánh trên JaCoCo.
- Số liệu lấy ngày 28/12/2026 từ nhánh `trenpt-next` (commit `d5c11fc0`).

| | Số lượng |
|---|---|
| Hàm public của các class `*ServiceImpl` | 261 |
| Đã có trong tài liệu test | 50 |
| Còn thiếu | 211 |
| Không được gọi ở đâu, không cần viết (mục 4) | 5 |
| **Cần viết** | **206** |

Độ phủ tầng service lúc đó: khoảng 59% dòng, 44% nhánh (712 test, 4 test báo cáo lỗi vì máy không có Docker).

## 1. Phân công

| Người | Phần phụ trách | Số class | Hàm cần viết | Số nhánh |
|---|---|---|---|---|
| DatTT | Sản xuất | 5 | 27 | 1166 |
| MinhPD | QC, lỗi, báo cáo | 9 | 30 | 969 |
| TrenPT | Bảo hành, đại lý, đăng nhập, duyệt chiết khấu | 6 | 51 | 883 |
| ThangLM | Tài chính, danh mục sản phẩm và giá | 12 | 43 | 861 |
| LongHT | Đơn RX, giao hàng, tài khoản | 12 | 55 | 701 |

DatTT giữ thêm ba sheet `Cover`, `Test Cases`, `Test Statistics`.

Cách đọc danh sách bên dưới:

- **Có sheet**: sheet đã có trong file Excel, chỉ thêm hàm hoặc case. **Tạo sheet**: chưa có, phải tạo mới.
- `*` sau tên hàm: chưa có test nào trong repo chạy tới hàm này. Hàm không có `*` đã được test khác chạm tới, nhưng vẫn phải viết case.
- Hàm nhóm báo cáo có `*` cần kiểm tra lại khi chạy với Docker.

### 1.1 DatTT

- [ ] `LabOrderServiceImpl` (12, tạo sheet; UC-LL-01/02/03/10, UC-WK-05): getLabOrders, getLabOrderSummary, getPackingOrders\*, getPackingOrder\*, getProductionSetup, saveProductionSetup, releaseToProduction, recordWaitingBlank, cancelOrder, readyToDelivery, getReasonCategories\*, getCannotProduceReports\*
- [ ] `JobOperationServiceImpl` (7, tạo sheet; UC-WK-01/02): getJobs\*, getJobDetail\*, startJob, completeJob, qcPass, batchStart\*, batchComplete\*
- [ ] `ProductionJobServiceImpl` (4, có sheet): getJobDetail\*, getJobStageExecutions\*, getAllStages\*, searchJobs
- [ ] `WorkerStationServiceImpl` (2, có sheet): getStationQueue, lookupByJobNo
- [ ] `CoatingBatchServiceImpl` (2, có sheet): listBatches, getBatchExecutions\*

Thêm case cho hàm đã có trong tài liệu:

- [ ] `scanStartStage`, `scanFinishStage`, `startJob`, `completeJob`: JOB đã đóng (`JOB_STATE_CHANGED`)
- [ ] `scanStartStage`: vào công đoạn 5 khi chưa đạt QC2
- [ ] `addExecutionToBatch`: công đoạn của JOB không khớp với mẻ
- [ ] `completeBatch`: người hoàn thành khác người bắt đầu (`FORBIDDEN`)
- [ ] `approveAndCreateJob`: `NO_SUGGESTED_BLANK`

### 1.2 MinhPD

- [ ] `DefectReportServiceImpl` (4, tạo sheet; UC-WK-03, UC-QC-02/04): reportDefect, getDefectReports\*, getDefectReportDetail, getPhoto
- [ ] `QcInspectionServiceImpl` (5, có sheet): getLensInspectionDetail\*, getDefectReports\*, getDefectReportDetail\*, listDefectGroups\*, listDefectCodesByGroup\*
- [ ] `LabDispositionServiceImpl` (0, có sheet): đã đủ hàm, chỉ thêm case
- [ ] `ProcessLogServiceImpl` (1, tạo sheet; UC-LL-06): getProcessLogs
- [ ] `DefectCatalogServiceImpl` (6, tạo sheet; UC-SA-16): getGroups\*, renameGroup\*, getCodes\*, create\*, update\*, setActive\*
- [ ] `ProductionConfigServiceImpl` (4, tạo sheet; UC-SA-15): getStages\*, addStep\*, updateStep\*, setActive\*
- [ ] `DashboardServiceImpl` (6, tạo sheet; UC-DR-01/02/03/05): overview\*, products\*, blanks, rxTechnical\*, sources\*, export
- [ ] `ProductionStatisticsServiceImpl` (3, tạo sheet; UC-AC-12/13): getStatistics, getSources\*, export
- [ ] `WorkerStatisticsServiceImpl` (1, tạo sheet; UC-LL-11): getStatistics

Thêm case cho hàm đã có trong tài liệu:

- [ ] `executeRemake`: thiếu số JOB (`VALIDATION_FAILED`), item đã hủy (`JOB_STATE_CHANGED`)
- [ ] `passJobQc`: `RESOURCE_NOT_FOUND`, `SURFACE_NOT_FINISHED`
- [ ] `submitQcFail`: `VALIDATION_FAILED`

Cần bật Docker vì các test báo cáo chạy trên MySQL 8.4.

### 1.3 TrenPT

- [ ] `WarrantyRequestServiceImpl` (16, tạo sheet; UC-SL-11/16/18, UC-CS-06/11/14, UC-QC-05, UC-LL-12): submitClaim\*, viewRequest, updateRequest\*, cancelOwnRequest\*, requestPhysicalLens\*, markOldLensSentBack\*, markOldLensReceived\*, acceptClaim\*, rejectClaim\*, qcInspectClaim, createFreeWarrantyOrder\*, createWarrantyOrder\*, declineChargeableWarranty\*, loadEvidence, searchRequests, getRequestDetail
- [ ] `WarrantyTicketServiceImpl` (7, tạo sheet; UC-CS-04/05/07): createWarrantyTicket\*, createManualWarrantyTicket\*, closeRequestsForDeliveredRemake, searchTickets\*, getTicketDetail, getTicketDetailByOrderId\*, deleteTicket\*
- [ ] `DealerServiceImpl` (20, tạo sheet; UC-SL-01 đến 06, UC-AC-01 đến 04, UC-AC-14, UC-DE-05/06/07): getDealers, getDealerDetail\*, requireAssignedDealer, requireActiveAssignedDealerForUpdate\*, createDealer\*, createBranch\*, issueDealerTemporaryPassword\*, issueBranchTemporaryPassword\*, getCreationDefaults\*, getBranches, getBranchPage, getBranchDetail, getBranchOrderSummary\*, getMyDealer, verifyDealerCode, getDealer, getDealerByCode, getCreditStatus, updateCreditTerms, reassignSales
- [ ] `AuthServiceImpl` (3, có sheet; UC-AU-04/05): refresh\*, getPersonalProfile\*, updatePersonalProfile\*
- [ ] `ApprovalRequestServiceImpl` (4, có sheet): requestNewDealerTerms\*, getRequests\*, createDealerDiscountRequest\*, getRequest\*
- [ ] `ApprovalRequestQueryServiceImpl` (1, tạo sheet; UC-SL-15): getDealerDiscountRequests

### 1.4 ThangLM

Tài chính:

- [ ] `PaymentRequestServiceImpl` (7, có sheet): submitEvidence\*, findFactoryBankAccount, cancelPaymentRequest, getRequests, getRequest, loadEvidence, export
- [ ] `CreditRequestServiceImpl` (3, có sheet): getRequests, getRequest, loadAttachment
- [ ] `CreditCalculationServiceImpl` (1, có sheet): releaseHeldOrders
- [ ] `PrepaymentAllocationServiceImpl` (0, có sheet): đã đủ hàm, chỉ kiểm tra độ phủ nhánh

Danh mục (UC-SA-07 đến 12, UC-SA-14, UC-DR-09), tất cả phải tạo sheet:

- [ ] `PriceListServiceImpl` (6): getPriceLists\*, getPriceList\*, create\*, update\*, publish\*, activateDuePriceLists
- [ ] `TechnicalLimitServiceImpl` (5): getActiveLimits\*, getAll\*, create\*, update\*, deactivate\*
- [ ] `AdditionalServiceServiceImpl` (4): getAdditionalServices\*, create\*, update\*, deactivate\*
- [ ] `LensProductServiceImpl` (7): getLensProducts\*, getAdminLensProducts\*, search\*, create\*, update\*, activate\*, deactivate\*
- [ ] `LensCatalogImportServiceImpl` (4): validate\*, importCatalog\*, getHistory\*, createTemplate\*
- [ ] `BlankImportServiceImpl` (3): process, getHistory\*, getDetail\*
- [ ] `BlankLookupServiceImpl` (2): suggestions, search\*
- [ ] `CatalogAttributeServiceImpl` (1): getAttributes

Thêm case cho hàm đã có trong tài liệu:

- [ ] `CreditRequestServiceImpl.approve`: `CREDIT_REQUEST_ALREADY_DECIDED`, `CREDIT_REQUEST_DEALER_NOT_ACTIVE`

### 1.5 LongHT

Đơn hàng và giao hàng:

- [ ] `RxOrderServiceImpl` (11, có sheet): submitWarrantyOrder, createFreeWarrantyOrder\*, withdrawReturnedOrder, getPhoto, getDeliveryProofPhoto, getBranchOrderSummary\*, searchOrders, exportOrders, decideRecallRequest\*, receiveOrder\*, returnOrder\*
- [ ] `OrderOperationServiceImpl` (6, có sheet): reportCannotProduce, submitRecallRequest, decideRecallRequest, rejectOrder, withdrawOrder, getOrderStages\*
- [ ] `OrderQueryServiceImpl` (2, tạo sheet; UC-LL-02): getOrderDetail, getOrderHistory\*
- [ ] `OrderStageProgressServiceImpl` (1, tạo sheet; UC-DE-02): getStageProgress
- [ ] `OrderStateMachineServiceImpl` (0, có sheet): đã đủ hàm, chỉ sửa case sai (mục 2)
- [ ] `CodeGeneratorServiceImpl` (1, có sheet): previewTemporaryDealerCode\*
- [ ] `DeliveryServiceImpl` (6, tạo sheet; UC-CS-03/08): createShipment, updateDeliveryResult\*, recordSuccess, recordFailure, searchDeliveries\*, getDeliveryDetail\*

Tài khoản (UC-SA-01 đến 06, UC-SA-13), tất cả phải tạo sheet:

- [ ] `UserAccountServiceImpl` (14): getUsers, getUser, createUser\*, updateUser\*, assignRoles\*, activate\*, deactivate, resetPassword\*, resetPin, createDealerHeadOfficeAccount\*, createBranchAccount\*, existsByEmail\*, findUsernameById\*, findActiveEmployeeByUserId\*
- [ ] `RoleServiceImpl` (5): getRoles, getPermissions\*, createRole, updateRole, deleteRole\*
- [ ] `EmployeeServiceImpl` (5): lookupEmployees, getEmployees, getEmployee, create, update
- [ ] `AdminSystemParameterServiceImpl` (3): getParameters, getParameter, updateParameter
- [ ] `SystemParameterServiceImpl` (1): getRequiredDecimal\*

Thêm case cho hàm đã có trong tài liệu:

- [ ] `submit`: ADD, tint density, dịch vụ, tint service hoặc chi nhánh không hợp lệ (`VALIDATION_FAILED`)
- [ ] `submit`: `LENS_COMBINATION_NOT_AVAILABLE`, `LENS_NOT_AVAILABLE`
- [ ] `resubmitReturnedOrder`: `STALE_DATA`

Các case cần thêm ở mục 1 tìm được bằng cách đối chiếu mã lỗi trong code với tài liệu, nên chưa phải toàn bộ nhánh còn thiếu.
Dùng JaCoCo để tìm phần còn lại.

## 2. Case ghi "Passed" nhưng không khớp code: sửa trước

| Người | Sheet | Case | Vấn đề |
|---|---|---|---|
| LongHT | `OrderStateMachineServiceImpl` | UTC003, 004, 007, 011, 013 | Kết quả mong đợi khác ma trận trạng thái hiện tại. Ví dụ `CANCELLED` nay là trạng thái cuối |
| LongHT | `RxOrderServiceImpl` | UTC053, 054 | Bị chép trùng sang phần `resubmitReturnedOrder`; thiếu số UTC042 đến 044. Thực tế 53 case, không phải 55 |
| TrenPT | `AuthServiceImpl` | UTC006, 008 | Code chưa có chức năng khóa tài khoản (đang là TODO) |
| ThangLM | `CreditRequestServiceImpl` | UTC009, 010 | `CREDIT_REQUEST_STATE_CHANGED` không có trong `ErrorCode` |

UC-LL-09 Evaluate Worker có trong SRS nhưng backend chưa có code, nên chưa viết unit test được.

## 3. Thứ tự làm

1. Sửa case sai ở mục 2.
2. Bổ sung hàm và case cho các sheet đã có.
3. Tạo sheet mới: class nghiệp vụ chính trước, danh mục và báo cáo sau.

## 4. Hàm không cần viết test

Không có nơi nào gọi các hàm này. Nhóm quyết định xóa hay giữ. Nếu giữ thì class chứa chúng không thể đạt 100%, cần ghi lý do.

- `WarrantyRequestServiceImpl.approveWarrantyRemake` (đã `@Deprecated`)
- `CodeGeneratorServiceImpl.generateJobNo`
- `ProductionJobServiceImpl.getJobLenses`
- `WorkerStationServiceImpl.authenticateStationWorker`
- `OrderQueryServiceImpl.searchOrders`

## 5. Quy ước chung

1. **Chia theo class.** Một class = một sheet = một file test = một người phụ trách. Trong sheet có nhiều hàm.
2. **Hàm dùng ở nhiều use case chỉ test một nơi**, trong sheet của class chứa hàm. Ghi các mã UC vào cột Note.
3. **Chỉ thêm case khi hàm chạy khác đi:** nhánh khác, kết quả hoặc lỗi khác, role khác, hoặc chạm ngưỡng. Chỉ đổi giá trị thì không thêm.
4. **Gọi sang service khác thì mock.** Chỉ kiểm tra class mình xử lý kết quả trả về ra sao. Ví dụ `submit` mock `calculate`, không test lại công thức công nợ.
5. **Class phụ trợ không có đuôi `ServiceImpl`** (`RxOrderPricingCalculator`, `StageExecutionPolicy`…) không cần sheet riêng. Người giữ class gọi tới nó sẽ phủ luôn.
6. **Số case tối thiểu:** mỗi hàm một Normal, mỗi mã lỗi một Abnormal, mỗi ngưỡng một Boundary.
7. **Không sửa sheet của người khác.** Cần thêm case thì nhắn người phụ trách.
8. **Code khác SRS thì báo nhóm**, không tự sửa kết quả mong đợi cho khớp code.
9. **Class quá lớn** có thể nhờ người khác viết giúp: chia theo trọn hàm, vẫn chung một sheet, giao trước khoảng mã UTC rồi đánh lại số khi ghép.

## 6. Quy ước viết code test

1. File `<TênClass>Test.java`, đặt trong `backend/src/test/java`, cùng package với class được test. File đã có thì viết tiếp, không tạo file thứ hai.
2. Mỗi case trong Excel có một test cùng mã: `@DisplayName("UTC025 updatePersonalProfile: outdated version")`.
3. Dùng JUnit 5 và Mockito. Kiểm tra giá trị trả về, dữ liệu đã lưu và mã lỗi, không chỉ kiểm tra "không lỗi".
4. Chạy test của một class, rồi chạy tất cả kèm báo cáo độ phủ:

   ```bash
   cd backend
   ./mvnw test -Dtest=AuthServiceImplTest
   ./mvnw verify
   ```

   Báo cáo nằm ở `backend/target/site/jacoco/index.html`.

## 7. Quy ước viết file Excel

### 7.1 Tạo sheet

1. Nhân bản một sheet có sẵn (nên dùng `CoatingBatchServiceImpl`), rồi đổi tên tab và ô B2. Không tạo sheet trắng vì sẽ mất công thức và danh sách chọn.
2. Tên sheet là đúng tên class Java, không viết tắt, không thêm số hay tên người. Excel giới hạn 31 ký tự; mọi class trong mục 1 đều vừa.
3. Không gõ đè công thức ở B3, B5:D7, B9:D9.
4. Mỗi hàm có một dòng tiêu đề ở cột A, chỉ ghi tên hàm. Các case nằm ngay bên dưới.

### 7.2 Các cột

| Cột | Cách ghi |
|---|---|
| A. Test Case ID | `UTC001`, `UTC002`… liên tục trong cả sheet, không trùng, không bắt đầu lại ở hàm mới |
| B. Pre-conditions | Dữ liệu có sẵn, người đăng nhập, kết quả mock. Không có thì ghi `—` |
| C. Input parameters | Đủ mọi tham số, mỗi tham số một dòng `- tên = giá trị`, kể cả `null` |
| D. Expected Results | Đủ 3 dòng `Return`, `Exception`, `Log Message`. Không có thì ghi `N/A` |
| E. Type | `Normal`, `Abnormal` hoặc `Boundary` |
| F, I, L. Round 1 đến 3 | `Passed`, `Failed` hoặc `Pending` |
| G, J, M. Test date | Ngày chạy thật, dạng `dd/mm/yyyy` |
| H, K, N. Tester | Tên người chạy, ví dụ `TrenPT` |
| O. Defect IDs | Mã lỗi, khi có vòng `Failed` |
| P. Note | `UC: …` và `Test input: …` |

### 7.3 Nội dung

1. Viết tiếng Anh, trừ thông báo tiếng Việt lấy nguyên văn từ sản phẩm.
2. Ghi giá trị cụ thể: `amount = 1000001`, không viết "số tiền lớn hơn nợ".
3. Kết quả phải kiểm tra được: trạng thái, số tiền, dữ liệu đã lưu.
4. Lỗi ghi đúng mã trong `ErrorCode`, không tự đặt mã.
5. Dữ liệu dài thì dùng dòng base (như `Base submit` trong sheet `RxOrderServiceImpl`). Case sau ghi `Same as … base.` rồi chỉ nêu phần khác. Dòng base không đánh mã UTC.

### 7.4 Chọn Type

- **Normal:** input hợp lệ, chạy đúng luồng.
- **Abnormal:** sai dữ liệu, trạng thái, quyền hoặc không tìm thấy.
- **Boundary:** giá trị tại ngưỡng hoặc sát ngưỡng, kể cả khi kết quả là lỗi. Ví dụ hạn mức 500.000.000 và 500.000.001.

### 7.5 Ghi kết quả

1. Chỉ ghi `Passed` khi test cùng mã trong code đã chạy thật.
2. Chưa chạy thì chọn `Pending`, không để trống, vì công thức chỉ đếm chữ `Pending`.
3. Test lỗi thì giữ `Failed` ở vòng đó và ghi mã lỗi. Sửa xong thì ghi kết quả ở vòng sau.
4. Sheet mới bắt đầu từ Round 1 với ngày thật.

### 7.6 Ví dụ một case

| Cột | Nội dung |
|---|---|
| A | `UTC025` |
| B | User 10 is signed in; user.version = 3 |
| C | - request (UpdatePersonalProfileRequest): phone = "0901234567"; version = 2 |
| D | Return: N/A<br>Exception: AppException STALE_DATA<br>Log Message: N/A |
| E | Abnormal |
| F | Pending |
| P | UC: UC-AU-05. Test input: outdated version |

### 7.7 Sheet tổng hợp (chỉ DatTT sửa)

1. `Test Cases`: thêm dòng cho class mới, kèm mô tả và link tới sheet.
2. `Test Statistics`: thêm dòng cho class mới và mở rộng công thức Sub total. Hiện công thức chỉ cộng dòng 12 đến 26.
3. `Test Statistics`: lấy Passed, Failed và Untested từ cùng một vòng, là vòng mới nhất của sheet. Hiện các dòng đang lấy lẫn Round 1 và Round 3.
4. `Test coverage` trong sheet này là tỉ lệ case đã chạy, không phải độ phủ code. Độ phủ code lấy từ JaCoCo.
5. `Cover`: thêm dòng vào Record of change và tăng phiên bản.

## 8. Tự kiểm tra trước khi nộp một class

- [ ] Mọi hàm trong mục 1 đều có dòng tiêu đề và case.
- [ ] Mã UTC không trùng, không nhảy số.
- [ ] Số ở ô B3 bằng tổng ba ô B9:D9.
- [ ] Mỗi case có test cùng mã trong code và đã chạy thật.
- [ ] JaCoCo của class đạt 100% dòng và nhánh, hoặc đã ghi lý do cho phần không chạy tới được.
