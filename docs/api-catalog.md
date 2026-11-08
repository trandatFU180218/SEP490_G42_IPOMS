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
| GET | `/api/v1/catalog/production-stages` | Danh mục công đoạn cố định | | `ProductionStageResponse[]` (id, stageCode, stageName, seqNo, qcPoint) | Đã đăng nhập | | `productionApi.getStages` | FE only | `stage_code`: PREPARATION, SURFACE, HARD_COAT, AR_COAT, PRINTING_PACKING |
| GET | `/api/v1/catalog/defect-codes` | Danh mục mã lỗi (bảng `defect_code`) | | `DefectCodeResponse[]` (id, code, name, category) | Đã đăng nhập | | `defectApi.getDefectCodes` | FE only | Chỉ đọc. CRUD danh mục lỗi của Admin (`/quality/defect-codes`) sẽ dùng chung path này. BE cần seed `defect_code` |

## order

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/rx-orders` | Danh sách đơn, lọc + phân trang | `OrderFilter`: keyword, status, dealerId, page, size. **Lab Leader thêm**: `statusCodes` (mã `OrderStatusCode`, phân tách bằng dấu phẩy), `onHold` (boolean) | `PageResponse<OrderResponse>`; Lab đọc dạng `LabOrderSummaryResponse` (id, orderCode, status, dealerName, branchName, customerName, priority, dueDate, itemCount, onHold, expectedBlankDate, waitingBlankNote, cannotProduce{reasonCategory, reason, reportedBy, reportedAt}, changeRequestState, cancellation{previousStatus, reasonCategory, reason, cancelledBy, cancelledAt}) | LAB_LEAD dùng cho Lab Review Queue / Released / Cancelled log; WORKER dùng cho Ready to Delivery (`statusCodes=IN_PROCESS`, keyword tìm cả số JOB) và đọc dạng `PackingOrderResponse` (id, orderCode, status, priority, dueDate, jobCount, finishedJobCount, canMarkReady) | | `orderApi.getOrders`, `productionApi.getLabOrders`, `productionApi.getPackingOrders` | FE only | Mở rộng endpoint có sẵn, không tạo `/lab-queue` hay `/packing`. Với WORKER server **không** trả đại lý, khách hàng, giá. `canMarkReady` do server tính (đơn IN_PROCESS, mọi JOB còn hiệu lực đã FINISHED). Response cho LAB_LEAD **không** có giá, chiết khấu, công nợ, mã số thuế. `CANCELLED` chưa có trong `OrderStatusCode`/seed: BE cần thêm dòng seed + hằng số |
| GET | `/api/v1/rx-orders/{id}` | Chi tiết đơn | | `OrderResponse` | | | `orderApi.getOrder` | FE only | |
| GET | `/api/v1/rx-orders/{id}/production-setup` | Dữ liệu Order Setup (UC-LL-01): item kèm mắt R/L, tròng, lớp phủ, thông số gọng, base trên đơn; nháp đã lưu; change request | | `ProductionSetupResponse` (items[], draft{items[], savedAt, savedBy}, changeRequest{state PENDING/ACCEPTED, changedFields[{itemId, field}]}, expectedBlankDate, waitingBlankNote, cannotProduce) | LAB_LEAD | | `productionApi.getSetup` | FE only | Không trả giá |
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
Chuyển công đoạn do server tính: xong SURFACE → WAITING_QC (QC1); công đoạn kế tiếp là PRINTING_PACKING → WAITING_QC (QC2); xong công đoạn cuối → FINISHED; còn lại → công đoạn kế tiếp, NOT_STARTED.

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/jobs` | Danh sách JOB; trạm quét theo số JOB | `JobFilter`: code (khớp đúng số JOB, không phân biệt hoa thường; JOB đang mở trước), ids (phân tách dấu phẩy), statusCodes, page, size | `PageResponse<JobResponse>` (id, jobNumber, orderId, orderCode, orderStatus, itemId, lensName, eyes[], lensCount, stage{id, stageCode, stageName, seqNo}, status, qcGate, owner{employeeId, name}, startedAt, finishedAt, arCoated, hasPendingChangeRequest, hasOpenDefect) | WORKER, QC, LAB_LEAD | | `jobApi.getJobs` | FE only | Không có giá, đại lý, khách hàng. Không tạo `/jobs/scan`: quét = lọc `code` |
| POST | `/api/v1/jobs/{id}/start` | Bắt đầu công đoạn hiện tại (UC-WK-02) | | `JobResponse` | WORKER | | `jobApi.start` | FE only | Chỉ NOT_STARTED (409 `JOB_STATE_CHANGED`); 409 `CHANGE_REQUEST_PENDING`; 409 `AR_COATED_ONCE`; đơn bị hủy → 409 `ORDER_STATE_CHANGED`. Gán owner = người gọi; lần start đầu đơn WAITING_FOR_PROCESS → IN_PROCESS |
| POST | `/api/v1/jobs/{id}/complete` | Hoàn thành công đoạn | `CompleteJobRequest`: okQty, ngQty (số nguyên ≥ 0, tổng = số tròng của JOB), note (≤ 255) | `JobResponse` | WORKER | | `jobApi.complete` | FE only | 403 `JOB_OWNER_ONLY` khi không phải người đã start; 400 `JOB_QTY_MISMATCH`. Ghi log (stage, người làm, giờ, OK/NG) vào `employee_has_process` |
| POST | `/api/v1/jobs/batch-start` | Bắt đầu theo lô (Hard Coat, AR Coat) | `BatchStartRequest`: jobIds[] | `JobResponse[]` | WORKER | | `jobApi.batchStart` | FE only | Tất cả hoặc không: mọi JOB cùng một công đoạn chạy lô, nếu không 400 `BATCH_NOT_ALLOWED`; một JOB lỗi thì không JOB nào đổi. Danh sách công đoạn chạy lô chưa chốt (`workerPolicy.ts`) |
| POST | `/api/v1/jobs/batch-complete` | Hoàn thành theo lô | `BatchCompleteRequest`: items[{jobId, okQty, ngQty}], note | `JobResponse[]` | WORKER | | `jobApi.batchComplete` | FE only | Như batch-start; cùng một thời điểm kết thúc |

