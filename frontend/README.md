# IPOMS Frontend

React 19 · TypeScript · Vite · React Router · HeroUI 3 · Tailwind CSS · TanStack Query · Axios · i18next (Việt/Anh).

## Đọc trước khi sửa

**Mỗi lần tạo/sửa frontend, đọc README này trước, sau đó đọc README của role/domain liên quan và kiểm tra code.**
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
├── layouts/      # AuthLayout, MainLayout, StationLayout; navigation.ts (menu sinh từ roles/)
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
└── styles/       # globals.css (IPOMS Enterprise)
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
- TanStack Query quản lý dữ liệu API/cache; state giao diện nằm trong component/hook.
  Dùng query key chung và invalidate sau mutation.
- Trước khi thêm API, kiểm tra API Catalog và code hai phía; ưu tiên dùng lại/mở rộng.
  Theo quy trình repository khi đề xuất endpoint mới. Không tự suy đoán schema hoặc business rules.
- Màn mới: tạo page trong `roles/<role>/pages/` (hoặc `domains/<module>/pages/` + `screens.ts` nếu nhiều role dùng y hệt),
  thêm một dòng vào `roles/<role>/routes.ts` (kèm `nav` nếu có menu, nhãn trong `locales/*/navigation.json`).
  Không sửa `AppRouter.tsx`/`navigation.ts` cho từng màn. Hai role cần giao diện khác nhau trên cùng path thì mỗi role khai báo page riêng; `RoleSwitch` chọn theo role.
- Sau khi sửa code, chạy typecheck/lint; build khi đổi cấu hình/provider/dependency.
  Kiểm tra loading, empty, error, quyền và các luồng bị ảnh hưởng. Cập nhật README khi cách dùng thay đổi.

## UI và ngôn ngữ

- **IPOMS Enterprise + Soft Glassmorphism**: tinh gọn, chuyên nghiệp, ưu tiên thao tác và độ rõ dữ liệu.
  Chỉ nâng cấp giao diện hiện có; giữ routes, quyền, fields, validation, workflows và dữ liệu. Không dựng dashboard/số liệu khi chưa có nguồn.
- **HeroUI 3** là thư viện component duy nhất; Tailwind cho layout/responsive. Không dùng AntD/shadcn mới.
  Giữ hình dáng form/card hiện tại, bo nhẹ **4px**, checkbox có thể 2px; không áp dụng góc bo 12–18px.
  Avatar dùng icon người mặc định (`UserAvatar`), không khung và không có tùy chọn thay ảnh; chấm trạng thái được phép tròn. Không bọc mọi trang trong card.
- **Palette chính thức — IPOMS Enterprise**: Primary Blue `#2563EB`, Deep Navy/text `#0F172A`,
  Soft Blue `#EFF6FF`, Page `#F8FAFC`, Surface `#FFFFFF`, Border `#E2E8F0`, Secondary text `#64748B`, Accent Purple `#8B5CF6`.
  `--brand` / HeroUI `--accent` dùng cho CTA và active; `--ink` / `--primary` cho heading; `--highlight` cho nhấn phụ/minh họa.
  Dùng token thay vì hardcode trong JSX. Cân bằng thị giác, không ép tỉ lệ pixel.
- **Chỉ dùng một bộ màu IPOMS Enterprise**, khai báo tập trung tại `styles/globals.css` cho toàn ứng dụng.
  Không còn bộ chọn giao diện, palette thay thế, hook/service đổi màu hoặc ghi đè token CSS từ localStorage.
  `main.tsx` dọn key tùy chọn màu cũ khi khởi động. Tùy chọn tài khoản chỉ giữ ngôn ngữ.
- **Glass có chọn lọc**: sidebar navy `#0F172A` 94%, blur 20px; chữ `#CBD5E1`, active xanh nhạt `#93C5FD`/chữ và icon navy `#0F172A`, đăng xuất `#F87171`. Header Dealer/Branch vẫn trắng 68%, blur 20px và viền sáng;
  nền chung sau đăng nhập hòa xanh lam `#2563EB` và tím `#8B5CF6` rất nhạt bằng radial/linear gradient tĩnh như panel login.
  Nền này áp dụng cho mọi role, gồm Dealer/Branch và Worker/QC; dùng thống nhất bộ màu Enterprise.
  Card xác thực có kính trắng/tím, blur 24px; xem README auth cho chi tiết. Có fallback nền đặc khi không hỗ trợ blur.
  Form quản trị, RX, tài chính, dữ liệu QC, import preview và bảng nghiệp vụ dùng surface đặc; không làm mờ dữ liệu.
  Khung điều hướng Worker/QC cũng dùng glass; dữ liệu và vùng thao tác trạm vẫn dùng nền đặc. KPI/chart panel chỉ dùng glass khi có dữ liệu/chức năng thực tế.
