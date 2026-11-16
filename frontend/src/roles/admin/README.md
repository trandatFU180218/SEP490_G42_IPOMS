# Admin (System Administrator)

Màn hình khai báo trong [routes.ts](routes.ts), theo Report 3 bản 15 (UC-SA-01…16) và giao diện bản demo "IPOMS Control Center"
(menu: Administration, User Accounts, Roles & Permissions, Employees, Product Catalog, Price Lists, Technical Limits, Additional
Services, Stages & Routes, Defect Codes, System Parameters, Audit Logs). API: [API Catalog](../../../../docs/api-catalog.md) mục
account, catalog, production, quality, system. Trang chủ: `/admin`.

| Màn hình | Path | Page | Domain | UC |
| --- | --- | --- | --- | --- |
| Tổng quan quản trị | `/admin` | `pages/AdminHomePage` | account, catalog | Demo "Administration": 4 số thật (tổng của API danh sách) + lối vào từng module |
| Tài khoản | `/users` | `pages/UserListPage` | `account` | UC-SA-02…05: tạo / sửa tài khoản nội bộ, gán vai trò, kích hoạt / vô hiệu, đặt lại mật khẩu, PIN |
| Vai trò và quyền | `/roles` | `pages/RoleManagementPage` | `account` | UC-SA-01: vai trò mặc định chỉ xem, vai trò tuỳ chỉnh kế thừa vai trò gốc, xoá mềm |
| Nhân viên | `/employees` | `pages/EmployeeListPage` | `account` | UC-SA-06 |
| Danh mục tròng kính | `/catalog/products` | `pages/ProductCatalogPage` + `components/ImportFileDialog` | `catalog` | UC-SA-11, 12 |
| Phôi và bảng quy đổi | `/catalog/blanks` (`/catalog/conversions` cùng màn) | `pages/BlankImportPage` + `components/ImportFileDialog` | `catalog` | UC-SA-14 |
| Bảng giá | `/pricing`, `/pricing/:priceListId` | `pages/PriceListPage`, `pages/PriceListDetailPage`, `components/PublishPriceListDialog` | `catalog` | UC-SA-07, 08 |
| Giới hạn kỹ thuật | `/catalog/technical-limits` | `pages/TechnicalLimitPage` | `catalog` | UC-SA-09 |
| Dịch vụ bổ sung | `/catalog/additional-services` | `pages/AdditionalServicePage` | `catalog` | UC-SA-10 |
| Công đoạn sản xuất | `/production/configuration` | `domains/production/pages/ProductionConfigPage` (dùng chung với Lab Leader) | `production` | UC-SA-15 |
| Danh mục lỗi | `/quality/defect-codes` | `domains/quality/pages/DefectCodeCatalogPage` (dùng chung với Lab Leader) | `quality` | UC-SA-16 |
| Tham số hệ thống | `/settings` | `pages/SystemSettingsPage` | `production` (tạm, TODO(BE-V11) module settings) | UC-SA-13 |
| Nhật ký kiểm toán | `/audit-logs` | Trang "đang phát triển" | - | PENDING: demo có, Report 3 không có UC |

## Luật chính

- Tài khoản: chỉ tài khoản nội bộ gắn nhân viên; tài khoản đại lý / chi nhánh do Sales tạo. Không gán vai trò DEALER / BRANCH
  cho tài khoản nội bộ. Không vô hiệu hoá hoặc bỏ vai trò Admin của System Admin đang hoạt động cuối cùng (GBR-SA-02).
  Đặt lại mật khẩu: mật khẩu tạm gửi email, bắt đổi khi đăng nhập (GBR-SA-04). PIN mới hiện một lần (PENDING: cơ chế gửi PIN).
- Vai trò tuỳ chỉnh: mã / vai trò gốc không đổi, quyền ⊆ quyền vai trò gốc, phạm vi dữ liệu kế thừa; xoá mềm khi không còn
  tài khoản nào (kể cả đã vô hiệu). TODO(BE-V11): bảng `role` chưa có cột vai trò gốc / loại / xoá mềm.
- Sản phẩm: khả năng đặt do server tính (đang bán + có giá trong bảng giá đang áp dụng + có phôi quy đổi, GBR-SA-01), không ép tay.
  Giá chỉ đổi qua Bảng giá: nháp sửa được, phát hành cần ngày hiệu lực và đủ giá; đơn đã gửi giữ giá cũ.
- Nhập Excel: tròng (FILE-01) nhập các dòng hợp lệ; phôi (FILE-05) tất cả hoặc không. PENDING: ánh xạ cột chờ mẫu FILE-01.
- Dịch vụ: mã 6 chữ số (DB V11); dịch vụ gia công vượt giới hạn là bắt buộc, không tắt / xoá được.
- Tham số: kiểm tra kiểu và khoảng, lý do bắt buộc; đổi hạn mức min / max cảnh báo số đại lý nằm ngoài khoảng (4.1).

## Mock (`npm run dev:mock`)

`services/mock/mockAdmin.ts` (seed `mockAdminSeed.ts`, localStorage `ipoms.mock.admin`) ghi thay đổi vào dữ liệu mà các mock khác đọc:
vô hiệu tài khoản thì không đăng nhập được, PIN mới dùng được ở trạm, sản phẩm không thể đặt biến khỏi form đại lý, mã lỗi tắt
biến khỏi form QC, tham số mới áp dụng cho luật (`constants/systemParams`). Mật khẩu tạm khi tạo / đặt lại: `Temp1234`.
Nhập Excel không đọc file: tên file chứa "error" hoặc "loi" giả lập dòng lỗi.
