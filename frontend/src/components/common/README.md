# Quy chuẩn UI chung

Đọc frontend/README.md trước khi sửa. Mọi role dùng cùng bộ token globals.css và HeroUI 3; giữ góc bo 4px.

| Thành phần | Quy tắc |
| --- | --- |
| PageHeader | Title Plus Jakarta Sans 600, body Inter 400, mô tả và actions xuống dòng trên mobile |
| Toolbar / work-panel | Toolbar mặc định không card, gap 12px; search bên trái, hành động bên phải. work-panel chỉ dùng khi cần surface riêng cho thao tác |
| Button HeroUI | primary cho hành động chính; outline cho phụ; ghost cho tiện ích; danger-soft cho thao tác phá hủy; hủy form dùng outline; action-warning cho báo lỗi; không tự tô màu theo role |
| Kích thước | 40px thường, 32px trong bảng, 48px auth; label/button Inter 500; disabled xám, pending giữ trạng thái rõ |
| Chữ trong form | Giá trị Input/InputGroup/TextArea/Select dùng foreground `#0F172A` cả lúc focus và autofill; focus chỉ đổi viền/ring xanh. Placeholder/disabled giữ màu phụ, lỗi validation giữ màu semantic |
| StatusBadge | neutral: nháp/chưa làm; info: đang xử lý; warning: đang chờ; success: hoàn tất; danger: lỗi/hủy. Luôn có chữ, icon hỗ trợ |
| DataTable | Một surface trắng, header nhạt, chỉ divider ngang; không card con hoặc bo từng dòng. Số tabular; cột actions tự căn phải, gap 8px; giữ cột và cuộn ngang trên mobile |
| AppModal | Nền đặc, 4px, nhóm Hủy/primary căn cuối, giữ focus/validation |
| FeedbackNotice | Không render nội tuyến; gửi toast vào NotificationCenter dùng chung. eventKey là submittedAt/errorUpdatedAt hoặc số tăng theo lần thao tác |

Popup chỉ hiện một thanh ở đầu trang, tối đa 480px, không nhận pointer hay focus; màu xanh/đỏ có icon/chữ để phân biệt. Hiện rồi ẩn trong 3 giây, không xếp chồng. Children của FeedbackNotice chỉ dành cho hành động nghiệp vụ bắt buộc (ví dụ báo lỗi NG), không dùng nút Thử lại hoặc điều khiển trong popup.

Luồng form/API/role không thay đổi khi sửa giao diện. Dùng token semantic, không hardcode palette riêng trong role. Hover 160ms, popup 180ms vào/160ms ra; reduced-motion tắt chuyển động. Màn chưa triển khai giữ trang khung, không dựng KPI/dữ liệu giả.

## Mẫu bố cục cho màn danh sách và thao tác

### Khoảng cách và thứ tự

| Phần | Quy tắc triển khai |
| --- | --- |
| Lề nội dung | `workspace-content` do layout quản lý: mobile 16px ngang/24px dọc, tablet 24px, desktop 32px; màn con không thêm lề trang thứ hai |
| Tiêu đề | PageHeader, cách nội dung kế tiếp 24px; mô tả ngắn, không card bao ngoài |
| Nhóm dữ liệu/form | Gap 24px giữa nhóm, 12–16px giữa control liên quan; không tạo khoảng trống tùy ý theo role |
| Hành động | `form-actions`: gap 12px, căn phải, tự xuống dòng trên mobile; bảng dùng `table-actions` gap 8px và cột actions ở cuối |
| Phân trang | Pagination dưới bảng, cách 16px; tổng bản ghi trái, điều khiển phải; nút icon 44px và có nhãn truy cập |
| Tablet ở trạm | Vùng bấm thao tác JOB tối thiểu 44px trên thiết bị cảm ứng; bảng vẫn cuộn ngang và giữ đủ dữ liệu |

Không đổi thứ tự nghiệp vụ/validation để khớp mẫu. Màn nhập nhiều dữ liệu giữ nhóm form nền đặc; màn thông tin không cần card khi đã có khoảng cách và divider.

Dùng bố cục đã chốt ở Trạm sản xuất làm mẫu cho các màn mới cùng loại, điều chỉnh nội dung theo nghiệp vụ:

