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

### admin (`ADMIN`) – trang chủ `/admin`

Chi tiết: [admin/README.md](admin/README.md).

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/admin` | Tổng quan quản trị | `roles/admin/pages/AdminHomePage` | Demo Administration |
| `/users` | Tài khoản người dùng | `roles/admin/pages/UserListPage` | UC-SA-02…05 |
| `/roles` | Vai trò và quyền | `roles/admin/pages/RoleManagementPage` | UC-SA-01 |
| `/employees` | Nhân viên | `roles/admin/pages/EmployeeListPage` | UC-SA-06 |
| `/catalog/products` | Danh mục tròng kính | `roles/admin/pages/ProductCatalogPage` | UC-SA-11, 12 |
| `/catalog/blanks` | Phôi và bảng quy đổi | `roles/admin/pages/BlankImportPage` (`/catalog/conversions` cùng màn) | UC-SA-14 |
| `/pricing` | Bảng giá | `roles/admin/pages/PriceListPage`, chi tiết `/pricing/:priceListId` | UC-SA-07, 08 |
| `/catalog/technical-limits` | Giới hạn kỹ thuật | `roles/admin/pages/TechnicalLimitPage` | UC-SA-09 |
| `/catalog/additional-services` | Dịch vụ bổ sung | `roles/admin/pages/AdditionalServicePage` | UC-SA-10 |
| `/production/configuration` | Công đoạn và tuyến | `domains/production/pages/ProductionConfigPage` (dùng chung) | UC-SA-15 |
| `/quality/defect-codes` | Danh mục lỗi | `domains/quality/pages/DefectCodeCatalogPage` (dùng chung) | UC-SA-16 |
| `/settings` | Tham số hệ thống | `roles/admin/pages/SystemSettingsPage` | UC-SA-13 |
| `/audit-logs` | Nhật ký kiểm toán | Chưa làm (PENDING: không có UC) | - |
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

### sales (`SALES`) – trang chủ `/dealers`

Theo Report 3 UC-SL-01…17; thanh toán theo CR-07 (Payment Request). Phạm vi: đại lý đang được giao (GBR-SL-01). Chi tiết: [sales/README.md](sales/README.md).

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/dealers` | Đại lý | `roles/sales/pages/DealerListPage` | UC-SL-01 |
| `/orders/new`, `/orders/:orderId/edit`, `/orders/:orderId/change` | Tạo đơn RX (2 đường dẫn sau không có menu) | `roles/sales/pages/SalesOrderFormPage` (chọn đại lý + `domains/order/pages/RxOrderFormPage` dùng chung) | UC-DE-01 flow 1.1, UC-DE-13, đổi đơn (file 00 §2) |
| `/orders` | Đơn hàng | `domains/order/pages/OrderListPage` (dùng chung) | UC-DE-04 |
| `/shipping` | Giao hàng | `domains/delivery/pages/ShipmentListPage` (dùng chung) | UC-CS-03/08; Sales actor |
| `/finance/debts` | Công nợ đại lý | `roles/sales/pages/DebtListPage` | UC-SL-05 |
| `/finance/payments` | Yêu cầu thanh toán | `roles/sales/pages/PaymentRequestListPage` | UC-SL-08 |
| `/dealers/new` | Không có menu | `roles/sales/pages/CreateDealerPage` | UC-SL-03 |
| `/dealers/:dealerId` | Không có menu | `roles/sales/pages/DealerDetailPage` (tab Thông tin / Chi nhánh / Đề xuất; tạo chi nhánh UC-SL-04) | UC-SL-02, UC-SL-04 |
| `/dealers/:dealerId/tier-request`, `/discount-request` | Không có menu | `roles/sales/pages/TierRequestPage`, `DiscountRequestPage` | UC-SL-12, UC-SL-14 |
| `/finance/debts/:dealerId` | Không có menu | `roles/sales/pages/DebtDetailPage` | UC-SL-06 |
| `/finance/payments/new`, `/finance/payments/:requestId` | Không có menu | `roles/sales/pages/CreatePaymentRequestPage`, `PaymentRequestDetailPage` (nộp chứng từ, huỷ) | UC-SL-07, 09, 10, 17 |
| `/finance/credit-requests/:requestId`, `/finance/discount-requests/:requestId` | Không có menu | `roles/sales/pages/ApprovalRequestDetailPage` | UC-SL-13, UC-SL-15 |
| `/orders/:orderId` | Không có menu | `roles/sales/pages/OrderDetailPage` (ghép mục Bảo hành) | UC-DE-02, UC-SL-11 |
| `/orders/:orderId/warranty-requests/:requestId` | Không có menu | `domains/warranty/pages/WarrantyRequestViewPage` (dùng chung với Dealer) | UC-SL-16 |

