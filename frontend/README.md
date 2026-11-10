# IPOMS Frontend

React 19 · TypeScript · Vite · React Router · HeroUI 3 · Tailwind CSS · TanStack Query · Axios · i18next (Việt/Anh).

## Đọc trước khi sửa

**Mỗi lần tạo/sửa frontend, đọc README này trước, sau đó đọc README của role/domain liên quan và kiểm tra code.**
Khi làm giao diện, áp dụng mặc định [IPOMS Design Taste](../.agents/skills/ipoms-design-taste/SKILL.md) cho cả màn hiện có và màn phát triển sau, theo [hướng dẫn repo](../AGENTS.md).
Tuân thủ [hướng dẫn repository](../CLAUDE.md), [cấu trúc dự án](../docs/project-structure.md)
và [API Catalog](../docs/api-catalog.md). Chỉ làm frontend, không sửa backend nếu chưa được yêu cầu.

README này chỉ ghi thông tin áp dụng chung: cách chạy, kiến trúc, quy tắc code, UI và i18n.
Màn hình của từng role: [src/roles/README.md](src/roles/README.md) và `src/roles/<role>/README.md`.
Nghiệp vụ, API, luật và mock: [src/domains/README.md](src/domains/README.md) và `src/domains/<module>/README.md`.
Khi sửa một màn hình/nghiệp vụ, cập nhật README tại đó; chỉ sửa README chung khi quy ước toàn frontend thay đổi.

## Chạy dự án

```bash
npm install
npm run dev        # API thật: cần backend tại localhost:8080
npm run dev:mock   # Dữ liệu mẫu: không cần backend; phạm vi hỗ trợ xem README domain
npm run typecheck
npm run lint
npm run build      # bản production trong dist/, luôn dùng API thật
```

Mở URL Vite hiển thị, thường là `http://localhost:5173`. Dừng bằng Ctrl+C trước khi đổi chế độ.
Copy `.env.example` thành `.env` nếu cần đổi `VITE_API_BASE_URL` (mặc định `/api/v1`).
Vite proxy `/api` sang `http://localhost:8080`.

## Đặt code ở đâu

```text
src/
├── app/          # AppRouter (sinh route từ roles/), roleRoutes, RoleSwitch, ProtectedRoute, HomeRedirect, providers
├── layouts/      # AuthLayout, AppShell (Main/Account), StationShell; components/ (Sidebar, Topbar, Breadcrumb); navigation.ts (menu + breadcrumb sinh từ roles/)
├── roles/        # <role>/{routes.ts, pages, components, README.md}; public/, common/; index.ts (registry)
├── domains/      # <module>/{api, hooks, components, constants, utils, pages, screens.ts, README.md}
├── components/   # common/: UI dùng chung dựa trên HeroUI
├── services/     # apiClient, tokenStorage, i18n; mock/mockAdapter
├── hooks/        # hook dùng chung
├── types/        # TypeScript types, request/response
├── utils/        # hàm thuần, định dạng ngày/tiền
├── constants/    # routes, permissions (ROLES, hasRole), queryKeys, config
├── locales/      # vi/en JSON theo nghiệp vụ; resources.ts
├── data/         # mock-data.json
└── styles/       # globals.css (token + component chung), station.css (màn trạm)
```

### Hai lớp: role và domain

| Lớp | Chứa gì | Ví dụ |
| --- | --- | --- |
| `roles/<role>/` | Màn hình của role: `routes.ts` (path, layout, menu, trang chủ), `pages/`, `components/` chỉ role đó dùng | `roles/lab-lead/pages/OrderSetupPage.tsx` |
| `domains/<module>/` | Nghiệp vụ dùng chung, tên theo module backend: API, hook, luật, component, màn hình nhiều role dùng y hệt | `domains/production/api/productionApi.ts` |

Quy tắc đặt file: **có luật nghiệp vụ, gọi API, hoặc ≥ 2 role dùng → `domains/`; chỉ ghép giao diện cho 1 role → `roles/<role>/`.**
Danh sách role, domain và màn hình: [roles/README.md](src/roles/README.md), [domains/README.md](src/domains/README.md).

## Quy tắc code

- Chiều import: **`app` → `layouts` → `roles` → `domains` → `components`/`hooks`/`services`/`types`/`utils`/`constants`**.
  Role không import role khác; domain không import domain khác hay `roles`. `npm run lint` (`.oxlintrc.json`) báo lỗi khi sai chiều.
- Quyền vào màn hình khai báo ở `roles/<role>/routes.ts`: route guard, sidebar và trang chủ đều sinh từ đó.
  Thao tác trong màn hình dùng chung nhiều role thì kiểm tra bằng `hasRole()`; backend luôn kiểm tra lại.
- Luồng dữ liệu: **page/component → hook → domain API → services/apiClient → backend**.
  Không gọi HTTP trực tiếp trong UI; không import JSON mẫu vào component.
  Lint chặn role import domain API, `http`/`apiClient`, Axios và gọi `fetch`/`XMLHttpRequest` trực tiếp; role dùng domain hooks.
  Role vẫn được dùng `ApiError` để hiển thị lỗi field từ server.
