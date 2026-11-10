# Quy chuẩn UI chung

Đọc frontend/README.md trước khi sửa (mục Quy chuẩn giao diện chung). Mọi role dùng cùng token trong `styles/globals.css`, HeroUI 3 và các component dưới đây.
Panel 8px, control 6px; màn đăng nhập giữ thiết kế riêng.

| Component | Quy tắc |
| --- | --- |
| `PageHeader` | `title` (Plus Jakarta Sans 600, 26px), `meta` (badge cạnh tiêu đề), `description`, `back` ({ to, label }), `actions` căn phải, xuống dòng trên mobile. Cách nội dung sau 24px |
| `StatStrip` / `StatTile` | 2–4 ô số thật (`value` từ query; `undefined` hiện "—"), `tone` tô vạch trái, `onPress` + `selected` để lọc nhanh. Không có số liệu thật thì không hiện |
| `FilterBar` (`Toolbar`) | Search (`SearchField`) và bộ lọc bên trái, `actions` bên phải; không card; cách dữ liệu 16px |
| `Section` | Panel đặc 8px: `title`, `description`, `actions`, `divided`, `flush` (bảng sát mép). Thay mọi `section` tự vẽ viền/bo |
| `DescriptionList` / `DescriptionItem` | Lưới nhãn (12px, chữ phụ) / giá trị (14px); `columns` 2–4, `wide` chiếm cả hàng |
| `DataTable` | Một surface 8px, header nhạt 12px, chỉ divider ngang, hover xanh nhạt, `selectedKey` tô dòng đang mở (vạch trái primary), `onRowClick`, cột `actions` sát phải gap 8px; skeleton khi tải, trống nằm trong vùng nhìn thấy |
| `PowerTable` | SPH/CYL/AXIS/ADD theo mắt (định dạng GBR-CM-13), `highlight` mắt cần chú ý, `showQuantity`, `extra` cột thêm |
| `DetailPanel` | HeroUI Drawer phải (`md` 560px, `lg` 720px; toàn màn trên điện thoại) cho chi tiết + form quyết định; giữ focus trap, Escape, bấm ngoài |
| `AppModal` | Xác nhận và form ngắn; nền đặc, nút Hủy (outline) + primary căn phải |
| Button HeroUI | primary: hành động chính; outline: phụ, hủy form; ghost: tiện ích; danger / danger-soft: phá huỷ; `action-warning`: báo lỗi tròng. 40px, 32px trong bảng (`size="sm"`), 48px+ ở trạm cảm ứng |
| `Tabs` HeroUI | Dạng gạch chân cho mọi màn (style chung trong `globals.css`): nền trong suốt, viền đáy cả hàng, tab chọn chữ primary 600 + vạch 2px. Không thêm class màu/nền riêng cho `Tabs.Tab` |
| `OrderCodeLabel` / `OrderFlags` | Mã đơn đậm (tabular) + nhãn chữ có icon: "Sắp đến ngày giao" (`isDueSoon`, PENDING tiêu chí) và "Bảo hành" cho đơn "-BH" (PENDING). Truyền `priority` / `dueDate` nếu response có; không chỉ dựa vào màu. Dùng ở mọi màn Lab Leader / Worker / QC hiện mã đơn |
| `StatusBadge` | Viên tròn; neutral: nháp/chưa làm; info: đang xử lý; warning: đang chờ; success: hoàn tất; danger: lỗi/hủy. Luôn có chữ |
| `EmptyState` | Icon trong ô xanh nhạt + tiêu đề + mô tả + action; `appearance="plain"` cho trang khung |
| `Pagination` | Tổng bản ghi trái; trước / trang / sau trong một nhóm viền phải |
| `FeedbackNotice` | Không render nội tuyến; gửi toast vào `NotificationCenter` (đầu trang, 8px, tự ẩn sau 3 giây, một toast một lúc). `eventKey` là submittedAt/errorUpdatedAt hoặc số tăng theo lần thao tác |

Class dùng chung trong `globals.css`: `.split-layout` (+ `__aside`, `--wide-aside`) cho 2 cột ≥ 1280px; `.sticky-actions` thanh thao tác dính đáy;
`.form-actions`, `.table-actions`, `.toolbar-actions`; `.glass` cho bề mặt kính. Màn trạm: `styles/station.css` (`station-capture`, `station-worklist`…).

Luồng form/API/role không thay đổi khi sửa giao diện. Không hardcode màu theo role, không thêm card lồng card, không dựng KPI/dữ liệu giả.

## Animate UI và chuyển động

- `@animate-ui/react` + `motion`; AnimateUIProvider/MotionConfig ở UiProvider theo tùy chọn reduced-motion của thiết bị.
- `MotionSurface` (Fade primitive, fade + dịch 6px trong 200ms; `distance={0}` chỉ fade) bọc trực tiếp một phần tử HTML qua asChild. Đã dùng trong PageHeader, StatStrip, FilterBar, DataTable, nội dung AppModal.
- Không gắn key theo dữ liệu tìm kiếm để chạy lại cả bảng; không animation từng dòng hay stagger bảng; không bounce/tilt/glow liên tục.
- Reduced-motion tắt dịch chuyển và transition mới; toast vẫn tự ẩn sau 3 giây.

Tài liệu: [Animate UI React](https://animate-ui.com/docs/react), [Fade primitive](https://animate-ui.com/docs/primitives/animate-ui/fade).
