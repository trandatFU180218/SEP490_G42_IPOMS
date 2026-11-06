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
└── styles/       # globals.css (palette Sage & Concrete)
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
  giữ tỉ lệ/màu gốc, chỉ cắt khoảng trắng quanh logo bằng viewBox. Slogan chính thức: **See the world better than now**.
- **Sage & Concrete / Japandi**: tối giản, nhiều khoảng trống, bề mặt phẳng; không gradient, bóng đổ nặng hoặc trang trí dư.
  Góc bo nhẹ 4px; dùng khoảng cách, đường viền và phân cấp chữ nhất quán. Bố cục, kích thước và hành vi cụ thể được mô tả trong README của từng feature.
- Palette nằm tại `styles/globals.css`, dùng chung cho HeroUI và Tailwind:
  `#F8F9F6` nền kem; `#D6DCD5` section/sidebar; `#A3B0A7` điểm nhấn sage;
  `#2A2F2D` chữ/icon; `#4A6B63` link và accent phụ. Nút hành động chính dùng quy chuẩn form bên dưới.
  Tông phụ được pha từ palette; lỗi/cảnh báo giữ màu ngữ nghĩa. Không gán palette riêng trong JSX.
- **Font**: Plus Jakarta Sans SemiBold/Bold (600/700) cho tiêu đề; Inter Regular/Medium (400/500) cho nội dung,
  nhãn, input và số liệu. Font được đóng gói local qua `@fontsource-variable/*` trong `src/main.tsx`;
  dùng `font-heading` cho tiêu đề không phải thẻ h1–h6, `font-sans` cho nội dung. Không mặc định dùng chữ nghiêng;
  chỉ dùng khi có mục đích rõ ràng, tránh italic cho thông số và nhãn form.
- **Quy chuẩn form** (token tại `styles/globals.css`, áp dụng chung HeroUI):

  | Thành phần | Quy chuẩn |
  | --- | --- |
  | Nền | `#F8F9F6` |
  | Viền input | `#D6DCD5`, nét mảnh 1px |
  | Focus/active | Chữ, viền và focus ring `#27403E` |
  | Nút hành động chính (ví dụ Đặt đơn) | Nền `#27403E`, chữ `#FFFFFF` |
  | Hướng dẫn kỹ thuật / ghi chú | `#4A5568` |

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