- **Semantic**: success/QC pass `#16A34A`, warning/pending `#F59E0B`, error/QC fail `#DC2626`,
  processing `#2563EB`, draft/inactive `#64748B`. Badge luôn có chữ; dùng icon khi phù hợp.
  Trên nền nhạt dùng biến thể chữ đậm (success `#15803D`, warning `#92400E`) để giữ tương phản.
  Không đổi mã trạng thái hay luồng sản xuất để phục vụ thiết kế.
- **Typography**: tiêu đề dùng **Plus Jakarta Sans 600** (`font-heading`), hạn chế 700. Nội dung/input/bảng dùng **Inter 400**;
  label/menu/button/header cột dùng **Inter 500**. Heading 24–30px, section 18–20px, body 14px, table 13–14px, label 12–14px, supporting 12–13px.
  Số tiền, mã, timestamp dùng `tabular-nums`. Cả hai font đóng gói local qua `@fontsource-variable/*` trong `main.tsx`,
  không tải font từ mạng và không dùng italic mặc định. Không dùng 300 cho form/số liệu nhỏ.
- **Control**: input/select/button mặc định 40px, CTA/form auth 48px, thao tác nhỏ 32px; nút icon/điều hướng đủ vùng bấm 44px.
  Nhóm liên quan cùng chiều cao; primary/outline/ghost rõ thứ tự. Loading, disabled, inline error và focus ring luôn rõ.
  Modal xác nhận và unsaved-changes giữ hành vi cũ; modal nền đặc, bo 4px, bóng nhẹ. Không đổi validation nghiệp vụ.
- **Thông báo thao tác**: dùng `FeedbackNotice`, thành công xanh lá, lỗi đỏ, có icon/chữ và tự ẩn sau 5 giây. Mỗi lần thao tác mới đặt `eventKey` để khởi động lại thời gian. Lỗi validation tại field, lỗi tải có nút thử lại và cảnh báo trạng thái cần xử lý giữ hiển thị.
- **Table**: nền trắng đặc, header nhạt, divider mảnh, hàng thoáng, hover nhẹ, skeleton khi tải, empty state rõ.
  Cuộn ngang trên màn nhỏ, không giấu cột quan trọng; tài chính căn phải. Không thêm sort/filter khi chưa có xử lý tương ứng.
- **Layout**: tái dùng WorkspaceLayout/MainLayout/StationLayout/AccountLayout. Role nội bộ không có header hoặc nút ba gạch; logo ở đầu sidebar, cụm avatar/tên/vai trò mở cài đặt và nút đăng xuất ở đáy.
  Mọi role nội bộ mặc định gọn (preference v2 theo tài khoản). Desktop giữ rail 72px; sidebar mở 256px đè lên nội dung từ đầu trang, không reflow. Hover mở tạm, click khoảng trống hoặc Enter/Space trên rail để ghim/thu gọn.
  Dealer/Branch giữ nguyên header, logo và dropdown tài khoản vì không có sidebar. Mobile nội bộ bấm logo để mở drawer HeroUI.
  Chi tiết và ánh xạ menu tại [layouts/README.md](src/layouts/README.md).
- **Motion**: hover 150–200ms, sidebar 250ms, nhãn fade nhẹ; giữ trục icon/chiều cao hàng, không làm nhảy menu.
  Tôn trọng `prefers-reduced-motion`; không hiệu ứng glow, parallax hoặc animation trang trí nặng.
- **Brand**: giữ PNG gốc `public/Image/zenoptic.png`, `vnoptictech.png`; tái dùng BrandLogo để cắt khoảng trắng đúng tỉ lệ.
  Slogan: **See the world better than now**. Thiết kế cụ thể của login nằm ở README auth.
- **i18n**: mọi nhãn/validation có cả vi/en, đăng ký namespace ở `locales/resources.ts`.
  `UiProvider` đồng bộ React Aria locale; đổi ngôn ngữ không reset form. Lỗi API qua `useApiErrorMessage`.
  Ngày `DD/MM/YYYY`, tiền VND qua `utils/format.ts`. Focus, nhãn, dialog và điều hướng bàn phím luôn truy cập được.

## Dữ liệu mẫu và tài liệu

- Dữ liệu mẫu đặt tại `src/data/mock-data.json`, truy cập qua `services/mock/`; không import trực tiếp vào UI.
- Chế độ mock chỉ phục vụ phát triển; thao tác chưa hỗ trợ trả lỗi rõ ràng, không tự gọi API thật.
  Phiên mock tách khỏi phiên thật. Không đưa thông tin thật vào dữ liệu mẫu hoặc tự thêm schema nghiệp vụ chưa xác nhận.
- README domain ghi phạm vi, API, luật, trạng thái API/mock; README role ghi màn hình, luồng thao tác và cách kiểm tra.
  Chi tiết đăng nhập, khôi phục mật khẩu và tài khoản mẫu: [domains/auth/README.md](src/domains/auth/README.md).
