# IPOMS Frontend

React 19 · TypeScript · Vite · React Router · HeroUI 3 · Tailwind CSS · TanStack Query · Axios · i18next (Việt/Anh).

## Đọc trước khi sửa

**Mỗi lần tạo/sửa frontend, đọc README này trước, sau đó đọc README của role/domain liên quan và kiểm tra code.**
Khi làm giao diện, áp dụng thiết kế hiện hành (mục "Quy chuẩn giao diện chung" và `src/styles/reference.css`) cho cả màn hiện có và màn phát triển sau, theo [hướng dẫn repo](../AGENTS.md).
Tuân thủ [hướng dẫn repository](../AGENTS.md), [cấu trúc dự án](../docs/project-structure.md)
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
├── layouts/      # AuthLayout, AppShell (Main/Account/Station); components/ (Sidebar, DealerNavigation, UserMenu, NotificationButton, LogoutDialog); navigation.ts (menu sinh từ roles/)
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

Mọi màn, kể cả màn làm sau, theo giao diện tham chiếu dưới đây (skill Impeccable đã bỏ).

> **Giao diện tham chiếu (từ 11/11/2026):** vùng nội dung của mọi màn theo bản demo "IPOMS Control Center"
> (ipoms-all-roles-demo): font Manrope, nền slate `#f8fafc`, khối trắng viền `#dfe6ee` bo 9px không bóng, nút trắng viền chữ 11px,
> nút chính, bước đang chọn, link, mục đang chọn, tab đều xanh `#0369a1`, bảng tiêu đề in hoa, chip trạng thái nền nhạt (không chấm),
> thông báo nền xanh nhạt; cỡ chữ lớn hơn demo khoảng 2px (nhỏ nhất 11px, thân 14px, `text-xs` nâng lên 13px).
> **Rà theo taste-skill (11/11/2026):** mọi chữ xám đạt tương phản 4.5:1 (`--muted` `#64748b`, chữ phụ `#5b6b80`, placeholder `#6b7a8f`); không dùng gạch dài
> (— –) trong chữ hiển thị, ô trống ghi "-"; mã đơn chữ đậm màu thường (xanh chỉ dành cho thứ bấm được); icon ô thống kê chọn theo nghĩa (prop `icon`), không gán theo màu;
> cột mã, tên, tròng, sales trong bảng không ngắt dòng; ô ngày trong thanh lọc có nhãn nằm trong ô (`compactLabel`).
> Đầu trang (`PageHeader`): tiêu đề, mô tả, nút Làm mới (không có ngày, đường dẫn, nhãn không gian làm việc hay ô "Bước tiếp theo").
> Thanh lọc nằm ngay trên bảng thì gộp thành một khối với bảng và phân trang.
> Toàn bộ quy tắc nằm ở `src/styles/reference.css` (cố ý đè style HeroUI, chỉ viết ở file này).
>
> **Chuyển động (animate-ui + motion, tắt khi thiết bị bật giảm chuyển động):** đổi trang thì nội dung hiện dần lên; tiêu đề, khối `Section`,
> ô thống kê, thanh lọc, bảng, trạng thái trống hiện dần (`MotionSurface`); số trên `StatTile` chạy (`CountingNumber`); dòng bảng hiện lần lượt;
> mục đang chọn ở sidebar và gạch dưới menu Dealer trượt sang mục mới (`layoutId`); đổi bước form RX thì nội dung trượt ngang; tab, nút bấm,
> hộp thoại, khung chi tiết, toast dùng hiệu ứng sẵn của HeroUI. Màn mới chỉ cần dùng các component chung là có đủ.
> Header Dealer và sidebar giữ kiểu của IPOMS. Khi mục dưới đây khác với file đó thì file đó đúng.

- **Component HeroUI 3, kiểu "IPOMS Control Center":** button / input / select / table / tabs / modal là của `@heroui/styles`; biến theme
  (`--accent` `#0369a1`, `--muted`, `--radius`…) ở đầu `src/styles/globals.css`. Kiểu chi tiết (viền, cỡ chữ, nút chính xanh `#0369a1`, chip,
  bảng) cố ý đè HeroUI trong **`src/styles/reference.css`** (nạp sau `globals.css`). Mọi rule đè kiểu component chỉ đặt ở `reference.css`,
  không đặt trong màn hay trong `globals.css`; `globals.css` chỉ giữ token và bố cục (sidebar, header Dealer, lưới, danh sách điện thoại).
  Không thêm class Tailwind cỡ / màu cố định cho control (ví dụ `min-h-10` trên `Select.Trigger`): làm vậy chặn kiểu chung và cỡ 44px của màn trạm.