- TanStack Query quản lý dữ liệu API/cache; state giao diện nằm trong component/hook.
  Dùng query key chung và invalidate sau mutation.
- Trước khi thêm API, kiểm tra API Catalog và code hai phía; ưu tiên dùng lại/mở rộng.
  Theo quy trình repository khi đề xuất endpoint mới. Không tự suy đoán schema hoặc business rules.
- Màn mới: tạo page trong `roles/<role>/pages/` (hoặc `domains/<module>/pages/` + `screens.ts` nếu nhiều role dùng y hệt),
  thêm một dòng vào `roles/<role>/routes.ts` (kèm `nav` nếu có menu, nhãn trong `locales/*/navigation.json`).
  Không sửa `AppRouter.tsx`/`navigation.ts` cho từng màn. Hai role cần giao diện khác nhau trên cùng path thì mỗi role khai báo page riêng; `RoleSwitch` chọn theo role.
- Sau khi sửa code, chạy typecheck/lint; build khi đổi cấu hình/provider/dependency.
  Kiểm tra loading, empty, error, quyền và các luồng bị ảnh hưởng. Cập nhật README khi cách dùng thay đổi.

## Quy chuẩn giao diện chung

Áp dụng [IPOMS Design Taste](../.agents/skills/ipoms-design-taste/SKILL.md) (`DESIGN_VARIANCE` 5 · `MOTION_INTENSITY` 5/3 · `VISUAL_DENSITY` 6) cho mọi màn, kể cả màn làm sau.

- **Hai phong cách:** **IPOMS Enterprise** – dữ liệu, bảng, form, modal, panel chi tiết nền đặc, dễ đọc; **Soft Glassmorphism** – kính mờ
  (trắng 68%, blur 20px, có fallback) **chỉ** cho sidebar, topbar, thanh trạm và thanh thao tác dính đáy; nền trang xanh–tím nhạt cố định.
- **Bo góc:** panel / card / bảng / modal **8px** (`--radius-panel`), control (button, input, select) **6px** (`--radius-control`), badge dạng viên.
  Màn đăng nhập giữ 4px riêng (khối `auth-*` trong `globals.css` không đổi).
- **Một bộ màu duy nhất**, tập trung tại `src/styles/globals.css`; dùng token, không tạo palette riêng theo role.

| Vai trò màu | Giá trị |
| --- | --- |
| Primary / CTA / active | `#2563EB` |
| Tiêu đề / chữ chính | `#0F172A` |
| Nền trang / surface / soft blue | `#F8FAFC` / `#FFFFFF` / `#EFF6FF` |
| Viền / chữ phụ | `#E2E8F0` / `#64748B` |
| Điểm nhấn phụ | `#8B5CF6` |
| Success / warning / error | `#16A34A` / `#F59E0B` / `#DC2626` |
| Processing / draft–inactive | `#2563EB` / `#64748B` |

- **Typography**: tiêu đề Plus Jakarta Sans 600; nội dung/input/bảng Inter 400; label/button/header cột Inter 500.
  Tiêu đề trang 26px (22px trên điện thoại), tiêu đề section 16px, body 14px, bảng 13px, phụ 12–13px. Số tiền, mã, thời gian dùng `tabular-nums`.
  Giá trị trong form luôn màu chữ chính, chỉ viền/focus ring đổi xanh; placeholder và disabled màu phụ.
- **Elevation:** `--shadow-panel` (panel), `--shadow-raised` (popover, toast, thanh dính), `--shadow-overlay` (modal, panel chi tiết). Không đổ bóng để trang trí.
- **Kích thước control:** 40px thường, 32px trong bảng, 48px auth, 52px ô quét trạm; vùng bấm trên thiết bị cảm ứng ở trạm ≥ 48px.

### Khung làm việc

| Layout | Dùng cho | Cấu trúc |
| --- | --- | --- |
| `AppShell` (`MainLayout`, `AccountLayout`) | Màn văn phòng mọi role nội bộ | Sidebar kính tự ẩn (rail icon 72px, rê chuột / focus thì mở 248px đè lên nội dung, rời chuột hoặc chọn màn thì thu lại) + topbar kính 56px (breadcrumb nhóm › màn › chi tiết, ngôn ngữ, tài khoản) + nội dung tối đa 1440px. Dưới 1024px sidebar là drawer trái |
| `AppShell` – Dealer/Branch | Đại lý | Không sidebar: topbar có logo + tab ngang `DealerNavigation` |
| `StationShell` (`StationLayout`, `layout: 'station'`) | Trạm sản xuất, đóng gói (Worker), trạm QC | Không sidebar: thanh trạm kính (logo, tên trạm, nhân viên đang làm, các màn trạm của role, ngôn ngữ, đăng xuất), nội dung rộng, control lớn. Tự đăng xuất: `StationIdleGuard` trong shell, màn đăng ký dọn dữ liệu bằng `useStationTimeout` |

Menu, breadcrumb và quyền vào URL đều sinh từ `roles/<role>/routes.ts`. Chi tiết: [layouts/README.md](src/layouts/README.md).

