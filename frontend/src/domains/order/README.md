# Orders

Đọc [README frontend](../../../README.md) trước khi sửa. Nghiệp vụ: `docs/business/07-dealer-branch.md` (UC-DE-01, UC-DE-04), file 00 §2.

## Màn hình

| Màn | File | Dùng cho |
| --- | --- | --- |
| Danh sách đơn (UC-DE-04) | `pages/OrderListPage.tsx` (`loadOrderListPage`) | DEALER (Head Office + Branch), SALES, CS, DIRECTOR, ADMIN. Lab Leader có màn riêng (`roles/lab-lead`) |
| Tạo đơn RX / tiếp tục nháp (UC-DE-01) | `pages/RxOrderFormPage.tsx` (`loadRxOrderFormPage`), `/orders/new`, nháp: `/orders/new?draft={id}` | DEALER (Head Office + Branch). Sales đặt hộ: chưa làm (cần ô chọn đại lý + chiết khấu) |

**Head Office và Branch dùng chung một màn**, chỉ khác những chỗ nghiệp vụ khác nhau; sửa cho một bên là sửa cho cả hai:

| | Head Office (`branchId` null) | Branch |
| --- | --- | --- |
| Danh sách | thấy đơn mọi chi nhánh; có cột + bộ lọc Chi nhánh | chỉ đơn chi nhánh mình; không có cột / bộ lọc chi nhánh |
| Form | chọn chi nhánh nhận hàng (bắt buộc khi đại lý có chi nhánh) | chi nhánh cố định, chỉ hiển thị |
| Giá | chỉ giá lẻ (GBR-CM-08); server không trả `total`, chiết khấu | như Head Office |

## Danh sách đơn

- Mặc định đơn trong tháng hiện tại, mới nhất trước, 20 dòng/trang (GBR-CM-24, GBR-CM-21). Lọc: từ khoá (mã đơn hoặc khách hàng, ≤ 100),
  trạng thái (chữ màu theo `OrderStatusText`), chi nhánh (Head Office), khoảng ngày (từ ≤ đến, MSG-CM-39). "Xóa bộ lọc" về mặc định.
- Nháp chưa có mã, chỉ người tạo thấy (GBR-CM-18); nút "Tiếp tục" mở lại form. Đơn có cờ On Hold hiện nhãn "Chờ duyệt".
- Cột tròng gộp tên trùng: "Blue Relax 1.60 ×2". Role nội bộ thấy thêm cột Đại lý và Sales phụ trách, tổng sau chiết khấu.
- Chi tiết đơn (UC-DE-02) **chưa làm**: dòng đơn đã gửi chưa mở được.

## Form đặt đơn

- Đầu đơn lấy từ `GET /dealers/me` (GBR-CM-11): đại lý, mã số thuế, Sales phụ trách, ngày đặt, người tạo. Không có MST → MSG-CM-05, khoá nút.
- Mỗi **cặp tròng** (item) có: chọn tròng theo cấp (`resolveLens`, GBR-CM-14; cấp chỉ có "không" thì ẩn, cấp có một lựa chọn tự điền),
  thông số mắt R/L (GBR-CM-13), gọng và lắp kính, nhuộm màu (ẩn với tròng đổi màu / Polar X). Thêm / xoá cặp tròng.
- Vượt giới hạn kỹ thuật (GBR-CM-02): cảnh báo MSG-CM-06 theo mắt, tự tick dịch vụ `015027` (khoá), tự thêm ghi chú cho Lab.
  Chưa cấu hình giới hạn → MSG-CM-29. Không chặn gửi.
- Tổng giá lẻ = giá tròng + dịch vụ (GBR-CM-15). Giá tròng: cặp đủ hai mắt lấy giá cặp, mắt lẻ lấy giá lẻ ([Nhóm], `itemPrice`, PENDING).
- Lưu nháp (MSG-CM-25) giữ nguyên form, đưa id nháp lên URL. Gửi đơn: kiểm tra toàn bộ, hỏi xác nhận (MSG-CM-26), server cấp mã và đặt PENDING.
  Server báo vượt hạn mức (`CREDIT_APPROVAL_CONFIRMATION_REQUIRED`) → hỏi MSG-CM-34 rồi gửi lại với `creditApprovalConfirmed`. Huỷ có dữ liệu → MSG-CM-36.
- Luật nằm ở `constants/rxOrderRules.ts`; chuyển đổi form ↔ request ở `components/rxOrderFormState.ts`.

## PENDING

- **Chưa có trong entity BE** (FE + mock giữ tạm, BE cần thêm cột): thông số gọng (`frame`), nhuộm màu (`tint`), tên ảnh (`photoNames`),
  hướng đáy prism gộp `prismBase` (BE đang tách prismBaseIn/Out/Up/Down). Danh sách loại gọng và màu nhuộm đang cài trong `RxOrderFormPage.tsx`.
- Dịch vụ chưa lọc theo loại tròng / chiết suất (chưa có bảng ghép). Số ảnh / dung lượng ảnh chưa chốt (≤ 5 × 5 MB như ảnh lỗi).
- Mock chưa mô phỏng kiểm tra công nợ (GBR-CM-17) và chiết khấu Sales (GBR-CM-19); thời điểm cấp mã đơn chưa chốt (file 00).

## Mock

`services/mock/mockRxOrder.ts`: danh mục (`catalog` trong `data/mock-data.json`), `/dealers/me` (`dealers`), lưu nháp, gửi đơn; đơn tạo mới
lưu ở localStorage `ipoms.mock.rx-orders` (id từ 9001). `GET /rx-orders` của role thương mại gộp đơn mẫu sản xuất + đơn tạo mới (`mockProduction.listOrders`).