- **Không gradient, không kính mờ, không dark mode.** Nền trang `--background`, panel `--surface`, popup / panel chi tiết `--overlay`.
- Các tên token cũ của dự án (`brand`, `ice`, `steel`, `card`, `destructive`, `muted-foreground`…) vẫn dùng được nhưng đều trỏ về token HeroUI
  (`accent`, `accent-soft`, `muted`, `surface`, `danger`…). Code mới nên dùng thẳng tên HeroUI.
- Trạng thái: `StatusBadge` → HeroUI `Chip` (`color` accent / success / warning / danger / default), luôn có chữ.
  Màu chung: Đã tiếp nhận = vàng; Chờ xử lý (`PENDING`), Chờ phôi = xám; đang làm = xanh; xong = xanh lá; huỷ/lỗi = đỏ.
- Dropdown lọc trạng thái: lựa chọn chỉ đổi **màu chữ** theo màu trạng thái (`StatusText` hoặc `XxxStatusText` của domain,
  dùng chung bảng tone với chip), "Tất cả trạng thái" giữ chữ thường. Đã áp dụng:
  - Lab Leader – Danh sách đơn (`LabOrderStatusText`)
  - Worker – Trạm sản xuất (`JobStatusText`)
  - Danh sách kiểm tra QC, dùng chung cho QC, Lab Leader, Director, Admin (`StatusText` + `STATUS_TONE`)
  - **Chưa có dropdown trạng thái** (khi thêm thì làm theo quy tắc trên, dùng tone của `OrderStatusBadge`):
    - Danh sách đơn dùng chung `domains/order/pages/OrderListPage.tsx`: Dealer/Branch, CS, Sales, Director, Admin
    - Accountant: chưa có màn danh sách lọc theo trạng thái
    - CS – Hàng đợi bảo hành, Lab Leader – Phát hành bảo hành, Lab Leader – Xử lý lỗi: đang lọc bằng tab, không phải dropdown
- **Nút quay lại:** màn mở từ một danh sách (chi tiết, thiết lập, sửa) truyền `back={{ to, label }}` cho `PageHeader`. Nút tròn viền trắng, icon ←,
  nằm ở góc trên bên trái vùng nội dung, ngang logo sidebar (Dealer/Branch: ngay dưới header; điện thoại: cạnh nút mở menu).
  **Mặc định về màn trước đó** (lịch sử trong app, `hooks/useGoBack.ts`), tooltip "Quay lại"; `to` / `label` chỉ dùng khi trang được mở
  trực tiếp (link, tải lại). Nút Huỷ / Bỏ dữ liệu của form cũng dùng `useGoBack`; sau khi lưu thì `navigate(…, { replace: true })` để back
  không quay về form đã gửi. Không dùng link chữ "← Danh sách…" và không đặt nút ở chỗ khác. Đã áp dụng:
  - Lab Leader – Chi tiết đơn, Thiết lập sản xuất
  - CS – Chi tiết ticket bảo hành
  - Dealer/Branch – Tạo đơn RX là màn độc lập, **không có nút quay lại**.
  - **Chưa có** (màn chưa làm, khi làm thì thêm `back` về danh sách tương ứng):
    - Dealer/Branch – Chi tiết đơn (`ORDER_DETAIL`), Sửa đơn bị trả lại (`ORDER_EDIT_RETURNED`): về Danh sách đơn
    - Dealer Head Office – Chi tiết chi nhánh (`DEALER_BRANCH_DETAIL`), Chi tiết thanh toán (`DEALER_PAYMENT_DETAIL`): về danh sách tương ứng
    - CS, Sales, Director, Admin, Accountant: chưa có màn chi tiết đơn riêng (chỉ có danh sách dùng chung)
