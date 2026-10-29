# IPOMS Frontend

React 19 + TypeScript + Vite, Tailwind CSS v4, shadcn/ui (Radix UI), React Router 7, TanStack Query 5, Axios; Ant Design 6; i18next + react-i18next (Việt/Anh).

## Bắt buộc đọc trước mỗi yêu cầu sửa frontend

Tài liệu này là bản đồ đi code của frontend IPOMS, áp dụng cho thành viên nhóm và AI assistant.
**Ở đầu mỗi yêu cầu tạo/sửa frontend, phải đọc lại `frontend/README.md` trước khi phân tích hoặc chỉnh code**, kể cả yêu cầu chỉ sửa giao diện, sửa lỗi, thêm màn hoặc chuyển thiết kế Figma thành code. Sau đó đọc các file thực tế liên quan; README mô tả cấu trúc, không thay thế việc kiểm tra implementation.

Trước khi sửa:

1. Đọc README này và [cấu trúc dự án](../docs/project-structure.md). Tuân thủ hướng dẫn repository áp dụng cho phạm vi đang sửa.
2. Xác định nghiệp vụ thuộc feature nào; kiểm tra page, component, hook, type và hàm API đã có để dùng lại hoặc mở rộng.
3. Xác định các điểm cần nối: route, layout, menu, quyền, query key và API. Với sửa nhỏ, chỉ thay đổi những điểm thực sự liên quan.
4. Khi làm API, đọc [API Catalog](../docs/api-catalog.md), kiểm tra cả backend và frontend; không coi endpoint mới chỉ được gọi ở frontend là API backend đã hoàn thiện. Thực hiện quy trình dùng lại/mở rộng/tạo mới trong tài liệu cấu trúc và `CLAUDE.md` ở gốc repository.
5. Sau khi sửa code, chạy kiểm tra phù hợp, đọc lại thay đổi và cập nhật README nếu cấu trúc hoặc cách sử dụng đã đổi. Với thay đổi chỉ tài liệu, kiểm tra nội dung, đường dẫn và Markdown.

Không sao chép toàn bộ code từ Figma Make thành một cấu trúc ứng dụng thứ hai. Phân tách giao diện và tương tác vào các thư mục dưới đây, dùng lại router, provider, layout và component hiện có.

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
│   └── providers/           # QueryClient, AuthProvider, UiProvider (AntD + locale)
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
├── locales/                 # resources.ts + vi/en: common, navigation, auth, orders, pages
├── services/                # apiClient.ts, tokenStorage.ts, i18n.ts
├── hooks/                   # useAuth, useDebounce, usePagination, useMediaQuery
├── types/                   # ApiResponse<T>, PageResponse<T>, AuthUser, OrderResponse, ...
├── utils/                   # cn, format (ngày, tiền VND, số), string
├── constants/               # ROUTES, ROLES, PERMISSIONS, DEFAULT_PAGE_SIZE, QUERY_KEYS
└── styles/                  # globals.css (Tailwind), antdTheme.ts (AntD token)
```

Features hiện có: `auth`, `users`, `dealers`, `orders`, `production`, `qc`, `shipping`, `reports`.
`auth` và `orders` là ví dụ frontend có page, hook và hàm gọi API; điều này không có nghĩa backend tương ứng đã hoàn thiện. Các feature khác hiện chủ yếu là trang khung. Luôn kiểm tra code và API Catalog để xác định tình trạng thực tế.

## Trách nhiệm của 10 thư mục chính

| Thư mục | Trách nhiệm và nơi đặt code |
| --- | --- |
| `app/` | Khởi tạo ứng dụng, router, provider và quản lý authentication state. `AppRouter.tsx` đăng ký route; `ProtectedRoute.tsx` kiểm tra đăng nhập/quyền; `HomeRedirect.tsx` chọn trang mặc định. |
| `layouts/` | Khung màn dùng chung: header, sidebar, menu và vùng nội dung. Có `AuthLayout`, `MainLayout`, `StationLayout`; menu nằm trong `navigation.ts`. |
| `features/` | Module theo nghiệp vụ. Mỗi feature có `pages/`, `components/`, `hooks/`, `api/`, `index.ts`. Không tổ chức toàn bộ source theo vai trò người dùng. |
| `components/` | UI tái sử dụng giữa các feature: `ui/` cho các thành phần cơ bản theo shadcn/ui/Radix; `common/` cho DataTable, Pagination, PageHeader, EmptyState... |
| `services/` | Hạ tầng giao tiếp chung: `apiClient.ts` cấu hình Axios, header JWT, interceptor, chuẩn hóa lỗi; `tokenStorage.ts` quản lý lưu token. Hàm endpoint riêng của nghiệp vụ nằm trong `features/<feature>/api/`. |
| `hooks/` | Hook React dùng chung như `useAuth`, `useDebounce`, `usePagination`, `useMediaQuery`. Hook TanStack Query riêng nghiệp vụ nằm trong `features/<feature>/hooks/`. |
| `types/` | Kiểu dữ liệu dùng chung, request/response khớp hợp đồng API, ví dụ `ApiResponse<T>`, `PageResponse<T>`, `OrderResponse`. Kiểu chỉ dùng nội bộ một component có thể đặt cùng component đó. |
| `utils/` | Hàm thuần dùng chung: định dạng ngày, tiền VND, số, chuỗi và `cn`. Không phụ thuộc React và không thay thế business rules của backend. |
| `constants/` | Đường dẫn trong `routes.ts`, role/quyền trong `permissions.ts`, query key trong `queryKeys.ts`, cấu hình và phân trang. Dùng `ROUTES`, `PERMISSIONS`, `QUERY_KEYS`, `DEFAULT_PAGE_SIZE`. |
| `styles/` | Tailwind CSS, global styles và design token trong `globals.css`. Tái sử dụng màu, spacing, typography; tránh tạo nhiều bộ theme trùng nhau. |

## Quy tắc phụ thuộc và luồng dữ liệu

```text
app -> layouts / features / styles
layouts -> components / hooks / types / utils / constants
features -> services / components / hooks / types / utils / constants

