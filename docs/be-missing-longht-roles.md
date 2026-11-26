# BE còn thiếu cho 6 role: Lab Leader, QC, Worker, Admin, Director, Accountant

Rà trên develop `5419ae0` (25/11/2026), đối chiếu với DB `Migrate_V11.sql` + `workbench/02→10` + `Migrate_V11_Warranty_Ticket_Soft_Delete.sql`
+ `Migrate_V16_Warranty_Order_Index.sql` + `Migrate_Dealer_Phone_Unique.sql`. Danh sách chung cho mọi role vẫn ở [be-missing-for-review.md](be-missing-for-review.md).

Mức ưu tiên: **Cao** = thiếu chức năng / mất dữ liệu; **TB** = hiển thị thiếu thông tin; **Thấp** = cosmetic.

## 1. Còn thiếu: DB đã có, BE chỉ cần trả ra

| # | Ưu tiên | Role | Endpoint | Thiếu | Dữ liệu trong DB | FE đang làm |
|---|---|---|---|---|---|---|
| 1.1 | TB | Admin | `GET /users`, `GET /users/{id}` | `lastLoginAt`, `employee.department`; lọc theo `employeeId` | `user_account.last_login_at` (entity `User.lastLoginAt`, `AuthServiceImpl` đã ghi khi đăng nhập), `employee.department` | Cột "Đăng nhập gần nhất", "Phòng ban" trống |
| 1.2 | Thấp | Admin | Nhật ký đăng nhập (UC-AU, GBR-AU-01) | Chưa có controller | Bảng `auth_event`; BE đã có `AuthEvent`, `AuthEventRepository` | Màn trống |
| 1.3 | Thấp | Admin | `GET /price-lists` | `createdBy` chỉ là id (`publishedBy` đã là `UserRef`) | `created_by` → `user_account` | Hiện id |
| 1.4 | Thấp | Admin | `GET /catalog/additional-services` | `rules` | Bảng `service_rule` | Không hiện luật |
| 1.6 | Cao | Admin | `POST /users` (tạo), `POST /users/{id}/reset-password` | `temporaryPassword` (nhóm chốt 25/11: không gửi email, Admin trao tận tay). `CreatedUserResponse` chỉ có `account`, `pin`; reset vẫn gửi email và trả `Void` (`UserAccountController:77`, `UserAccountServiceImpl:173-199`). Đại lý / chi nhánh đã có (`CreatedAccountResponse.temporaryPassword`, trenpt 3a0b706) | Không cần cột mới | minhpd bf6c391: hộp thoại hiện mật khẩu tạm khi BE trả, null thì chỉ hiện PIN |
| 1.5 | Thấp | Admin, Director | `GET /lens-products` | Chiết suất dạng số (chỉ có `refractiveIndexId` / tên) | `refractive_index.index_value` | Tách số từ tên ("1.60 MR-8" → 1.60) |

## 2. Còn thiếu: DB chưa có cột, cần nhóm chốt nghiệp vụ

| # | Ưu tiên | Role | Thiếu | Trong DB hiện có |
|---|---|---|---|---|
| 2.1 | Cao | QC | `qc-verification` chưa nhận `reworkEyes`, `measurements` (đã nhận `rejectReason`, `inspectionMode`, `symptomGroup` từ fea4a17) | `warranty_request` chỉ có `qc_conclusion`, `fault_attribution`, `agreed_with_lab_leader`, `warranty_result`. Thêm cột, hay FE bỏ / ghi vào `qc_conclusion`? |
| 2.2 | TB | QC, Lab Leader | `GET /warranty-requests/{id}`: `physicalLensRequest`, `quoteBasis`, `quote`, `preferentialProposal`, `finalAmount`, `release.productionMode` | Không có cột cho `physicalLensRequest`, `productionMode`. Báo giá có `price_type`, `price_per_eye`, `dealer_agreed_at`, đề xuất ưu đãi ở `approval_request` loại `WARRANTY_PRICE`: BE tính được `quote` / `finalAmount` |
| 2.3 | PENDING | Director | Export Đợt 2: chờ trả lời § G mục 18 của `be-missing-for-review.md` | Đang dùng `/dashboard/{screen}/export`, `/production-statistics/export` |

## 3. Đã xong (develop 22–24/11)

| Việc | BE | FE |
|---|---|---|
| Người chịu trách nhiệm cho QC / Lab Leader / Worker: `GET /employees/lookup?department=PRODUCTION` (không có `department` vẫn 403) | dattt 9742d5a | dattt 9742d5a |
| `POST /warranty-requests/{id}/request-physical-lens` (body `reason`) | dattt fea4a17 | dattt fea4a17 |
| `qc-verification` nhận `rejectReason` | dattt fea4a17 | dattt fea4a17 |
| `/jobs`, `/jobs/{id}`: `lenses[]` ({eye, lensStatus}, R → L), `blankCode` (2 phôi khác nhau nối ", ") | dattt fea4a17 | longht 24/11: chỉ sửa dòng trạng thái, type / mapper đã khớp |
| `GET /catalog/attributes` | thanglm 91239a1 | thanglm 91239a1 |
| `/roles`: `assignedUsers` (`dataScope` FE suy từ base role, DB không có cột) | thanglm 91239a1 | thanglm 91239a1 |
| `/blanks`: `material`, `brand` | thanglm | thanglm |
| Tham số hệ thống: `updatedByUser` | thanglm 91239a1 | thanglm 91239a1 |
| Accountant: `bankAccount`, `closedReason`, `allocatedAt` | trenpt 9cb3aa6, 8d681ef, 4d51b7d | minhpd be1a959 (màn Accountant mới hiện `closedReason`) |
| Lỗi 500: tạo phiếu thanh toán, tham số STRING, dashboard `only_full_group_by` | đã sửa | |

## 4. Ghi chú chạy local

- Mỗi lần pull có file migration mới trong `docs/db/` thì phải chạy vào DB local. Các file viết cứng `USE ipoms;`: chạy vào DB khác thì đổi dòng này lúc chạy.
- `POST /rx-orders/recall-requests/{id}/decide` nay chỉ cho CS. FE chỉ màn CS dùng.
