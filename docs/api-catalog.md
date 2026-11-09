# API Catalog

Danh sách mọi endpoint của Backend. **Tra ở đây trước khi tạo API mới** và cập nhật trong cùng PR khi thêm/sửa endpoint
(quy tắc: [project-structure.md, mục 4](project-structure.md#4-quy-tắc-tái-sử-dụng-api-bắt-buộc)).

- Prefix chung: `/api/v1` (`AppConstants.API_V1`), trừ health check.
- Response thành công: `ApiResponse<T>`; danh sách: `ApiResponse<PageResponse<T>>`; lỗi: `ErrorResponse`.
- Cột **Trạng thái**: `Done` (BE đã có) · `FE only` (FE đã gọi, BE chưa làm) · `Planned` (đã thống nhất, chưa ai làm).

Cách ghi một dòng (ví dụ, không phải endpoint thật):

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE (Controller#method) | FE (api fn) | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/rx-orders` | Danh sách đơn, lọc + phân trang | `RxOrderFilter`: keyword, status, dealerId, page, size | `PageResponse<RxOrderResponse>` | SALES, MANAGER, DEALER (scope) | `RxOrderController#getOrders` | `orderApi.getOrders` | Done | |

---

## auth

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| POST | `/api/v1/auth/login` | Đăng nhập bằng tên đăng nhập hoặc email + mật khẩu | `LoginRequest`: login (có `@` thì tra theo email), password | `AuthResponse` (accessToken, expiresIn, userId, roles, dealerId, branchId, employeeId) | Public | `AuthController#login` | | Done | 401 `INVALID_CREDENTIALS` khi sai; 403 `ACCOUNT_DISABLED` khi status khác ACTIVE / đã xoá. Chưa khoá TK khi sai nhiều lần (TODO) |
| POST | `/api/v1/auth/pin-login` | Đăng nhập trạm sản xuất / QC bằng mã nhân viên + PIN | `PinLoginRequest`: employeeCode, pin (4–6 chữ số) | `AuthResponse` | Public | `AuthController#loginWithPin` | | Done | Nhân viên phải có User liên kết (`user.employee_id`); token cấp cho User đó. 403 khi nhân viên không ACTIVE |

## account

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/employees` | Danh sách nhân viên rút gọn cho ô chọn | `department=PRODUCTION` (chỉ nhân viên sản xuất đang ACTIVE) | `ProductionEmployeeResponse[]` (id, code, name) | WORKER, QC | | `defectApi.getProductionEmployees` | FE only | Chọn "người chịu trách nhiệm" khi báo lỗi tròng. Khi làm màn Nhân viên (Admin, UC-SA-06) dùng chung endpoint này + phân trang; chuyển hàm FE sang domain account |

## dealer

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## catalog

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/blanks` | Phôi gợi ý cho một tròng theo bảng quy đổi tròng–phôi | `lensId`, `coded=true` (chỉ phôi có `blank_code`) | `BlankSuggestionResponse[]` (id, blankCode, name, base, dia, refractiveIndex, material, brand) | LAB_LEAD | | `productionApi.getBlankSuggestions` | FE only | Phôi chưa có mã không bao giờ xuất hiện. Khi có CRUD phôi cho Admin, dùng chung endpoint này + query param |
| GET | `/api/v1/catalog/production-stages` | Danh mục công đoạn cố định | | `ProductionStageResponse[]` (id, stageCode, stageName, seqNo, qcPoint, standardMinutes) | Đã đăng nhập | | `productionApi.getStages` | FE only | `stage_code`: PREPARATION, SURFACE, HARD_COAT, AR_COAT, PRINTING_PACKING |
| GET | `/api/v1/catalog/defect-codes` | Danh mục mã lỗi (bảng `defect_code`) | | `DefectCodeResponse[]` (id, code, name, category) | Đã đăng nhập | | `defectApi.getDefectCodes` | FE only | Chỉ đọc. CRUD danh mục lỗi của Admin (`/quality/defect-codes`) sẽ dùng chung path này. BE cần seed `defect_code` |
| GET | `/api/v1/catalog/reason-categories` | Danh mục lý do (GBR-LL-20) | group: CANNOT_PRODUCE / CANCEL | `ReasonCategoryResponse[]` (code, name) | Đã đăng nhập | | `productionApi.getReasonCategories` | FE only | **Mới.** Master data, thay danh sách cài cứng trong `labLeaderPolicy.ts`. BE cần bảng + seed |

## order

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/rx-orders` | Danh sách đơn, lọc + phân trang | `OrderFilter`: keyword, status, dealerId, page, size. **Lab Leader thêm**: `statusCodes` (mã `OrderStatusCode`, phân tách bằng dấu phẩy), `onHold` (boolean) | `PageResponse<OrderResponse>`; Lab đọc dạng `LabOrderSummaryResponse` (id, orderCode, status, customerName, priority, dueDate, itemCount, onHold, expectedBlankDate, waitingBlankNote, cannotProduce{reasonCategory, reason, reportedBy, reportedAt}, changeRequestState, cancellation{previousStatus, reasonCategory, reason, cancelledBy, cancelledAt}) | LAB_LEAD dùng cho Lab Review Queue / Released / Cancelled log; WORKER dùng cho Ready to Delivery (`statusCodes=IN_PROCESS`, keyword tìm cả số JOB) và đọc dạng `PackingOrderResponse` (id, orderCode, status, priority, dueDate, jobCount, finishedJobCount, canMarkReady) | | `orderApi.getOrders`, `productionApi.getLabOrders`, `productionApi.getPackingOrders` | FE only | Mở rộng endpoint có sẵn, không tạo `/lab-queue` hay `/packing`. Với WORKER server **không** trả đại lý, khách hàng, giá. `canMarkReady` do server tính (đơn IN_PROCESS, mọi JOB còn hiệu lực đã FINISHED). Response cho LAB_LEAD, QC, WORKER **không** có giá, chiết khấu, công nợ, mã số thuế, tên đại lý/chi nhánh (file 00 §2); role nhà máy gọi không kèm `statusCodes` vẫn nhận dạng Lab/Packing, không nhận `OrderResponse`. Lab Leader dùng cho cả UC-LL-10 (Danh sách đơn). `CANCELLED` chưa có trong `OrderStatusCode`/seed: BE cần thêm dòng seed + hằng số |
| GET | `/api/v1/rx-orders/{id}` | Chi tiết đơn | | `OrderResponse` | Không mở cho LAB_LEAD, QC, WORKER (có giá, tên đại lý) | | `orderApi.getOrder` | FE only | |
| GET | `/api/v1/rx-orders/{id}/production-setup` | Dữ liệu Order Setup (UC-LL-01): item kèm mắt R/L, tròng, lớp phủ, thông số gọng, base trên đơn, `technicalLimit` (M_comp theo loại tròng × chiết suất, GBR-CM-02; null = không kiểm tra); nháp đã lưu; change request | | `ProductionSetupResponse` (items[], draft{items[], savedAt, savedBy}, changeRequest{state PENDING/ACCEPTED, changedFields[{itemId, field}]}, expectedBlankDate, waitingBlankNote, cannotProduce) | LAB_LEAD | | `productionApi.getSetup` | FE only | Không trả giá Item có thêm `skipArCoat` (cờ lớp phủ không có AR, lấy từ master data lớp phủ, thay cho so tên "Coat One"). Lab Leader đọc được ở mọi trạng thái (màn chi tiết đơn UC-LL-02). |
| PUT | `/api/v1/rx-orders/{id}/production-setup` | Lưu nháp setup, **không đổi trạng thái** | `SaveProductionSetupRequest`: items[{itemId, jobNumber, blankId, base, baseChangeReason, dia, diaSpecial, diaReason, stageIds[]}] | `ProductionSetupResponse` | LAB_LEAD | | `productionApi.saveSetup` | FE only | Chỉ khi RECEIVED/WAITING_BLANK, không gắn Cannot produce. 409 `SETUP_LOCKED` khi có change request PENDING. Lưu sau khi change request ACCEPTED coi như đã duyệt lại |
| POST | `/api/v1/rx-orders/{id}/release` | Phát lệnh: tạo JOB cho mỗi item, đơn → `WAITING_FOR_PROCESS` (Ready for Production) | `SaveProductionSetupRequest` | `LabOrderSummaryResponse` | LAB_LEAD | | `productionApi.release` | FE only | Server kiểm tra: mọi item có JOB + phôi + tuyến; JOB không trùng trong đơn và với JOB đang mở (409 `JOB_NUMBER_IN_USE`, `errors[].field = items[i].jobNumber`); phôi nằm trong gợi ý của tròng (có mã); đổi base có lý do; Dia Special trong [40, DIA_MAX] có lý do |
| POST | `/api/v1/rx-orders/{id}/waiting-blank` | Ghi nhận chờ phôi; nếu đơn đã WAITING_BLANK thì chỉ cập nhật ngày dự kiến | `WaitingBlankRequest`: expectedDate (bắt buộc, ≥ hôm nay), note (≤ 255) | `LabOrderSummaryResponse` | LAB_LEAD | | `productionApi.recordWaitingBlank` | FE only | Không ghi việc đại lý đồng ý chờ |
| POST | `/api/v1/rx-orders/{id}/cannot-produce` | Báo không sản xuất được; **không đổi trạng thái**, đơn mang nhãn cho CS xử lý | `LabReasonRequest`: reasonCategory (tuỳ chọn), reason (bắt buộc, ≤ 255) | `LabOrderSummaryResponse` | LAB_LEAD | | `productionApi.reportCannotProduce` | FE only | Lab không Reject; CS mới Reject |
| POST | `/api/v1/rx-orders/{id}/cancel` | Hủy đơn, lưu trạng thái trước khi hủy | `LabReasonRequest` | `LabOrderSummaryResponse` | LAB_LEAD | | `productionApi.cancel` | FE only | Chưa chốt (B2): chỉ RECEIVED, WAITING_BLANK, WAITING_FOR_PROCESS, IN_PROCESS |
| POST | `/api/v1/rx-orders/{id}/restore` | Khôi phục đơn đã hủy về trạng thái trước khi hủy (IN_PROCESS → WAITING_FOR_PROCESS) | | `LabOrderSummaryResponse` | LAB_LEAD | | `productionApi.restore` | FE only | Chưa chốt (B2) |
| POST | `/api/v1/rx-orders/{id}/ready-to-delivery` | Ghi nhận đơn sẵn sàng giao (UC-WK-05), đơn → `READY_TO_DELIVERY` | | `PackingOrderResponse` | WORKER | | `productionApi.markReadyToDelivery` | FE only | 409 `ORDER_NOT_READY` khi đơn không IN_PROCESS hoặc còn JOB chưa FINISHED (bỏ qua JOB REPLACED/REJECTED) |

## production

JOB = một cặp tròng trên tuyến sản xuất (bảng `process` + `order_item_has_process` + `employee_has_process`). Trạng thái JOB
(`JobStatus`): NOT_STARTED, IN_PROGRESS, WAITING_QC, STOPPED, FAIL, FINISHED, REPLACED, REJECTED; **BE cần seed `process_status` + hằng số**.
Chuyển công đoạn do server tính: xong SURFACE → WAITING_QC (QC1); vào PRINTING_PACKING thì `step` = PRINTING, xong in tròng → WAITING_QC (QC2); QC2 Pass → `step` = PACKING, NOT_STARTED; xong đóng gói → FINISHED; còn lại → công đoạn kế tiếp, NOT_STARTED (file 00 §3). Cách quét quanh QC2 chưa chốt (`workerPolicy.ts` QC2_SCAN_MODE = TWO_SCANS). `JobResponse` có thêm `step` (PRINTING / PACKING / null).

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/jobs` | Danh sách JOB; trạm quét theo số JOB | `JobFilter`: code (khớp đúng số JOB, không phân biệt hoa thường; JOB đang mở trước), ids (phân tách dấu phẩy), statusCodes, page, size | `PageResponse<JobResponse>` (id, jobNumber, orderId, orderCode, orderStatus, itemId, lensName, eyes[], lensCount, stage{id, stageCode, stageName, seqNo}, status, qcGate, owner{employeeId, name}, startedAt, finishedAt, arCoated, hasPendingChangeRequest, hasOpenDefect) | WORKER, QC, LAB_LEAD | | `jobApi.getJobs` | FE only | Không có giá, đại lý, khách hàng. Không tạo `/jobs/scan`: quét = lọc `code` Thêm query `orderId` (chi tiết đơn) và `keyword` (khớp một phần số JOB / mã đơn, màn chi tiết item). |
| GET | `/api/v1/jobs/{id}` | Chi tiết JOB (UC-LL-07, UC-QC-03) | | `JobDetailResponse` = `JobResponse` + coatingName, skipArCoat, refractiveIndex, prescription[{eye, sph, cyl, axis, add, quantity}], blankCode, routeStageIds, replacesJob{id, jobNumber}, replacedBy{id, jobNumber}, reworkCount | WORKER, QC, LAB_LEAD | | `jobApi.getJob` | FE only | **Mới.** Không giá, đại lý, khách hàng |
| POST | `/api/v1/jobs/{id}/start` | Bắt đầu công đoạn hiện tại (UC-WK-02) | | `JobResponse` | WORKER | | `jobApi.start` | FE only | Chỉ NOT_STARTED (409 `JOB_STATE_CHANGED`); 409 `CHANGE_REQUEST_PENDING`; 409 `AR_COATED_ONCE`; đơn bị hủy → 409 `ORDER_STATE_CHANGED`. Gán owner = người gọi; lần start đầu đơn WAITING_FOR_PROCESS → IN_PROCESS |
| POST | `/api/v1/jobs/{id}/complete` | Hoàn thành công đoạn | `CompleteJobRequest`: okQty, ngQty (số nguyên ≥ 0, tổng = số tròng của JOB), machine (tuỳ chọn, ≤ 50, lưu `process.machine`), note (≤ 255) | `JobResponse` | WORKER | | `jobApi.complete` | FE only | 403 `JOB_OWNER_ONLY` khi không phải người đã start; 400 `JOB_QTY_MISMATCH`. Ghi log (stage, người làm, giờ, OK/NG) vào `employee_has_process` |
| POST | `/api/v1/jobs/{id}/qc-pass` | QC Pass (UC-QC-01) | | `JobResponse` | QC | | `jobApi.qcPass` | FE only | **Mới, endpoint hành động.** Chỉ khi WAITING_QC (409 `JOB_STATE_CHANGED`). QC1 → công đoạn kế tiếp; QC2 → bước PACKING của công đoạn 5. Ghi người/giờ QC vào audit log. Fail dùng `POST /jobs/{id}/defect-reports` |
| POST | `/api/v1/jobs/batch-start` | Bắt đầu theo lô (Hard Coat, AR Coat) | `BatchStartRequest`: jobIds[] | `JobResponse[]` | WORKER | | `jobApi.batchStart` | FE only | Tất cả hoặc không: mọi JOB cùng một công đoạn chạy lô, nếu không 400 `BATCH_NOT_ALLOWED`; một JOB lỗi thì không JOB nào đổi. Danh sách công đoạn chạy lô chưa chốt (`workerPolicy.ts`) |
| POST | `/api/v1/jobs/batch-complete` | Hoàn thành theo lô | `BatchCompleteRequest`: items[{jobId, okQty, ngQty}], machine (tuỳ chọn), note | `JobResponse[]` | WORKER | | `jobApi.batchComplete` | FE only | Như batch-start; cùng một thời điểm kết thúc |
| GET | `/api/v1/process-logs` | Log các lần hoàn thành công đoạn; cờ làm nhanh (file 00 §3, DN A11) | `ProcessLogFilter`: fastOnly, employeeId, from, to (yyyy-MM-dd), page, size | `PageResponse<ProcessLogResponse>` (id, jobId, jobNumber, orderCode, stage{id, stageCode, stageName, seqNo}, worker{employeeId, name}, startedAt, finishedAt, durationMinutes, standardMinutes, machine, okQty, ngQty, fastFlag) | LAB_LEAD | | `productionApi.getProcessLogs` | FE only | **Mới.** `fastFlag` do server tính khi Complete: thời gian thực < ½ `production_stage.standard_minutes`, lưu `process.flag_cheating`. Sắp xếp finishedAt giảm dần. Sẽ dùng lại cho UC-LL-11 (thống kê thợ) Thêm query `jobId` (lịch sử công đoạn của một JOB); QC cũng đọc được (gợi ý người chịu trách nhiệm, GBR-QC-07). |

## quality

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| POST | `/api/v1/jobs/{id}/defect-reports` | Báo tròng lỗi (UC-WK-03); JOB → STOPPED chờ QC xác nhận | multipart/form-data: part `request` = `DefectReportRequest` (JSON): eye (R/L/BOTH, **bắt buộc**), defectCodeId, originStageId (tuỳ chọn), responsibleEmployeeId, description (bắt buộc, ≤ 255); part `photos` (0..n ảnh JPG/PNG/WEBP, tuỳ chọn; số ảnh/dung lượng chưa chốt, FE đề xuất ≤ 5 ảnh × 5 MB) | `DefectReportResponse` (id, jobId, status WAITING_QC_CONFIRMATION, reportedBy, reportedAt) | WORKER, QC | | `defectApi.reportDefect` | FE only | Chỉ khi JOB NOT_STARTED / IN_PROGRESS / WAITING_QC; mỗi JOB một báo cáo đang mở (409 `DEFECT_ALREADY_OPEN`). Nhóm lỗi, khuyến nghị, số đo là trường của QC. Lưu vào `quality_control` / `order_item_report` **QC** gọi khi JOB WAITING_QC (UC-QC-02): bắt buộc thêm `qcRecommendation` (NEW_BLANK / SAME_LENS) và `originStageId`; `measurements` (tuỳ chọn, ≤ 255). Báo cáo của QC được xác nhận ngay → `AWAITING_LAB_DECISION`, FAIL_1 (QC1) / FAIL_2 (QC2), JOB → FAIL. QC gọi khi JOB không ở điểm QC → 409 `JOB_STATE_CHANGED`. |
| GET | `/api/v1/defect-reports` | Báo cáo lỗi cho Lab Leader: chờ quyết định, chờ QC, nhật ký (UC-LL-04/06/08) | `DefectReportFilter`: statusCodes (WAITING_QC_CONFIRMATION, AWAITING_LAB_DECISION, DECIDED; phân tách dấu phẩy), decision (NEW_BLANK/SAME_LENS/REJECT_ITEM), keyword (số JOB, mã đơn, mã lỗi), page, size, sort | `PageResponse<DefectReportDetailResponse>` (id, status, source SELF_CHECK/QC1/QC2, failLevel, qcRecommendation, orderId, orderCode, priority, itemId, lensId, lensName, coatingName, prescription[{eye, sph, cyl, axis, add}], jobId, jobNumber, jobStage, routeStageIds, blankCode, arCoated, reworkCount, eye, defectCode, originStage, responsible, description, photoCount, reportedBy, reportedAt, confirmedBy, confirmedAt, decision{decision, reworkStage, newJobNumber, newBlankCode, reason, decidedBy, decidedAt}) | LAB_LEAD, QC | | `defectApi.getDefectReports` | FE only | **Mới.** Không có giá, đại lý, khách hàng. Trạng thái báo cáo cần seed + hằng số như các bảng trạng thái khác Thêm query `jobId`; trạng thái thêm `DISMISSED`; response thêm `measurements`, `skipArCoat`, `dismissal{reason, dismissedBy, dismissedAt}`. |
| POST | `/api/v1/defect-reports/{id}/disposition` | Lab Leader quyết định xử lý tròng lỗi (UC-LL-05/08) | `DispositionRequest`: decision (NEW_BLANK / SAME_LENS / REJECT_ITEM), reworkStageId, blankId, jobNumber, stageIds[], reason | `DefectReportDetailResponse` | LAB_LEAD | | `defectApi.decide` | FE only | **Mới, endpoint hành động**, server tự gán trạng thái. Chỉ khi báo cáo AWAITING_LAB_DECISION và JOB FAIL (409 `DEFECT_STATE_CHANGED`); đơn bị hủy → 409 `ORDER_STATE_CHANGED`. **NEW_BLANK** (Remake): phôi trong gợi ý của tròng, JOB cũ → REPLACED, tạo JOB mới từ công đoạn đầu tuyến, số JOB mặc định giữ số cũ, lưu `replacesJobId` (GBR-LL-18); trùng JOB đang mở → 409 `JOB_NUMBER_IN_USE`. **SAME_LENS** (Rework): chỉ SURFACE / HARD_COAT trên tuyến của JOB, JOB về NOT_STARTED ở công đoạn đó; tròng đã mạ AR → 409 `AR_COATED_ONCE` (GBR-CM-26). Giới hạn số lần Rework chưa chốt. **REJECT_ITEM**: reason ≥ 20 ký tự (GBR-LL-21), JOB → REJECTED. Nhãn Remake/Rework ánh xạ ở `domains/quality/constants/disposition.ts` |
| POST | `/api/v1/defect-reports/{id}/confirm` | QC xác nhận báo lỗi của thợ (UC-WK-03 → UC-QC-02) | `ConfirmDefectRequest`: eye, defectCodeId, originStageId, responsibleEmployeeId, description, qcRecommendation, measurements | `DefectReportDetailResponse` | QC | | `defectApi.confirm` | FE only | **Mới, endpoint hành động.** Chỉ khi WAITING_QC_CONFIRMATION và JOB STOPPED (409 `DEFECT_STATE_CHANGED`). → AWAITING_LAB_DECISION, JOB → FAIL. FAIL_1 nếu công đoạn hiện tại ≤ Surface, còn lại FAIL_2 (`qcPolicy.ts`, chưa chốt) |
| POST | `/api/v1/defect-reports/{id}/dismiss` | QC kết luận không phải lỗi | `DismissDefectRequest`: reason (bắt buộc, ≤ 255) | `DefectReportDetailResponse` | QC | | `defectApi.dismiss` | FE only | **Mới.** Chưa có trong spec, bật/tắt bằng `QC_CAN_DISMISS_SELF_CHECK`. Báo cáo → DISMISSED, JOB về trạng thái trước khi dừng |

## warranty

Luồng mới (UC-LL-12): CS Accept → QC kiểm tra (lỗi do ai, kết quả đề xuất) → `AWAITING_LAB_DECISION` → **Lab Leader quyết cuối** → Release for Production.
Response cho Lab Leader không có số tiền, chiết khấu, tên đại lý/chi nhánh (file 00 §2): chỉ trạng thái giá (`pricing.type`, `preferentialApproval`) và `dealerResponse`.

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/warranty-requests` | Danh sách yêu cầu bảo hành cho Lab Leader | `WarrantyRequestFilter`: processingStatus (phân tách dấu phẩy), released (boolean), keyword (ticket / mã đơn / số JOB), page, size (FE dùng 20) | `PageResponse<WarrantyRequestRow>` (id, ticketCode, requestCode, processingStatus, orderId, orderCode, itemId, itemLabel, defectEyes[], eyesToRework[], defectGroup, qcRecommendedResult, faultAttribution, oldLensStatus, repeatClaim, qcVerifiedAt, originalJobNumber, jobRecordedAt, pricing{type, preferentialApproval}, dealerResponse, decision{result, reason, note, decidedBy, decidedAt}, release{productionMode, orderCode, jobNumber, releasedBy, releasedAt}) | LAB_LEAD | | `warrantyApi.getRequests` | FE only (mock) | Mô hình Ticket + Request (file 00 §5) |
| GET | `/api/v1/warranty-requests/{id}` | Chi tiết cho dialog Decide / Release | | `WarrantyRequestDetail` = row + lensId, coatingName, skipArCoat, prescription[], description, media[{id, type IMAGE/VIDEO, url}], qc{faultAttribution, recommendedResult, measurements, note, verifiedBy, verifiedAt}, previousRequests[{requestCode, processingStatus, eyes, decidedAt}] (cùng item + cùng mắt) | LAB_LEAD | | `warrantyApi.getRequest` | FE only (mock) | |
| POST | `/api/v1/warranty-requests/{id}/lab-decision` | Lab Leader quyết Free of charge / Chargeable / Rejected | `LabDecisionRequest`: result (FREE / CHARGEABLE / REJECTED), eyes[] (R/L, ⊆ defectEyes, ≥ 1 khi FREE/CHARGEABLE, rỗng khi REJECTED), reason (bắt buộc khi REJECTED, ≥ 20, ≤ 255), note (≤ 255) | `WarrantyRequestDetail` | LAB_LEAD | | `warrantyApi.decide` | FE only (mock) | **Endpoint hành động**: server đặt APPROVED_FREE / CHARGEABLE / REJECTED. 409 `WARRANTY_STATE_CHANGED` khi không còn AWAITING_LAB_DECISION. 400 `OLD_LENS_REQUIRED` khi Free cho claim lặp mà tròng cũ chưa RECEIVED_AT_LAB. Chargeable: CS báo giá theo mắt, giá ưu đãi Director duyệt, đại lý đồng ý mới release. Rework có thể 1 mắt (GBR-CS-05). Thay endpoint cũ `/decision` |
| POST | `/api/v1/warranty-requests/{id}/release` | Release for Production | `ReleaseWarrantyRequest`: productionMode (REUSE_ORIGINAL / NEW_BH_ORDER), lenswareJob (bắt buộc), blankId (tuỳ chọn) | `WarrantyRequestDetail` | LAB_LEAD | | `warrantyApi.release` | FE only (mock) | Chỉ khi chưa release và (APPROVED_FREE hoặc CHARGEABLE + dealerResponse AGREED + giá STANDARD hoặc ưu đãi APPROVED), nếu không 409 `WARRANTY_NOT_RELEASABLE`. REUSE_ORIGINAL: JOB mới trên đơn gốc, đơn → WARRANTY_IN_PROGRESS; NEW_BH_ORDER: đơn `<mã gốc>-BH` giá 0 + JOB mới. FE gợi ý REUSE khi ≤ 30 ngày từ ngày ghi JOB (`REWORK_REUSE_ORIGINAL_DAYS`), Lab Leader đổi được. Body không có tuyến: server dùng tuyến gợi ý theo lớp phủ. JOB trùng JOB đang mở → 409 `JOB_NUMBER_IN_USE` |

## delivery

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## finance

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## report

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/reports/worker-statistics` | Thống kê thợ (UC-LL-11) | `WorkerStatisticsFilter`: from, to (yyyy-MM-dd, tối đa 12 tháng) | `WorkerStatisticsResponse` (from, to, totalOutput, totalNg, totalAttributedDefects, avgMinutesPerLens, stages[{stage, output, ngQty}], workers[{employeeId, employeeCode, name, output, okQty, ngQty, attributedDefects, defectRate, avgMinutesPerLens, fastFlagCount}]) | LAB_LEAD, DIRECTOR | | `reportApi.getWorkerStatistics` | FE only | **Mới.** Server tổng hợp từ `process` và báo cáo lỗi đã xác nhận. Không doanh thu, giá. Không có cột mục tiêu (UC-LL-09 backlog). Cột "lỗi quy cho thợ" chỉ Lab Leader / Giám đốc |

## system

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/health` | Health check | | `Map` (status, service, profile, version) | public | `HealthController#checkHealth` | | Done | Không bọc `ApiResponse`. |
| GET | `/api/v1/system-parameters/{key}` | Đọc một tham số hệ thống | | `SystemParameterResponse` (key, value) | Đã đăng nhập | | `productionApi.getSystemParameter` | FE only | Lab dùng `DIA_MAX`; FE dùng mặc định 70 khi lỗi/không có. Trạm sản xuất dùng `IDLE` (phút tự đăng xuất, mặc định 5). Khi làm feature settings, chuyển hàm FE xuống `services/` dùng chung |
