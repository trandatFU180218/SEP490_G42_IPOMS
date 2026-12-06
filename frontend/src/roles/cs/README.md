# CS (Customer Service)

Màn hình khai báo trong [routes.ts](routes.ts). Nghiệp vụ: `docs/business/00-quyet-dinh-moi-nhat.md`, `06-cs.md` (UC-CS-01…14).
API: [API Catalog](../../../../docs/api-catalog.md) mục order, delivery, warranty.

| Màn | Path | File | UC |
| --- | --- | --- | --- |
| Đơn hàng | `/orders` | `domains/order/pages/OrderListPage` | UC-CS-09, 13 |
| Chi tiết đơn + thao tác | `/orders/:orderId` | `pages/CsOrderDetailPage` | UC-CS-01, 03, 04/05, 08, 10, 12; đổi đơn (thay UC-CS-02) |
| Xem trước bản in | `/orders/print?ids=` | `domains/order/pages/OrderPrintPage` | UC-CS-13 |
| Quản lý giao hàng | `/shipping` | `pages/DeliveryManagementPage` | UC-CS-08, 03 |
| Yêu cầu / phiếu bảo hành | `/warranties/requests`, `/warranties`, `/warranties/:ticketId` | `pages/WarrantyRequestQueuePage`, `WarrantyTicketListPage`, `WarrantyTicketDetailPage` (+ `components/WarrantyRequestPanel`, `ChargeableReworkDialog`…; luật ở `domains/warranty/constants/warrantyPolicy.ts`) | UC-CS-04…07, 11, 14 |
| Tra cứu tròng kính và phôi | `/catalog/lookup` | `domains/catalog/pages/LensBlankLookupPage` (dùng chung) | UC-DR-09 |

## Luồng đơn

- **Danh sách (UC-CS-09):** đơn đã gửi tới nhà máy, **bỏ đơn còn cờ giữ đơn** (GBR-CM-20), **không có giá** (UC-CS-09, GBR-CM-25), có tên đại lý / chi nhánh
  như mô tả UC (người dùng chốt 15/11). 4 ô việc cần làm (Chờ tiếp nhận, Chờ phôi, Đang sản xuất, Sẵn sàng giao) bấm để lọc; nút "Có yêu cầu đổi đơn";
  nhãn "Đang chờ duyệt đổi đơn", "Không sản xuất được", ngày phôi dự kiến. Tích đơn để **In**, **Xuất Excel** theo bộ lọc (≤ 10.000 dòng, GBR-CS-04).
- **Chi tiết (UC-CS-10)** hiện một thao tác chính theo trạng thái:
  - Có yêu cầu đổi đơn chờ: Chấp nhận (chỉ khi Chờ tiếp nhận / Đã tiếp nhận / Chờ phôi, người dùng chốt 15/11 // PENDING) hoặc Từ chối (lý do).
    "Recall" của UC-CS-02 đã thay bằng yêu cầu đổi đơn (file 00 §2).
  - Chờ tiếp nhận: Nhận đơn → Đã tiếp nhận, vào hàng Lab Leader; Trả đơn (lý do) → Trả lại để làm rõ (UC-CS-01).
  - Đã tiếp nhận + Không sản xuất được: Từ chối (lý do của Lab Leader, ghi chú tuỳ chọn); Chờ phôi: Từ chối (lý do bắt buộc) (UC-CS-12).
  - Sẵn sàng giao / Đang giao còn cặp chưa gửi: Ghi đang giao (chọn cặp, shipper + mã vận đơn hoặc Sales giao) (UC-CS-08).
  - Lần giao chưa có kết quả: Ghi kết quả (thành công: ≥ 1 ảnh + ngày giờ; thất bại: lý do) (UC-CS-03). Giao đủ mọi cặp → Giao thành công + tự tạo ticket bảo hành.
  - Giao thành công chưa có ticket: Tạo ticket bảo hành; đã có ticket: Xem ticket (UC-CS-04/05). Luôn có "Xem bản in".
- 409 (đơn hoặc yêu cầu đã đổi trạng thái) → toast MSG-CS-04 / MSG-CS-05 và màn tải lại.

## Kiểm tra

FE không còn mock (03/12). Thử với BE chạy ở máy và DB demo: cách dựng và tài khoản mẫu ở
[docs/db/README.md](../../../../docs/db/README.md); bản đồ màn / API ở [docs/code-map.md](../../../../docs/code-map.md).
