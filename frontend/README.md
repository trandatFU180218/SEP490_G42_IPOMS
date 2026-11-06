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
- **Button HeroUI**: `primary` cho hành động chính (nền màu chủ đạo, chữ trắng), `outline` cho hành động phụ,
  `ghost` cho thao tác nhẹ; thao tác nguy hiểm dùng màu ngữ nghĩa. Nhãn ngắn, rõ hành động; icon cùng nét và kích thước.
  Các nút cùng nhóm có chiều cao và khoảng cách nhất quán. Có hover, focus-visible, disabled và loading rõ ràng;
  dùng `isPending`/`isDisabled` để ngăn gửi lặp khi đang xử lý, nút chỉ có icon phải có `aria-label`.
- **Kích thước control**: mặc định 40px cho input/select/button; cỡ lớn 48px cho hành động nổi bật,
  cỡ nhỏ 32px cho thao tác phụ. Dùng token `--control-height*`, giữ control cùng hàng có chiều cao thống nhất.
  Giữ nhãn 14px, thông báo lỗi 12px có line-height rõ ràng; trạng thái loading/error/empty/success được hiển thị phù hợp.
- **Bảng màu giao diện**: Cobalt Ice mặc định, Ocean, Forest, Graphite, Teal Mist, Sage & Amber và Indigo Silver.
  Khai báo tại `styles/palettes.ts`; `services/palettePreference.ts` áp dụng biến CSS trước khi render.
  Màu chính thức: Cobalt Ice — nền `#F3F6FC`, chủ đạo `#173B70`, điểm nhấn `#60A5FA`.
  Áp dụng mặc định khi chưa chọn hoặc giá trị lưu không hợp lệ; giữ lựa chọn cá nhân đã lưu.
  Người dùng chọn tại Tài khoản → Tùy chọn; lưu `ipoms.ui.palette` theo trình duyệt, đồng bộ giữa các tab.
  Không gọi API hoặc thêm thư viện; lựa chọn không thay đổi trên thiết bị khác. Storage bị chặn vẫn đổi được trong tab hiện tại.
  Palette thay đồng bộ nền, bề mặt, heading/nút chính, viền, chữ phụ, link, hover/focus, vùng chọn và minh họa.
  Giữ nguyên logo, màu thông tin (`--info`), lỗi, cảnh báo và thành công. Màu nhấn sáng không dùng cho chữ nhỏ trên nền sáng.
  Dùng token HeroUI/Tailwind, không hardcode màu giao diện trong JSX (ngoại trừ các mẫu màu của bộ chọn).
  Tỉ lệ 60–30–10 là định hướng thị giác, không ép pixel. `--accent` là màu nút chính, `--highlight` là màu nhấn.

  | Palette | Nền | Chủ đạo | Điểm nhấn |
  | --- | --- | --- | --- |
  | Ocean | #F0F4F8 | #0A2540 | #00D2FF |
  | Forest | #F4F7F6 | #1B3B36 | #2BE6A3 |
  | Graphite | #F4F5F7 | #181E29 | #A3E635 |
  | Teal Mist | #F1F7F7 | #164E52 | #22D3C5 |
  | Cobalt Ice (mặc định) | #F3F6FC | #173B70 | #60A5FA |
  | Sage & Amber | #F0F3EF | #233831 | #FF9F29 |
  | Indigo Silver | #F4F5FA | #30365B | #A5B4FC |

- **Phân bổ 60–30–10 trên từng màn**: 60% nền sáng `--background` cho vùng làm việc/form/bảng;
  30% màu chủ đạo thể hiện rõ ở sidebar đậm (`--sidebar`), tiêu đề và CTA; header giữ `--surface` sáng.
  10% màu nhấn dùng cho icon/vạch của mục hiện tại, dấu chọn, đường nhấn ngắn dưới tiêu đề và minh họa.
  Sidebar dùng chữ sáng, chữ phụ/viền/hover riêng cho nền tối; không tái dùng chữ phụ của form sáng.
  Mục đang chọn có nền pha màu nhấn, icon và vạch chỉ vị trí; trạng thái có nhãn và dấu hiệu ngoài màu.
  Trang không có sidebar (Dealer/Branch) vẫn giữ nền sáng, tiêu đề/CTA màu chủ đạo và đường nhấn theo palette;
  không thêm sidebar hay mảng trang trí lớn để ép đủ tỉ lệ. Bố cục login giữ hai cột đã chốt.
  Form và bảng ưu tiên độ rõ, card chỉ nhóm dữ liệu thật; không phủ màu nhấn cả bảng hoặc card trạng thái trống.
  Dùng nhịp khoảng cách 16/24/32px, bo 4px và bố cục responsive. Đây là phân cấp thị giác, không là tỉ lệ pixel bắt buộc.
- **Điều hướng nội bộ**: sidebar cao toàn màn hình, có thể thu gọn chỉ còn icon bằng nút ba gạch ở đầu sidebar;
  header và logo nằm trong vùng nội dung bên phải sidebar;
  desktop nhớ trạng thái theo tài khoản, mobile dùng drawer. Dealer/Branch không có sidebar nội bộ.
  Ánh xạ menu theo Report 3 và trạng thái từng màn hình tại [layouts/README.md](src/layouts/README.md).
- **Font**: Plus Jakarta Sans SemiBold/Bold (600/700) cho tiêu đề; Inter Regular/Medium (400/500) cho nội dung,
  nhãn, input và số liệu. Font được đóng gói local qua `@fontsource-variable/*` trong `src/main.tsx`;
  dùng `font-heading` cho tiêu đề không phải thẻ h1–h6, `font-sans` cho nội dung. Không mặc định dùng chữ nghiêng;
  chỉ dùng khi có mục đích rõ ràng, tránh italic cho thông số và nhãn form.
- **Quy chuẩn form** (token tại `styles/globals.css`, áp dụng chung HeroUI):

  | Thành phần | Quy chuẩn |
  | --- | --- |
  | Nền | `--background` (Cobalt Ice: `#F3F6FC`) |
  | Viền input | `--field-border`, nét mảnh 1px |
  | Focus/active | `--field-border-active` / `--focus` |
  | Nút hành động chính (ví dụ Đặt đơn) | Nền `--accent`, chữ `--accent-foreground` |
  | Hướng dẫn kỹ thuật / ghi chú | `--muted-foreground`, đủ tương phản cho chữ nhỏ |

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