Khi màn hình cần dữ liệu:
features/<feature>/pages hoặc components
    -> features/<feature>/hooks (TanStack Query)
    -> features/<feature>/api/<resource>Api.ts
    -> services/apiClient.ts (Axios + JWT + chuẩn hóa lỗi)
    -> Backend API
```

- `app` nối các thành phần để chạy ứng dụng; không đặt logic của từng màn vào router hoặc provider chung.
- Feature **không import lẫn nhau** và không import từ `app`. Phần nhiều feature cùng cần được đưa xuống lớp shared phù hợp.
- `components/common`, `hooks`, `utils`, `types` và `constants` không import ngược từ `features` hoặc `app`.
- Không gọi `axios` hoặc `http` trực tiếp trong page/component. Hàm endpoint của feature đi qua `features/<feature>/api` rồi dùng `services/apiClient`.
- Trường hợp API danh mục thực sự dùng chung giữa nhiều feature có thể đặt tại `services/catalogApi.ts`, dùng cùng `apiClient`; đây là quy ước được nêu trong tài liệu cấu trúc dự án. Chỉ thêm khi có nhu cầu thực tế và đã kiểm tra tái sử dụng.
- TanStack Query quản lý server state, cache, loading/error và invalidation. Trạng thái giao diện cục bộ như mở dialog, tab đang chọn, giá trị form chưa gửi nằm trong component/hook phù hợp.
- Frontend hiển thị, kiểm tra dữ liệu nhập để hỗ trợ người dùng và điều phối tương tác. Backend quyết định nghiệp vụ, kiểm tra quyền/data scope và xác nhận thay đổi dữ liệu.
- Ẩn menu/nút và bảo vệ route ở frontend không thay thế kiểm tra quyền tại API.

## Tìm đúng file trước khi sửa

| Việc cần làm | File/thư mục cần kiểm tra |
| --- | --- |
| Thêm hoặc sửa màn hình | `features/<feature>/pages/`, component và hook của feature đó |
| Thêm bộ lọc, dialog, biểu đồ riêng nghiệp vụ | `features/<feature>/components/` |
| Sửa component nhiều màn cùng dùng | Tìm component hiện có trong `components/ui/` và `components/common/` trước |
| Lấy dữ liệu, mutation, refresh sau khi lưu | `features/<feature>/hooks/`, API module hiện có, `constants/queryKeys.ts` |
| Hàm gọi API | `features/<feature>/api/`, `services/apiClient.ts`, `types/`, `../docs/api-catalog.md` |
| Thêm route | `constants/routes.ts`, `app/AppRouter.tsx`, export page trong `features/<feature>/index.ts` |
| Thêm hoặc sửa sidebar | `layouts/navigation.ts`, `layouts/components/Sidebar.tsx` |
| Quyền truy cập hoặc trang mặc định | `constants/permissions.ts`, `app/ProtectedRoute.tsx`, `app/HomeRedirect.tsx` và menu |
| Khung trang hoặc màn trạm | `layouts/MainLayout.tsx`, `AuthLayout.tsx`, `StationLayout.tsx` |
| Định dạng ngày, tiền, số | `utils/format.ts` và utility dùng chung hiện có |
| Màu, theme, global typography | `styles/globals.css`; kiểm tra component UI đang dùng token nào |

### Tổ chức màn theo nghiệp vụ, phân quyền theo vai trò

- Các feature hiện tại: `auth`, `users`, `dealers`, `orders`, `production`, `qc`, `shipping`, `reports`.
- Màn đại lý thuộc `dealers`; báo cáo thuộc `reports`. Các nhóm tài chính mới cần xác định ranh giới nghiệp vụ và API trước khi thêm feature.
- Không tạo hai bộ code trùng nhau chỉ vì Accountant và Director cùng sử dụng một nghiệp vụ. Ví dụ Credit Requests nên dùng chung page/component và kiểm soát thao tác bằng quyền.
- Không tự coi `MANAGER` hiện tại tương đương đầy đủ với Director trong SRS; kiểm tra hợp đồng role/quyền thực tế khi triển khai.

## Thêm một feature / trang mới

1. Đọc phần bắt buộc ở đầu README; tìm chức năng, component, hook và API tương tự đã có.
2. Chọn feature theo nghiệp vụ. Chỉ thêm các file thực sự cần; màn chỉ sửa UI không bắt buộc tạo API/hook mới.
3. Nếu dùng API, kiểm tra API Catalog và code hai phía. Ưu tiên dùng lại hoặc mở rộng. Không tạo endpoint chỉ khác cách lọc, không tạo API module thứ hai cho cùng resource. Nếu đề xuất API mới, làm theo quy trình xác nhận trong hướng dẫn repository.
4. Khai báo hoặc dùng lại request/response trong `types/`. Thêm hàm vào API module hiện có của resource, qua `http.get/post/...` từ `services/apiClient`.
5. Thêm query key vào `constants/queryKeys.ts`, tạo/dùng lại hook `useQuery` hoặc `useMutation` trong `features/<feature>/hooks/`. Sau mutation, invalidate các query liên quan.
6. Tạo page và component riêng nghiệp vụ; dùng lại component shared. Export page qua `features/<feature>/index.ts`.
7. Nếu có màn/đường dẫn mới, cập nhật `constants/routes.ts`, quyền trong `constants/permissions.ts`, route có guard trong `app/AppRouter.tsx` và menu trong `layouts/navigation.ts` nếu cần.
8. Kiểm tra loading, empty, lỗi API, lỗi field, quyền truy cập và ngăn gửi lặp cho những tương tác có liên quan. Backend phải kiểm tra lại quyền và nghiệp vụ.
9. Nếu thay đổi hợp đồng API, cập nhật `../docs/api-catalog.md`. Chạy `npm run typecheck` và `npm run lint`; chạy `npm run build` khi cần kiểm tra bundle hoặc cấu hình build.

Thêm component shadcn/ui: `npx shadcn@latest add <component>` (cấu hình trong `components.json`); trước hết kiểm tra component đó đã tồn tại chưa.

## Đa ngôn ngữ (i18n) và Ant Design

### Thiết kế chung

- Hai ngôn ngữ ban đầu: tiếng Việt (`vi`, mặc định) và tiếng Anh (`en`). Lựa chọn được lưu riêng tại `localStorage["ipoms.language"]`; đăng xuất không xóa lựa chọn này. Storage bị chặn thì chuyển ngôn ngữ vẫn hoạt động trong phiên hiện tại.
- `services/i18n.ts` khởi tạo một i18next instance với fallback tiếng Việt; `locales/resources.ts` đăng ký JSON đã đóng gói sẵn, không cần gọi API lấy bản dịch.
- `constants/languages.ts` chứa mã ngôn ngữ và storage key. `document.documentElement.lang` được đồng bộ khi đổi ngôn ngữ.
- `app/providers/AppProviders.tsx` bọc ứng dụng bằng `I18nextProvider` -> `UiProvider` -> `QueryClientProvider` -> `AuthProvider`.
- `UiProvider.tsx` cấu hình `ConfigProvider` và `App` của AntD; đồng bộ `vi_VN`/`en_GB` và Day.js `vi`/`en-gb`. Dùng `App.useApp()` hoặc hook context của AntD cho message/notification/modal để kế thừa locale/theme; tránh static `message.*`, `notification.*`, `Modal.confirm` ngoài context.
- `components/common/LanguageSwitcher.tsx` dùng AntD Select và có trong cả AuthLayout, MainLayout, StationLayout. Đổi ngôn ngữ cập nhật nhãn tại chỗ, không reload trang hoặc reset form/bộ lọc.
- `styles/antdTheme.ts` cấu hình theme AntD (xanh đậm `#163F3C`, radius 2 (panel 4), font 14, control 36). Màu primary/ring của Tailwind trong `globals.css` phải đồng bộ khi đổi palette. Đây là nền light theme; `.dark` hiện có của Tailwind không tự kích hoạt dark algorithm cho AntD.
- AntD styles dùng `StyleProvider layer`; CSS khai báo thứ tự `theme, base, antd, components, utilities` để Tailwind reset không ghi đè component. Không thêm `antd/dist/reset.css` toàn cục vì project đã có Tailwind reset.

