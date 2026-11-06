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
└── styles/       # globals.css (palette 60–30–10)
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

- **Dùng HeroUI 3 cho UI component**: Button, TextField/InputGroup, Checkbox, Select, Modal, Table, Chip…
  Tailwind CSS phụ trách layout, spacing, responsive. Không dùng Ant Design hoặc thêm shadcn/ui mới.
  HeroUI 3 dùng compound components và `onPress`; không áp dụng API HeroUI 2/AntD.
- Nhận diện thương hiệu dùng PNG gốc tại `public/Image/zenoptic.png` và
  `public/Image/vnoptictech.png` (kèm nhãn “Sản xuất bởi”). Tái sử dụng `components/common/BrandLogo.tsx`;
  giữ tỉ lệ và PNG gốc, chỉ cắt khoảng trắng bằng viewBox; dùng `onDark` để hiển thị logo đơn sắc sáng trên nền tối, không bọc card trắng. Slogan chính thức: **See the world better than now**.
- **Minimalism / Japandi**: tối giản, nhiều khoảng trống, bề mặt phẳng; không gradient, bóng đổ nặng hoặc trang trí dư.
  Góc bo nhẹ 4px; dùng khoảng cách, đường viền và phân cấp chữ nhất quán. Bố cục, kích thước và hành vi cụ thể được mô tả trong README của từng feature.
- **Hình dáng component thống nhất toàn dự án**: dùng HeroUI 3, dáng vuông vức, bo góc nhẹ **4px** cho
  Button, Input/InputGroup, Select/Popover, Card, Modal và khung Table. Thành phần nhỏ như Checkbox có thể bo **2px**.
  Dùng radius token chung trong `styles/globals.css`; không tự tăng độ bo hoặc dùng nút dạng viên thuốc (`rounded-full`).
  Avatar và chấm trạng thái được phép hình tròn theo chức năng. Không dùng bóng đổ nặng.
- **Button HeroUI**: `primary` cho hành động chính (nền Deep Ocean Navy, chữ trắng), `outline` cho hành động phụ,
  `ghost` cho thao tác nhẹ; thao tác nguy hiểm dùng màu ngữ nghĩa. Nhãn ngắn, rõ hành động; icon cùng nét và kích thước.
  Các nút cùng nhóm có chiều cao và khoảng cách nhất quán. Có hover, focus-visible, disabled và loading rõ ràng;
  dùng `isPending`/`isDisabled` để ngăn gửi lặp khi đang xử lý, nút chỉ có icon phải có `aria-label`.
- **Palette đã chốt: Cyan Slate & Ocean Cobalt — 60–30–10**, khai báo tại `styles/globals.css` và dùng chung HeroUI/Tailwind:
  Đây là bộ màu chính thức của frontend; các màn hình mới tuân theo token này, chỉ đổi palette khi người dùng yêu cầu rõ ràng.
  60% nền trắng sương biển `#F0F4F8` cho trang/form; 30% Deep Ocean Navy `#0A2540` cho heading, header/sidebar, nút chính và khung giao diện;
  10% cyan `#00D2FF` cho điểm nhấn, icon được chọn và minh họa quang học.
  Đây là định hướng cân bằng thị giác, không ép tỉ lệ pixel trên từng màn hình. Trên nền Deep Ocean Navy dùng chữ sáng/trắng;
  cyan dùng làm điểm nhấn hoặc đi cùng chữ Deep Ocean Navy, không làm chữ nhỏ trên nền sáng. Tông phụ pha từ palette;
  lỗi/cảnh báo giữ màu ngữ nghĩa. `--primary`/`--brand` là Deep Ocean Navy cho layout/heading;
  `--accent` là Deep Ocean Navy và `--accent-foreground` là trắng cho nút `primary` của HeroUI; `--highlight` là cyan. Không hardcode palette riêng trong JSX.