## quality

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| POST | `/api/v1/jobs/{id}/defect-reports` | Báo tròng lỗi (UC-WK-03); JOB → STOPPED chờ QC xác nhận | `DefectReportRequest`: eye (R/L/BOTH, tuỳ chọn), defectCodeId, originStageId (tuỳ chọn), responsibleEmployeeId, description (bắt buộc, ≤ 255) | `DefectReportResponse` (id, jobId, status WAITING_QC_CONFIRMATION, reportedBy, reportedAt) | WORKER, QC | | `defectApi.reportDefect` | FE only | Chỉ khi JOB NOT_STARTED / IN_PROGRESS / WAITING_QC; mỗi JOB một báo cáo đang mở (409 `DEFECT_ALREADY_OPEN`). Nhóm lỗi, khuyến nghị, số đo là trường của QC. Lưu vào `quality_control` / `order_item_report` |

## delivery

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## finance

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## report

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## system

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/health` | Health check | | `Map` (status, service, profile, version) | public | `HealthController#checkHealth` | | Done | Không bọc `ApiResponse`. |
| GET | `/api/v1/system-parameters/{key}` | Đọc một tham số hệ thống | | `SystemParameterResponse` (key, value) | Đã đăng nhập | | `productionApi.getSystemParameter` | FE only | Lab dùng `DIA_MAX`; FE dùng mặc định 70 khi lỗi/không có. Trạm sản xuất dùng `IDLE` (phút tự đăng xuất, mặc định 5). Khi làm feature settings, chuyển hàm FE xuống `services/` dùng chung |
