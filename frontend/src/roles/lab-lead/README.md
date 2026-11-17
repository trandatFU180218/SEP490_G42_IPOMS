# Lab Leader (`LAB_LEAD`)

Đọc [README frontend](../../../README.md) trước khi sửa. Màn hình khai báo trong [routes.ts](routes.ts); bảng đầy đủ ở [roles/README.md](../README.md).
Nghiệp vụ, API, luật chưa chốt và dữ liệu mẫu nằm ở [domains/production](../../domains/production/README.md).

Đã làm (UC-LL-01): A1, A2, A3, A4 và các mục chưa chốt B2, B4, B5, B7.
Đã làm thêm: UC-LL-10 (Danh sách đơn), UC-LL-04/05/06/08 (Xử lý lỗi: Remake / Rework / Reject + nhật ký), log công đoạn có cờ làm nhanh.

- **UC-LL-08 – Xử lý tròng lỗi (DB V11 `lab_disposition`, 17/11):** hiện đề xuất của QC (`qc_recommendation`, chọn sẵn) và kết quả QC theo từng mắt. **Rework** chỉ về công đoạn 2 Surface hoặc 3 Hard Coat (bắt buộc chọn); các lần ghi công đoạn sau đó có nhãn "Làm lại" (`is_rework`), rồi QC1 (và in, QC2) chạy lại. **Remake**: phôi mới, JOB mới chạy lại theo công đoạn của đơn. **Loại**: bắt buộc lý do (≥ 20 ký tự). Tròng đã phủ AR chỉ được Remake hoặc Loại (GBR-CM-26).
Đã làm thêm: UC-LL-02 (chi tiết đơn + tiến độ), UC-LL-07 (chi tiết item/JOB, quyết định ngay khi FAIL), UC-LL-11 (thống kê thợ), UC-LL-12 (Warranty, nhóm chốt 10/11: QC đã chốt kết quả và mắt làm lại; Lab Leader chỉ duyệt sản xuất. Tab "Chờ duyệt sản xuất" (Free, hoặc Chargeable khi đại lý đồng ý giá chốt) → dialog Duyệt sản xuất: miễn phí dùng lại đơn gốc (≤ 1 tháng) hoặc đơn -BH, có phí tạo đơn mới mã thường → IN_PRODUCTION; tab "Đang sản xuất / Đã đóng". Không hiện giá, tên đại lý).
Backlog: UC-LL-09 (đánh giá thợ).

## Màn hình

| Path | Page | Ghi chú |
| --- | --- | --- |
| `/production` (menu "Duyệt kỹ thuật Lab", trang chủ) | `pages/LabWorkspacePage` | Tab **Lab Review Queue**, **Released Orders**, **Cancelled Orders Log** (`?tab=released` / `?tab=cancelled`). Hai tab sau tắt cùng `CANCEL_ENABLED` |
| `/production/orders/:orderId/setup` | `pages/OrderSetupPage` | Mở từ queue (Set up / Resume Review), không có menu |
| `/orders` (menu "Đơn hàng") | `pages/LabOrderListPage` | UC-LL-10, không giá, không tên đại lý |
| `/quality/disposition` (menu "Xử lý lỗi") | `pages/DefectDispositionPage` | Tab Chờ Lab quyết định / Chờ QC xác nhận / Nhật ký. `/quality/remakes`, `/quality/rework` mở nhật ký đã lọc. Quyết định trong `components/DispositionDialog` |
| `/production/stage-log` (menu "Log công đoạn") | `pages/StageLogPage` | Mặc định chỉ hiện công đoạn bị cờ làm nhanh (< ½ thời gian chuẩn) |

Component riêng của Lab: `components/ReviewQueueTable`, `ReleasedOrdersTable`, `CancelledOrdersTable`, `SetupItemCard`.
Các phần dùng lại được (dialog Waiting Blank / Cannot Produce / Cancel / Restore, ReasonField, BlankSelect, DiaField, OrderStageEditor…) ở `domains/production/components`.
Không màn hình nào của Lab hiển thị giá, chiết khấu, công nợ, mã số thuế hay tên đại lý (file 00 §2).

## Sidebar hiện tại

- **Đơn hàng** (`/orders`): `pages/LabOrderListPage` (UC-LL-10), không dùng màn đơn chung vì màn đó có giá và tên đại lý. Đọc dạng Lab của `GET /rx-orders`; ô KPI Chờ Lab duyệt / Đã phát lệnh lọc nhanh danh sách.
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
  - **Công đoạn của đơn** (rx_order_stage, GBR-LL-10, quyết định 15/11): chọn một lần cho cả đơn; công đoạn 1, 2, 3, 5 luôn có và khoá; công đoạn 4 AR Coat tick sẵn nếu lớp phủ có AR (`hasArCoat`, chỉ đọc; Coat One = 0), Lab Leader bỏ / tick được. Mỗi đơn chỉ 1 cặp tròng (file 00, 16/11) nên không còn cảnh báo lẫn lớp phủ. JOB làm lại đi theo công đoạn của đơn, không chọn lại.
  - **Hiển thị công đoạn:** 5 công đoạn của DB V11; dưới mỗi công đoạn là các bước (`production_step`): Surface kết thúc bằng QC1 (có nhuộm màu); Printing & Packing là in tròng → QC2 → đóng gói (đóng gói = Sẵn sàng giao, UC-WK-05).
  - **Thông tin đơn (V12, chỉ xem):** địa chỉ giao / liên hệ (`contactAddress`, trống = địa chỉ chi nhánh / trụ sở), ảnh sản phẩm, màu tráng gương của cặp tròng, prism 4 hướng B.I / B.O / B.U / B.D (cột Prism chỉ hiện khi có).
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
| 41001-179-KD001-2611-001 | Setup đầy đủ, Release. Thử JOB `LW-260401` (đang mở) để thấy lỗi 409 tại ô nhập |
| 41002-2611-002 | 2 cặp tròng; Coat One không có AR; gợi ý Dia 70 (không thông số gọng / Ultrathin) |
| 41001-182-2611-003 / …-004 | Waiting Blank: badge đỏ (quá hạn) / vàng; Update expected date, Resume Review; 0104 thiết kế FT |
| 41003-2611-005 | On Hold, không hiện trong queue |
| 41003-2611-006 | Tròng 1.74 chỉ có phôi chưa mã: trạng thái rỗng + 2 nút (B7) |
| 41001-179-2611-007 | Change request PENDING: banner khoá, không lưu được |
| 41002-2611-008 | Change request ACCEPTED: tô sáng trường đã đổi, giữ nháp cũ |
| 41003-KD001-2611-009 / …-010 | Tab Released: Cancel (In Process / Ready for Production) |
| 41002-2611-011 | Cancelled Orders Log: Restore In Process → Ready for Production |

Đăng nhập role khác (ví dụ `sales`) rồi mở thẳng `/production` → bị chuyển về 403.

- i18n: tên 5 công đoạn được dịch theo stageCode tại lúc render, gồm công đoạn của đơn, bảng JOB, modal hoàn thành, tìm kiếm và thông báo Start. Lỗi field Order Setup đã biết được chuyển sang key dịch; lỗi lạ dùng thông báo kiểm tra trường. Dữ liệu/ID/payload gốc giữ nguyên.
