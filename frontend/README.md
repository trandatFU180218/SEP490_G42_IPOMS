# IPOMS Frontend

React 19 + TypeScript + Vite, Tailwind CSS v4, shadcn/ui (Radix UI), React Router 7, TanStack Query 5, Axios.

## Chạy local

```bash
npm install
npm run dev        # http://localhost:5173, /api được proxy sang http://localhost:8080
npm run typecheck  # kiểm tra kiểu TypeScript
npm run lint       # oxlint
npm run build      # typecheck + build production vào dist/
```

Biến môi trường: copy `.env.example` thành `.env` nếu cần đổi `VITE_API_BASE_URL` (mặc định `/api/v1`).

## Cấu trúc thư mục

```
src/
├── main.tsx                 # entry point
├── app/                     # khởi tạo ứng dụng, router, provider, route guard
│   ├── App.tsx
│   ├── AppRouter.tsx        # khai báo toàn bộ route (lazy-load theo feature)
│   ├── ProtectedRoute.tsx   # chặn chưa đăng nhập / không đủ quyền
│   ├── HomeRedirect.tsx     # "/" -> trang mặc định theo vai trò
│   ├── pages/               # 403, 404, lỗi route
│   └── providers/           # QueryClient, AuthProvider (trạng thái đăng nhập)
├── layouts/                 # AuthLayout, MainLayout, StationLayout + Sidebar, UserMenu
├── features/                # mỗi nghiệp vụ là một module độc lập
│   └── <feature>/
│       ├── api/             # hàm gọi API của feature (dùng services/apiClient)
│       ├── components/      # component chỉ dùng trong feature
│       ├── hooks/           # TanStack Query hooks của feature
│       ├── pages/           # trang gắn vào route
│       └── index.ts         # public API: chỉ export các page
├── components/
│   ├── ui/                  # shadcn/ui: button, input, dialog, table, ...
│   └── common/              # DataTable, Pagination, PageHeader, EmptyState, ...
├── services/                # apiClient.ts (Axios + interceptor), tokenStorage.ts
├── hooks/                   # useAuth, useDebounce, usePagination, useMediaQuery
├── types/                   # ApiResponse<T>, PageResponse<T>, AuthUser, OrderResponse, ...
├── utils/                   # cn, format (ngày, tiền VND, số), string
├── constants/               # ROUTES, ROLES, PERMISSIONS, DEFAULT_PAGE_SIZE, QUERY_KEYS
└── styles/globals.css       # Tailwind + design token (CSS variables)
```

Features hiện có: `auth`, `users`, `dealers`, `orders`, `production`, `qc`, `shipping`, `reports`.
`auth` và `orders` là ví dụ hoàn chỉnh; các feature khác đang là trang khung.

## Quy tắc phụ thuộc

- `app` → `layouts`, `features`, `styles`
- `features` → `services` và lớp dùng chung (`components`, `hooks`, `types`, `utils`, `constants`)
- `layouts` → lớp dùng chung
- Feature **không import lẫn nhau** và không import từ `app`; phần dùng chung đưa xuống lớp shared.
- Không gọi `axios` trực tiếp trong component: luôn qua `features/<x>/api` → `services/apiClient`.

## Thêm một feature / trang mới

1. Tạo `src/features/<feature>/api/<feature>Api.ts` dùng `http.get/post/...` (tự bóc `ApiResponse<T>`).
2. Thêm query key vào `constants/queryKeys.ts`, viết hook `useXxx` trong `hooks/` bằng `useQuery`/`useMutation`.
3. Tạo page trong `pages/`, export trong `index.ts`.
4. Thêm path vào `constants/routes.ts`, quyền vào `constants/permissions.ts`,
   route vào `app/AppRouter.tsx` (`guarded(...)`) và menu vào `layouts/navigation.ts`.

Thêm component shadcn/ui: `npx shadcn@latest add <component>` (cấu hình trong `components.json`).

## Quy ước đặt tên

| Loại | Quy ước | Ví dụ |
| --- | --- | --- |
| Component, page, layout | PascalCase `.tsx` | `OrderListPage.tsx` |
| Hook | `useXxx.ts` | `useOrders.ts` |
| API module | `<feature>Api.ts` | `orderApi.ts` |
| Hằng số | UPPER_SNAKE_CASE | `ROUTES`, `DEFAULT_PAGE_SIZE` |
| Kiểu dữ liệu khớp DTO backend | tên giống DTO | `OrderResponse`, `CreateOrderRequest` |
