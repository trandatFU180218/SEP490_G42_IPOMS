# Sales

Màn hình của role `SALES` theo Report 3 UC-SL-01…17. Thanh toán theo **CR-07 (Payment Request)**, người dùng chọn 12/11/2026 thay cho mô hình "giao dịch" của file 00 §6. Giao diện theo thiết kế hiện hành (`styles/reference.css`).

Phạm vi dữ liệu: chỉ các đại lý **đang được giao** cho Sales (GBR-SL-01, `employee_has_dealer.end_time is null`). Server kiểm lại ở mọi API; đại lý không được giao trả 404 (MSG-CM-24) khi đọc, 403 khi ghi (MSG-CM-23).

| Màn | Route | File | UC |
| --- | --- | --- | --- |
| Đại lý của tôi | `/dealers` | `pages/SalesDealerListPage` | UC-SL-01 |
| Chi tiết đại lý (Thông tin / Chi nhánh / Đề xuất) | `/dealers/:dealerId` | `pages/SalesDealerDetailPage`, `components/CreateBranchDialog`, `components/DealerRequestsTab` | UC-SL-02, UC-SL-04 |
| Tạo tài khoản đại lý | `/dealers/new` | `pages/CreateDealerPage` | UC-SL-03 |
| Công nợ đại lý, chi tiết công nợ | `/finance/debts`, `/finance/debts/:dealerId` | `pages/DebtListPage`, `pages/DebtDetailPage` | UC-SL-05, UC-SL-06 |
| Yêu cầu thanh toán: danh sách, tạo, chi tiết, nộp chứng từ, huỷ | `/finance/payments`, `/new`, `/:requestId` | `pages/PaymentRequestListPage`, `CreatePaymentRequestPage`, `PaymentRequestDetailPage`, `components/SubmitEvidenceDialog`, `components/CancelPaymentRequestDialog` | UC-SL-07…10, UC-SL-17 |
| Đề xuất tăng hạn mức, đề xuất chiết khấu | `/dealers/:dealerId/credit-limit-request`, `/discount-request` | `pages/CreditLimitRequestPage`, `pages/DiscountRequestPage` (luật nhập ở `domains/dealer/utils/termsValidation.ts`) | UC-SL-12, UC-SL-14 |
| Chi tiết đề xuất | `/finance/credit-requests/:id`, `/finance/discount-requests/:id` | `pages/SalesApprovalRequestDetailPage` | UC-SL-13, UC-SL-15 |
| Tạo đơn RX / nháp / sửa đơn bị trả / yêu cầu đổi đơn | `/orders/new`, `/orders/:orderId/edit`, `/orders/:orderId/change` | `pages/SalesOrderFormPage` (chọn đại lý + form RX dùng chung với Dealer, giá kinh doanh: chiết khấu %, tự nhập tổng tiền; > 65% cần lý do và Giám đốc duyệt; hàng tặng tạm ẩn, `GIFT_ORDER_ENABLED = false`) | UC-DE-01 flow 1.1, UC-DE-13 |
| Chi tiết đơn + mục Bảo hành | `/orders/:orderId` | `pages/SalesOrderDetailPage` (ghép `domains/order` + `domains/warranty`) | UC-DE-02, UC-SL-11 |
| Chi tiết yêu cầu bảo hành | `/orders/:orderId/warranty-requests/:requestId` | `domains/warranty/pages/WarrantyRequestViewPage` (dùng chung với Dealer) | UC-SL-16 |

Không có menu riêng cho đề xuất và yêu cầu bảo hành: Report 3 không có UC danh sách, xem trong tab Đề xuất của chi tiết đại lý và trong chi tiết đơn.

## Chưa làm / PENDING

- Đặt đơn: yêu cầu đổi đơn có chiết khấu vượt 65% bị chặn (chưa có quy định duyệt).
- Lịch sử công nợ các kỳ trước (UC-SL-06 "View history"): CR-07 không còn spec.
- Cấp mặc định, hạn mức từng cấp A/B/C và số tài khoản ngân hàng nhà máy: CHƯA BIẾT (file 00 §6).
- Gửi lại thông tin đăng nhập (MSG-SL-08 nhắc "gửi lại từ Chi tiết đại lý"): chưa có UC / API.

## Kiểm tra

FE không còn mock (03/12). Thử với BE chạy ở máy và DB demo: cách dựng và tài khoản mẫu ở
[docs/db/README.md](../../../../docs/db/README.md); bản đồ màn / API ở [docs/code-map.md](../../../../docs/code-map.md).
