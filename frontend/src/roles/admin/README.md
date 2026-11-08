# Admin (System Administrator)

Màn hình khai báo trong [routes.ts](routes.ts). Hiện mọi trang đều là trang khung (`UnderConstruction`), chưa có nghiệp vụ hay API.
Khi triển khai, đọc [README frontend](../../../README.md) và [API Catalog](../../../../docs/api-catalog.md) trước;
API, hook và luật nghiệp vụ đặt trong domain tương ứng (cột Domain), page chỉ ghép giao diện. Chỉ tạo file thực sự cần, không tự tạo dữ liệu mẫu.

| Màn hình | Path | Page | Domain khi làm | Phạm vi | UC |
| --- | --- | --- | --- | --- | --- |
| Tài khoản | `/users` | `pages/UserListPage` | `account` | Tài khoản nội bộ, gán role, bật/tắt, reset PIN | UC-SA-02…05 |
| Vai trò và quyền | `/roles` | `pages/RoleManagementPage` | `account` | Default/custom roles, permission groups, base role và data scope kế thừa. Không chứa tạo/sửa tài khoản | UC-SA-01 |
| Nhân viên | `/employees` | `pages/EmployeeListPage` | `account` | Hồ sơ nhân viên và thông tin công việc. Tài khoản, gán role, reset PIN thuộc màn Tài khoản | UC-SA-06 |
| Danh mục tròng kính | `/catalog/products` | `pages/ProductCatalogPage` | `catalog` | Tròng kính, phôi, quy đổi tròng–phôi, dịch vụ bổ sung, giới hạn kỹ thuật; nhập Excel danh mục. Bảng giá thuộc màn Bảng giá | UC-SA-09…12 |
| Bảng giá | `/pricing` | `pages/PriceListPage` | `catalog` | Danh sách phiên bản, tạo/sửa bản nháp, publish, ngày hiệu lực. Không chứa công nợ, thanh toán | UC-SA-07…08 |
| Tham số hệ thống | `/settings` | `pages/SystemSettingsPage` | `system` (chưa có module BE) | Tham số hệ thống. Cấu hình công đoạn/tuyến thuộc production; danh mục lỗi thuộc quality | Report 3 – cấu hình hệ thống |

Các màn chưa có page (phôi, quy đổi, giới hạn kỹ thuật, dịch vụ bổ sung, công đoạn, danh mục lỗi) hiện trang "đang phát triển"; xem [roles/README.md](../README.md).

Nhãn menu `/roles` dùng key `roleManagement` trong `locales/*/navigation.json`. Không dùng key `roles` cho menu:
key đó là object tên các role, sidebar dùng để hiển thị vai trò dưới avatar (`roles.ADMIN`, `roles.LAB_LEAD`…).
