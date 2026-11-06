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
| POST | `/api/v1/auth/login` | Đăng nhập bằng tên đăng nhập hoặc email + mật khẩu | `LoginRequest`: login (có `@` thì tra theo email), password | `AuthResponse` (accessToken, expiresIn, userId, roles, dealerId, branchId, employeeId) | Public | `AuthController#login` | | Done | 401 `INVALID_CREDENTIALS` khi sai hoặc tài khoản không ACTIVE / đã xoá, không tiết lộ lý do (MSG09). Chưa khoá TK khi sai nhiều lần (TODO) |
| POST | `/api/v1/auth/pin-login` | Đăng nhập trạm sản xuất / QC bằng mã nhân viên + PIN | `PinLoginRequest`: employeeCode, pin (4–6 chữ số) | `AuthResponse` | Public | `AuthController#loginWithPin` | | Done | Nhân viên phải có User liên kết (`user.employee_id`); token cấp cho User đó. 401 `INVALID_CREDENTIALS` khi sai hoặc nhân viên không ACTIVE |

## account

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## dealer

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## catalog

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## order

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/rx-orders` | Danh sách đơn, lọc + phân trang | `OrderFilter`: keyword, status, dealerId, page, size | `PageResponse<OrderResponse>` | | | `orderApi.getOrders` | FE only | |
| GET | `/api/v1/rx-orders/{id}` | Chi tiết đơn | | `OrderResponse` | | | `orderApi.getOrder` | FE only | |
| POST | `/api/v1/rx-orders` | Lưu đơn RX mới dạng nháp (UC-DE-01) | `SaveRxOrderRequest`: dealerId, branchId, customerName, storeStaffName, priorityId, expectedDate, note, items (lensId, eyes), additionalServiceIds, discountPercent hoặc netAmount | `RxOrderResponse` (kèm warningCodes) | Tài khoản đại lý/chi nhánh, SALES (scope) | `RxOrderController#createDraft` | | Done | Chưa có mã đơn. Quyền kiểm tra trong service. dealerId, chiết khấu chỉ áp dụng cho Sales |
| PUT | `/api/v1/rx-orders/{id}` | Sửa nháp | `SaveRxOrderRequest` | `RxOrderResponse` | Người tạo nháp | `RxOrderController#updateDraft` | | Done | Thay toàn bộ nội dung nháp (GBR-18) |
| POST | `/api/v1/rx-orders/{id}/submit` | Nộp đơn: kiểm tra toàn bộ, chốt giá, xét công nợ, sinh mã, server tự gán trạng thái | `SubmitRxOrderRequest`: discountApprovalReason, creditApprovalConfirmed | `RxOrderResponse` | Người tạo nháp | `RxOrderController#submit` | | Done | Thành PENDING, hoặc WAITING kèm request DISCOUNT_APPROVAL (discount > 65%) / CREDIT_APPROVAL. Trừ công nợ khi nộp. 422: `INVALID_RX_DATA`, `DEALER_TAX_CODE_REQUIRED`, `DISCOUNT_APPROVAL_REASON_REQUIRED`, `CREDIT_APPROVAL_CONFIRMATION_REQUIRED` |

## production

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

## quality

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |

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
