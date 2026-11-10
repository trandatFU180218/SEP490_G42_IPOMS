# Cổng Dealer / Branch

Đối chiếu bản mẫu React v14 với Report 3 SRS v1.6. Dùng AppHeader, HeroUI và token của IPOMS. Hai loại tài khoản dùng cùng role DEALER, nhận diện Head Office bằng dealerId và branchId bằng null. Menu nằm cùng hàng với logo và tài khoản trên desktop. Trên màn nhỏ, menu xuống hàng và cuộn ngang. Tạo đơn RX luôn dùng nút chính màu xanh.

| Nhóm | Mục | Phạm vi |
| --- | --- | --- |
| Đơn RX | Danh sách, tạo, chi tiết và sửa đơn trả về | Head Office và Branch. Chi tiết là điểm vào cho thu hồi, theo dõi và bảo hành (UC-DE-01–04, UC-DE-13, UC-SL-11/16). |
| Danh mục tròng | Tra cứu tròng trước khi tạo đơn | Head Office và Branch (UC-DE-01, SRS III.3.3). |
| Chi nhánh | Danh sách và chi tiết chỉ xem | Head Office (UC-DE-06/07). |
| Tín dụng | Hạn mức, dư nợ và cảnh báo | Head Office (UC-DE-05). |
| Thanh toán | Danh sách, chi tiết, lịch sử và gửi chứng từ | Head Office (UC-DE-09–12). Chứng từ không tự tạo giao dịch hay thay đổi công nợ. |

Đã làm: **Danh sách đơn** và **Tạo đơn RX / tiếp tục nháp**, dùng chung cho Head Office và Branch (khác nhau ở chi nhánh, xem [domains/order/README.md](../../domains/order/README.md)). Các đường dẫn khác vẫn hiển thị khung đang phát triển. Cổng chặn Branch truy cập URL tài chính hoặc quản lý chi nhánh ngay cả khi nhập trực tiếp. Phạm vi từng bản ghi và giá bán phải được kiểm tra ở API khi triển khai chi tiết. Không dùng dữ liệu demo của prototype.

Form Tạo đơn RX đã có nút quay lại về Danh sách đơn. Màn chi tiết / sửa (chi tiết đơn, sửa đơn trả về, chi tiết chi nhánh, chi tiết thanh toán) **chưa có nút quay lại** vì chưa làm màn. Khi làm, truyền `back={{ to, label }}` cho `PageHeader` để có nút tròn ← ở góc trái, ngay dưới header (xem mục "Nút quay lại" trong [frontend/README.md](../../../README.md)).
