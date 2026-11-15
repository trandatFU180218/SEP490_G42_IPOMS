# Domain account

Tài khoản nội bộ, vai trò / quyền và nhân viên của System Admin (Report 3 bản 15, UC-SA-01…06; DB V11 `user_account`, `role`,
`permission`, `user_role`, `role_permission`, `employee`). Màn hình: `roles/admin/pages/{UserListPage, RoleManagementPage, EmployeeListPage}`.

- `api/accountApi.ts`: `/users`, `/users/{id}/{roles|activate|deactivate|reset-password|reset-pin}`, `/roles`, `/permissions`, `/employees`
  (docs/api-catalog.md § account). Đổi trạng thái là endpoint hành động; server kiểm tra System Admin cuối cùng (GBR-SA-02).
- `hooks/useAccountAdmin.ts`: query + mutation; mọi thay đổi làm mới nhóm `account` và ô chọn nhân viên sản xuất.
- `constants/accountPolicy.ts`: định dạng username / email / SĐT / mã, tone trạng thái, phòng ban (PENDING: chưa có danh mục chốt).
- `components/AccountBadges.tsx`: trạng thái tài khoản, nhân viên, loại vai trò.

TODO(BE-V11): bảng `role` chưa có vai trò gốc / loại / xoá mềm (vai trò tuỳ chỉnh chỉ có trên mock); `permission` chưa có seed.