- PageHeader gồm tiêu đề và mô tả; không thêm thẻ nhân viên “Đang làm việc” cạnh tiêu đề.
- Vùng nhập/thao tác chính tách rõ phía trên khi cần. Bộ lọc đứng riêng không bọc card; bảng giữ một surface trắng, viền mảnh, bo 4px. Danh sách có tiêu đề/số lượng/thao tác theo lô có thể gom trong cùng surface, không thêm card con.
- Search và bộ lọc ở đầu danh sách; thao tác theo lô có hàng riêng nếu nghiệp vụ hỗ trợ. Không thêm thao tác theo lô cho màn chưa có.
- Cột Thao tác luôn ở cuối, dùng `className: 'table-action-column'` trong DataTable. Các nút nằm trong `table-actions`, gom sát phải, gap 8px; không chừa ô trống cố định giữa nút chính/phụ và nút gỡ.
- Mã chính nổi bật, thông tin phụ nhỏ hơn; trạng thái dùng StatusBadge. Giữ dữ liệu đầy đủ, bảng cuộn ngang trên màn nhỏ.
- Tái dùng HeroUI, token và component chung; không sao chép nghiệp vụ hoặc import CSS của role Worker sang role khác.

- Dùng `SearchField` cho ô tìm kiếm trong `Toolbar` hoặc hàng lọc. Component thống nhất icon, khoảng cách và nhãn truy cập, còn mỗi màn quản lý giá trị và lọc dữ liệu.
- Trạng thái rỗng của `DataTable` nằm trong vùng nhìn thấy của bảng, kể cả khi cột rộng hơn màn hình.

## Giảm card thừa

- Dùng khoảng cách, tiêu đề và divider cho thông tin ngắn/bộ lọc; không tạo một card cho mỗi dòng hoặc mỗi nhóm nút.
- Giữ nền đặc cho bảng dữ liệu, form nhiều trường, từng cặp tròng trong Order Setup và thanh xác nhận cố định. Không giảm độ rõ của dữ liệu để tăng glass.
- DataTable bỏ lớp padding/card bên trong mặc định của HeroUI; không bỏ cột hay thay dữ liệu. Cột định danh là row header thay cho cột checkbox. Bảng RX có nền đặc, số căn phải và header/nhãn mắt nhẹ.

## Animate UI và chuyển động

- Dùng `@animate-ui/react` + `motion`; AnimateUIProvider/MotionConfig tại UiProvider theo tùy chọn reduced-motion của thiết bị.
- `MotionSurface` dùng Fade primitive chính thức của Animate UI, fade kết hợp dịch 6px trong 200ms; `distance={0}` chỉ fade. Áp trực tiếp lên một phần tử HTML qua asChild, không thêm container hay đổi bố cục.
- PageHeader, Toolbar, DataTable và nội dung AppModal đã dùng hiệu ứng chung; StatusBadge fade khi đổi nhóm trạng thái. Vùng quét JOB Worker cũng dùng cùng MotionSurface.
- Không gắn key theo dữ liệu tìm kiếm/lần refetch để chạy lại cả bảng; không remount form khi đổi ngôn ngữ hay reduced-motion. Không chạy animation từng dòng hoặc stagger bảng nghiệp vụ.
- Nút HeroUI thu nhẹ khi bấm; disabled/pending giữ nguyên. Modal, select và sidebar giữ cơ chế focus/keyboard/đóng mở sẵn có; không lồng animation thay thế lên cùng phần tử đang có hiệu ứng.
- Reduced-motion tắt dịch chuyển và thời gian hiệu ứng mới. Popup vẫn giữ tổng thời gian 3 giây; hiệu ứng vào/ra hiện tại không đổi.
- Màn mới tái dùng component chung trước; khi cần hiệu ứng riêng, bọc phần tử HTML bằng MotionSurface. Không chạy CLI chuyển toàn bộ HeroUI sang Radix/shadcn, không thêm hiệu ứng bounce/tilt/glow liên tục.

Tài liệu: [Animate UI React](https://animate-ui.com/docs/react), [Fade primitive](https://animate-ui.com/docs/primitives/animate-ui/fade).