### Khối dựng màn

| Component | Khi nào dùng |
| --- | --- |
| `PageHeader` | Mọi màn: `back` (link về danh sách), tiêu đề + `meta` (badge trạng thái), mô tả, `actions` (tối đa 1 primary) |
| `StatStrip` + `StatTile` | 2–4 số **thật** từ query có sẵn (totalElements…), có thể bấm để lọc nhanh. Không dựng KPI giả |
| `FilterBar` (`Toolbar`) + `SearchField` | Tìm kiếm trái, bộ lọc, `actions` phải; không bọc card |
| `Section` | Mọi nhóm dữ liệu / form / bảng có tiêu đề: panel đặc 8px, `flush` khi bên trong là bảng |
| `DescriptionList` + `DescriptionItem` | Lưới nhãn/giá trị 2–4 cột (2 cột trên điện thoại) |
| `DataTable` | Bảng dữ liệu: header nhạt, chỉ divider ngang, hover, `selectedKey` cho dòng đang mở, cột `actions` sát phải, cuộn ngang |
| `PowerTable` | Bảng SPH / CYL / AXIS / ADD theo mắt, đánh dấu mắt cần chú ý |
| `DetailPanel` | Danh sách → chi tiết dài hoặc form quyết định: panel phải (560/720px, toàn màn trên điện thoại) |
| `AppModal` | Xác nhận, form ngắn |
| `.split-layout` | 2 cột ≥ 1280px: nội dung + cột phụ dính (`split-layout--wide-aside` khi cột phải là chi tiết lớn) |
| `.sticky-actions` | Thanh thao tác dính đáy cho form dài (Order Setup) |
| `StatusBadge`, `EmptyState`, `Pagination`, `FeedbackNotice` | Trạng thái có chữ; trống/không quyền; phân trang; toast 3 giây ở đầu trang |

Thông số chi tiết: [quy chuẩn component](src/components/common/README.md).

### Quy tắc bố cục cho mọi màn hình

- Nhịp màn: `PageHeader` → `StatStrip` (nếu có số thật) → `FilterBar` / tab → dữ liệu (`Section`, `DataTable`) → `Pagination`.
- Danh sách có chi tiết: mở `DetailPanel` bên phải hoặc dùng `.split-layout` với cột chi tiết dính; không chuyển sang trang khác chỉ để xem.
- Chi tiết một bản ghi: nội dung chính trái, thông tin theo dõi (JOB, lịch sử) cột phải dính.
- Không card lồng card; chia nhóm bằng `Section` có tiêu đề hoặc khoảng cách 24px. Khoảng cách theo thang 8/12/16/24/32px; lề trang do layout quản lý.
- Cùng thao tác dùng cùng nhãn, màu và vị trí; mỗi nhóm nút một primary, phụ outline, phá huỷ danger.
- Worker/QC: vùng quét lớn trên cùng, danh sách một panel, nút ≥ 48px trên cảm ứng. Màn quản trị/tài chính: dữ liệu dễ so sánh, số căn phải.
- Trạng thái: màu semantic kèm chữ (và icon khi phù hợp); không đổi mã trạng thái hay luật chuyển trạng thái vì thiết kế.
- Thông báo lỗi/thành công qua `FeedbackNotice` → toast 3 giây, một toast một lúc; validation ở field, cảnh báo khoá nghiệp vụ ở form.
- Chuyển động: Animate UI + Motion; modal/panel/tab 180–300ms, thao tác lặp phản hồi ngay; sidebar hover chỉ đổi nền; tôn trọng `prefers-reduced-motion`.
- Responsive và accessibility: kiểm tra desktop + điện thoại; bảng rộng cuộn ngang, không giấu dữ liệu; loading/empty/error, nhãn, focus, bàn phím; Việt/Anh.
- Biểu đồ dùng Recharts với token màu IPOMS, chỉ khi có nguồn dữ liệu.

## Ngôn ngữ

- Mọi nhãn/validation có cả Việt và Anh trong `src/locales/`; đăng ký namespace tại `locales/resources.ts`.
- Đổi ngôn ngữ không reset form; UiProvider đồng bộ React Aria locale. Lỗi API qua `useApiErrorMessage`.
- Ngày `DD/MM/YYYY`, tiền VND qua `utils/format.ts`.

## Dữ liệu mẫu và tài liệu

- Dữ liệu mẫu đặt tại `src/data/mock-data.json`, truy cập qua `services/mock/`; không import trực tiếp vào UI.
- Chế độ mock chỉ phục vụ phát triển; thao tác chưa hỗ trợ trả lỗi rõ ràng, không tự gọi API thật.
  Phiên mock tách khỏi phiên thật. Không đưa thông tin thật vào dữ liệu mẫu hoặc tự thêm schema nghiệp vụ chưa xác nhận.
- README domain ghi phạm vi, API, luật, trạng thái API/mock; README role ghi màn hình, luồng thao tác và cách kiểm tra.
  Chi tiết đăng nhập, khôi phục mật khẩu và tài khoản mẫu: [domains/auth/README.md](src/domains/auth/README.md).