- **Màn trạng thái** (`app/pages/StatusPage.tsx`): 403, 404 và lỗi bất ngờ dùng chung một giao diện (minh hoạ, mã, tiêu đề, mô tả, nút).
  Lỗi route 404/403 hiện đúng trang 404/403. Màn không tải được code (bản cũ sau deploy / dev server đổi file) tự tải lại trang một lần
  (`app/staleModule.ts`, cả sự kiện `vite:preloadError`), sau đó mới hiện "Ứng dụng vừa được cập nhật" + Tải lại trang. Khi dev, nội dung lỗi hiện dưới nút.
- **Typography:** tiêu đề Plus Jakarta Sans 600, nội dung Inter. Tiêu đề trang 26px (22px trên điện thoại), section 16px, body 14px.
  Số tiền, mã, thời gian dùng `tabular-nums`.
- **Màn trạm:** control tối thiểu 44px, 48px trên màn cảm ứng, ô quét 52px.

### Khung làm việc

| Layout | Dùng cho | Cấu trúc |
| --- | --- | --- |
| `AppShell` (`MainLayout`, `AccountLayout`) | Màn văn phòng mọi role nội bộ | **Chỉ sidebar, không thanh trên.** Desktop: rail 72px, rê chuột / focus thì mở 248px đè lên nội dung (250ms), rời chuột hoặc chọn màn thì thu lại; màn cảm ứng luôn mở. Dưới 1024px: nút menu nổi góc trái mở sidebar dạng Drawer. Đáy sidebar: avatar + Đăng xuất. Góc trên bên phải: chuông thông báo + avatar (menu Cài đặt / Đăng xuất); góc trên bên trái: nút quay lại (nếu có). Nội dung tối đa 1440px |
| `AppShell` – Dealer/Branch | Đại lý | Không sidebar: header một hàng (logo, menu giữa, chuông và tài khoản); dưới 1440px menu trong nút ba gạch; đổi ngôn ngữ ở /account |
| `AppShell station` (`StationLayout`, `layout: 'station'`) | Trạm sản xuất, đóng gói (Worker), trạm QC | Cùng sidebar như văn phòng; control lớn hơn; `StationIdleGuard` tự đăng xuất, màn đăng ký dọn dữ liệu bằng `useStationTimeout` |

Không có breadcrumb: màn chi tiết dùng link quay lại của `PageHeader`. Nhân viên đổi ngôn ngữ ở trang Tài khoản.
Menu và quyền vào URL sinh từ `roles/<role>/routes.ts`. Chi tiết: [layouts/README.md](src/layouts/README.md).

### Khối dựng màn

| Component | Khi nào dùng |
| --- | --- |
| `PageHeader` | Mọi màn: `back` (link về danh sách), tiêu đề + `meta` (badge trạng thái), mô tả, `actions` (tối đa 1 primary) |
| `StatStrip` + `StatTile` | 2–4 số **thật** từ query có sẵn (totalElements…), có thể bấm để lọc nhanh. Không dựng KPI giả |
| `FilterBar` (`Toolbar`) + `SearchField` | Tìm kiếm trái, bộ lọc, `actions` phải; không bọc card |
| `Section` | Mọi nhóm dữ liệu / form / bảng có tiêu đề: panel đặc (bo góc và bóng theo Card HeroUI), `flush` khi bên trong là bảng |
| `DescriptionList` + `DescriptionItem` | Lưới nhãn/giá trị 2–4 cột (2 cột trên điện thoại) |
| `DataTable` | Bảng HeroUI: `selectedKey` cho dòng đang mở, cột `actions` sát phải, cuộn ngang; dưới 640px tự thành danh sách |
| `RowActions` | Ô thao tác của dòng: 1 nút chính + menu "⋯" cho phần còn lại |
| `DateInput` | Ô ngày DD/MM/YYYY (HeroUI DateField), thay `<input type="date">` |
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
- Chuyển động: Animate UI + Motion; modal/panel/tab 150–300ms, sidebar thu/mở 250ms, thao tác lặp phản hồi ngay; tôn trọng `prefers-reduced-motion`.
- Responsive và accessibility: kiểm tra desktop + điện thoại; bảng rộng cuộn ngang, không giấu dữ liệu; loading/empty/error, nhãn, focus, bàn phím; Việt/Anh.
- Biểu đồ dùng Recharts với màu theme HeroUI (`var(--accent)`…), chỉ khi có nguồn dữ liệu.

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
