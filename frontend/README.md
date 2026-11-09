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
├── layouts/      # AuthLayout, MainLayout, StationLayout; hooks/ giao diện; navigation.ts (menu sinh từ roles/)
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

Dùng `$ipoms-design-taste` trong Codex khi thiết kế hoặc rà soát UI. Skill dùng quy chuẩn IPOMS làm nguồn chính và hướng dẫn kiểm tra giao diện trên trình duyệt. [IPOMS Design Taste](../.agents/skills/ipoms-design-taste/SKILL.md)

- **IPOMS Enterprise + Soft Glassmorphism**: hiện đại, tinh gọn, dễ đọc; dùng **HeroUI 3** và Tailwind cho toàn frontend.
  Giữ form/card bo nhẹ **4px**, không bọc mọi trang trong card. Khi chỉnh giao diện, giữ nguyên quyền, dữ liệu, fields, validation và workflow.
  Ưu tiên bố cục thoáng: toolbar/bộ lọc và thông tin tóm tắt nằm trực tiếp trên nền trang; dùng khoảng cách hoặc divider để phân nhóm.
  Giữ surface đặc cho bảng, form dài và thao tác quan trọng; tránh card lồng card và viền/bóng chỉ để trang trí.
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
  Heading 24–30px, section 18–20px, body 14px, table 13–14px, supporting 12–13px.
  Font đóng gói local; số tiền, mã và timestamp dùng `tabular-nums`. Sidebar chỉ in đậm mục được chọn.
  Chữ giá trị nhập/chọn trong form luôn dùng màu chữ chính `#0F172A`, kể cả focus; chỉ viền/focus ring đổi xanh. Placeholder và trường disabled dùng màu phụ.
- **Bề mặt**: nền workspace trắng lạnh, xanh 15% ở góc trên phải và tím 12% ở góc dưới trái. Glass dùng có chọn lọc cho điều hướng và xác thực, có fallback khi không hỗ trợ blur.
  Bảng, form nghiệp vụ, dữ liệu tài chính/QC và modal dùng nền đặc để giữ độ rõ.
- **Component dùng chung**: tái dùng PageHeader, Toolbar, DataTable, StatusBadge, AppModal và FeedbackNotice.
  Nút chính primary, phụ outline, tiện ích ghost, thao tác phá hủy danger-soft; disabled xám trung tính.
  Control thường 40px, thao tác trong bảng 32px, auth 48px; giữ vùng bấm icon/điều hướng tối thiểu 44px.
  Không tự đặt màu, kích thước hoặc spacing khác theo role. Chi tiết: [quy chuẩn component](src/components/common/README.md).
  Màn danh sách mới theo mẫu bố cục đã chốt tại tài liệu này: tiêu đề/bộ lọc/bảng rõ nhóm, cột thao tác gom sát phải.
- **Trạng thái**: dùng màu semantic kèm nhãn rõ ràng và icon khi phù hợp; không chỉ dựa vào màu.
  Không đổi mã trạng thái hoặc quy tắc chuyển trạng thái để phục vụ thiết kế.
- **Thông báo**: lỗi/thành công qua FeedbackNotice → NotificationCenter, popup chữ nhật nhỏ ở đầu màn hình,
  phân biệt màu và tự ẩn sau **3 giây**. Chỉ hiện một thông báo, không đẩy layout hoặc chặn thao tác.
  Không thêm thông báo nội tuyến hay nút “Thử lại”; validation tại field và cảnh báo khóa nghiệp vụ vẫn ở form.
- **Layout**: tái dùng layout chung. Role nội bộ dùng sidebar hover overlay; nút ba gạch cạnh logo ghim mở và dành lại không gian cho nội dung;
  Dealer/Branch giữ header vì không có sidebar. Menu chỉ lấy từ `roles/<role>/routes.ts`.
  Hành vi sidebar, mobile và branding: [layouts/README.md](src/layouts/README.md).
- **Responsive và accessibility**: cho phép cuộn ngang bảng rộng, không giấu thông tin quan trọng; số tài chính căn phải.
  Có loading/empty state, nhãn form, lỗi rõ ràng, focus và điều hướng bàn phím.
  Dùng **Animate UI + Motion** và CSS theo quy tắc Taste. Chuyển form xác thực, modal và nội dung tab ở mức **5/10**, thường 180–300ms.
  Thao tác lặp như quét JOB, lọc bảng và cập nhật trạng thái ở mức **3/10**, phản hồi ngay và chỉ nhấn nhẹ khi cần.
  Ưu tiên độ mờ và dịch chuyển nhẹ, giữ blur cố định và tôn trọng `prefers-reduced-motion`. HeroUI phụ trách các thành phần và khả năng tiếp cận.
- Chỉ hiển thị chức năng và số liệu có nguồn thực tế; không dựng KPI hoặc biểu đồ giả để trang trí.
- Dùng **Recharts** cho biểu đồ báo cáo có nguồn dữ liệu. Giữ nhãn và đơn vị rõ ràng, dùng token màu IPOMS và đặt biểu đồ trong màn báo cáo liên quan.

### Quy tắc bố cục cho mọi màn hình

- Chốt hướng **Enterprise SaaS**, giữ thiết kế hiện tại. Dùng layout/component chung trước khi thêm CSS theo role.
- Thứ tự rõ ràng: tiêu đề/mô tả → bộ lọc hoặc thao tác chính → dữ liệu → phân trang; form chia theo nhóm có tên.
- Lề nội dung thống nhất theo breakpoint; khoảng cách dùng thang 8/12/16/24/32px. Không tự bọc container hẹp hoặc card ngoài cùng cho từng role.
- Cùng thao tác dùng cùng nhãn, màu và vị trí; nhóm nút có một primary, hành động phụ outline, hủy thao tác thông thường không dùng màu nguy hiểm.
- Worker/QC ưu tiên quét, định danh JOB và vùng bấm lớn; màn quản trị/tài chính ưu tiên dữ liệu dễ đọc, so sánh và căn số thống nhất.
- Sidebar chỉ đổi nền nhẹ khi hover, không nâng hoặc đổ bóng. Không thêm hiệu ứng tím mới vào tab/checkbox/modal; giữ điểm nhấn hiện tại.
- Màn mới phải có Việt/Anh, loading/empty/error, bàn phím/focus và kiểm tra mobile/tablet; không thêm chức năng ngoài phạm vi đã có.

Thông số và mẫu triển khai: [quy chuẩn component](src/components/common/README.md); cơ chế điều hướng: [layout](src/layouts/README.md).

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
