# Quy Trình Làm Việc Git & Tiêu Chuẩn Đóng Góp (Git Workflow Guidelines)

## 1. Mô hình phân nhánh (Branching Strategy)

Dự án áp dụng mô hình phân nhánh linh hoạt dựa trên **Gitflow / GitHub Flow**:

- `main`: Nhánh chứa mã nguồn ổn định nhất, sẵn sàng triển khai môi trường Production/Staging.
  - **Quy tắc**: Nhánh được bảo vệ (Protected Branch). **Tuyệt đối không push trực tiếp**. Chỉ merge từ `develop` sau khi đã hoàn thành các vòng lặp kiểm thử (Testing/QA/Sprint Demo).
- `develop`: Nhánh tích hợp chính (Integration branch) của toàn bộ nhóm trong suốt quá trình phát triển Sprint.
  - Mọi tính năng (`feat`) và sửa lỗi (`fix`) đều xuất phát từ `develop` và tạo Pull Request (PR) merge ngược lại vào `develop`.
- `feat/<tên-tính-năng>` hoặc `feat/WBS-<mã-wbs>-<mô-tả>`: Tạo từ `develop` để phát triển tính năng mới.
  - Ví dụ: `feat/dealer-management`, `feat/WBS-1.2-order-api`
- `fix/<mô-tả>`: Sửa lỗi phát sinh trong quá trình dev/test (tạo từ `develop`).
  - Ví dụ: `fix/login-token-expired`
- `hotfix/<mô-tả>`: Sửa lỗi khẩn cấp phát hiện trên `main` (tạo từ `main`, sau khi sửa xong merge ngược vào cả `main` và `develop`).

---

## 2. Quy trình chuẩn mỗi khi Đẩy Code (Git Push Workflow)

> 💡 **Quy tắc vàng:** *"Luôn kéo code mới nhất từ `develop` về nhánh của mình trước khi push lên remote để giải quyết conflict tại máy cá nhân, tránh làm hỏng code chung."*

```mermaid
gitGraph
   commit id: "Khởi tạo"
   branch develop
   checkout develop
   commit id: "Dev Baseline"
   branch feat/feature-A
   checkout feat/feature-A
   commit id: "Commit A1"
   commit id: "Commit A2"
   checkout develop
   commit id: "Code thành viên khác"
   checkout feat/feature-A
   merge develop id: "Pull/Merge Develop về"
   checkout develop
   merge feat/feature-A id: "PR vào Develop"
   commit id: "Testing & Sprint Loops"
   checkout main
   merge develop id: "Release lên Main"
```

### Các bước thực hiện chi tiết:

### Bước 1: Commit công việc tại nhánh cá nhân
Trước khi kéo code mới, hãy lưu các thay đổi hiện tại của bạn vào nhánh feature/fix:
```bash
git add .
git commit -m "mô tả công việc vừa làm"
```

### Bước 2: Kéo code mới nhất từ `develop` về nhánh của mình
Đứng tại nhánh cá nhân của bạn, thực hiện merge nhánh `develop` mới nhất về:
```bash
# Đảm bảo đang ở nhánh cá nhân
git checkout feat/my-feature

# Kéo code mới nhất từ develop về nhánh hiện tại
git pull origin develop
```

### Bước 3: Giải quyết xung đột (Resolve Conflict) & Chạy thử local
- Nếu có **Conflict** (xung đột mã nguồn):
  - Mở file bị conflict trên IDE, trao đổi với người viết đoạn code đó (nếu cần) để chọn đoạn code đúng (`Accept Current`, `Accept Incoming` hoặc kết hợp cả hai).
  - Sau khi giải quyết xong:
    ```bash
    git add .
    git commit -m "merge develop and resolve conflicts"
    ```
- **Kiểm tra nhanh**: Chạy thử project ở local (Backend/Frontend) để đảm bảo ứng dụng vẫn khởi động và build bình thường, không bị lỗi cú pháp hay gãy logic.

### Bước 4: Push nhánh cá nhân lên GitHub & Tạo Pull Request vào `develop`
- Đẩy nhánh cá nhân lên remote:
  ```bash
  git push origin feat/my-feature
  ```
- Lên GitHub, tạo **Pull Request (PR)**:
  - **Base branch (đích)**: `develop`
  - **Compare branch (nguồn)**: `feat/my-feature`
  - Gắn tag hoặc nhắc đồng đội (reviewer) kiểm tra. Sau khi có ít nhất **1 approve** và CI/CD pass (nếu có), tiến hành Merge vào `develop`.

### Bước 5: Vòng lặp kiểm thử (Testing & QA Loop) trên `develop`
- Code sau khi vào `develop` sẽ tham gia vào các vòng lặp kiểm thử tích hợp (Integration testing, Sprint demo, QA/Tester kiểm tra chéo giữa các module).
- Nếu phát sinh lỗi trong quá trình này: Tạo nhánh `fix/...` từ `develop`, lặp lại từ Bước 1 đến Bước 4.

### Bước 6: Cập nhật lên `main` (Release)
- Khi toàn bộ tính năng trong sprint/giai đoạn đã chạy ổn định qua các vòng lặp trên `develop`:
  - Tech Lead / Nhóm trưởng sẽ tạo PR từ `develop` vào `main`.
  - Kiểm tra lần cuối và merge vào `main` để làm bản phát hành (Release / Demo hội đồng).

---

## 3. Quy định Commit Message (Thoải mái & Linh hoạt)

Quy định commit của nhóm theo tiêu chí **linh hoạt, không gò bó khắt khe**, chỉ cần rõ ràng để khi xem lại `git log` mọi người hiểu được bạn đã làm gì.

### Tiêu chí:
- Có thể viết bằng **tiếng Việt có dấu** hoặc **tiếng Anh**.
- Ngắn gọn, mô tả đúng việc đã làm.
- **Tránh** các commit vô nghĩa như: `aaa`, `asdasd`, `fix`, `test`, `ok`.

### Gợi ý format (Khuyến khích, không ép buộc):
Nếu thuận tiện, bạn có thể thêm tiền tố để phân loại nhanh:
- `feat: <nội dung>`: Thêm tính năng mới (ví dụ: `feat: làm màn hình đăng nhập`, `feat: thêm api lấy danh sách đại lý`)
- `fix: <nội dung>`: Sửa lỗi (ví dụ: `fix: sửa lỗi không nhận token jwt`, `fix: căn lại nút bấm bị lệch trên mobile`)
- `update: <nội dung>` hoặc `refactor: <nội dung>`: Chỉnh sửa/tối ưu code đã có
- `docs: <nội dung>`: Viết tài liệu (ví dụ: `docs: cập nhật tài liệu database`)

*Ví dụ commit hợp lệ:*
- `hoàn thiện form tạo đơn hàng và validate dữ liệu`
- `fix: loi hien thi avatar khi chua upload`
- `update giao dien dashboard giong figma`
- `feat(api): bo sung endpoint lay chi tiet don thuoc`

---

## 4. Checklist kiểm tra khi tạo Pull Request (PR)

1. [ ] Đã chạy `git pull origin develop` và xử lý hết conflict ở local chưa?
2. [ ] Ứng dụng ở local có build và chạy thành công không?
3. [ ] Đã chọn nhánh đích (base branch) là `develop` chưa?
4. [ ] Tiêu đề PR có tóm tắt rõ tính năng / mục tiêu không?
5. [ ] Đã báo đồng đội review và merge chưa?

