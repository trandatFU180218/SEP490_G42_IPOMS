# Roles – màn hình theo role

Đọc [README frontend](../../README.md) trước. Mỗi thư mục ở đây là **một role**; mở thư mục đó là thấy mọi màn hình của role.

## Cấu trúc

```text
roles/
├── index.ts          # Registry ROLE_MODULES + homeFor(), canOpen(); chỉ app/ và layouts/ import file này
├── types.ts          # RoleModule, RoleScreen, ScreenNav
├── <role>/
│   ├── routes.ts     # NGUỒN DUY NHẤT: màn hình, layout, menu, trang chủ của role
│   ├── pages/        # Trang chỉ role này dùng
│   ├── components/   # Component chỉ role này dùng (ghép từ domains/)
│   └── README.md     # Luồng thao tác, cách test (khi role có màn hình thật)
├── public/           # Chưa đăng nhập: login, quên/đặt lại mật khẩu
└── common/           # Mọi role đã đăng nhập: /account
```

Từ `routes.ts`, hệ thống tự sinh:
- **route guard:** role nào khai báo path thì được vào, role khác bị chuyển về 403 (`app/roleRoutes.tsx`);
- **sidebar:** các màn hình có `nav` (`layouts/navigation.ts`);
- **trang chủ** sau đăng nhập, và việc mở lại trang đã yêu cầu trước khi đăng nhập (`app/HomeRedirect.tsx`).

## Quy tắc

- **Role không import role khác.** Phần hai role cùng cần → chuyển xuống `domains/<module>/`. `npm run lint` báo lỗi nếu vi phạm.
- **Không gọi API trong `roles/`.** API, hook, luật nghiệp vụ nằm ở `domains/`. Lint chặn import domain API, HTTP client/Axios và gọi fetch/XMLHttpRequest trực tiếp; dùng domain hooks. Có thể import ApiError để hiển thị lỗi server.
- **Màn hình nhiều role dùng y hệt:** đặt ở `domains/<module>/pages/`, export hàm nạp trong `domains/<module>/screens.ts`,
  rồi mỗi role tham chiếu cùng hàm đó (ví dụ `loadOrderListPage`). Router gộp thành một route cho tất cả các role đó.
- **Cùng path nhưng mỗi role một giao diện:** mỗi role khai báo page riêng cho path đó; `app/RoleSwitch.tsx` chọn page theo role đăng nhập.
- **Thêm màn hình:** thêm một dòng vào `routes.ts`. Không cần sửa `AppRouter.tsx` hay `navigation.ts`.
  Màn chưa làm: bỏ `load`, hệ thống hiện trang "đang phát triển".
- **Chuyển một màn hình sang role khác:** dời dòng trong `routes.ts` (và thư mục page nếu là page riêng). Không đụng domain.
- Dòng không có `nav` có hai loại: màn hình mở từ màn khác (ví dụ Order Setup), hoặc **giữ quyền URL cũ không có menu** (có comment trong `routes.ts`). Nhóm cần quyết định giữ hay bỏ loại thứ hai.
- **Thao tác trong màn hình dùng chung** (ví dụ chỉ một role được bấm Hủy) kiểm tra bằng `hasRole()` từ `constants/permissions.ts`. Backend luôn kiểm tra lại.

## Role → màn hình

Bảng sinh từ `routes.ts` ngày tạo cấu trúc. Khi thêm hoặc sửa màn hình, cập nhật dòng tương ứng.
Role `MANAGER`, `TECHNICIAN`, `WAREHOUSE` trong `constants/permissions.ts` không có trong Report 3 và backend, nên chưa có module.

### admin (`ADMIN`) – trang chủ `/users`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/users` | Tài khoản người dùng | `roles/admin/pages/UserListPage` | UC-SA-02…05 |
| `/roles` | Vai trò và quyền | `roles/admin/pages/RoleManagementPage` | UC-SA-01 |
| `/employees` | Nhân viên | `roles/admin/pages/EmployeeListPage` | UC-SA-06 |
| `/catalog/products` | Danh mục tròng kính | `roles/admin/pages/ProductCatalogPage` | UC-SA-11…12 |
| `/catalog/blanks` | Danh mục phôi | Chưa làm (trang "đang phát triển") | System Admin actor / Master Data |
| `/catalog/conversions` | Quy đổi tròng – phôi | Chưa làm (trang "đang phát triển") | System Admin actor / Master Data |
| `/pricing` | Bảng giá | `roles/admin/pages/PriceListPage` | UC-SA-07…08 |
| `/catalog/technical-limits` | Giới hạn kỹ thuật | Chưa làm (trang "đang phát triển") | UC-SA-09 |
| `/catalog/additional-services` | Dịch vụ bổ sung | Chưa làm (trang "đang phát triển") | UC-SA-10 |
| `/production/configuration` | Công đoạn và tuyến | Chưa làm (trang "đang phát triển") | System Admin actor / Master Data |
| `/quality/defect-codes` | Danh mục lỗi | Chưa làm (trang "đang phát triển") | System Admin actor / Master Data |
| `/settings` | Tham số hệ thống | `roles/admin/pages/SystemSettingsPage` | System Admin actor / Master Data |
| `/orders` | — (không có menu) | `domains/order/pages/OrderListPage` (dùng chung) |  |
| `/dealers` | — (không có menu) | `domains/dealer/pages/DealerListPage` (dùng chung) |  |
| `/qc` | — (không có menu) | `domains/quality/pages/QcInspectionListPage` (dùng chung) |  |
| `/shipping` | — (không có menu) | `domains/delivery/pages/ShipmentListPage` (dùng chung) |  |
| `/reports/kpi` | — (không có menu) | `domains/report/pages/KpiReportPage` (dùng chung) |  |

