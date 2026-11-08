# Lab Leader (`LAB_LEAD`)

Đọc [README frontend](../../../README.md) trước khi sửa. Màn hình khai báo trong [routes.ts](routes.ts); bảng đầy đủ ở [roles/README.md](../README.md).
Nghiệp vụ, API, luật chưa chốt và dữ liệu mẫu nằm ở [domains/production](../../domains/production/README.md).

Đã làm (UC-LL-01): A1, A2, A3, A4 và các mục chưa chốt B2, B4, B5, B7.
Chưa làm: Remake/Rework, Worker Statistics, Warranty, Flagged scans, theo dõi sản xuất (UC-LL-07/10).

## Màn hình

| Path | Page | Ghi chú |
| --- | --- | --- |
| `/production` (menu "Duyệt kỹ thuật Lab", trang chủ) | `pages/LabWorkspacePage` | Tab **Lab Review Queue**, **Released Orders**, **Cancelled Orders Log** (`?tab=released` / `?tab=cancelled`). Hai tab sau tắt cùng `CANCEL_ENABLED` |
| `/production/orders/:orderId/setup` | `pages/OrderSetupPage` | Mở từ queue (Set up / Resume Review), không có menu |

Component riêng của Lab: `components/ReviewQueueTable`, `ReleasedOrdersTable`, `CancelledOrdersTable`, `SetupItemCard`.
Các phần dùng lại được (dialog Waiting Blank / Cannot Produce / Cancel / Restore, ReasonField, BlankSelect, DiaField, RouteEditor…) ở `domains/production/components`.
Không màn hình nào của Lab hiển thị giá, chiết khấu, công nợ hay mã số thuế.

## Sidebar hiện tại

- **Đơn hàng** (`/orders`): màn danh sách dùng chung đã có code; mock danh sách chung chưa hỗ trợ đầy đủ.
- **Duyệt kỹ thuật Lab** (`/production`, trang chủ): hàng chờ duyệt, đơn đã phát lệnh và nhật ký đơn đã hủy; hai tab sau theo CANCEL_ENABLED.
- Luồng: Duyệt kỹ thuật Lab → Set up/Resume Review → Order Setup → lưu nháp, phát lệnh, ghi nhận chờ phôi hoặc báo không sản xuất được → quay lại hàng chờ.
- Order Setup không là mục riêng trên sidebar. Tài khoản/đăng xuất giữ ở đáy.
- Chưa hiện menu: Chi tiết JOB, Xử lý lỗi, Remake, Rework, Phiếu bảo hành, các báo cáo và Tra cứu. Các route đã khai báo vẫn giữ quyền truy cập hiện có; thêm lại nav khi có màn hình thực tế, không chỉ trang khung.

## Luồng thao tác

- **A1 – Queue:**
  - chỉ đơn `RECEIVED` và `WAITING_BLANK`, gửi `onHold=false` để server bỏ đơn còn cờ On Hold;
  - Waiting Blank có badge ngày dự kiến, chuyển đỏ khi quá ngày;
  - đơn đã báo Cannot produce chỉ hiện nhãn và nút Cancel, chờ CS xử lý.
- **A2 – Order Setup:** mỗi item là một cặp tròng, tương ứng một JOB.
  - **Số JOB LensWare:** bắt buộc. FE báo trùng giữa các item trong đơn; trùng với JOB đang mở do server báo lỗi 409, FE hiện lỗi tại ô nhập.
  - **Phôi:** chỉ chọn trong danh sách gợi ý theo tròng, không nhập tự do.
  - **Base:** sửa được; khác base trên đơn thì bắt buộc nhập lý do.
  - **Tuyến:** gợi ý theo lớp phủ (Coat One bỏ AR, lớp phủ khác đủ 5 công đoạn); Lab Leader được bật/tắt công đoạn.
  - **Hiển thị công đoạn:** Surface kết thúc bằng QC1, có nhuộm màu; Printing & Packing là in tròng → QC2 → đóng gói.
  - **Save draft:** không đổi trạng thái.
  - **Release:** chỉ bật khi mọi item hợp lệ, có modal xác nhận; xong thì đơn thành Ready for Production (`WAITING_FOR_PROCESS`).
- **A3 – Waiting Blank:**
  - Ngày dự kiến bắt buộc, ≥ hôm nay (giờ Asia/Ho_Chi_Minh); ghi chú ≤ 255 ký tự, có bộ đếm.
  - Không ghi việc đại lý đồng ý chờ.
  - "Update expected date" dùng lại dialog này; "Resume Review" mở lại Order Setup.
- **A4 – Cannot Produce:**
  - Lý do bắt buộc (≤ 255, có bộ đếm), danh mục lý do tuỳ chọn.
  - Trạng thái đơn không đổi, đơn chỉ mang nhãn. Lab không Reject.

## Kiểm tra (`npm run dev:mock`, đăng nhập `lablead` / PIN `1234`)

| Đơn | Kiểm tra |
| --- | --- |
| RX-2611-0101 | Setup đầy đủ, Release. Thử JOB `LW-260401` (đang mở) để thấy lỗi 409 tại ô nhập |
| RX-2611-0102 | 2 cặp tròng; Coat One không có AR; gợi ý Dia 70 (không thông số gọng / Ultrathin) |
| RX-2611-0103 / 0104 | Waiting Blank: badge đỏ (quá hạn) / vàng; Update expected date, Resume Review; 0104 thiết kế FT |
| RX-2611-0105 | On Hold, không hiện trong queue |
| RX-2611-0106 | Tròng 1.74 chỉ có phôi chưa mã: trạng thái rỗng + 2 nút (B7) |
| RX-2611-0107 | Change request PENDING: banner khoá, không lưu được |
| RX-2611-0108 | Change request ACCEPTED: tô sáng trường đã đổi, giữ nháp cũ |
| RX-2611-0109 / 0110 | Tab Released: Cancel (In Process / Ready for Production) |
| RX-2611-0111 | Cancelled Orders Log: Restore In Process → Ready for Production |

Đăng nhập role khác (ví dụ `sales`) rồi mở thẳng `/production` → bị chuyển về 403.

- i18n: tên 5 công đoạn được dịch theo stageCode tại lúc render, gồm tuyến, bảng JOB, modal hoàn thành, tìm kiếm và thông báo Start. Lỗi field Order Setup đã biết được chuyển sang key dịch; lỗi lạ dùng thông báo kiểm tra trường. Dữ liệu/ID/payload gốc giữ nguyên.
