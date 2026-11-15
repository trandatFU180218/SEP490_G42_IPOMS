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
| GET | `/api/v1/dealers` | Tìm đại lý cho form đơn, lọc + phân trang | `DealerFilter`: keyword (mã, tên, MST, SĐT; khớp một phần), status; page, size, sort (mặc định `name`) | `PageResponse<DealerResponse>` (id, dealerCode, name, taxCode, defaultDiscountPct) | Đăng nhập (scope) | `DealerController#getDealers` | | Done | SALES: chỉ đại lý đang được giao (`sales_assignment.end_at is null`). Nhân viên nhà máy: tất cả. Dealer/Branch: 403 `FORBIDDEN`, dùng `/dealers/me` |
| GET | `/api/v1/dealers/me` | Đại lý của tài khoản đang đăng nhập | | `DealerResponse` | DEALER, BRANCH | `DealerController#getMyDealer` | | Done | `dealerId` lấy từ principal (tra theo userId mỗi request). Tài khoản không gắn đại lý: 403 `FORBIDDEN` |
| GET | `/api/v1/dealers/{id}/branches` | Chi nhánh `ACTIVE` của đại lý, sắp theo mã (dropdown form đơn) | | `List<BranchResponse>` (id, name) | Đăng nhập (scope) | `DealerController#getBranches` | | Done | Đại lý ngoài scope: 404 `RESOURCE_NOT_FOUND`. Tài khoản Branch chỉ nhận chi nhánh của mình |

## catalog

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/lens-products` | Toàn bộ tròng `ACTIVE` cho form đơn, sắp theo tên | | `List<LensProductResponse>` (id, daisyCode, nameDaisy; brand, lensType, lensDesign, visionZone, refractiveIndex, lensMaterial, coating, lensColor, colorFeature: id + name; retailPricePair, retailPricePiece) | Đăng nhập | `LensProductController#getLensProducts` | | Done | Không phân trang, FE tải 1 lần, cache và tự lọc. `lensColor*`, `colorFeature*` null nếu tròng không có. Giá lẻ có VAT, chỉ để tạm tính, server tự chốt giá khi lưu |
| GET | `/api/v1/additional-services` | Dịch vụ thêm `ACTIVE`, sắp theo nhóm rồi tên | `lensProductId` (tuỳ chọn) | `List<AdditionalServiceResponse>` (id, name, serviceGroupId, serviceGroupName, retailPrice, priceUnit) | Đăng nhập | `AdditionalServiceController#getAdditionalServices` | | Done | Có `lensProductId`: BE đọc tròng từ DB (không ACTIVE thì 404 `RESOURCE_NOT_FOUND`), chỉ trả dịch vụ hợp với tròng: không có luật, hoặc có ít nhất 1 dòng `service_rule` khớp `lens_type_id` + `min_index_value`; bỏ dịch vụ `is_mandatory_over_limit`. `photochromic_allowed`, `tint_allowed` và giới hạn kỹ thuật (kèm xác nhận phụ phí vượt giới hạn) kiểm tra lúc nộp đơn. Không có `lensProductId`: mọi dịch vụ ACTIVE |