### director (`DIRECTOR`) – trang chủ `/reports/overview`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/dealers` | Đại lý | `domains/dealer/pages/DealerListPage` (dùng chung) | UC-SL-01…04; UC-AC-01…04 |
| `/finance/credit-requests` | Yêu cầu tín dụng | Chưa làm (trang "đang phát triển") | UC-SL-12…13; UC-AC-06…08 |
| `/finance/approvals` | Yêu cầu phê duyệt | Chưa làm (trang "đang phát triển") | UC-DR-06…08 |
| `/reports/overview` | Dashboard tổng quan | Chưa làm (trang "đang phát triển") | UC-DR-01/05 |
| `/reports/products` | Phân tích tròng kính | Chưa làm (trang "đang phát triển") | UC-DR-02 |
| `/reports/blanks` | Phân tích sử dụng phôi | Chưa làm (trang "đang phát triển") | UC-DR-03 |
| `/reports/rx-technical` | Thống kê kỹ thuật RX | Chưa làm (trang "đang phát triển") | UC-DR-04 |
| `/reports/production` | Thống kê sản xuất | Chưa làm (trang "đang phát triển") | UC-AC-13…14; UC-LL-11 |
| `/catalog/lookup` | Tra cứu tròng kính và phôi | Chưa làm (trang "đang phát triển") | UC-DR-09 |
| `/orders` | — (không có menu) | `domains/order/pages/OrderListPage` (dùng chung) |  |
| `/qc` | — (không có menu) | `domains/quality/pages/QcInspectionListPage` (dùng chung) |  |
| `/shipping` | — (không có menu) | `domains/delivery/pages/ShipmentListPage` (dùng chung) |  |
| `/reports/kpi` | — (không có menu) | `domains/report/pages/KpiReportPage` (dùng chung) |  |

### accountant (`ACCOUNTANT`) – trang chủ `/dealers`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/dealers` | Đại lý | `domains/dealer/pages/DealerListPage` (dùng chung) | UC-SL-01…04; UC-AC-01…04 |
| `/dealers/verification` | Xác minh mã đại lý | Chưa làm (trang "đang phát triển") | UC-AC-16 |
| `/finance/debts` | Công nợ đại lý | Chưa làm (trang "đang phát triển") | UC-SL-05…07; UC-AC-02/05 |
| `/finance/debt-import` | Nhập số dư công nợ | Chưa làm (trang "đang phát triển") | UC-AC-05 |
| `/finance/payments` | Giao dịch thanh toán | Chưa làm (trang "đang phát triển") | UC-SL-08…10; UC-AC-09…12 |
| `/finance/credit-requests` | Yêu cầu tín dụng | Chưa làm (trang "đang phát triển") | UC-SL-12…13; UC-AC-06…08 |
| `/reports/production` | Thống kê sản xuất | Chưa làm (trang "đang phát triển") | UC-AC-13…14; UC-LL-11 |
| `/catalog/lookup` | Tra cứu tròng kính và phôi | Chưa làm (trang "đang phát triển") | UC-DR-09 |

### sales (`SALES`) – trang chủ `/orders`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/dealers` | Đại lý | `domains/dealer/pages/DealerListPage` (dùng chung) | UC-SL-01…04; UC-AC-01…04 |
| `/orders/new` | Tạo đơn RX | Chưa làm (trang "đang phát triển") | UC-DE-01 |
| `/orders` | Đơn hàng | `domains/order/pages/OrderListPage` (dùng chung) | UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10 |
| `/shipping` | Giao hàng | `domains/delivery/pages/ShipmentListPage` (dùng chung) | UC-CS-03/08; Sales actor |
| `/warranties/requests` | Yêu cầu bảo hành | Chưa làm (trang "đang phát triển") | UC-SL-11/16; UC-CS-11 |
| `/finance/debts` | Công nợ đại lý | Chưa làm (trang "đang phát triển") | UC-SL-05…07; UC-AC-02/05 |
| `/finance/payments` | Giao dịch thanh toán | Chưa làm (trang "đang phát triển") | UC-SL-08…10; UC-AC-09…12 |
| `/finance/credit-requests` | Yêu cầu tín dụng | Chưa làm (trang "đang phát triển") | UC-SL-12…13; UC-AC-06…08 |
| `/finance/discount-requests` | Đề xuất chiết khấu | Chưa làm (trang "đang phát triển") | UC-SL-14…15 |