### Bản đồ file

```text
src/
├── constants/languages.ts
├── locales/
│   ├── resources.ts
│   ├── vi/{common,navigation,auth,orders,pages}.json
│   └── en/{common,navigation,auth,orders,pages}.json
├── services/i18n.ts
├── app/providers/UiProvider.tsx
├── components/common/LanguageSwitcher.tsx
├── hooks/useApiErrorMessage.ts
└── styles/antdTheme.ts
```

`locales/` là lớp shared bổ sung cho bản đồ 10 thư mục ở trên. Bản dịch chia theo **nghiệp vụ/namespace**, không theo role. Khi thêm `finance` hoặc `reports`, tạo JSON cùng tên ở cả `vi` và `en`, rồi đăng ký vào `resources.ts`.

### Quy tắc bản dịch

1. Không hard-code nhãn, placeholder, tooltip, aria-label, trạng thái, validation và thông báo mới trong JSX. Dùng `useTranslation('<namespace>')` và key có nghĩa như `columns.total`, không dùng cả câu làm key.
2. Thêm cùng key ở cả hai ngôn ngữ. Dùng interpolation cho câu có biến; không ghép nhiều đoạn dịch thành câu. Với plural, dùng quy tắc plural của i18next và truyền `count`.
3. Menu và cấu hình tĩnh lưu translation key. Gọi `t()` trong component/hook để đổi ngôn ngữ cập nhật ngay; không dịch một lần ở cấp module. Cột bảng tương tự phải được tạo trong render hoặc memo có phụ thuộc bản dịch.
4. Không dịch ID, route, query key, permission, status code gửi API, mã JOB/mã đơn, tên khách hàng hoặc dữ liệu người dùng nhập. Chỉ dịch nhãn hiển thị.
5. Tiền vẫn là VND, ngày theo DD/MM/YYYY và múi giờ công ty theo `utils/format.ts`, dù UI dùng tiếng Anh. Không đổi tiền tệ hoặc thông số nghiệp vụ theo ngôn ngữ. DatePicker dùng `format="DD/MM/YYYY"`; chuyển giá trị sang định dạng hợp đồng API trước khi gửi.
6. Lỗi API cần dịch theo error code đã được thống nhất, không so khớp câu trả về. `useApiErrorMessage` hiện dịch `NETWORK_ERROR`/`HTTP_ERROR`; lỗi backend chưa có mapping vẫn giữ message gốc. Không tuyên bố backend đã hỗ trợ đa ngôn ngữ chỉ vì UI đã dịch.

