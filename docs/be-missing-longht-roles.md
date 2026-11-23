# BE còn thiếu cho 6 role: Lab Leader, QC, Worker, Admin, Director, Accountant

Rà trên develop `6e8de22` (23/11/2026). Mỗi dòng ghi: thiếu gì, ở file BE nào, FE đang tạm làm gì.
Danh sách chung cho mọi role vẫn ở [be-missing-for-review.md](be-missing-for-review.md); file này chỉ lọc phần của 6 role trên.

Mức ưu tiên: **Cao** = màn hình hỏng hoặc thiếu chức năng; **TB** = hiển thị thiếu thông tin; **Thấp** = cosmetic.

## 1. Lỗi / quyền (cần sửa trước)

| # | Ưu tiên | Role | Vấn đề | Chỗ BE | FE đang làm |
|---|---|---|---|---|---|
| 1.1 | Cao | QC, Lab Leader, Worker | `GET /employees` trả 403: chỉ `EMPLOYEE_MANAGE`, `DEALER_FINANCE_MANAGE` được đọc. Form báo lỗi cần chọn "người chịu trách nhiệm" nên ô chọn rỗng. | `controller/account/EmployeeController.java:36-37` | Bắt 403, ô chọn rỗng (`accountApi.getEmployees`, `TODO(BE)`) |

Đề xuất: thêm một endpoint tra cứu gọn (giống `/employees/lookup` của CS) cho role nhà máy, hoặc nới `@PreAuthorize` của `GET /employees` cho `LAB_LEADER`, `QC`, `WORKER`.

Cách test: đăng nhập QC → màn kiểm tra → mở form báo lỗi → ô "Người chịu trách nhiệm" (Network: `GET /api/v1/employees` → 403).

## 2. Endpoint chưa có

| # | Ưu tiên | Role | Endpoint | UC | FE đang làm |
|---|---|---|---|---|---|
| 2.1 | Cao | QC | `POST /warranty-requests/{id}/request-physical-lens` (QC yêu cầu gửi tròng thật về) | UC-QC-05 | Mock trong trình duyệt (`BE_MISSING` ở `services/mockDomains.ts`) |
| 2.2 | TB | Admin | `GET /catalog/attributes` (bảng lookup: thương hiệu, chất liệu, thiết kế, màu, chiết suất…) | UC-SA-09…11 | Ghép từ `/lens-products?page=`, `/technical-limits`, `/additional-services`; chỉ có giá trị đang được dùng, giá trị mới chưa gắn sản phẩm sẽ không hiện |
| 2.3 | Thấp | Admin | Nhật ký đăng nhập (`auth_event`): chưa có API nào | UC-AU, GBR-AU-01 | Không gọi HTTP, màn hiển thị trống |
| 2.4 | PENDING | Director | Export Đợt 2: chờ BE trả lời câu hỏi § G mục 18 của `be-missing-for-review.md`. Hiện đã có `/dashboard/{screen}/export` và `/production-statistics/export` | UC-DR-* | Dùng 2 export đang có |

## 3. Field còn thiếu trong response / request