### cs (`CS`) – trang chủ `/orders`

Chi tiết luồng CS: [cs/README.md](cs/README.md).

| Path | Menu | Trang | UC |
| --- | --- | --- | --- |
| `/orders` | Đơn hàng | `domains/order/pages/OrderListPage` (dùng chung; CS: ô việc cần làm, nhãn, không giá, in / xuất) | UC-CS-09, 13 |
| `/orders/:orderId` | - | `roles/cs/pages/CsOrderDetailPage` (chi tiết dùng chung + thao tác CS) | UC-CS-01, 02 (đổi đơn), 03, 04/05, 08, 10, 12 |
| `/orders/print` | - | `domains/order/pages/OrderPrintPage` (dùng chung với Sales) | UC-CS-13 |
| `/shipping` | Giao hàng | `roles/cs/pages/DeliveryManagementPage` | UC-CS-08, 03 |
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
| `/reports/production` | Thống kê sản xuất | `roles/lab-lead/pages/WorkerStatisticsPage` | UC-LL-11 |
| `/catalog/lookup` | — (ẩn đến khi triển khai) | Chưa làm (trang "đang phát triển") | UC-DR-09 |
| `/production/configuration` | Công đoạn và tuyến | `domains/production/pages/ProductionConfigPage` (dùng chung với Admin) | UC-SA-15 |
| `/quality/defect-codes` | Danh mục lỗi | `domains/quality/pages/DefectCodeCatalogPage` (dùng chung với Admin) | UC-SA-16 |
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
| `/orders/new` | Tạo đơn RX | `domains/order/pages/RxOrderFormPage` | UC-DE-01 |
| `/orders` | Đơn hàng | `domains/order/pages/OrderListPage` (dùng chung) | UC-DE-04 |
| `/dealer/catalog` | Danh mục tròng kính | `roles/dealer/pages/LensCatalogPage` | UC-DE-01; SRS III.3.3 |
| `/dealer/branches` | Chi nhánh (chỉ Head Office) | `roles/dealer/pages/BranchListPage` | UC-DE-06 |
| `/dealer/credit` | Tình trạng tín dụng (chỉ Head Office) | `roles/dealer/pages/CreditStatusPage` | UC-DE-05 |
| `/dealer/payments` | Yêu cầu thanh toán (chỉ Head Office) | `roles/dealer/pages/PaymentListPage` | UC-DE-09 |
| `/orders/:orderId` | Không có menu | `roles/dealer/pages/OrderDetailPage` (ghép mục Bảo hành) | UC-DE-02, UC-SL-11 |
| `/orders/:orderId/warranty-requests/:requestId` | Không có menu | `domains/warranty/pages/WarrantyRequestViewPage` | UC-SL-16 |
| `/orders/:orderId/edit`, `/orders/:orderId/change` | Không có menu | `domains/order/pages/RxOrderFormPage` (sửa đơn bị trả / yêu cầu đổi đơn) | UC-DE-13; đổi đơn thay UC-DE-03 (file 00 §2) |
| `/dealer/branches/:branchId` | Không có menu (chỉ Head Office) | `roles/dealer/pages/BranchDetailPage` | UC-DE-07 |
| `/dealer/payments/:paymentId` | Không có menu (chỉ Head Office) | `roles/dealer/pages/PaymentDetailPage` | UC-DE-10 |

Khung và phạm vi Head Office/Branch xem tại [dealer/README.md](dealer/README.md).

### public, common

| Path | Trang |
| --- | --- |
| `/login`, `/forgot-password`, `/reset-password` | `roles/public/pages/*` |
| `/account` | `roles/common/pages/AccountPage` (mọi role) |