Ví dụ trong page/component:

```tsx
import { Button } from 'antd'
import { useTranslation } from 'react-i18next'

export function SearchActions() {
  const { t } = useTranslation('common')
  return <Button>{t('close')}</Button>
}
// DatePicker: truyền placeholder={t('...')} và format="DD/MM/YYYY".
```

### Dùng AntD cùng component hiện có

- Ưu tiên AntD cho màn nghiệp vụ mới: Table, Form, Input, Select, DatePicker, Modal, Drawer, Tabs, Upload, Steps, Result, Alert và notification.
- Tailwind phụ trách layout, spacing và responsive. Theme component AntD chỉnh qua token, tránh CSS selector nội bộ hoặc `!important` tùy tiện.
- Giữ các wrapper shadcn/Radix đang dùng để chuyển dần; không đổi implementation của shared component nếu chưa kiểm tra tất cả nơi sử dụng. Một form hoặc dialog chỉ dùng một bộ component điều khiển để tránh lệch hành vi và focus.
- Không ép API AntD Table vào `DataTable` hiện có. Dùng AntD Table trực tiếp trong feature trước; chỉ tạo wrapper shared khi nhiều màn thực sự cần cùng hành vi. Phân trang/lọc qua API khi backend hỗ trợ, không chỉ lọc trang đang xem.
- AntD locale chỉ dịch nhãn sẵn của thư viện; nhãn nghiệp vụ/validation vẫn phải dùng i18next. `Form` validation và thông báo thao tác nên lấy `t()` ở thời điểm hiển thị, kể cả sau khi đổi ngôn ngữ.
- Không cài thêm thư viện form, bảng hoặc state chỉ để làm việc AntD/TanStack Query hiện đáp ứng được; kiểm tra `package.json` trước.

