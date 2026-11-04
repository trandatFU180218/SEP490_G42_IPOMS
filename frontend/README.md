# IPOMS Frontend

React 19 · TypeScript · Vite · React Router · Ant Design · Tailwind CSS · TanStack Query · Axios · i18next (Việt/Anh).

## Đọc trước khi sửa

**Mỗi lần tạo/sửa frontend, đọc README này trước, sau đó kiểm tra code liên quan.**
Tuân thủ [hướng dẫn repository](../CLAUDE.md), [cấu trúc dự án](../docs/project-structure.md)
và [API Catalog](../docs/api-catalog.md). Chỉ làm frontend, không sửa backend nếu chưa được yêu cầu.

## Chạy dự án

```bash
npm install
npm run dev        # API thật: cần backend tại localhost:8080
npm run dev:mock   # JSON mẫu: chỉ test đăng nhập, không cần backend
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
├── components/   # ui/ và common/: UI dùng chung
├── services/     # apiClient, tokenStorage, i18n; mock/mockAdapter
├── hooks/        # hook dùng chung
├── types/        # TypeScript types, request/response
├── utils/        # hàm thuần, định dạng ngày/tiền
├── constants/    # routes, permissions, queryKeys, config
├── locales/      # vi/en JSON theo nghiệp vụ; resources.ts
├── data/         # mock-data.json
└── styles/       # globals.css và antdTheme.ts
```

Features hiện có: `auth`, `users`, `dealers`, `orders`, `production`, `qc`, `shipping`, `reports`.
Nhiều màn còn là khung; có hàm gọi API ở frontend không có nghĩa backend đã hỗ trợ.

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

- **Dùng Ant Design cho toàn bộ UI component**: Button, Input, Form, Table, Modal, Select…
  Tailwind CSS chỉ dùng cho layout, spacing và responsive. Khi sửa màn cũ, chuyển các component đang sửa sang Ant Design;
  không thêm component shadcn/ui mới. Component dùng chung phải dựa trên Ant Design; không chép nguyên ứng dụng Figma Make.
- Inter; màu chính `#163f3c`, chữ phụ `#526e68`; thiết kế vuông gọn, input/nút bo 2px, panel/modal tối đa 4px.
  Đồng bộ token giữa `styles/globals.css` và `styles/antdTheme.ts`.
- Nhãn/validation dùng `useTranslation`, thêm key ở cả `locales/vi` và `locales/en`;
  namespace mới đăng ký tại `locales/resources.ts`. Lỗi API dịch theo code qua `useApiErrorMessage`.
- `UiProvider` đồng bộ locale/theme AntD; dùng `App.useApp()` cho message/notification/modal.
  Giữ CSS layers hiện có, không thêm `antd/dist/reset.css` toàn cục.
- Đổi ngôn ngữ không reset form. Ngày `DD/MM/YYYY`, tiền VND qua `utils/format.ts`.

## Đăng nhập và dữ liệu mẫu

API thật: `/auth/login` nhận `{ login, password }`; `/auth/pin-login` nhận `{ employeeCode, pin }`.
Nhân viên đăng nhập bằng modal, PIN 4–6 chữ số. Axios gửi Bearer token; phiên hết hạn/401 thì đăng xuất.
Backend chưa có `/auth/me`, forgot/reset password hoặc thu hồi JWT; recovery hiện hướng dẫn liên hệ quản trị viên.

Chế độ `dev:mock` đọc `src/data/mock-data.json` qua `services/mock/mockAdapter.ts`:

| Cách đăng nhập | Tài khoản / mã nhân viên | Mật khẩu / PIN |
| --- | --- | --- |
| Modal nhân viên | `admin`, `director`, `lablead`, `qc`, `worker`, `sales`, `accountant` | PIN `1234` |
| Form đại lý | `dealer`, `dealer2` | Mật khẩu `123456` |
| Test tài khoản bị khóa (modal) | `inactive` | PIN `1234` |

Chỉ có dữ liệu đăng nhập và liên kết nhân viên/đại lý. `orders` để trống; chưa có schema hay mock API đơn hàng.
Thao tác chưa hỗ trợ trả `MOCK_NOT_IMPLEMENTED`, không gọi backend thật. Sửa JSON rồi reload để cập nhật mẫu.
Phiên mock (`ipoms.mock.*`) tách khỏi phiên thật (`ipoms.*`). Không đưa thông tin thật vào JSON mẫu.