| # | Ưu tiên | Role | Endpoint | Thiếu | Chỗ BE | FE đang làm |
|---|---|---|---|---|---|---|
| 3.1 | Cao | Lab Leader, QC, Worker | `GET /jobs`, `GET /jobs/{id}` | `lenses[]` (trạng thái từng mắt R/L); hiện chỉ có `lensStatus` của tròng đầu | `dto/response/production/JobResponse.java:33`, `JobDetailResponse.java` | Dựng 1 tròng từ `lensStatus`, mắt còn lại không có trạng thái riêng |
| 3.2 | TB | Lab Leader, QC | `GET /jobs/{id}` | `blankCode`: field có trong DTO nhưng luôn trả `null` | `service/production/impl/JobOperationServiceImpl.java:472` (`.blankCode(null)`) | Hiển thị "—" |
| 3.3 | Cao | QC | `POST /warranty-requests/{id}/qc-verification` | Request chưa nhận `reworkEyes`, `rejectReason`, `measurements`; BE chỉ đọc `qcConclusion`, `faultAttribution`, `agreedWithLabLeader`, `result`, `qcEmployeeId` | `controller/warranty/WarrantyController.java:272-288`, `QcInspectClaimRequest` | FE vẫn gửi các field này, BE bỏ qua, nên kết quả đo / mắt cần làm lại bị mất |
| 3.4 | TB | QC, Lab Leader | `GET /warranty-requests/{id}` | `physicalLensRequest`, `quoteBasis`, `quote`, `preferentialProposal`, `finalAmount`, `release.productionMode`. Hiện chỉ có `preferentialApproval`, đang luôn trả `null` | `dto/response/warranty/WarrantyRequestResponse.java` | Mapper để `null`, các khối đó ẩn |
| 3.5 | TB | Lab Leader, Director | `GET /blanks` | `material`, `brand` (bảng tra phôi) | `controller/catalog/BlankLookupController.java` | Cột chất liệu / thương hiệu trống |
| 3.6 | TB | Admin | `GET /users`, `GET /users/{id}` | `lastLoginAt`, `employee.department`; lọc theo `employeeId` | `dto/response/account/UserResponse.java` | Cột "Đăng nhập gần nhất", "Phòng ban" trống; lọc theo nhân viên làm ở FE |
| 3.7 | Thấp | Admin | `GET /roles` | `assignedUsers`, `dataScope`; không phân trang / lọc | `dto/response/account/RoleResponse.java` | Đếm user từ `GET /users`, lọc / chia trang ở mapper |
| 3.8 | Thấp | Admin | `GET /price-lists` | `createdBy` chỉ là id (riêng `publishedBy` đã là `UserRef`) | `dto/response/catalog/PriceListResponse.java:15` | Hiện id |
| 3.9 | Thấp | Admin | `PUT /system-parameters/{key}` | `updatedBy` chỉ là id, không có tên | `dto/response/account/SystemParameterResponse.java:16` | Hiện id |
| 3.10 | Thấp | Admin | `GET /catalog/additional-services` | `rules` (luật áp dụng dịch vụ) | `AdditionalServiceResponse.java` | Không hiện luật |
| 3.11 | Thấp | Admin, Director | `GET /lens-products` | Chiết suất dạng số (chỉ có `refractiveIndexId` / tên) | `LensProductResponse.java:44` | Tách số từ `refractiveIndexName` ("1.60 MR-8" → 1.60) |

## 3b. Đối chiếu với DB mới nhất

Rà trên `Migrate_V11.sql`, `workbench/02→10`, `Migrate_V11_Warranty_Ticket_Soft_Delete.sql` và 2 file `Migrate_Account_*` / `Migrate_Dealer_*`.

**DB đã có, BE chỉ cần trả ra (không cần migration):**

| # | Dữ liệu có sẵn trong DB | BE cần làm |
|---|---|---|
| 3.1 | `job_lens.lens_status`: mỗi mắt một dòng (`uq_job_lens` theo `production_job_id`, `order_eye_id`) | Trả `lenses[]` thay vì một `lensStatus` |
| 3.2 | `job_lens.blank_id` → `blank.blank_code` | Join, bỏ `.blankCode(null)` |
| 3.5 | `blank.brand_id`, `blank.lens_material_id` | Join tên thương hiệu, chất liệu |
| 3.6 | `user_account.last_login_at` (entity `User.lastLoginAt`, `AuthServiceImpl:97` đã ghi khi đăng nhập), `employee.department` | Thêm vào `UserResponse` |
| 3.7 | `assignedUsers`: đếm từ `user_role` | Thêm số lượng |
| 3.8, 3.9 | `created_by`, `updated_by` là FK tới `user_account` | Trả `UserRef` (id + tên), giống `publishedBy` |
| 3.10 | Bảng `service_rule` | Trả `rules` |
| 3.11 | `refractive_index.index_value` | Trả giá trị số |
| 2.2 | Các bảng lookup `brand`, `lens_material`, `lens_design`, `lens_color`, `refractive_index`… | Chỉ thiếu endpoint |
| 2.3 | Bảng `auth_event`; BE đã có `AuthEvent`, `AuthEventRepository` | Chỉ thiếu controller để đọc |
| 1.1 | Không liên quan DB, chỉ là `@PreAuthorize` | Sửa quyền |