### Kiểm tra trước khi bàn giao

- Chạy typecheck, lint và build sau khi thay provider/dependency.
- Kiểm tra đổi Việt/Anh trên login, sidebar, header, bảng, nhãn trạng thái, lỗi và component AntD.
- Reload vẫn giữ lựa chọn; giá trị form/bộ lọc không bị xóa khi đổi ngôn ngữ; mã API/role không thay đổi.
- Kiểm tra cả trang desktop và station/mobile. AntD locale không thay thế quy định hiển thị VND, DD/MM/YYYY của IPOMS.
- Hiện nền i18n áp dụng cho các màn khung và ví dụ có sẵn; màn nghiệp vụ thêm sau phải bổ sung namespace/bản dịch tương ứng.

Tài liệu tham khảo chính thức: [AntD i18n](https://ant.design/docs/react/i18n/), [AntD + Tailwind CSS layers](https://ant.design/docs/react/compatible-style/), [react-i18next](https://react.i18next.com/).

## Quy ước đặt tên

| Loại | Quy ước | Ví dụ |
| --- | --- | --- |
| Component, page, layout | PascalCase `.tsx` | `OrderListPage.tsx` |
| Hook | `useXxx.ts` | `useOrders.ts` |
| API module | `<feature>Api.ts` | `orderApi.ts` |
| Hằng số | UPPER_SNAKE_CASE | `ROUTES`, `DEFAULT_PAGE_SIZE` |
| Kiểu dữ liệu khớp DTO backend | tên giống DTO | `OrderResponse`, `CreateOrderRequest` |

## Giao diện trước đăng nhập

- Bố cục tối giản theo hướng Figma: hai vùng phẳng, nền xanh nhạt bên trái và form trắng bên phải. Không gradient, hình trang trí, thẻ bo lớn hoặc bóng đổ. Mobile thu gọn một cột. Các màn recovery dùng chung layout để chuyển trang nhất quán.
- Layout chung nằm trong `layouts/AuthLayout.tsx`; thương hiệu dùng chung tại `components/common/AuthBrand.tsx`; page/form/hộp thoại hỗ trợ nằm trong `features/auth/`. Không nhập code hoặc logic demo từ thư mục Make.
- Form dùng AntD, Việt–Anh; modal nhân viên chỉ có mã nhân viên và PIN, không quét thẻ. Không hiển thị banner/chế độ xem thử.
- `features/auth/data/auth.seed.json` là dữ liệu khởi tạo. `localAuthRepository.ts` đọc JSON và lưu thay đổi vào localStorage key `ipoms.authDatabase.v1`. Trình duyệt không ghi lại file JSON trên ổ đĩa. Xóa key này để khởi tạo lại (đồng thời đăng xuất).
- `VITE_AUTH_SOURCE=local` là mặc định cho frontend hiện tại; `api` dùng lại `/auth/login` và `/auth/me` hiện có. Không tạo endpoint backend mới. Các luồng recovery/PIN chưa có backend sẽ báo chưa kết nối nếu chọn `api`.
- Luồng gọi: page/component → hook TanStack Query → repository cục bộ hoặc `authApi` hiện có. Không lưu dữ liệu ngay trong component. JSON chỉ chứa tài khoản mẫu, không chứa thông tin người dùng thật. Password/PIN lưu PBKDF2-SHA256, salt riêng; đây là xác thực cục bộ cho phát triển giao diện, không thay thế backend hoặc phân quyền máy chủ khi triển khai.
- Tách luồng: form chính chỉ dành cho **DEALER** bằng tài khoản/mật khẩu; modal nội bộ dành cho **LAB_LEAD, QC, WORKER, SALES, ACCOUNTANT, DIRECTOR, ADMIN** bằng mã nhân viên + PIN.
- Dealer mẫu: `dealer` / **123456**, email `dealer@ipoms.local`. Mã nhân viên mẫu: `lablead`, `qc`, `worker`, `sales`, `accountant`, `director`, `admin`; tất cả PIN **123**. Nhân viên không đăng nhập hoặc reset mật khẩu qua form Dealer. Không dùng mã NV001/NV002 nữa.
- JSON phân biệt `accountType: EMPLOYEE | DEALER`; nhân viên có `employeeCode`, PIN hash và `password: null`; đại lý có password hash và không có PIN. Revision 2 tự nâng dữ liệu đã lưu, bổ sung Lab Lead/Sales, cập nhật mã/PIN/role và hủy phiên/link cũ. Mật khẩu Dealer đã tự đổi được giữ lại.
- Frontend có role DIRECTOR và LAB_LEAD riêng; vẫn giữ MANAGER/TECHNICIAN để tương thích dữ liệu cũ. Home mặc định: Admin → Users, Director → KPI, Lab Lead → Production, QC/Worker → trạm tương ứng, Sales/Dealer → Orders, Accountant → Dealers. Quyền Lab Lead hiện giới hạn xem đơn hàng/sản xuất/QC trên các màn sẵn có; không có quyền quản trị tài khoản.
- Forgot Password lưu yêu cầu và liên kết trong `outbox` cục bộ, không gửi email. Có thể mở link ngay trong màn xác nhận; link hiệu lực 15 phút, dùng một lần; gửi lại sau 30 giây và vô hiệu link trước. Email không tồn tại không tạo link. Reset cập nhật hash, hủy phiên cũ; mật khẩu mới dùng được sau reload. Khôi phục mật khẩu chỉ áp dụng cho Dealer; PIN nhân viên quản lý riêng.
- Phiên cục bộ tồn tại 8 giờ, được kiểm tra lại khi reload và xóa khi đăng xuất. Token có prefix `ipoms-local:` không được gửi backend; các màn nghiệp vụ chưa có dữ liệu local sẽ báo chưa có dữ liệu thay vì gửi yêu cầu bằng phiên local.
- Ghi nhớ chỉ lưu tên đăng nhập, không lưu mật khẩu/PIN rõ. Đóng modal xóa dữ liệu nhập. Kiểm tra sai tài khoản/PIN, reset token hết hạn/đã dùng, gửi lại, đổi ngôn ngữ, reload và mobile khi sửa luồng auth.

## Màu chữ và hình dáng giao diện

- Màu chữ chính và màu thương hiệu: `#163f3c`; chữ phụ: `#526e68`, theo mẫu tiêu đề “Rõ từng bước”. Giữ nguyên font Inter hiện tại.
- Token màu Tailwind/shadcn tại `src/styles/globals.css`; token Ant Design tại `src/styles/antdTheme.ts`. Khi sửa palette, đồng bộ cả hai. Component dùng `text-foreground`, `text-muted-foreground`, `text-primary`, `bg-primary`, tránh màu chữ cố định trong JSX.
- Input/nút bo 2px, panel/modal tối đa 4px; ưu tiên đường viền, không bóng đổ hay trang trí thừa. Avatar và trạng thái có thể giữ hình dạng riêng khi có mục đích rõ ràng.
- Chữ trên nút/nền tối vẫn sáng; lỗi, cảnh báo và thành công giữ màu ngữ nghĩa. Không ép mọi chữ về một màu làm mất độ tương phản.

- Đổi mật khẩu Dealer mẫu: tài khoản còn dùng credential khởi tạo tự nhận mật khẩu mới từ seed; mật khẩu đã đổi qua Reset Password được giữ nguyên. Các phiên/link reset của tài khoản được cập nhật sẽ bị vô hiệu.
