# Cổng Dealer / Branch

Đối chiếu bản mẫu React v14 với Report 3 SRS v1.6. Dùng AppHeader, HeroUI và token của IPOMS. Hai loại tài khoản dùng cùng role DEALER, nhận diện Head Office bằng dealerId và branchId bằng null. Menu nằm giữa logo và tài khoản trên một hàng; dưới 1440px thu vào nút ba gạch. Tạo đơn RX cùng kiểu điều hướng với các mục khác; không nền xanh cố định, không nút quay lại. Header không có dropdown ngôn ngữ; đổi ở Tài khoản.

| Nhóm | Mục | Phạm vi |
| --- | --- | --- |
| Đơn RX | Danh sách, tạo, chi tiết và sửa đơn trả về | Head Office và Branch. Chi tiết là điểm vào cho thu hồi, theo dõi và bảo hành (UC-DE-01–04, UC-DE-13, UC-SL-11/16). |
| Danh mục tròng | Tra cứu tròng trước khi tạo đơn | Head Office và Branch (UC-DE-01, SRS III.3.3). |
| Chi nhánh | Danh sách và chi tiết chỉ xem | Head Office (UC-DE-06/07). |
| Tín dụng | Hạn mức, dư nợ và cảnh báo | Head Office (UC-DE-05). |
| Thanh toán | Danh sách, chi tiết, lịch sử | Head Office (UC-DE-09, 10, 12). UC-DE-11 (gửi chứng từ / Pay) **Backlog**: không có màn, không có nút. |

Đã làm đủ các màn (12/11/2026), giao diện theo thiết kế hiện hành, nghiệp vụ đối chiếu file 00 > ghi chú ⚠ > Report 3:

| Màn | Route | File | Ai dùng |
| --- | --- | --- | --- |
| Danh sách đơn, tạo đơn / nháp | `/orders`, `/orders/new` | domains/order | Head Office + Branch |
| Chi tiết đơn, sửa đơn trả về, yêu cầu đổi đơn | `/orders/:id`, `/orders/:id/edit`, `/orders/:id/change` | domains/order | Head Office + Branch |
| Danh mục tròng kính | `/dealer/catalog` | roles/dealer `LensCatalogPage` | Head Office + Branch |
| Chi nhánh | `/dealer/branches` | roles/dealer `BranchListPage` | Head Office |
| Chi tiết chi nhánh (3 tab) | `/dealer/branches/:id` | roles/dealer `BranchDetailPage` (ghép dealer + order) | Head Office |
| Tình trạng tín dụng | `/dealer/credit` | roles/dealer `CreditStatusPage` (ghép dealer + finance) | Head Office |
| Yêu cầu thanh toán, chi tiết (CR-07, chỉ xem) | `/dealer/payments`, `/dealer/payments/:id` | roles/dealer `PaymentListPage`, `PaymentDetailPage` (dùng domains/finance) | Head Office |

Quyết định nghiệp vụ đã áp: giữ **Recall** (UC-DE-03, nhóm chốt 25/11); thanh toán theo **Report 3 CR-07** (Sales tạo yêu cầu, nộp chứng từ; đại lý chỉ xem 4 trạng thái, không thấy chứng từ / lý do, GBR-DE-09; bỏ màn Lịch sử thanh toán UC-DE-12 vì CR-07 không còn spec); chi tiết đơn có mục Bảo hành (gửi / xem / huỷ yêu cầu, UC-SL-11/16); thanh toán **không phân bổ theo đơn** nên tab Tổng hợp đơn của chi nhánh không có "đã thanh toán" (GBR-CM-25 thắng GBR-DE-07); công nợ chỉ hiển thị, do server tính (GBR-DE-05). **CHƯA BIẾT** (để cờ / PENDING): số tài khoản ngân hàng nhà máy thật (API `GET /settings/factory-bank-account`, mock dùng số mẫu), trạng thái được phép đổi đơn (`constants/orderRules.ts`). Branch vào URL tài chính / chi nhánh bị chặn (route `headOfficeOnly`, API 403). Nút quay lại: chi tiết đơn, chi tiết chi nhánh, chi tiết thanh toán (về đúng màn đã mở nó), sửa / đổi đơn (về chi tiết đơn).

Form đặt đơn cập nhật 11/11/2026: bố cục I–VIII, cascade và luật validate/dịch vụ theo `D:/Zenoptic`; style HeroUI của IPOMS. Đã bỏ tìm tên/mã và chọn nhanh tròng. Cả Head Office/Branch dùng cùng màn. Chi tiết, khác biệt với spec cũ và phạm vi mock xem [Orders](../../domains/order/README.md).
