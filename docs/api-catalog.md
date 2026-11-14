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
| GET | `/api/v1/catalog/lens-products` | Toàn bộ tròng `ACTIVE` cho form đơn, sắp theo tên | | `List<LensProductResponse>` (id, daisyCode, nameDaisy; brand, lensType, lensDesign, refractiveIndex, coating, colorFeature: id + name; refractiveIndexValue; retailPricePair, retailPricePiece) | Đăng nhập | `CatalogController#getLensProducts` | | Done | Không phân trang để FE cache và tự dựng dropdown lọc. `colorFeature*` null nếu tròng không có. Giá lẻ có VAT, chỉ để tạm tính, server tự chốt giá khi lưu |
| GET | `/api/v1/catalog/technical-limits` | Toàn bộ giới hạn kỹ thuật đang hiệu lực | | `List<TechnicalLimitResponse>` (lensTypeId, refractiveIndexId, lensDesignId, sphMin, sphMax, cylMin, cylMax, mcomp) | Đăng nhập | `CatalogController#getTechnicalLimits` | | Done | FE cache và tự tra theo tròng: ưu tiên dòng trùng `lensDesignId`, không có thì dòng `lensDesignId = null`. Server vẫn phải kiểm tra lại khi lưu đơn (`TechnicalLimitRepository.findApplicable`) |
| GET | `/api/v1/catalog/additional-services` | Toàn bộ dịch vụ thêm `ACTIVE` kèm luật áp dụng, sắp theo nhóm rồi tên | | `List<AdditionalServiceResponse>` (id, name, serviceGroupId, serviceGroupName, retailPrice, priceUnit, mandatoryOverLimit, rules[lensTypeId, minIndexValue, photochromicAllowed, tintAllowed]) | Đăng nhập | `CatalogController#getAdditionalServices` | | Done | Không phân trang để FE cache. `rules` rỗng = không giới hạn; FE dùng để khoá dịch vụ không hợp với tròng. `mandatoryOverLimit` = dịch vụ tự chọn khi vượt giới hạn kỹ thuật. Giá chỉ để tạm tính, server tự chốt khi lưu |

## order

| Method | Path | Mô tả | Query / Body | Response | Quyền | BE | FE | Trạng thái | Ghi chú |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| GET | `/api/v1/rx-orders` | Danh sách đơn, lọc + phân trang | `OrderFilter`: keyword, status, dealerId, page, size | `PageResponse<OrderResponse>` | | | `orderApi.getOrders` | FE only | |
| GET | `/api/v1/rx-orders/{id}` | Chi tiết đơn | | `OrderResponse` | | | `orderApi.getOrder` | FE only | |
| POST | `/api/v1/rx-orders` | Lưu đơn RX mới dạng nháp (UC-DE-01) | `SaveRxOrderRequest`: dealerId, branchId, customerName, storeStaffName, priorityId, expectedDate, note, items (lensId, eyes), additionalServiceIds, discountPercent hoặc netAmount | `RxOrderResponse` (kèm warningCodes) | Tài khoản đại lý/chi nhánh, SALES (scope) | `RxOrderController#createDraft` | | Đang thiết kế lại | Chưa có mã đơn. Quyền kiểm tra trong service. dealerId, chiết khấu chỉ áp dụng cho Sales |
| PUT | `/api/v1/rx-orders/{id}` | Sửa nháp | `SaveRxOrderRequest` | `RxOrderResponse` | Người tạo nháp | `RxOrderController#updateDraft` | | Đang thiết kế lại | Thay toàn bộ nội dung nháp (GBR-18) |
| POST | `/api/v1/rx-orders/{id}/submit` | Nộp đơn: kiểm tra toàn bộ, chốt giá, xét công nợ, sinh mã, server tự gán trạng thái | `SubmitRxOrderRequest`: discountApprovalReason, creditApprovalConfirmed | `RxOrderResponse` (kèm `holdDiscount`, `holdCredit`, `warningCodes`) | Người tạo nháp | `RxOrderController#submit` | | Đang thiết kế lại | Luôn thành PENDING. Chiết khấu > 65% thì bật `holdDiscount` và tạo request DISCOUNT_APPROVAL. Sau đó kiểm tra hạn mức trên tổng sau chiết khấu: vượt hạn mức thì bật `holdCredit` và tạo request CREDIT_APPROVAL. Hai cờ độc lập, có thể cùng bật. Đơn chỉ vào hàng CS/Lab khi không còn cờ (GBR-CM-20). Trừ công nợ khi nộp. Mã đơn `{ĐL}[_{CN}][-{SalesCode}]-{YYMM}-{STT}`, STT đếm chung toàn nhà máy theo tháng (`code_sequence`, `code_type = ORDER`). 422: `DEALER_TAX_CODE_REQUIRED`, `DISCOUNT_APPROVAL_REASON_REQUIRED`, `CREDIT_APPROVAL_CONFIRMATION_REQUIRED` |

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