## order

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/rx-orders` | Danh sách đơn, lọc + phân trang | `OrderFilter`: keyword, status, dealerId, page, size | `PageResponse<OrderResponse>` | | | `orderApi.getOrders` | FE only | |
| GET | `/api/v1/rx-orders/{id}` | Chi tiết đơn | | `OrderResponse` | | | `orderApi.getOrder` | FE only | |
| POST | `/api/v1/rx-orders/submit` | Lưu và nộp đơn RX mới trong 1 lần gọi (UC-DE-01) | `SubmitRxOrderRequest` = `SaveRxOrderRequest` (dealerId, branchId, salesEmployeeCode, storeStaffName, customerName, customerPhone, urgent, requestedDate, note, discountInput, discountPct, totalAmount, items: lensProductId, serviceIds, thông số tint/frame/BVD, eyes: side, quantity, sph, cyl, axis...) + overLimitConfirmed, discountApprovalReason, creditApprovalConfirmed | `SubmitRxOrderResponse` (id, orderCode, status, retailTotal, discountPct/discountAmount/totalAmount (null với Dealer/Branch), holdDiscount, holdCredit, discountRequestCode, creditRequestCode, warningCodes) | DEALER, BRANCH, SALES (scope) | `RxOrderController#submit` | | Done | Đại lý, chi nhánh, nguồn tạo, Sales, chiết khấu lấy theo tài khoản. Mọi dòng cùng 1 tròng; mỗi dòng tách min(R,L) thành item PAIR, phần dư thành SINGLE. Vượt giới hạn kỹ thuật thì 422 `OVER_LIMIT_CONFIRMATION_REQUIRED`, xác nhận xong gắn phụ phí theo từng chiếc vượt. Chiết khấu > chiết khấu mặc định của đại lý thì bắt buộc lý do (422 `DISCOUNT_APPROVAL_REASON_REQUIRED`), gắn `holdDiscount`, tạo `approval_request ORDER_DISCOUNT`. `credit_used + total > credit_limit` thì 422 `CREDIT_APPROVAL_CONFIRMATION_REQUIRED`, xác nhận xong gắn `holdCredit`, tạo `credit_request RELEASE_HELD_ORDER`. Luôn cộng `dealer.credit_used` (khoá dòng dealer). Luôn PENDING. Không lưu gì khi trả 422. Cảnh báo: MSG-CM-29, MSG-CM-33. Gán `over_limit_flag` khi có mắt vượt giới hạn. |
| POST | `/api/v1/rx-orders` | Lưu đơn RX mới dạng nháp (UC-DE-01) | `SaveRxOrderRequest` (như phần nội dung của `/rx-orders/submit`) | `SubmitRxOrderResponse` (orderCode = null, status DRAFT) | DEALER, BRANCH, SALES (scope) | `RxOrderController#createDraft` | | Done | Chưa có mã đơn, không cộng `credit_used`, không xét giới hạn kỹ thuật / chiết khấu / hạn mức / MST. Cho phép chưa có dòng đơn; có dòng thì vẫn bắt cùng 1 tròng ACTIVE, dịch vụ hợp lệ và tính giá. Mắt có quantity = 0 không được lưu. Ghi `order_status_history` (→ DRAFT). MSG-CM-25 |
| PUT | `/api/v1/rx-orders/{id}` | Sửa nháp, thay toàn bộ nội dung (GBR-18) | `SaveRxOrderRequest` | `SubmitRxOrderResponse` | Người tạo nháp | `RxOrderController#updateDraft` | | Done | Kiểm tra như tạo nháp. Không phải người tạo hoặc đã xoá: 404. Không còn DRAFT: 409 `ORDER_STATUS_CHANGE_NOT_ALLOWED` |
| POST | `/api/v1/rx-orders/{id}/submit` | Nộp một nháp đã có | `SubmitRxOrderRequest` (toàn bộ nội dung + overLimitConfirmed, discountApprovalReason, creditApprovalConfirmed) | `SubmitRxOrderResponse` | Người tạo nháp | `RxOrderController#submitDraft` | | Done | Ghi nội dung trong body vào nháp rồi nộp, kiểm tra y như `POST /rx-orders/submit`. Ghi lịch sử DRAFT → PENDING. Khi trả 422 thì rollback, nháp giữ nội dung cũ (FE muốn giữ phần đã sửa thì gọi PUT trước, MSG-CM-35). 404 / 409 như PUT |
| DELETE | `/api/v1/rx-orders/{id}` | Xoá nháp (xoá mềm `is_deleted`) | | 204, không body | Người tạo nháp | `RxOrderController#deleteDraft` | | Done | 404 / 409 như PUT |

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
