# Quy chuẩn UI chung

Đọc frontend/README.md trước khi sửa. Mọi role dùng cùng bộ token globals.css và HeroUI 3; giữ góc bo 4px.

| Thành phần | Quy tắc |
| --- | --- |
| PageHeader | Title Plus Jakarta Sans 600, body Inter 400, mô tả và actions xuống dòng trên mobile |
| Toolbar / work-panel | Bề mặt trắng đặc, viền mảnh, padding 16px, gap 12px; search bên trái, hành động nhóm bên phải |
| Button HeroUI | primary cho hành động chính; outline cho phụ; ghost cho tiện ích; danger-soft cho hủy; action-warning cho báo lỗi; không tự tô màu theo role |
| Kích thước | 40px thường, 32px trong bảng, 48px auth; label/button Inter 500; disabled xám, pending giữ trạng thái rõ |
| StatusBadge | neutral: nháp/chưa làm; info: đang xử lý; warning: đang chờ; success: hoàn tất; danger: lỗi/hủy. Luôn có chữ, icon hỗ trợ |
| DataTable | Trắng đặc, header nhạt, số tabular; table-actions gap 8px; giữ cột và cho cuộn ngang trên mobile |
| AppModal | Nền đặc, 4px, nhóm Hủy/primary căn cuối, giữ focus/validation |
| FeedbackNotice | Không render nội tuyến; gửi toast vào NotificationCenter dùng chung. eventKey là submittedAt/errorUpdatedAt hoặc số tăng theo lần thao tác |

Popup chỉ hiện một thanh ở đầu trang, tối đa 480px, không nhận pointer hay focus; màu xanh/đỏ có icon/chữ để phân biệt. Hiện rồi ẩn trong 3 giây, không xếp chồng. Children của FeedbackNotice chỉ dành cho hành động nghiệp vụ bắt buộc (ví dụ báo lỗi NG), không dùng nút Thử lại hoặc điều khiển trong popup.

Luồng form/API/role không thay đổi khi sửa giao diện. Dùng token semantic, không hardcode palette riêng trong role. Hover 160ms, popup 180ms vào/160ms ra; reduced-motion tắt chuyển động. Màn chưa triển khai giữ trang khung, không dựng KPI/dữ liệu giả.

## Mẫu bố cục cho màn danh sách và thao tác

Dùng bố cục đã chốt ở Trạm sản xuất làm mẫu cho các màn mới cùng loại, điều chỉnh nội dung theo nghiệp vụ:

- PageHeader gồm tiêu đề và mô tả; không thêm thẻ nhân viên “Đang làm việc” cạnh tiêu đề.
- Vùng nhập/thao tác chính tách rõ phía trên khi cần. Danh sách gom tiêu đề, số lượng thực tế, bộ lọc và bảng trong một surface trắng, viền mảnh, bo 4px.
- Search và bộ lọc ở đầu danh sách; thao tác theo lô có hàng riêng nếu nghiệp vụ hỗ trợ. Không thêm thao tác theo lô cho màn chưa có.
- Cột Thao tác luôn ở cuối, dùng `className: 'table-action-column'` trong DataTable. Các nút nằm trong `table-actions`, gom sát phải, gap 8px; không chừa ô trống cố định giữa nút chính/phụ và nút gỡ.
- Mã chính nổi bật, thông tin phụ nhỏ hơn; trạng thái dùng StatusBadge. Giữ dữ liệu đầy đủ, bảng cuộn ngang trên màn nhỏ.
- Tái dùng HeroUI, token và component chung; không sao chép nghiệp vụ hoặc import CSS của role Worker sang role khác.
