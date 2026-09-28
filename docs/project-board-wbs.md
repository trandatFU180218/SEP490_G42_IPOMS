# Quy Định Quản Lý Dự Án: GitHub Project Board & Ánh Xạ WBS (Issue ↔ WBS Mapping)

Tài liệu này chuẩn hóa quy trình quản lý tiến độ cho nhóm **SEP490_G42**, đáp ứng tiêu chí đánh giá quy trình phần mềm (Software Process & Project Management) thông qua việc gắn kết 1:1 giữa **WBS (Work Breakdown Structure)** trong báo cáo và **GitHub Issues / Projects**.

---

## 1. Chu trình liên kết khép kín (End-to-End Traceability)

```text
Báo cáo WBS Item (VD: WBS 2.1.3)
       │
       ▼
GitHub Issue: [WBS-2.1.3]: Xây dựng API Order Intake (#12)
       │
       ▼
Git Branch: feat/WBS-2.1.3-order-intake
       │
       ▼
Commit: feat: [WBS-2.1.3] triển khai DTO và Controller tiếp nhận đơn tròng RX
       │
       ▼
Pull Request: [WBS-2.1.3] API Order Intake (Closes #12)
       │
       ▼
GitHub Actions CI Passed ➔ Review & Merge ➔ Issue tự động chuyển sang DONE trên Board
```

---

## 2. Thiết lập GitHub Project Board (Kanban)

Nhóm tạo một **GitHub Project** (dạng Board) liên kết trực tiếp với Repository `SEP490_G42_IPOMS` với 5 cột chuẩn:

| Cột (Column) | Ý nghĩa trạng thái | Tiêu chí chuyển cột |
| :--- | :--- | :--- |
| **1. Backlog** | Tất cả các task WBS trong toàn bộ dự án | Task đã được rã từ WBS và tạo thành Issue |
| **2. Ready / Sprint Backlog** | Các task được chọn cho Sprint hiện tại | Được thống nhất trong buổi Sprint Planning |
| **3. In Progress** | Thành viên đang viết code | Khi thành viên bắt đầu checkout branch làm việc |
| **4. In Review (PR & CI)** | Code đã đẩy lên và đang chờ review | PR được mở, CI chạy kiểm thử tự động |
| **5. Done** | Task hoàn thành và đã tích hợp | PR được merge vào nhánh `develop`, Issue được đóng |

### Các trường dữ liệu (Custom Fields) trên Project Board:
- **WBS Code**: Mã gói công việc (VD: `1.1`, `2.1.3`).
- **Sprint**: `Sprint 1`, `Sprint 2`, `Sprint 3`,...
- **Module**: `Dealer`, `Order`, `Lens Tracking`, `QC`, `Warehouse`, `Debt`, `KPI`.
- **Assignee**: Thành viên phụ trách chính.

---

## 3. Quy ước đặt tên chi tiết

### 3.1. Tiêu đề GitHub Issue
Sử dụng template tại `.github/ISSUE_TEMPLATE/task-wbs.md`:
```text
[WBS-<Mã_WBS>]: <Tên công việc ngắn gọn>
```
*Ví dụ:*
- `[WBS-1.2]: Thiết kế bảng dữ liệu Dealers và Orders`
- `[WBS-2.1.1]: Xây dựng API tiếp nhận đơn tròng kính RX`
- `[WBS-3.2.4]: Giao diện màn hình tra cứu tiến độ tròng kính`

### 3.2. Tên nhánh Git (Branch Name)
Nhánh được tạo từ `develop`:
```text
feat/WBS-<Mã_WBS>-<tên-ngắn-kebab-case>
fix/WBS-<Mã_WBS>-<tên-lỗi-kebab-case>
```
*Ví dụ:*
- `git checkout -b feat/WBS-2.1.1-order-rx-api`

### 3.3. Thông điệp Commit (Commit Message)
```text
<type>: [WBS-<Mã_WBS>] <mô tả thay đổi>
```
*Ví dụ:*
- `feat: [WBS-2.1.1] tạo OrderController và validation cho độ cận SPH`
- `test: [WBS-2.1.1] thêm unit test kiểm tra dải độ loạn CYL hợp lệ`

### 3.4. Pull Request (PR)
- **Tiêu đề PR**: `[WBS-2.1.1] Xây dựng API tiếp nhận đơn tròng kính RX`
- **Mô tả PR**: Chứa từ khóa tự động đóng Issue: `Closes #<Số_Issue>` (Ví dụ: `Closes #15`). Khi PR được merge, GitHub Project sẽ tự động chuyển Issue sang cột **Done**.
