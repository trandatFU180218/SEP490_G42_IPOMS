# Quy Trình Làm Việc Git & Tiêu Chuẩn Commit (Git Workflow & Commit Guidelines)

## 1. Mô hình phân nhánh (Branching Strategy)

Dự án áp dụng mô hình biến thể tiêu chuẩn của **Gitflow / GitHub Flow**:

- `main`: Nhánh chạy mã nguồn ổn định nhất, sẵn sàng triển khai môi trường Production/Staging. Được bảo vệ (Protected Branch), chỉ merge qua Pull Request có tối thiểu 1-2 review approvals.
- `develop`: Nhánh tích hợp chính cho quá trình phát triển các Sprint.
- `feature/<tên-tính-năng>` hoặc `feat/WBS-<mã-wbs>-<mô-tả>`: Tạo từ `develop` để phát triển tính năng mới theo WBS.
  - Ví dụ: `feat/WBS-1.2-dealer-management`, `feat/WBS-2.1-order-rx-api`
- `bugfix/<mô-tả>` hoặc `fix/WBS-<mã-wbs>-<mô-tả>`: Sửa lỗi phát sinh trong sprint (tạo từ `develop`).
- `hotfix/<mô-tả>`: Sửa lỗi khẩn cấp trên `main` (tạo từ `main`, sau đó merge ngược vào cả `main` và `develop`).
> Chi tiết quy trình quản lý bảng Kanban và liên kết WBS xem tại [docs/project-board-wbs.md](project-board-wbs.md).

---

## 2. Tiêu chuẩn Commit (Conventional Commits)

Format chuẩn: `<type>(<scope>): <mô tả ngắn bằng tiếng Việt hoặc tiếng Anh>`

### Các loại Type:
- `feat`: Tính năng mới (new feature).
- `fix`: Sửa lỗi (bug fix).
- `docs`: Thêm hoặc chỉnh sửa tài liệu (documentation).
- `style`: Thay đổi định dạng code (khoảng trắng, formatting, thiếu dấu chấm phẩy,... không ảnh hưởng logic).
- `refactor`: Tái cấu trúc code (không sửa bug cũng không thêm feature mới).
- `test`: Thêm hoặc cập nhật unit/integration test.
- `chore`: Cập nhật build tool, dependencies, cấu hình CI/CD.

### Ví dụ:
- `feat(auth): bổ sung API đăng nhập bằng JWT và refresh token`
- `fix(order): sửa lỗi tính sai tổng tiền khi áp dụng mã giảm giá`
- `chore(docker): cấu hình Nginx staging reverse proxy`
- `docs(api): cập nhật data dictionary cho bảng app_users`

---

## 3. Quy trình Pull Request (PR Review Checklist)

Mỗi khi tạo PR merge vào `develop` hoặc `main`:
1. **Tiêu đề PR**: Rõ ràng, phản ánh đúng nội dung (ví dụ: `[IPOMS-12] Triển khai API Authentication`).
2. **CI Check**: Bắt buộc tất cả workflow `backend-ci.yml` và `frontend-ci.yml` phải màu xanh (Passed).
3. **Conflict**: Tự rebase hoặc merge develop mới nhất vào feature branch để giải quyết xung đột trước khi yêu cầu review.
4. **Review**: Ít nhất 1 thành viên khác trong nhóm duyệt code trước khi bấm Merge.
