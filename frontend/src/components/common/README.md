# Quy chuẩn UI chung

Đọc frontend/README.md trước khi sửa (mục Quy chuẩn giao diện chung). Giao diện là HeroUI 3 mặc định; `styles/globals.css` chỉ ánh xạ tên token cũ sang token HeroUI và lo bố cục.
Panel theo bo góc / bóng của Card HeroUI; control theo HeroUI. Không gradient, không kính mờ, không CSS đè component HeroUI.

| Component | Quy tắc |
| --- | --- |
| `PageHeader` | `title` (Plus Jakarta Sans 600, 26px), `meta` (badge cạnh tiêu đề), `description`, `back` ({ to, label }): nút tròn màu xanh nhấn (`primary`) chỉ có icon ←, ở góc trên bên trái vùng nội dung, thẳng mép trái tiêu đề (`.page-back`), `label` là tên đọc màn hình và tooltip. `BackButton` dùng riêng được (trạng thái loading / lỗi), `actions` căn phải, xuống dòng trên mobile. Cách nội dung sau 24px |
| `StatStrip` / `StatTile` | 2–4 ô số thật (`value` từ query; `undefined` hiện "—"), `tone` tô chấm màu cạnh nhãn, `onPress` + `selected` để lọc nhanh. Không có số liệu thật thì không hiện |
| `FilterBar` (`Toolbar`) | Search (`SearchField`) và bộ lọc bên trái, `actions` bên phải; không card; cách dữ liệu 16px |
| `Section` | Panel đặc (như Card HeroUI): `title`, `description`, `actions`, `divided`, `flush` (bảng sát mép). Thay mọi `section` tự vẽ viền/bo |
| `DescriptionList` / `DescriptionItem` | Lưới nhãn (12px, chữ phụ) / giá trị (14px); `columns` 2–4, `wide` chiếm cả hàng |
| `DataTable` | Bảng HeroUI mặc định, `selectedKey` tô dòng đang mở (nền accent-soft), `onRowClick`, cột `actions` sát phải gap 8px (cột thao tác **luôn** đặt key `actions`); cột gồm nhiều badge (mã đơn + nhãn, trạng thái + ngày dự kiến) đặt `wrap: true` để badge xuống dòng thay vì làm bảng rộng ra; khi bảng hẹp hơn 1100px ô bảng gọn lại và cột `actions` ghim ở mép phải trong lúc các cột khác cuộn ngang; skeleton khi tải, trống nằm trong vùng nhìn thấy. Dưới 640px tự chuyển thành danh sách: cột đầu là tiêu đề, các cột khác thành nhãn/giá trị 2 cột, `actions` ở cuối |
| `RowActions` | Ô thao tác của dòng: tối đa 1 nút chính + 1 nút phụ hiển thị, còn lại vào menu "⋯" (`menu`: id, label, icon, onAction, `danger` xếp cuối, chữ đỏ, vẫn phải mở xác nhận). Dùng khi một dòng có ≥ 3 thao tác |
| `DateInput` | Ô ngày DD/MM/YYYY cho cả hai ngôn ngữ (HeroUI DateField, locale từ UiProvider), giá trị vào/ra là chuỗi ISO `yyyy-MM-dd`; `min`, `isInvalid`, `errorMessage`, `compactLabel` cho thanh lọc. Không dùng `<input type="date">` |
| `PowerTable` | SPH/CYL/AXIS/ADD theo mắt (định dạng GBR-CM-13), `highlight` mắt cần chú ý, `showQuantity`, `extra` cột thêm |
| `DetailPanel` | HeroUI Drawer phải (`md` 560px, `lg` 720px; toàn màn trên điện thoại) cho chi tiết + form quyết định; giữ focus trap, Escape, bấm ngoài |
| `AppModal` | Xác nhận và form ngắn; nền đặc, nút Hủy (outline) + primary căn phải |
| Button HeroUI | primary: hành động chính; secondary / outline: phụ; ghost: tiện ích; danger / danger-soft: phá huỷ; `action-warning`: báo lỗi tròng. Kích thước mặc định HeroUI, `size="sm"` trong bảng, ≥ 48px ở trạm cảm ứng |
| `Tabs` HeroUI | Kiểu mặc định của HeroUI, không thêm class màu/nền. Trên điện thoại nhãn không xuống dòng, danh sách tab cuộn ngang |
| `OrderCodeLabel` / `OrderFlags` | Mã đơn đậm (tabular) + nhãn chữ có icon: "Sắp đến ngày giao" (`isDueSoon`, PENDING tiêu chí) và "Bảo hành" cho đơn "-BH" (PENDING). Truyền `priority` / `dueDate` nếu response có; không chỉ dựa vào màu. Dùng ở mọi màn Lab Leader / Worker / QC hiện mã đơn |
| `StatusBadge` | HeroUI `Chip` soft; tone → `color`: neutral → default, info → accent, success, warning, danger. Luôn có chữ |
| `StatusText` | Cùng tone với `StatusBadge` nhưng chỉ đổi màu chữ, không nền. Dùng cho lựa chọn trong dropdown lọc trạng thái |
| `EmptyState` | Icon trong ô xanh nhạt + tiêu đề + mô tả + action; `appearance="plain"` cho trang khung |
| `Pagination` | Tổng bản ghi trái; trước / trang / sau trong một nhóm viền phải |
| `FeedbackNotice` | Không render nội tuyến; gửi toast vào `NotificationCenter` (đầu trang, tự ẩn sau 3 giây, một toast một lúc). `eventKey` là submittedAt/errorUpdatedAt hoặc số tăng theo lần thao tác |

Class dùng chung trong `globals.css`: `.split-layout` (+ `__aside`, `--wide-aside`) cho 2 cột ≥ 1280px; `.sticky-actions` thanh thao tác dính đáy;
`.form-actions`, `.table-actions`, `.toolbar-actions`; Màn trạm: `styles/station.css` (`station-capture`, `station-worklist`…).

Luồng form/API/role không thay đổi khi sửa giao diện. Không hardcode màu theo role, không thêm card lồng card, không dựng KPI/dữ liệu giả.

## Animate UI và chuyển động

- `@animate-ui/react` + `motion`; AnimateUIProvider/MotionConfig ở UiProvider theo tùy chọn reduced-motion của thiết bị.
- `MotionSurface` (Fade primitive, fade + dịch 6px trong 200ms; `distance={0}` chỉ fade) bọc trực tiếp một phần tử HTML qua asChild. Đã dùng trong PageHeader, StatStrip, FilterBar, DataTable, nội dung AppModal.
- Không gắn key theo dữ liệu tìm kiếm để chạy lại cả bảng; không animation từng dòng hay stagger bảng; không bounce/tilt/glow liên tục.
- Reduced-motion tắt dịch chuyển và transition mới; toast vẫn tự ẩn sau 3 giây.

Tài liệu: [Animate UI React](https://animate-ui.com/docs/react), [Fade primitive](https://animate-ui.com/docs/primitives/animate-ui/fade).