- **Màu bổ trợ theo chức năng** (cùng thuộc các nhóm 60–30–10, không chia thêm các mảng màu lớn):
  `#E2EEF7` (`ice`) cho bộ lọc/header bảng và hover; `#DDF7FC` (`cyan-soft`) cho vùng chọn/thông tin nhẹ;
  `#58738D` (`steel`) cho icon phụ; chữ nhỏ dùng biến thể đậm `#4A627A` để giữ tương phản.
  `#2563EB` (`info`/link) cho liên kết và trạng thái đang xử lý, nền `#E8F0FE`;
  `#0F766E` (`teal`/success) cho hoàn tất/thành công, nền `#DEF3EE`. Trạng thái luôn có nhãn, không chỉ phân biệt bằng màu.
  Các màu được khai báo thành token chung; nút chính và heading vẫn giữ navy, cyan sáng dùng làm điểm nhấn.
- **Phân bổ bố cục theo palette**: nền sáng là vùng làm việc chính; mảng Deep Ocean Navy tập trung ở điều hướng/header và CTA.
  Dùng card sáng, viền mảnh và header bảng xanh xám nhạt để phân nhóm nội dung. Cyan chỉ nhấn icon đang chọn,
  vạch chỉ vị trí hoặc minh họa; không phủ cyan cả bảng hay toàn bộ nhãn. Sidebar gọn, header thấp;
  vùng nội dung dùng nhịp khoảng cách 16/24/32px. Giữ tương phản chữ rõ và bố cục responsive.
- **Font**: Plus Jakarta Sans SemiBold/Bold (600/700) cho tiêu đề; Inter Regular/Medium (400/500) cho nội dung,
  nhãn, input và số liệu. Font được đóng gói local qua `@fontsource-variable/*` trong `src/main.tsx`;
  dùng `font-heading` cho tiêu đề không phải thẻ h1–h6, `font-sans` cho nội dung. Không mặc định dùng chữ nghiêng;
  chỉ dùng khi có mục đích rõ ràng, tránh italic cho thông số và nhãn form.
- **Quy chuẩn form** (token tại `styles/globals.css`, áp dụng chung HeroUI):

  | Thành phần | Quy chuẩn |
  | --- | --- |
  | Nền | `#F0F4F8` |
  | Viền input | `#CCD8E4`, nét mảnh 1px |
  | Focus/active | Chữ, viền và focus ring `#0A2540` |
  | Nút hành động chính (ví dụ Đặt đơn) | Nền `#0A2540`, chữ `#FFFFFF` |
  | Hướng dẫn kỹ thuật / ghi chú | `#4A627A` (xanh thép đậm, đủ tương phản cho chữ nhỏ) |

- Import `tailwindcss` trước `@heroui/styles`. HeroUI 3 không cần HeroUIProvider;
  `UiProvider` dùng React Aria `I18nProvider` để đồng bộ `vi-VN` / `en-GB`.
- Nhãn/validation dùng `useTranslation`; thêm key ở cả `locales/vi` và `locales/en`, đăng ký namespace tại `locales/resources.ts`.
  Lỗi API dịch theo code qua `useApiErrorMessage`. Đổi ngôn ngữ không reset form.
  Ngày `DD/MM/YYYY`, tiền VND qua `utils/format.ts`.

## Dữ liệu mẫu và tài liệu feature

- Dữ liệu mẫu đặt tại `src/data/mock-data.json`, truy cập qua `services/mock/`; không import trực tiếp vào UI.
- Chế độ mock chỉ phục vụ phát triển; thao tác chưa hỗ trợ trả lỗi rõ ràng, không tự gọi API thật.
  Phiên mock tách khỏi phiên thật. Không đưa thông tin thật vào dữ liệu mẫu hoặc tự thêm schema nghiệp vụ chưa xác nhận.
- README feature ghi phạm vi, file liên quan, luồng xử lý, trạng thái API/mock và cách kiểm tra.
  Chi tiết đăng nhập, khôi phục mật khẩu và tài khoản mẫu: [auth/README.md](src/features/auth/README.md).
