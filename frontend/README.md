# IPOMS Frontend

React 19 · TypeScript · Vite · React Router · HeroUI 3 · Tailwind CSS · TanStack Query · Axios · i18next (Việt/Anh).

## Đọc trước khi sửa

**Mỗi lần tạo/sửa frontend, đọc README này trước, sau đó đọc README của feature và kiểm tra code liên quan.**
Tuân thủ [hướng dẫn repository](../CLAUDE.md), [cấu trúc dự án](../docs/project-structure.md)
và [API Catalog](../docs/api-catalog.md). Chỉ làm frontend, không sửa backend nếu chưa được yêu cầu.

README này chỉ ghi thông tin áp dụng chung: cách chạy, kiến trúc, quy tắc code, UI và i18n.
Thiết kế từng màn hình, luồng nghiệp vụ, API cụ thể và hướng dẫn test đặt trong `src/features/<feature>/README.md`.
Khi sửa một feature, cập nhật tài liệu tại feature đó; chỉ sửa README chung khi quy ước toàn frontend thay đổi.

## Chạy dự án

```bash
npm install
npm run dev        # API thật: cần backend tại localhost:8080
npm run dev:mock   # Dữ liệu mẫu: không cần backend; phạm vi hỗ trợ xem README feature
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
├── app/          # AppRouter, ProtectedRoute, HomeRedirect, providers
├── layouts/      # AuthLayout, MainLayout, StationLayout; navigation.ts
├── features/     # <feature>/{pages,components,hooks,api,index.ts}
├── components/   # common/: UI dùng chung dựa trên HeroUI
├── services/     # apiClient, tokenStorage, i18n; mock/mockAdapter
├── hooks/        # hook dùng chung
├── types/        # TypeScript types, request/response
├── utils/        # hàm thuần, định dạng ngày/tiền
├── constants/    # routes, permissions, queryKeys, config
├── locales/      # vi/en JSON theo nghiệp vụ; resources.ts
├── data/         # mock-data.json
└── styles/       # globals.css (IPOMS Enterprise)
```

### Feature theo nghiệp vụ (Report 3)

| Feature | Phạm vi |
| --- | --- |
| `auth` | Đăng nhập, phiên, profile và đổi mật khẩu khi được triển khai |
| `accounts` | Tài khoản nội bộ, gán role, bật/tắt và reset PIN |
| `access-control` | Vai trò, quyền và data scope kế thừa |
| `employees` | Hồ sơ nhân viên |
| `dealers` | Đại lý/chi nhánh, tài khoản Dealer/Branch theo luồng Sales, xác minh mã, Sales phụ trách |
| `catalog` | Tròng kính, phôi, quy đổi tròng–phôi, dịch vụ bổ sung, giới hạn kỹ thuật |
| `pricing` | Phiên bản bảng giá, bản nháp, publish |
| `orders` | Đơn RX, chi tiết, tiếp nhận/trả về, recall, in/xuất đơn |
| `production` | JOB, công đoạn, trạm worker, tuyến và cấu hình công đoạn |
| `quality` | QC, báo lỗi, remake/rework, danh mục lỗi |
| `delivery` | Đợt giao, trạng thái và kết quả giao hàng |
| `warranties` | Yêu cầu/phiếu bảo hành, xác minh và quyết định |
| `finance` | Công nợ, hạn mức, credit/approval requests, giao dịch thanh toán |
| `reports` | Dashboard, thống kê sản xuất/KPI, phân tích tròng kính/phôi, xuất báo cáo |
| `settings` | Tham số hệ thống |

Các role dùng chung feature theo quyền; không tạo thư mục `admin`, `accountant`, `director`…

## Quy tắc code

- Chia feature theo nghiệp vụ, không theo role. Tái sử dụng code giữa các role; không import chéo feature hoặc từ feature lên `app`.
- Luồng dữ liệu: **page/component → hook → feature API → services/apiClient → backend**.
  Không gọi HTTP trực tiếp trong UI; không import JSON mẫu vào component.
- TanStack Query quản lý dữ liệu API/cache; state giao diện nằm trong component/hook.
  Dùng query key chung và invalidate sau mutation.
- Trước khi thêm API, kiểm tra API Catalog và code hai phía; ưu tiên dùng lại/mở rộng.
  Theo quy trình repository khi đề xuất endpoint mới. Không tự suy đoán schema hoặc business rules.
- Màn mới: export page qua `features/<feature>/index.ts`; cập nhật `routes.ts`, `AppRouter.tsx`,
  `permissions.ts` và `layouts/navigation.ts` khi cần. Backend vẫn kiểm tra quyền/nghiệp vụ.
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

## Dữ liệu mẫu và tài liệu feature

- Dữ liệu mẫu đặt tại `src/data/mock-data.json`, truy cập qua `services/mock/`; không import trực tiếp vào UI.
- Chế độ mock chỉ phục vụ phát triển; thao tác chưa hỗ trợ trả lỗi rõ ràng, không tự gọi API thật.
  Phiên mock tách khỏi phiên thật. Không đưa thông tin thật vào dữ liệu mẫu hoặc tự thêm schema nghiệp vụ chưa xác nhận.
- README feature ghi phạm vi, file liên quan, luồng xử lý, trạng thái API/mock và cách kiểm tra.
  Chi tiết đăng nhập, khôi phục mật khẩu và tài khoản mẫu: [auth/README.md](src/features/auth/README.md).