**DB chưa có cột, cần chốt nghiệp vụ trước (BE không tự thêm được):**

| # | Thiếu | Trong DB hiện có |
|---|---|---|
| 3.3 | `reworkEyes`, `rejectReason`, `measurements` của QC bảo hành | `warranty_request` chỉ có `qc_conclusion`, `fault_attribution`, `agreed_with_lab_leader`, `warranty_result`, `qc_by`, `qc_at`. Các cột `measured_sph/cyl/axis` thuộc kiểm tra QC của job sản xuất, không phải bảo hành. Cần hỏi nhóm: thêm cột, hay FE bỏ các field này (ghi vào `qc_conclusion`)? |
| 2.1 | QC yêu cầu gửi tròng thật về (`request-physical-lens`) | Không có cột riêng. `old_lens_status` có giá trị `WILL_BE_SENT`, `WAITING_RETURN`. Có thể làm endpoint QC chuyển `old_lens_status` sang `WAITING_RETURN` mà không cần thêm cột; cần nhóm chốt. |
| 3.4 | `physicalLensRequest`, `release.productionMode` | Không có cột. Các field báo giá thì có sẵn (`price_type`, `price_per_eye`, `dealer_agreed_at`; đề xuất giá ưu đãi nằm ở `approval_request` loại `WARRANTY_PRICE`), nên `quote` / `finalAmount` BE tự tính được |
| 3.7 | `dataScope` của role | Không có cột `data_scope`; phạm vi dữ liệu đang suy ra theo role trong `SecurityUtils`. FE có thể tự gắn nhãn theo mã role |

## 4. BE đã làm xong (develop 22–23/11)

Không cần báo BE. FE (`be1a959`) đã đọc cả 3 field ở mapper:
- `closedReason`: hiện ở màn chi tiết yêu cầu tín dụng.
- `bankAccount`, `allocatedAt`: màn Accountant chưa hiện (chỉ màn Sales / Dealer hiện `bankAccount`).

Đã chạy `Migrate_V11_Warranty_Ticket_Soft_Delete.sql` vào `ipoms_full` (23/11). BE develop `6e8de22` khởi động được và schema khớp.

| Role | Thay đổi BE | Commit |
|---|---|---|
| Accountant | `PaymentRequestResponse.bankAccount` | 9cb3aa6 |
| Accountant | `CreditRequestResponse.closedReason` | 8d681ef |
| Accountant | Công nợ: `allocatedAt` trong từng phân bổ (`CreditStatusResponse`) | 4d51b7d |
| Lab Leader / Worker | dattt chuyển logic từ controller xuống service (`JobOperationService`, `LabOrderService`, `ProcessLogService`); URL và quyền không đổi | 20863ce |

Ghi chú:
- `POST /rx-orders/recall-requests/{id}/decide` nay chỉ cho CS (trước có cả Lab Leader, Admin). FE chỉ màn CS dùng nên không ảnh hưởng.
- DB: cần chạy thêm `docs/db/Migrate_V11_Warranty_Ticket_Soft_Delete.sql`. File viết cứng `USE ipoms;`, chạy vào DB khác thì phải chỉnh dòng này.

## 5. Đã sửa (không cần báo lại)

- Tạo phiếu thanh toán trả 500.
- Lưu tham số hệ thống kiểu STRING trả 500.
- Dashboard trả 500 (`only_full_group_by`).
- `lwCode`, `serviceCode` đã có trong DTO; FE Admin đã đọc.