### cs (`CS`) – trang chủ `/orders`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/orders` | Đơn hàng | `domains/order/pages/OrderListPage` (dùng chung) | UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10 |
| `/orders/recall-requests` | Yêu cầu thu hồi | Chưa làm (trang "đang phát triển") | UC-CS-02 |
| `/shipping` | Giao hàng | `domains/delivery/pages/ShipmentListPage` (dùng chung) | UC-CS-03/08; Sales actor |
| `/warranties/requests` | Yêu cầu bảo hành | `roles/cs/pages/WarrantyRequestQueuePage` (yêu cầu mới, tính phí) | UC-CS-11, UC-CS-14 |
| `/warranties` | Phiếu bảo hành | `roles/cs/pages/WarrantyTicketListPage`; chi tiết `/warranties/:ticketId` → `WarrantyTicketDetailPage` | UC-CS-04…07, 11, 14 |
| `/catalog/lookup` | Tra cứu tròng kính và phôi | Chưa làm (trang "đang phát triển") | UC-DR-09 |

### lab-lead (`LAB_LEAD`) – trang chủ `/production`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/orders` | Đơn hàng | `roles/lab-lead/pages/LabOrderListPage` (không giá, không tên đại lý) | UC-LL-10 |
| `/production` | Duyệt kỹ thuật Lab | `roles/lab-lead/pages/LabWorkspacePage` | UC-LL-01 |
| `/production/orders/:orderId/setup` | — (không có menu) | `roles/lab-lead/pages/OrderSetupPage` |  |
| `/production/orders/:orderId` | — (mở từ Danh sách đơn) | `roles/lab-lead/pages/LabOrderDetailPage` | UC-LL-02 |
| `/production/items` | Chi tiết tròng kính / JOB | `roles/lab-lead/pages/LabItemDetailPage` (ghép `domains/production/pages/ItemLookupPage`) | UC-LL-07 |
| `/production/stage-log` | Log công đoạn / làm nhanh | `roles/lab-lead/pages/StageLogPage` | DN A11 (cờ < ½ thời gian chuẩn) |
| `/quality/disposition` | Xử lý lỗi | `roles/lab-lead/pages/DefectDispositionPage` | UC-LL-04/05/06/08 |
| `/quality/remakes` | — (không có menu) | `DefectDispositionPage`, mở nhật ký lọc NEW_BLANK | UC-LL-04…05 |
| `/quality/rework` | — (không có menu) | `DefectDispositionPage`, mở nhật ký lọc SAME_LENS | UC-LL-06 |
| `/warranties` | Yêu cầu bảo hành | `roles/lab-lead/pages/WarrantyReleasePage` | UC-LL-12 |
| `/reports/blanks` | — (ẩn đến khi triển khai) | Chưa làm (trang "đang phát triển") | UC-DR-03 |
| `/reports/rx-technical` | — (ẩn đến khi triển khai) | Chưa làm (trang "đang phát triển") | UC-DR-04 |
| `/reports/production` | Thống kê sản xuất | `domains/report/pages/WorkerStatisticsPage` | UC-LL-11 |
| `/catalog/lookup` | — (ẩn đến khi triển khai) | Chưa làm (trang "đang phát triển") | UC-DR-09 |
| `/qc` | — (không có menu) | `domains/quality/pages/QcInspectionListPage` (dùng chung) | UC-QC-04 (xem) |

Sidebar Lab Lead chỉ hiển thị các màn đã có code ở trên. Route dự kiến được giữ để không thay đổi quyền URL; Order Setup mở từ hàng chờ.

### qc (`QC`) – trang chủ `/station/qc`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/station/qc` (Station) | Trạm kiểm định QC | `roles/qc/pages/QcStationPage` | UC-QC-01…02 |
| `/production/items` | Chi tiết tròng kính / JOB | `roles/qc/pages/QcItemDetailPage` (ghép `domains/production/pages/ItemLookupPage`) | UC-QC-03 |
| `/qc` | Báo cáo QC | `domains/quality/pages/QcInspectionListPage` (dùng chung) | UC-QC-04 |
| `/warranties/verification` | Xác minh lỗi bảo hành | `roles/qc/pages/WarrantyVerificationPage` | UC-QC-05 |

### worker (`WORKER`) – trang chủ `/station/production`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/station/production` (Station) | JOB và công đoạn | `roles/worker/pages/ProductionStationPage` | UC-WK-01…04 |
| `/production/packing` | Đóng gói / Sẵn sàng giao | `roles/worker/pages/PackingPage` | UC-WK-05 |

### dealer (`DEALER`) – trang chủ `/orders`

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/orders` | Đơn hàng | `domains/order/pages/OrderListPage` (dùng chung) | UC-DE-04 |

Khung và phạm vi Head Office/Branch xem tại [dealer/README.md](dealer/README.md).

### public, common

| Path | Trang |
| --- | --- |
| `/login`, `/forgot-password`, `/reset-password` | `roles/public/pages/*` |
| `/account` | `roles/common/pages/AccountPage` (mọi role) |
