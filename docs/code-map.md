# Bản đồ code FE (sinh tự động)

Sinh từ `frontend/src/roles/<vai trò>/routes.ts` và dòng chú thích trên mỗi hàm `frontend/src/domains/<nghiệp vụ>/api/*.ts`. Đừng sửa tay: sửa code rồi chạy `node docs/tools/code-map.cjs`. Bấm vào tên file để mở đúng dòng.

## Tìm code nhanh

| Hội đồng hỏi | Mở ở đâu |
|---|---|
| "Màn X nằm ở file nào?" | Mục **Màn hình theo vai trò** bên dưới; nguồn là `roles/<vai trò>/routes.ts` |
| "Gọi API Y ở đâu?" | Mục **API theo nghiệp vụ**; mỗi endpoint đúng một hàm trong `domains/<nghiệp vụ>/api/` |
| "UC / luật Z làm ở đâu?" | Mục **Tra theo mã UC**, hoặc tìm mã (ví dụ `UC-DE-01`, `GBR-CM-19`) trong VS Code (Ctrl+Shift+F) |
| "Gọi API rồi dữ liệu đi đâu?" | `api/` gọi BE → `mappers/` đổi dữ liệu BE sang kiểu FE → `hooks/` (TanStack Query) → `pages/` / `components/` hiển thị |

Thứ tự phụ thuộc (lint kiểm tra): `app → layouts → roles → domains → components, hooks, services, types, utils, constants`. Màn chỉ một vai trò dùng nằm ở `roles/<vai trò>/pages`; màn nhiều vai trò dùng chung nằm ở `domains/<nghiệp vụ>/pages`.

## Màn hình theo vai trò

### Đại lý / Chi nhánh (`roles/dealer`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/orders/new` | **Tạo đơn RX** | UC-DE-01 | [domains/order/pages/RxOrderFormPage.tsx](../frontend/src/domains/order/pages/RxOrderFormPage.tsx) | [roles/dealer/routes.ts:17](../frontend/src/roles/dealer/routes.ts#L17) |
| `/orders` | **Đơn hàng** | UC-DE-04 | [domains/order/pages/OrderListPage.tsx](../frontend/src/domains/order/pages/OrderListPage.tsx) | [roles/dealer/routes.ts:22](../frontend/src/roles/dealer/routes.ts#L22) |
| `/dealer/catalog` | **Danh mục tròng kính** | UC-DE-01; SRS III.3.3 | [roles/dealer/pages/LensCatalogPage.tsx](../frontend/src/roles/dealer/pages/LensCatalogPage.tsx) | [roles/dealer/routes.ts:23](../frontend/src/roles/dealer/routes.ts#L23) |
| `/dealer/branches` | **Chi nhánh** | UC-DE-06 | [roles/dealer/pages/BranchListPage.tsx](../frontend/src/roles/dealer/pages/BranchListPage.tsx) | [roles/dealer/routes.ts:28](../frontend/src/roles/dealer/routes.ts#L28) |
| `/dealer/credit` | **Tình trạng tín dụng** | UC-DE-05 | [roles/dealer/pages/CreditStatusPage.tsx](../frontend/src/roles/dealer/pages/CreditStatusPage.tsx) | [roles/dealer/routes.ts:34](../frontend/src/roles/dealer/routes.ts#L34) |
| `/dealer/payments` | **Yêu cầu thanh toán** | UC-DE-09 | [roles/dealer/pages/PaymentListPage.tsx](../frontend/src/roles/dealer/pages/PaymentListPage.tsx) | [roles/dealer/routes.ts:40](../frontend/src/roles/dealer/routes.ts#L40) |
| `/orders/:orderId` | Chi tiết đơn RX _(mở từ màn khác)_ | - | [roles/dealer/pages/DealerOrderDetailPage.tsx](../frontend/src/roles/dealer/pages/DealerOrderDetailPage.tsx) | [roles/dealer/routes.ts:46](../frontend/src/roles/dealer/routes.ts#L46) |
| `/orders/:orderId/warranty-requests/:requestId` | Yêu cầu bảo hành _(mở từ màn khác)_ | - | [domains/warranty/pages/WarrantyRequestViewPage.tsx](../frontend/src/domains/warranty/pages/WarrantyRequestViewPage.tsx) | [roles/dealer/routes.ts:51](../frontend/src/roles/dealer/routes.ts#L51) |
| `/orders/:orderId/edit` | Sửa đơn trả về _(mở từ màn khác)_ | - | [domains/order/pages/RxOrderFormPage.tsx](../frontend/src/domains/order/pages/RxOrderFormPage.tsx) | [roles/dealer/routes.ts:52](../frontend/src/roles/dealer/routes.ts#L52) |
| `/dealer/branches/:branchId` | Chi tiết chi nhánh _(mở từ màn khác)_ | - | [roles/dealer/pages/BranchDetailPage.tsx](../frontend/src/roles/dealer/pages/BranchDetailPage.tsx) | [roles/dealer/routes.ts:53](../frontend/src/roles/dealer/routes.ts#L53) |
| `/dealer/payments/:paymentId` | Chi tiết yêu cầu thanh toán _(mở từ màn khác)_ | - | [roles/dealer/pages/PaymentDetailPage.tsx](../frontend/src/roles/dealer/pages/PaymentDetailPage.tsx) | [roles/dealer/routes.ts:59](../frontend/src/roles/dealer/routes.ts#L59) |

### Sales (`roles/sales`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/dealers` | **Đại lý** | UC-SL-01 | [roles/sales/pages/SalesDealerListPage.tsx](../frontend/src/roles/sales/pages/SalesDealerListPage.tsx) | [roles/sales/routes.ts:19](../frontend/src/roles/sales/routes.ts#L19) |
| `/orders/new` | **Tạo đơn RX** | UC-DE-01 flow 1.1 | [roles/sales/pages/SalesOrderFormPage.tsx](../frontend/src/roles/sales/pages/SalesOrderFormPage.tsx) | [roles/sales/routes.ts:24](../frontend/src/roles/sales/routes.ts#L24) |
| `/orders` | **Đơn hàng** | UC-DE-04 | [domains/order/pages/OrderListPage.tsx](../frontend/src/domains/order/pages/OrderListPage.tsx) | [roles/sales/routes.ts:29](../frontend/src/roles/sales/routes.ts#L29) |
| `/finance/debts` | **Công nợ đại lý** | UC-SL-05 | [roles/sales/pages/DebtListPage.tsx](../frontend/src/roles/sales/pages/DebtListPage.tsx) | [roles/sales/routes.ts:30](../frontend/src/roles/sales/routes.ts#L30) |
| `/finance/payments` | **Yêu cầu thanh toán** | UC-SL-08 | [roles/sales/pages/PaymentRequestListPage.tsx](../frontend/src/roles/sales/pages/PaymentRequestListPage.tsx) | [roles/sales/routes.ts:35](../frontend/src/roles/sales/routes.ts#L35) |
| `/orders/print` | Xem trước bản in đơn _(mở từ màn khác)_ | - | [domains/order/pages/OrderPrintPage.tsx](../frontend/src/domains/order/pages/OrderPrintPage.tsx) | [roles/sales/routes.ts:43](../frontend/src/roles/sales/routes.ts#L43) |
| `/orders/:orderId` | Chi tiết đơn RX _(mở từ màn khác)_ | - | [roles/sales/pages/SalesOrderDetailPage.tsx](../frontend/src/roles/sales/pages/SalesOrderDetailPage.tsx) | [roles/sales/routes.ts:44](../frontend/src/roles/sales/routes.ts#L44) |
| `/orders/:orderId/edit` | Sửa đơn trả về _(mở từ màn khác)_ | - | [roles/sales/pages/SalesOrderFormPage.tsx](../frontend/src/roles/sales/pages/SalesOrderFormPage.tsx) | [roles/sales/routes.ts:49](../frontend/src/roles/sales/routes.ts#L49) |
| `/orders/:orderId/warranty-requests/:requestId` | Yêu cầu bảo hành _(mở từ màn khác)_ | - | [domains/warranty/pages/WarrantyRequestViewPage.tsx](../frontend/src/domains/warranty/pages/WarrantyRequestViewPage.tsx) | [roles/sales/routes.ts:50](../frontend/src/roles/sales/routes.ts#L50) |
| `/dealers/new` | Tạo tài khoản đại lý _(mở từ màn khác)_ | - | [roles/sales/pages/CreateDealerPage.tsx](../frontend/src/roles/sales/pages/CreateDealerPage.tsx) | [roles/sales/routes.ts:51](../frontend/src/roles/sales/routes.ts#L51) |
| `/dealers/:dealerId` | Chi tiết đại lý _(mở từ màn khác)_ | - | [roles/sales/pages/SalesDealerDetailPage.tsx](../frontend/src/roles/sales/pages/SalesDealerDetailPage.tsx) | [roles/sales/routes.ts:56](../frontend/src/roles/sales/routes.ts#L56) |
| `/dealers/:dealerId/credit-limit-request` | Đề xuất tăng hạn mức _(mở từ màn khác)_ | - | [roles/sales/pages/CreditLimitRequestPage.tsx](../frontend/src/roles/sales/pages/CreditLimitRequestPage.tsx) | [roles/sales/routes.ts:61](../frontend/src/roles/sales/routes.ts#L61) |
| `/dealers/:dealerId/discount-request` | Đề xuất chiết khấu _(mở từ màn khác)_ | - | [roles/sales/pages/DiscountRequestPage.tsx](../frontend/src/roles/sales/pages/DiscountRequestPage.tsx) | [roles/sales/routes.ts:66](../frontend/src/roles/sales/routes.ts#L66) |
| `/finance/debts/:dealerId` | Chi tiết công nợ _(mở từ màn khác)_ | - | [roles/sales/pages/DebtDetailPage.tsx](../frontend/src/roles/sales/pages/DebtDetailPage.tsx) | [roles/sales/routes.ts:71](../frontend/src/roles/sales/routes.ts#L71) |
| `/finance/payments/new` | Tạo yêu cầu thanh toán _(mở từ màn khác)_ | - | [roles/sales/pages/CreatePaymentRequestPage.tsx](../frontend/src/roles/sales/pages/CreatePaymentRequestPage.tsx) | [roles/sales/routes.ts:72](../frontend/src/roles/sales/routes.ts#L72) |
| `/finance/payments/:requestId` | Chi tiết yêu cầu thanh toán _(mở từ màn khác)_ | - | [roles/sales/pages/PaymentRequestDetailPage.tsx](../frontend/src/roles/sales/pages/PaymentRequestDetailPage.tsx) | [roles/sales/routes.ts:77](../frontend/src/roles/sales/routes.ts#L77) |
| `/finance/credit-requests/:requestId` | Chi tiết đề xuất tín dụng _(mở từ màn khác)_ | - | [roles/sales/pages/SalesApprovalRequestDetailPage.tsx](../frontend/src/roles/sales/pages/SalesApprovalRequestDetailPage.tsx) | [roles/sales/routes.ts:82](../frontend/src/roles/sales/routes.ts#L82) |
| `/finance/discount-requests/:requestId` | Chi tiết đề xuất chiết khấu _(mở từ màn khác)_ | - | [roles/sales/pages/SalesApprovalRequestDetailPage.tsx](../frontend/src/roles/sales/pages/SalesApprovalRequestDetailPage.tsx) | [roles/sales/routes.ts:87](../frontend/src/roles/sales/routes.ts#L87) |

### CS / Lab (`roles/cs`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/orders` | **Đơn hàng** | UC-CS-09, 13 | [domains/order/pages/OrderListPage.tsx](../frontend/src/domains/order/pages/OrderListPage.tsx) | [roles/cs/routes.ts:12](../frontend/src/roles/cs/routes.ts#L12) |
| `/orders/print` | Xem trước bản in đơn _(mở từ màn khác)_ | - | [domains/order/pages/OrderPrintPage.tsx](../frontend/src/domains/order/pages/OrderPrintPage.tsx) | [roles/cs/routes.ts:18](../frontend/src/roles/cs/routes.ts#L18) |
| `/orders/:orderId` | Chi tiết đơn RX _(mở từ màn khác)_ | - | [roles/cs/pages/CsOrderDetailPage.tsx](../frontend/src/roles/cs/pages/CsOrderDetailPage.tsx) | [roles/cs/routes.ts:20](../frontend/src/roles/cs/routes.ts#L20) |
| `/shipping` | **Giao hàng** | UC-CS-08, 03 | [roles/cs/pages/DeliveryManagementPage.tsx](../frontend/src/roles/cs/pages/DeliveryManagementPage.tsx) | [roles/cs/routes.ts:25](../frontend/src/roles/cs/routes.ts#L25) |
| `/warranties/requests` | **Yêu cầu bảo hành** | UC-SL-11/16; UC-CS-11 | [roles/cs/pages/WarrantyRequestQueuePage.tsx](../frontend/src/roles/cs/pages/WarrantyRequestQueuePage.tsx) | [roles/cs/routes.ts:30](../frontend/src/roles/cs/routes.ts#L30) |
| `/warranties` | **Phiếu bảo hành** | UC-CS-04…07 | [roles/cs/pages/WarrantyTicketListPage.tsx](../frontend/src/roles/cs/pages/WarrantyTicketListPage.tsx) | [roles/cs/routes.ts:35](../frontend/src/roles/cs/routes.ts#L35) |
| `/warranties/:ticketId` | - _(mở từ màn khác)_ | - | [roles/cs/pages/WarrantyTicketDetailPage.tsx](../frontend/src/roles/cs/pages/WarrantyTicketDetailPage.tsx) | [roles/cs/routes.ts:40](../frontend/src/roles/cs/routes.ts#L40) |
| `/catalog/lookup` | **Tra cứu tròng kính và phôi** | UC-DR-09 | [domains/catalog/pages/LensBlankLookupPage.tsx](../frontend/src/domains/catalog/pages/LensBlankLookupPage.tsx) | [roles/cs/routes.ts:41](../frontend/src/roles/cs/routes.ts#L41) |

### Trưởng Lab (`roles/lab-lead`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/orders` | **Đơn hàng** | UC-LL-10 | [roles/lab-lead/pages/LabOrderListPage.tsx](../frontend/src/roles/lab-lead/pages/LabOrderListPage.tsx) | [roles/lab-lead/routes.ts:15](../frontend/src/roles/lab-lead/routes.ts#L15) |
| `/production` | **Duyệt kỹ thuật Lab** | UC-LL-01 | [roles/lab-lead/pages/LabWorkspacePage.tsx](../frontend/src/roles/lab-lead/pages/LabWorkspacePage.tsx) | [roles/lab-lead/routes.ts:17](../frontend/src/roles/lab-lead/routes.ts#L17) |
| `/production/orders/:orderId/setup` | - _(mở từ màn khác)_ | - | [roles/lab-lead/pages/OrderSetupPage.tsx](../frontend/src/roles/lab-lead/pages/OrderSetupPage.tsx) | [roles/lab-lead/routes.ts:19](../frontend/src/roles/lab-lead/routes.ts#L19) |
| `/production/stage-log` | **Log công đoạn / làm nhanh** | DN A11 | [roles/lab-lead/pages/StageLogPage.tsx](../frontend/src/roles/lab-lead/pages/StageLogPage.tsx) | [roles/lab-lead/routes.ts:21](../frontend/src/roles/lab-lead/routes.ts#L21) |
| `/quality/disposition` | **Xử lý lỗi** | UC-LL-04/05/06/08 | [roles/lab-lead/pages/DefectDispositionPage.tsx](../frontend/src/roles/lab-lead/pages/DefectDispositionPage.tsx) | [roles/lab-lead/routes.ts:23](../frontend/src/roles/lab-lead/routes.ts#L23) |
| `/quality/remakes` | - _(mở từ màn khác)_ | - | [roles/lab-lead/pages/DefectDispositionPage.tsx](../frontend/src/roles/lab-lead/pages/DefectDispositionPage.tsx) | [roles/lab-lead/routes.ts:24](../frontend/src/roles/lab-lead/routes.ts#L24) |
| `/quality/rework` | - _(mở từ màn khác)_ | - | [roles/lab-lead/pages/DefectDispositionPage.tsx](../frontend/src/roles/lab-lead/pages/DefectDispositionPage.tsx) | [roles/lab-lead/routes.ts:25](../frontend/src/roles/lab-lead/routes.ts#L25) |
| `/production/orders/:orderId` | - _(mở từ màn khác)_ | - | [roles/lab-lead/pages/LabOrderDetailPage.tsx](../frontend/src/roles/lab-lead/pages/LabOrderDetailPage.tsx) | [roles/lab-lead/routes.ts:27](../frontend/src/roles/lab-lead/routes.ts#L27) |
| `/production/items` | **Chi tiết tròng kính / JOB** | UC-LL-07 | [roles/lab-lead/pages/LabItemDetailPage.tsx](../frontend/src/roles/lab-lead/pages/LabItemDetailPage.tsx) | [roles/lab-lead/routes.ts:29](../frontend/src/roles/lab-lead/routes.ts#L29) |
| `/warranties` | **Yêu cầu bảo hành** | UC-LL-12 | [roles/lab-lead/pages/WarrantyReleasePage.tsx](../frontend/src/roles/lab-lead/pages/WarrantyReleasePage.tsx) | [roles/lab-lead/routes.ts:32](../frontend/src/roles/lab-lead/routes.ts#L32) |
| `/dashboard` | **Dashboard** | UC-DR-03, UC-DR-04 | [roles/lab-lead/pages/LabDashboardPage.tsx](../frontend/src/roles/lab-lead/pages/LabDashboardPage.tsx) | [roles/lab-lead/routes.ts:34](../frontend/src/roles/lab-lead/routes.ts#L34) |
| `/reports/blanks` | - _(mở từ màn khác)_ | - | [domains/report/pages/LegacyReportRedirect.tsx](../frontend/src/domains/report/pages/LegacyReportRedirect.tsx) | [roles/lab-lead/routes.ts:35](../frontend/src/roles/lab-lead/routes.ts#L35) |
| `/reports/rx-technical` | - _(mở từ màn khác)_ | - | [domains/report/pages/LegacyReportRedirect.tsx](../frontend/src/domains/report/pages/LegacyReportRedirect.tsx) | [roles/lab-lead/routes.ts:36](../frontend/src/roles/lab-lead/routes.ts#L36) |
| `/reports/production` | **Thống kê sản xuất** | UC-LL-11 | [roles/lab-lead/pages/WorkerStatisticsPage.tsx](../frontend/src/roles/lab-lead/pages/WorkerStatisticsPage.tsx) | [roles/lab-lead/routes.ts:38](../frontend/src/roles/lab-lead/routes.ts#L38) |
| `/catalog/lookup` | **Tra cứu tròng kính và phôi** | UC-DR-09 | [roles/lab-lead/pages/LabLensBlankLookupPage.tsx](../frontend/src/roles/lab-lead/pages/LabLensBlankLookupPage.tsx) | [roles/lab-lead/routes.ts:40](../frontend/src/roles/lab-lead/routes.ts#L40) |
| `/production/configuration` | **Công đoạn và tuyến** | UC-SA-15 | [domains/production/pages/ProductionConfigPage.tsx](../frontend/src/domains/production/pages/ProductionConfigPage.tsx) | [roles/lab-lead/routes.ts:42](../frontend/src/roles/lab-lead/routes.ts#L42) |
| `/quality/defect-codes` | **Danh mục lỗi** | UC-SA-16 | [domains/quality/pages/DefectCodeCatalogPage.tsx](../frontend/src/domains/quality/pages/DefectCodeCatalogPage.tsx) | [roles/lab-lead/routes.ts:43](../frontend/src/roles/lab-lead/routes.ts#L43) |
| `/qc` | - _(mở từ màn khác)_ | - | [domains/quality/pages/QcInspectionListPage.tsx](../frontend/src/domains/quality/pages/QcInspectionListPage.tsx) | [roles/lab-lead/routes.ts:45](../frontend/src/roles/lab-lead/routes.ts#L45) |

### QC (`roles/qc`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/station/qc` | **Trạm kiểm định** | UC-QC-01…02 | [roles/qc/pages/QcStationPage.tsx](../frontend/src/roles/qc/pages/QcStationPage.tsx) | [roles/qc/routes.ts:10](../frontend/src/roles/qc/routes.ts#L10) |
| `/production/items` | **Chi tiết tròng kính / JOB** | UC-LL-07; UC-QC-03 | [roles/qc/pages/QcItemDetailPage.tsx](../frontend/src/roles/qc/pages/QcItemDetailPage.tsx) | [roles/qc/routes.ts:11](../frontend/src/roles/qc/routes.ts#L11) |
| `/qc` | **Báo cáo QC** | UC-QC-04 | [domains/quality/pages/QcInspectionListPage.tsx](../frontend/src/domains/quality/pages/QcInspectionListPage.tsx) | [roles/qc/routes.ts:12](../frontend/src/roles/qc/routes.ts#L12) |
| `/warranties/verification` | **Xác minh lỗi bảo hành** | UC-QC-05 | [roles/qc/pages/WarrantyVerificationPage.tsx](../frontend/src/roles/qc/pages/WarrantyVerificationPage.tsx) | [roles/qc/routes.ts:13](../frontend/src/roles/qc/routes.ts#L13) |

### Công nhân (trạm) (`roles/worker`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/station/production` | **JOB và công đoạn** | UC-WK-01…04 | [roles/worker/pages/ProductionStationPage.tsx](../frontend/src/roles/worker/pages/ProductionStationPage.tsx) | [roles/worker/routes.ts:9](../frontend/src/roles/worker/routes.ts#L9) |
| `/production/packing` | **Đóng gói / Sẵn sàng giao** | UC-WK-05 | [roles/worker/pages/PackingPage.tsx](../frontend/src/roles/worker/pages/PackingPage.tsx) | [roles/worker/routes.ts:10](../frontend/src/roles/worker/routes.ts#L10) |

### Kế toán (`roles/accountant`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/dealers` | **Đại lý** | UC-SL-01…04; UC-AC-01…04 | [roles/accountant/pages/AccountantDealerListPage.tsx](../frontend/src/roles/accountant/pages/AccountantDealerListPage.tsx) | [roles/accountant/routes.ts:16](../frontend/src/roles/accountant/routes.ts#L16) |
| `/dealers/:dealerId` | Chi tiết đại lý _(mở từ màn khác)_ | - | [roles/accountant/pages/AccountantDealerDetailPage.tsx](../frontend/src/roles/accountant/pages/AccountantDealerDetailPage.tsx) | [roles/accountant/routes.ts:18](../frontend/src/roles/accountant/routes.ts#L18) |
| `/dealers/verification` | **Xác minh mã đại lý** | AC-14 bản 15 | [roles/accountant/pages/DealerCodeVerificationPage.tsx](../frontend/src/roles/accountant/pages/DealerCodeVerificationPage.tsx) | [roles/accountant/routes.ts:19](../frontend/src/roles/accountant/routes.ts#L19) |
| `/dealers/verification/:dealerId` | Xác minh mã đại lý _(mở từ màn khác)_ | - | [roles/accountant/pages/DealerCodeVerificationPage.tsx](../frontend/src/roles/accountant/pages/DealerCodeVerificationPage.tsx) | [roles/accountant/routes.ts:20](../frontend/src/roles/accountant/routes.ts#L20) |
| `/finance/debts` | - _(mở từ màn khác)_ | - | [roles/accountant/pages/DebtRedirect.tsx](../frontend/src/roles/accountant/pages/DebtRedirect.tsx) | [roles/accountant/routes.ts:23](../frontend/src/roles/accountant/routes.ts#L23) |
| `/finance/debts/:dealerId` | - _(mở từ màn khác)_ | - | [roles/accountant/pages/DebtRedirect.tsx](../frontend/src/roles/accountant/pages/DebtRedirect.tsx) | [roles/accountant/routes.ts:24](../frontend/src/roles/accountant/routes.ts#L24) |
| `/finance/payments` | **Yêu cầu thanh toán** | AC-08…11 bản 15 | [roles/accountant/pages/PaymentReviewListPage.tsx](../frontend/src/roles/accountant/pages/PaymentReviewListPage.tsx) | [roles/accountant/routes.ts:26](../frontend/src/roles/accountant/routes.ts#L26) |
| `/finance/payments/:requestId` | Chi tiết yêu cầu thanh toán _(mở từ màn khác)_ | - | [roles/accountant/pages/PaymentReviewDetailPage.tsx](../frontend/src/roles/accountant/pages/PaymentReviewDetailPage.tsx) | [roles/accountant/routes.ts:27](../frontend/src/roles/accountant/routes.ts#L27) |
| `/finance/credit-requests` | **Yêu cầu tín dụng** | AC-05…07 bản 15 | [domains/finance/pages/CreditRequestListPage.tsx](../frontend/src/domains/finance/pages/CreditRequestListPage.tsx) | [roles/accountant/routes.ts:28](../frontend/src/roles/accountant/routes.ts#L28) |
| `/finance/credit-requests/:requestId` | Chi tiết yêu cầu tín dụng _(mở từ màn khác)_ | - | [domains/finance/pages/CreditRequestDetailPage.tsx](../frontend/src/domains/finance/pages/CreditRequestDetailPage.tsx) | [roles/accountant/routes.ts:29](../frontend/src/roles/accountant/routes.ts#L29) |
| `/orders/:orderId` | Chi tiết đơn RX _(mở từ màn khác)_ | - | [domains/order/pages/OrderDetailPage.tsx](../frontend/src/domains/order/pages/OrderDetailPage.tsx) | [roles/accountant/routes.ts:31](../frontend/src/roles/accountant/routes.ts#L31) |
| `/reports/production` | **Thống kê sản xuất** | AC-12…13 bản 15 | [domains/report/pages/ProductionStatisticsPage.tsx](../frontend/src/domains/report/pages/ProductionStatisticsPage.tsx) | [roles/accountant/routes.ts:33](../frontend/src/roles/accountant/routes.ts#L33) |
| `/catalog/lookup` | **Tra cứu tròng kính và phôi** | UC-DR-09 | [domains/catalog/pages/LensBlankLookupPage.tsx](../frontend/src/domains/catalog/pages/LensBlankLookupPage.tsx) | [roles/accountant/routes.ts:34](../frontend/src/roles/accountant/routes.ts#L34) |

### Giám đốc (`roles/director`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/dealers` | **Đại lý** | View Dealer List; View Dealer Detail | [domains/dealer/pages/DealerListPage.tsx](../frontend/src/domains/dealer/pages/DealerListPage.tsx) | [roles/director/routes.ts:15](../frontend/src/roles/director/routes.ts#L15) |
| `/dealers/:dealerId` | Chi tiết đại lý _(mở từ màn khác)_ | - | [domains/dealer/pages/DealerDetailPage.tsx](../frontend/src/domains/dealer/pages/DealerDetailPage.tsx) | [roles/director/routes.ts:17](../frontend/src/roles/director/routes.ts#L17) |
| `/finance/credit-requests` | **Yêu cầu tín dụng** | View Credit Request List / Detail; Review Credit Request | [domains/finance/pages/CreditRequestListPage.tsx](../frontend/src/domains/finance/pages/CreditRequestListPage.tsx) | [roles/director/routes.ts:18](../frontend/src/roles/director/routes.ts#L18) |
| `/finance/credit-requests/:requestId` | Chi tiết yêu cầu tín dụng _(mở từ màn khác)_ | - | [domains/finance/pages/CreditRequestDetailPage.tsx](../frontend/src/domains/finance/pages/CreditRequestDetailPage.tsx) | [roles/director/routes.ts:19](../frontend/src/roles/director/routes.ts#L19) |
| `/orders/:orderId` | Chi tiết đơn RX _(mở từ màn khác)_ | - | [domains/order/pages/OrderDetailPage.tsx](../frontend/src/domains/order/pages/OrderDetailPage.tsx) | [roles/director/routes.ts:21](../frontend/src/roles/director/routes.ts#L21) |
| `/finance/approvals` | **Yêu cầu phê duyệt** | View Approval Request List | [roles/director/pages/ApprovalRequestListPage.tsx](../frontend/src/roles/director/pages/ApprovalRequestListPage.tsx) | [roles/director/routes.ts:22](../frontend/src/roles/director/routes.ts#L22) |
| `/finance/approvals/:requestId` | Chi tiết yêu cầu phê duyệt _(mở từ màn khác)_ | - | [roles/director/pages/ApprovalRequestDetailPage.tsx](../frontend/src/roles/director/pages/ApprovalRequestDetailPage.tsx) | [roles/director/routes.ts:23](../frontend/src/roles/director/routes.ts#L23) |
| `/dashboard` | **Dashboard** | UC-DR-01…04 | [domains/report/pages/DashboardPage.tsx](../frontend/src/domains/report/pages/DashboardPage.tsx) | [roles/director/routes.ts:25](../frontend/src/roles/director/routes.ts#L25) |
| `/reports/overview` | - _(mở từ màn khác)_ | - | [domains/report/pages/LegacyReportRedirect.tsx](../frontend/src/domains/report/pages/LegacyReportRedirect.tsx) | [roles/director/routes.ts:27](../frontend/src/roles/director/routes.ts#L27) |
| `/reports/products` | - _(mở từ màn khác)_ | - | [domains/report/pages/LegacyReportRedirect.tsx](../frontend/src/domains/report/pages/LegacyReportRedirect.tsx) | [roles/director/routes.ts:28](../frontend/src/roles/director/routes.ts#L28) |
| `/reports/blanks` | - _(mở từ màn khác)_ | - | [domains/report/pages/LegacyReportRedirect.tsx](../frontend/src/domains/report/pages/LegacyReportRedirect.tsx) | [roles/director/routes.ts:29](../frontend/src/roles/director/routes.ts#L29) |
| `/reports/rx-technical` | - _(mở từ màn khác)_ | - | [domains/report/pages/LegacyReportRedirect.tsx](../frontend/src/domains/report/pages/LegacyReportRedirect.tsx) | [roles/director/routes.ts:30](../frontend/src/roles/director/routes.ts#L30) |
| `/reports/production` | **Thống kê sản xuất** | AC-12…13 bản 15 | [domains/report/pages/ProductionStatisticsPage.tsx](../frontend/src/domains/report/pages/ProductionStatisticsPage.tsx) | [roles/director/routes.ts:32](../frontend/src/roles/director/routes.ts#L32) |
| `/catalog/lookup` | **Tra cứu tròng kính và phôi** | Look Up Finished Lenses and Blanks | [domains/catalog/pages/LensBlankLookupPage.tsx](../frontend/src/domains/catalog/pages/LensBlankLookupPage.tsx) | [roles/director/routes.ts:33](../frontend/src/roles/director/routes.ts#L33) |
| `/orders` | - _(mở từ màn khác)_ | - | [domains/order/pages/OrderListPage.tsx](../frontend/src/domains/order/pages/OrderListPage.tsx) | [roles/director/routes.ts:35](../frontend/src/roles/director/routes.ts#L35) |
| `/qc` | - _(mở từ màn khác)_ | - | [domains/quality/pages/QcInspectionListPage.tsx](../frontend/src/domains/quality/pages/QcInspectionListPage.tsx) | [roles/director/routes.ts:36](../frontend/src/roles/director/routes.ts#L36) |

### System Admin (`roles/admin`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|
| `/admin` | **Tổng quan quản trị** | Demo Administration | [roles/admin/pages/AdminHomePage.tsx](../frontend/src/roles/admin/pages/AdminHomePage.tsx) | [roles/admin/routes.ts:26](../frontend/src/roles/admin/routes.ts#L26) |
| `/users` | **Tài khoản người dùng** | UC-SA-02…05 | [roles/admin/pages/UserListPage.tsx](../frontend/src/roles/admin/pages/UserListPage.tsx) | [roles/admin/routes.ts:31](../frontend/src/roles/admin/routes.ts#L31) |
| `/roles` | **Vai trò và quyền** | UC-SA-01 | [roles/admin/pages/RoleManagementPage.tsx](../frontend/src/roles/admin/pages/RoleManagementPage.tsx) | [roles/admin/routes.ts:36](../frontend/src/roles/admin/routes.ts#L36) |
| `/employees` | **Nhân viên** | UC-SA-06 | [roles/admin/pages/EmployeeListPage.tsx](../frontend/src/roles/admin/pages/EmployeeListPage.tsx) | [roles/admin/routes.ts:41](../frontend/src/roles/admin/routes.ts#L41) |
| `/employees/:employeeId` | - _(mở từ màn khác)_ | - | [roles/admin/pages/EmployeeDetailPage.tsx](../frontend/src/roles/admin/pages/EmployeeDetailPage.tsx) | [roles/admin/routes.ts:46](../frontend/src/roles/admin/routes.ts#L46) |
| `/catalog/products` | **Danh mục tròng kính** | UC-SA-11, 12 | [roles/admin/pages/ProductCatalogPage.tsx](../frontend/src/roles/admin/pages/ProductCatalogPage.tsx) | [roles/admin/routes.ts:47](../frontend/src/roles/admin/routes.ts#L47) |
| `/catalog/blanks` | **Phôi và bảng quy đổi** | UC-SA-14 | [roles/admin/pages/BlankImportPage.tsx](../frontend/src/roles/admin/pages/BlankImportPage.tsx) | [roles/admin/routes.ts:53](../frontend/src/roles/admin/routes.ts#L53) |
| `/catalog/conversions` | - _(mở từ màn khác)_ | - | [roles/admin/pages/BlankImportPage.tsx](../frontend/src/roles/admin/pages/BlankImportPage.tsx) | [roles/admin/routes.ts:58](../frontend/src/roles/admin/routes.ts#L58) |
| `/pricing` | **Bảng giá** | UC-SA-07, 08 | [roles/admin/pages/PriceListPage.tsx](../frontend/src/roles/admin/pages/PriceListPage.tsx) | [roles/admin/routes.ts:59](../frontend/src/roles/admin/routes.ts#L59) |
| `/pricing/:priceListId` | - _(mở từ màn khác)_ | - | [roles/admin/pages/PriceListDetailPage.tsx](../frontend/src/roles/admin/pages/PriceListDetailPage.tsx) | [roles/admin/routes.ts:64](../frontend/src/roles/admin/routes.ts#L64) |
| `/catalog/technical-limits` | **Giới hạn kỹ thuật** | UC-SA-09 | [roles/admin/pages/TechnicalLimitPage.tsx](../frontend/src/roles/admin/pages/TechnicalLimitPage.tsx) | [roles/admin/routes.ts:65](../frontend/src/roles/admin/routes.ts#L65) |
| `/catalog/additional-services` | **Dịch vụ bổ sung** | UC-SA-10 | [roles/admin/pages/AdditionalServicePage.tsx](../frontend/src/roles/admin/pages/AdditionalServicePage.tsx) | [roles/admin/routes.ts:70](../frontend/src/roles/admin/routes.ts#L70) |
| `/production/configuration` | **Công đoạn và tuyến** | UC-SA-15 | [domains/production/pages/ProductionConfigPage.tsx](../frontend/src/domains/production/pages/ProductionConfigPage.tsx) | [roles/admin/routes.ts:76](../frontend/src/roles/admin/routes.ts#L76) |
| `/quality/defect-codes` | **Danh mục lỗi** | UC-SA-16 | [domains/quality/pages/DefectCodeCatalogPage.tsx](../frontend/src/domains/quality/pages/DefectCodeCatalogPage.tsx) | [roles/admin/routes.ts:81](../frontend/src/roles/admin/routes.ts#L81) |
| `/settings` | **Tham số hệ thống** | UC-SA-13 | [roles/admin/pages/SystemSettingsPage.tsx](../frontend/src/roles/admin/pages/SystemSettingsPage.tsx) | [roles/admin/routes.ts:86](../frontend/src/roles/admin/routes.ts#L86) |
| `/audit-logs` | **Nhật ký kiểm toán** | PENDING (no UC) | _chưa có màn_ | [roles/admin/routes.ts:92](../frontend/src/roles/admin/routes.ts#L92) |
| `/qc` | - _(mở từ màn khác)_ | - | [domains/quality/pages/QcInspectionListPage.tsx](../frontend/src/domains/quality/pages/QcInspectionListPage.tsx) | [roles/admin/routes.ts:95](../frontend/src/roles/admin/routes.ts#L95) |

### Dùng chung mọi vai trò (`roles/common`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|


### Chưa đăng nhập (`roles/public`)

| Đường dẫn | Màn (in đậm = có trên menu) | UC | File màn hình | Khai báo |
|---|---|---|---|---|


## API theo nghiệp vụ

Trạng thái lấy từ dòng chú thích: `KHỚP BE`, `BE THIẾU FIELD`, `BE SAI`, `BE-MISSING` (chạy bằng mock).

### `account` (accountApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getUsers` | `GET /users` | KHỚP BE | UC-SA-02 | [domains/account/api/accountApi.ts:21](../frontend/src/domains/account/api/accountApi.ts#L21) |
| `getUser` | `GET /users/{id}` | KHỚP BE | UC-SA-02 | [domains/account/api/accountApi.ts:26](../frontend/src/domains/account/api/accountApi.ts#L26) |
| `createUser` | `POST /users` | KHỚP BE | UC-SA-02 | [domains/account/api/accountApi.ts:29](../frontend/src/domains/account/api/accountApi.ts#L29) |
| `updateUser` | `PUT /users/{id}` | KHỚP BE | UC-SA-02 | [domains/account/api/accountApi.ts:34](../frontend/src/domains/account/api/accountApi.ts#L34) |
| `assignRoles` | `PUT /users/{id}/roles` | KHỚP BE | UC-SA-03, GBR-SA-02 | [domains/account/api/accountApi.ts:38](../frontend/src/domains/account/api/accountApi.ts#L38) |
| `activateUser` | `POST /users/{id}/activate` | KHỚP BE | UC-SA-02, UC-SA-03, GBR-SA-02 | [domains/account/api/accountApi.ts:42](../frontend/src/domains/account/api/accountApi.ts#L42) |
| `deactivateUser` | `POST /users/{id}/deactivate` | KHỚP BE | UC-SA-02, UC-SA-03, GBR-SA-02 | [domains/account/api/accountApi.ts:45](../frontend/src/domains/account/api/accountApi.ts#L45) |
| `resetPassword` | `POST /users/{id}/reset-password` | KHỚP BE | UC-SA-05, GBR-SA-04 | [domains/account/api/accountApi.ts:52](../frontend/src/domains/account/api/accountApi.ts#L52) |
| `resetPin` | `POST /users/{id}/reset-pin` | KHỚP BE | UC-SA-05 | [domains/account/api/accountApi.ts:55](../frontend/src/domains/account/api/accountApi.ts#L55) |
| `getRoles` | `GET /roles` | KHỚP BE | UC-SA-01 | [domains/account/api/accountApi.ts:58](../frontend/src/domains/account/api/accountApi.ts#L58) |
| `createRole` | `POST /roles` | KHỚP BE | UC-SA-01 | [domains/account/api/accountApi.ts:63](../frontend/src/domains/account/api/accountApi.ts#L63) |
| `updateRole` | `PUT /roles/{id}` | KHỚP BE | UC-SA-01 | [domains/account/api/accountApi.ts:68](../frontend/src/domains/account/api/accountApi.ts#L68) |
| `deleteRole` | `DELETE /roles/{id}?version=` | KHỚP BE | UC-SA-01 | [domains/account/api/accountApi.ts:74](../frontend/src/domains/account/api/accountApi.ts#L74) |
| `getPermissions` | `GET /permissions` | KHỚP BE | UC-SA-01 | [domains/account/api/accountApi.ts:79](../frontend/src/domains/account/api/accountApi.ts#L79) |
| `lookupEmployees` | `GET /employees/lookup` | KHỚP BE | UC-CS-08, UC-QC-02, UC-WK-03 | [domains/account/api/accountApi.ts:83](../frontend/src/domains/account/api/accountApi.ts#L83) |
| `getEmployees` | `GET /employees` | KHỚP BE | UC-SA-06, AC-04 | [domains/account/api/accountApi.ts:87](../frontend/src/domains/account/api/accountApi.ts#L87) |
| `getEmployee` | `GET /employees/{id}` | KHỚP BE | UC-SA-06 | [domains/account/api/accountApi.ts:92](../frontend/src/domains/account/api/accountApi.ts#L92) |
| `createEmployee` | `POST /employees` | KHỚP BE | UC-SA-06 | [domains/account/api/accountApi.ts:95](../frontend/src/domains/account/api/accountApi.ts#L95) |
| `updateEmployee` | `PUT /employees/{id}` | KHỚP BE | UC-SA-06 | [domains/account/api/accountApi.ts:100](../frontend/src/domains/account/api/accountApi.ts#L100) |

### `auth` (authApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getPersonalProfile` | `GET /auth/profile` | KHỚP BE | UC-AU-04 | [domains/auth/api/authApi.ts:41](../frontend/src/domains/auth/api/authApi.ts#L41) |
| `savePersonalProfile` | `PATCH /auth/profile` | KHỚP BE | UC-AU-05 | [domains/auth/api/authApi.ts:45](../frontend/src/domains/auth/api/authApi.ts#L45) |
| `changeOwnPassword` | `POST /auth/change-password` | KHỚP BE | UC-AU-01 | [domains/auth/api/authApi.ts:49](../frontend/src/domains/auth/api/authApi.ts#L49) |
| `logout` | `POST /auth/logout` | KHỚP BE | UC-AU | [domains/auth/api/authApi.ts:54](../frontend/src/domains/auth/api/authApi.ts#L54) |
| `requestPasswordReset` | `POST /auth/password-reset/request` | BE-MISSING | UC-AU (chưa có số) — public; same answer whether the e-mail exists or not | [domains/auth/api/authApi.ts:63](../frontend/src/domains/auth/api/authApi.ts#L63) |
| `validateResetToken` | `GET /auth/password-reset/validate?token=` | BE-MISSING | UC-AU (chưa có số) — public; one-use link, expires (PENDING: 15 phút) | [domains/auth/api/authApi.ts:65](../frontend/src/domains/auth/api/authApi.ts#L65) |
| `resetPassword` | `POST /auth/password-reset/confirm` | BE-MISSING | UC-AU (chưa có số) — public; 400 RESET_LINK_INVALID / RESET_PASSWORD_INVALID / RESET_PASSWORD_UNCHANGED | [domains/auth/api/authApi.ts:69](../frontend/src/domains/auth/api/authApi.ts#L69) |
| `refresh` | `POST /auth/refresh` | KHỚP BE | UC-AU-01 | [domains/auth/api/authApi.ts:74](../frontend/src/domains/auth/api/authApi.ts#L74) |
| `login` | `POST /auth/login` | KHỚP BE | UC-AU-01 | [domains/auth/api/authApi.ts:78](../frontend/src/domains/auth/api/authApi.ts#L78) |
| `employeeLogin` | `POST /auth/pin-login` | KHỚP BE | UC-AU-01, GBR-WK-02 | [domains/auth/api/authApi.ts:83](../frontend/src/domains/auth/api/authApi.ts#L83) |

### `catalog` (catalogApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getAttributes` | `GET /catalog/attributes` | KHỚP BE | UC-SA-11 | [domains/catalog/api/catalogApi.ts:63](../frontend/src/domains/catalog/api/catalogApi.ts#L63) |
| `getLensProducts` | `GET /lens-products` | KHỚP BE | UC-DE-01, GBR-CM-14 | [domains/catalog/api/catalogApi.ts:67](../frontend/src/domains/catalog/api/catalogApi.ts#L67) |
| `getLensProductsAdmin` | `GET /lens-products?page=` | KHỚP BE | UC-SA-11, UC-DR-09 | [domains/catalog/api/catalogApi.ts:74](../frontend/src/domains/catalog/api/catalogApi.ts#L74) |
| `createLensProduct` | `POST /lens-products` | KHỚP BE | UC-SA-11 | [domains/catalog/api/catalogApi.ts:79](../frontend/src/domains/catalog/api/catalogApi.ts#L79) |
| `updateLensProduct` | `PUT /lens-products/{id}` | KHỚP BE | UC-SA-11 | [domains/catalog/api/catalogApi.ts:82](../frontend/src/domains/catalog/api/catalogApi.ts#L82) |
| `getBlankImport` | `GET /catalog/blank-imports/{id}` | KHỚP BE | UC-SA-14 | [domains/catalog/api/catalogApi.ts:92](../frontend/src/domains/catalog/api/catalogApi.ts#L92) |
| `downloadLensTemplate` | `GET /lens-products/import/template` | KHỚP BE | UC-SA-12 | [domains/catalog/api/catalogApi.ts:95](../frontend/src/domains/catalog/api/catalogApi.ts#L95) |
| `getPriceLists` | `GET /price-lists` | KHỚP BE | UC-SA-07 | [domains/catalog/api/catalogApi.ts:122](../frontend/src/domains/catalog/api/catalogApi.ts#L122) |
| `getPriceList` | `GET /price-lists/{id}` | KHỚP BE | UC-SA-08 (theo resource) | [domains/catalog/api/catalogApi.ts:127](../frontend/src/domains/catalog/api/catalogApi.ts#L127) |
| `createPriceList` | `POST /price-lists` | KHỚP BE | UC-SA-07, UC-SA-08 (theo resource) | [domains/catalog/api/catalogApi.ts:129](../frontend/src/domains/catalog/api/catalogApi.ts#L129) |
| `updatePriceList` | `PUT /price-lists/{id}` | KHỚP BE | UC-SA-08 (theo resource) | [domains/catalog/api/catalogApi.ts:131](../frontend/src/domains/catalog/api/catalogApi.ts#L131) |
| `publishPriceList` | `POST /price-lists/{id}/publish` | KHỚP BE | UC-SA-08 | [domains/catalog/api/catalogApi.ts:134](../frontend/src/domains/catalog/api/catalogApi.ts#L134) |
| `getTechnicalLimits` | `GET /catalog/technical-limits` | KHỚP BE | GBR-CM-02, UC-SA-09, UC-DE-01 | [domains/catalog/api/catalogApi.ts:137](../frontend/src/domains/catalog/api/catalogApi.ts#L137) |
| `createTechnicalLimit` | `POST /catalog/technical-limits` | KHỚP BE | UC-SA-09 | [domains/catalog/api/catalogApi.ts:139](../frontend/src/domains/catalog/api/catalogApi.ts#L139) |
| `updateTechnicalLimit` | `PUT /catalog/technical-limits/{id}` | KHỚP BE | GBR-CM-02, UC-SA-09 (theo resource) | [domains/catalog/api/catalogApi.ts:142](../frontend/src/domains/catalog/api/catalogApi.ts#L142) |
| `deleteTechnicalLimit` | `DELETE /catalog/technical-limits/{id}?version=` | KHỚP BE | GBR-CM-02, UC-SA-09 (theo resource) | [domains/catalog/api/catalogApi.ts:146](../frontend/src/domains/catalog/api/catalogApi.ts#L146) |
| `getServices` | `GET /additional-services` | KHỚP BE | UC-DE-01, GBR-CM-08 | [domains/catalog/api/catalogApi.ts:157](../frontend/src/domains/catalog/api/catalogApi.ts#L157) |
| `getServicesAdmin` | `GET /catalog/additional-services` | KHỚP BE | UC-SA-10 | [domains/catalog/api/catalogApi.ts:160](../frontend/src/domains/catalog/api/catalogApi.ts#L160) |
| `createService` | `POST /catalog/additional-services` | KHỚP BE | UC-SA-10 | [domains/catalog/api/catalogApi.ts:163](../frontend/src/domains/catalog/api/catalogApi.ts#L163) |
| `updateService` | `PUT /catalog/additional-services/{id}` | KHỚP BE | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) | [domains/catalog/api/catalogApi.ts:166](../frontend/src/domains/catalog/api/catalogApi.ts#L166) |
| `deleteService` | `DELETE /catalog/additional-services/{id}?version=` | KHỚP BE | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource) | [domains/catalog/api/catalogApi.ts:175](../frontend/src/domains/catalog/api/catalogApi.ts#L175) |

### `dealer` (dealerApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getDealers` | `GET /dealers` | KHỚP BE | UC-SL-01, UC-SL-05, UC-AC-01, UC-AC-14 | [domains/dealer/api/dealerApi.ts:17](../frontend/src/domains/dealer/api/dealerApi.ts#L17) |
| `getMyDealer` | `GET /dealers/me` | KHỚP BE | UC-DE-01, GBR-CM-11 | [domains/dealer/api/dealerApi.ts:21](../frontend/src/domains/dealer/api/dealerApi.ts#L21) |
| `getDealerBranches` | `GET /dealers/{dealerId}/branches` | KHỚP BE | UC-DE-01, GBR-CM-11 | [domains/dealer/api/dealerApi.ts:24](../frontend/src/domains/dealer/api/dealerApi.ts#L24) |
| `getDealer` | `GET /dealers/{id}` | KHỚP BE | UC-SL-02 | [domains/dealer/api/dealerApi.ts:26](../frontend/src/domains/dealer/api/dealerApi.ts#L26) |
| `getDealerByCode` | `GET /dealers/by-code?dealerCode=` | KHỚP BE | UC-DE-01 luồng 1.1 | [domains/dealer/api/dealerApi.ts:29](../frontend/src/domains/dealer/api/dealerApi.ts#L29) |
| `getCreationDefaults` | `GET /dealers/creation-defaults` | KHỚP BE | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12 | [domains/dealer/api/dealerApi.ts:32](../frontend/src/domains/dealer/api/dealerApi.ts#L32) |
| `verifyCode` | `PUT /dealers/{id}/verify-code` | KHỚP BE | UC-AC-14, GBR-AC-14 | [domains/dealer/api/dealerApi.ts:35](../frontend/src/domains/dealer/api/dealerApi.ts#L35) |
| `updateCreditTerms` | `PUT /dealers/{id}/credit-terms` | KHỚP BE | UC-AC-03, GBR-AC-04 | [domains/dealer/api/dealerApi.ts:38](../frontend/src/domains/dealer/api/dealerApi.ts#L38) |
| `reassignSales` | `POST /dealers/{id}/sales-assignment` | KHỚP BE | UC-AC-04, GBR-AC-05 | [domains/dealer/api/dealerApi.ts:41](../frontend/src/domains/dealer/api/dealerApi.ts#L41) |
| `createDealer` | `POST /dealers` | KHỚP BE | UC-SL-03, GBR-SL-08 | [domains/dealer/api/dealerApi.ts:44](../frontend/src/domains/dealer/api/dealerApi.ts#L44) |
| `issueDealerTemporaryPassword` | `POST /dealers/{id}/temporary-password` | KHỚP BE | UC-SL-03 bước 11.1 | [domains/dealer/api/dealerApi.ts:47](../frontend/src/domains/dealer/api/dealerApi.ts#L47) |
| `getBranches` | `GET /branches` | KHỚP BE | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02 | [domains/dealer/api/dealerApi.ts:51](../frontend/src/domains/dealer/api/dealerApi.ts#L51) |
| `getBranch` | `GET /branches/{id}` | KHỚP BE | UC-DE-07 | [domains/dealer/api/dealerApi.ts:53](../frontend/src/domains/dealer/api/dealerApi.ts#L53) |
| `getBranchOrderSummary` | `GET /branches/{id}/order-summary` | KHỚP BE | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6 | [domains/dealer/api/dealerApi.ts:55](../frontend/src/domains/dealer/api/dealerApi.ts#L55) |
| `createBranch` | `POST /branches` | KHỚP BE | UC-SL-04 | [domains/dealer/api/dealerApi.ts:57](../frontend/src/domains/dealer/api/dealerApi.ts#L57) |
| `issueBranchTemporaryPassword` | `POST /branches/{id}/temporary-password` | KHỚP BE | UC-SL-04 | [domains/dealer/api/dealerApi.ts:59](../frontend/src/domains/dealer/api/dealerApi.ts#L59) |
| `getCreditStatus` | `GET /dealers/{dealerId}/credit-status` | KHỚP BE | UC-DE-05, file 00 §6 | [domains/dealer/api/dealerApi.ts:63](../frontend/src/domains/dealer/api/dealerApi.ts#L63) |

### `delivery` (deliveryApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `create` | `POST /deliveries` | KHỚP BE | UC-CS-08 | [domains/delivery/api/deliveryApi.ts:12](../frontend/src/domains/delivery/api/deliveryApi.ts#L12) |
| `recordSuccess` | `POST /deliveries/{id}/success` | KHỚP BE | UC-CS-03 | [domains/delivery/api/deliveryApi.ts:15](../frontend/src/domains/delivery/api/deliveryApi.ts#L15) |
| `recordFail` | `POST /deliveries/{id}/fail` | KHỚP BE | UC-CS-03 7.1 | [domains/delivery/api/deliveryApi.ts:22](../frontend/src/domains/delivery/api/deliveryApi.ts#L22) |

### `finance` (approvalRequestApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getCreditRequests` | `GET /credit-requests` | KHỚP BE | UC-AC-05, UC-SL-02, GBR-AC-08, file 00 §6 | [domains/finance/api/approvalRequestApi.ts:16](../frontend/src/domains/finance/api/approvalRequestApi.ts#L16) |
| `getCreditRequest` | `GET /credit-requests/{id}` | KHỚP BE | UC-AC-06, UC-SL-13 | [domains/finance/api/approvalRequestApi.ts:19](../frontend/src/domains/finance/api/approvalRequestApi.ts#L19) |
| `createCreditLimitRequest` | `POST /credit-requests` | KHỚP BE | UC-SL-12 | [domains/finance/api/approvalRequestApi.ts:22](../frontend/src/domains/finance/api/approvalRequestApi.ts#L22) |
| `approveCreditRequest` | `POST /credit-requests/{id}/approve` | KHỚP BE | UC-AC-07, GBR-AC-04, GBR-AC-08, GBR-CM-20 | [domains/finance/api/approvalRequestApi.ts:26](../frontend/src/domains/finance/api/approvalRequestApi.ts#L26) |
| `rejectCreditRequest` | `POST /credit-requests/{id}/reject` | KHỚP BE | UC-AC-07, GBR-AC-08, GBR-CM-20 | [domains/finance/api/approvalRequestApi.ts:29](../frontend/src/domains/finance/api/approvalRequestApi.ts#L29) |
| `getDiscountRequests` | `GET /approval-requests` | KHỚP BE | UC-DR-06 | [domains/finance/api/approvalRequestApi.ts:32](../frontend/src/domains/finance/api/approvalRequestApi.ts#L32) |
| `getDiscountRequest` | `GET /approval-requests/{id}` | KHỚP BE | UC-DR-07 | [domains/finance/api/approvalRequestApi.ts:39](../frontend/src/domains/finance/api/approvalRequestApi.ts#L39) |
| `createDiscountRequest` | `POST /approval-requests` | KHỚP BE | UC-SL-14, GBR-SL-32 | [domains/finance/api/approvalRequestApi.ts:42](../frontend/src/domains/finance/api/approvalRequestApi.ts#L42) |
| `approveApprovalRequest` | `POST /approval-requests/{id}/approve` | KHỚP BE | UC-DR-08 | [domains/finance/api/approvalRequestApi.ts:46](../frontend/src/domains/finance/api/approvalRequestApi.ts#L46) |
| `rejectApprovalRequest` | `POST /approval-requests/{id}/reject` | KHỚP BE | UC-DR-08 | [domains/finance/api/approvalRequestApi.ts:49](../frontend/src/domains/finance/api/approvalRequestApi.ts#L49) |

### `finance` (paymentApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getRequests` | `GET /payment-requests` | KHỚP BE | UC-SL-08, UC-DE-09, UC-AC-08 (salesEmployeeId, sort), GBR-SL-18, GBR-AC-10 | [domains/finance/api/paymentApi.ts:16](../frontend/src/domains/finance/api/paymentApi.ts#L16) |
| `getRequest` | `GET /payment-requests/{id}` | KHỚP BE | UC-SL-09, UC-DE-10, UC-AC-09 | [domains/finance/api/paymentApi.ts:19](../frontend/src/domains/finance/api/paymentApi.ts#L19) |
| `createRequest` | `POST /payment-requests` | KHỚP BE | UC-SL-07 | [domains/finance/api/paymentApi.ts:22](../frontend/src/domains/finance/api/paymentApi.ts#L22) |
| `submitEvidence` | `POST /payment-requests/{id}/evidence` | KHỚP BE | UC-SL-10 | [domains/finance/api/paymentApi.ts:25](../frontend/src/domains/finance/api/paymentApi.ts#L25) |
| `cancelRequest` | `POST /payment-requests/{id}/cancel` | KHỚP BE | UC-SL-17, GBR-SL-22 | [domains/finance/api/paymentApi.ts:33](../frontend/src/domains/finance/api/paymentApi.ts#L33) |
| `confirmRequest` | `POST /payment-requests/{id}/confirm` | KHỚP BE | UC-AC-10, GBR-AC-09 | [domains/finance/api/paymentApi.ts:37](../frontend/src/domains/finance/api/paymentApi.ts#L37) |
| `rejectRequest` | `POST /payment-requests/{id}/reject` | KHỚP BE | UC-AC-10, GBR-AC-09 | [domains/finance/api/paymentApi.ts:41](../frontend/src/domains/finance/api/paymentApi.ts#L41) |
| `previewAllocation` | `GET /payment-requests/{id}/allocation-preview` | KHỚP BE | UC-AC-10, GBR-AC-09 | [domains/finance/api/paymentApi.ts:45](../frontend/src/domains/finance/api/paymentApi.ts#L45) |
| `getFactoryBankAccount` | `GET /settings/factory-bank-account` | KHỚP BE | GBR-SL-14 | [domains/finance/api/paymentApi.ts:49](../frontend/src/domains/finance/api/paymentApi.ts#L49) |
| `exportRequests` | `GET /payment-requests/export` | KHỚP BE | UC-AC-11, GBR-AC-11 | [domains/finance/api/paymentApi.ts:52](../frontend/src/domains/finance/api/paymentApi.ts#L52) |

### `order` (orderApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getOrders` | `GET /rx-orders` | KHỚP BE | UC-DE-04, GBR-CM-23, GBR-CM-24, UC-CS-02 | [domains/order/api/orderApi.ts:20](../frontend/src/domains/order/api/orderApi.ts#L20) |
| `getOrder` | `GET /rx-orders/{id}` | KHỚP BE | UC-DE-02, UC-LL-02, GBR-CM-08, GBR-05 | [domains/order/api/orderApi.ts:25](../frontend/src/domains/order/api/orderApi.ts#L25) |
| `submit` | `POST /rx-orders/submit` | KHỚP BE | UC-DE-01, GBR-CM-13…GBR-CM-20 | [domains/order/api/orderApi.ts:32](../frontend/src/domains/order/api/orderApi.ts#L32) |
| `getPhoto` | `GET /rx-orders/{id}/photos/{photoId}` | KHỚP BE | UC-DE-02, UC-LL-01 | [domains/order/api/orderApi.ts:40](../frontend/src/domains/order/api/orderApi.ts#L40) |
| `getDeliveryPhoto` | `GET /rx-orders/{id}/deliveries/{deliveryId}/photos/{photoId}` | KHỚP BE | UC-DE-02, UC-CS-03 | [domains/order/api/orderApi.ts:44](../frontend/src/domains/order/api/orderApi.ts#L44) |
| `resubmit` | `POST /rx-orders/{id}/resubmit` | KHỚP BE | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13 | [domains/order/api/orderApi.ts:48](../frontend/src/domains/order/api/orderApi.ts#L48) |
| `getHistory` | `GET /rx-orders/{id}/history` | KHỚP BE | UC-CS-10, UC-DE-02 | [domains/order/api/orderApi.ts:51](../frontend/src/domains/order/api/orderApi.ts#L51) |
| `requestRecall` | `POST /rx-orders/{id}/recall-requests` | KHỚP BE | UC-DE-03, GBR-DE-01, GBR-DE-02 | [domains/order/api/orderApi.ts:55](../frontend/src/domains/order/api/orderApi.ts#L55) |
| `receive` | `POST /rx-orders/{id}/receive` | KHỚP BE | UC-CS-01, GBR-CM-20 | [domains/order/api/orderApi.ts:61](../frontend/src/domains/order/api/orderApi.ts#L61) |
| `returnOrder` | `POST /rx-orders/{id}/return` | KHỚP BE | UC-CS-01 5.1, UC-DE-13 | [domains/order/api/orderApi.ts:64](../frontend/src/domains/order/api/orderApi.ts#L64) |
| `reject` | `POST /rx-orders/{id}/reject` | KHỚP BE | UC-CS-12 | [domains/order/api/orderApi.ts:68](../frontend/src/domains/order/api/orderApi.ts#L68) |
| `decideRecall` | `POST /rx-orders/recall-requests/{requestId}/decide` | KHỚP BE | UC-CS-02, GBR-DE-03 | [domains/order/api/orderApi.ts:71](../frontend/src/domains/order/api/orderApi.ts#L71) |
| `exportOrders` | `GET /rx-orders/export` | KHỚP BE | UC-CS-13, GBR-CS-04 | [domains/order/api/orderApi.ts:76](../frontend/src/domains/order/api/orderApi.ts#L76) |

### `production` (jobApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getJobs` | `GET /jobs` | KHỚP BE | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) | [domains/production/api/jobApi.ts:12](../frontend/src/domains/production/api/jobApi.ts#L12) |
| `getJob` | `GET /jobs/{jobId}` | KHỚP BE | UC-LL-07, UC-QC-03 | [domains/production/api/jobApi.ts:16](../frontend/src/domains/production/api/jobApi.ts#L16) |
| `start` | `POST /jobs/{jobId}/start` | KHỚP BE | UC-WK-02 | [domains/production/api/jobApi.ts:18](../frontend/src/domains/production/api/jobApi.ts#L18) |
| `complete` | `POST /jobs/{jobId}/complete` | KHỚP BE | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource) | [domains/production/api/jobApi.ts:21](../frontend/src/domains/production/api/jobApi.ts#L21) |
| `batchStart` | `POST /jobs/batch-start` | KHỚP BE | GBR-WK-01, coating_batch, production_stage.is_batch | [domains/production/api/jobApi.ts:23](../frontend/src/domains/production/api/jobApi.ts#L23) |
| `batchComplete` | `POST /jobs/batch-complete` | KHỚP BE | GBR-WK-01, coating_batch, production_stage.is_batch | [domains/production/api/jobApi.ts:26](../frontend/src/domains/production/api/jobApi.ts#L26) |
| `qcPass` | `POST /jobs/{jobId}/qc-pass` | KHỚP BE | UC-QC-01 | [domains/production/api/jobApi.ts:33](../frontend/src/domains/production/api/jobApi.ts#L33) |

### `production` (productionApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getLabOrders` | `GET /lab-orders` | KHỚP BE | UC-LL-01, UC-LL-02, UC-LL-10 | [domains/production/api/productionApi.ts:33](../frontend/src/domains/production/api/productionApi.ts#L33) |
| `getPackingOrders` | `GET /packing-orders` | KHỚP BE | UC-WK-05 | [domains/production/api/productionApi.ts:45](../frontend/src/domains/production/api/productionApi.ts#L45) |
| `getSetup` | `GET /rx-orders/{orderId}/production-setup` | KHỚP BE | UC-LL-01, GBR-CM-02, UC-LL-02, GBR-LL-10 | [domains/production/api/productionApi.ts:54](../frontend/src/domains/production/api/productionApi.ts#L54) |
| `saveSetup` | `PUT /rx-orders/{orderId}/production-setup` | KHỚP BE | UC-LL-01, GBR-LL-10 | [domains/production/api/productionApi.ts:57](../frontend/src/domains/production/api/productionApi.ts#L57) |
| `release` | `POST /rx-orders/{orderId}/release` | KHỚP BE | UC-LL-01, GBR-LL-10 | [domains/production/api/productionApi.ts:60](../frontend/src/domains/production/api/productionApi.ts#L60) |
| `recordWaitingBlank` | `POST /rx-orders/{orderId}/waiting-blank` | KHỚP BE | UC-LL-13 | [domains/production/api/productionApi.ts:63](../frontend/src/domains/production/api/productionApi.ts#L63) |
| `reportCannotProduce` | `POST /rx-orders/{orderId}/cannot-produce` | KHỚP BE | UC-LL-03, GBR-LL-20 | [domains/production/api/productionApi.ts:67](../frontend/src/domains/production/api/productionApi.ts#L67) |
| `cancel` | `POST /rx-orders/{orderId}/cancel` | KHỚP BE | UC-LL-14 | [domains/production/api/productionApi.ts:72](../frontend/src/domains/production/api/productionApi.ts#L72) |
| `restore` | `POST /rx-orders/{orderId}/restore` | KHỚP BE | UC-LL-14 | [domains/production/api/productionApi.ts:75](../frontend/src/domains/production/api/productionApi.ts#L75) |
| `getBlanks` | `GET /blanks` | KHỚP BE | GBR-SA-01, UC-LL-01, UC-DR-09 | [domains/production/api/productionApi.ts:81](../frontend/src/domains/production/api/productionApi.ts#L81) |
| `getReasonCategories` | `GET /catalog/reason-categories` | KHỚP BE | GBR-LL-20 | [domains/production/api/productionApi.ts:86](../frontend/src/domains/production/api/productionApi.ts#L86) |
| `getStages` | `GET /catalog/production-stages` | KHỚP BE | UC-SA-15 | [domains/production/api/productionApi.ts:88](../frontend/src/domains/production/api/productionApi.ts#L88) |
| `getSystemParameter` | `GET /system-parameters/{key}` | KHỚP BE | UC-SA-13 (theo resource) | [domains/production/api/productionApi.ts:90](../frontend/src/domains/production/api/productionApi.ts#L90) |
| `getSystemParameters` | `GET /system-parameters` | KHỚP BE | UC-SA-13 | [domains/production/api/productionApi.ts:94](../frontend/src/domains/production/api/productionApi.ts#L94) |
| `markReadyToDelivery` | `POST /rx-orders/{orderId}/ready-to-delivery` | KHỚP BE | UC-WK-05, Gate G5 | [domains/production/api/productionApi.ts:97](../frontend/src/domains/production/api/productionApi.ts#L97) |
| `getProcessLogs` | `GET /process-logs` | BE SAI: stage.stageCode theo bảng 8 công đoạn cũ | file 00 §3, UC-LL-11, GBR-QC-07 | [domains/production/api/productionApi.ts:100](../frontend/src/domains/production/api/productionApi.ts#L100) |
| `addStep` | `POST /production-stages/{stageId}/steps` | KHỚP BE | UC-SA-15 | [domains/production/api/productionApi.ts:104](../frontend/src/domains/production/api/productionApi.ts#L104) |
| `updateStep` | `PUT /production-steps/{id}` | KHỚP BE | UC-SA-15, GBR-SA-07 | [domains/production/api/productionApi.ts:106](../frontend/src/domains/production/api/productionApi.ts#L106) |
| `setStepActive` | `POST /production-steps/{id}/{activate|deactivate}` | KHỚP BE | UC-SA-15, GBR-SA-07 | [domains/production/api/productionApi.ts:108](../frontend/src/domains/production/api/productionApi.ts#L108) |
| `updateSystemParameter` | `PUT /system-parameters/{key}` | KHỚP BE | UC-SA-13 | [domains/production/api/productionApi.ts:112](../frontend/src/domains/production/api/productionApi.ts#L112) |

### `quality` (defectApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getDefectCodes` | `GET /catalog/defect-codes` | KHỚP BE | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) | [domains/quality/api/defectApi.ts:22](../frontend/src/domains/quality/api/defectApi.ts#L22) |
| `getDefectGroups` | `GET /catalog/defect-groups` | KHỚP BE | GBR-QC-11 | [domains/quality/api/defectApi.ts:24](../frontend/src/domains/quality/api/defectApi.ts#L24) |
| `renameDefectGroup` | `PUT /catalog/defect-groups/{id}` | KHỚP BE | UC-SA-16 | [domains/quality/api/defectApi.ts:26](../frontend/src/domains/quality/api/defectApi.ts#L26) |
| `createDefectCode` | `POST /catalog/defect-codes` | KHỚP BE | UC-SA-16 | [domains/quality/api/defectApi.ts:28](../frontend/src/domains/quality/api/defectApi.ts#L28) |
| `updateDefectCode` | `PUT /catalog/defect-codes/{id}` | KHỚP BE | GBR-SA-08 | [domains/quality/api/defectApi.ts:30](../frontend/src/domains/quality/api/defectApi.ts#L30) |
| `setDefectCodeActive` | `POST /catalog/defect-codes/{id}/{activate|deactivate}` | KHỚP BE | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource) | [domains/quality/api/defectApi.ts:32](../frontend/src/domains/quality/api/defectApi.ts#L32) |
| `reportDefect` | `POST /jobs/{jobId}/defect-reports` | KHỚP BE | UC-WK-03, UC-QC-02 | [domains/quality/api/defectApi.ts:38](../frontend/src/domains/quality/api/defectApi.ts#L38) |
| `getDefectReports` | `GET /defect-reports` | KHỚP BE | UC-LL-04 | [domains/quality/api/defectApi.ts:47](../frontend/src/domains/quality/api/defectApi.ts#L47) |
| `decide` | `POST /defect-reports/{reportId}/disposition` | KHỚP BE | UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21 | [domains/quality/api/defectApi.ts:53](../frontend/src/domains/quality/api/defectApi.ts#L53) |

### `report` (dashboardApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `exportSelection` | `GET /dashboard/{screen}/export` | KHỚP BE | UC-DR-05 | [domains/report/api/dashboardApi.ts:16](../frontend/src/domains/report/api/dashboardApi.ts#L16) |
| `getOverview` | `GET /dashboard/overview` | KHỚP BE | UC-DR-01, GBR-DR-02, GBR-DR-03, GBR-DR-04 | [domains/report/api/dashboardApi.ts:25](../frontend/src/domains/report/api/dashboardApi.ts#L25) |
| `getProducts` | `GET /dashboard/products` | KHỚP BE | UC-DR-02, GBR-DR-04, GBR-DR-05 | [domains/report/api/dashboardApi.ts:27](../frontend/src/domains/report/api/dashboardApi.ts#L27) |
| `getBlanks` | `GET /dashboard/blanks` | KHỚP BE | UC-DR-03, GBR-DR-06 | [domains/report/api/dashboardApi.ts:30](../frontend/src/domains/report/api/dashboardApi.ts#L30) |
| `getRxTechnical` | `GET /dashboard/rx-technical` | KHỚP BE | UC-DR-04, GBR-DR-07 | [domains/report/api/dashboardApi.ts:32](../frontend/src/domains/report/api/dashboardApi.ts#L32) |
| `getSources` | `GET /dashboard/sources` | KHỚP BE | UC-DR-01 6.1, UC-DR-02 8.1, UC-DR-03 5.1, UC-DR-04 5.1 | [domains/report/api/dashboardApi.ts:35](../frontend/src/domains/report/api/dashboardApi.ts#L35) |

### `report` (reportApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `getWorkerStatistics` | `GET /reports/worker-statistics` | KHỚP BE | UC-LL-11, UC-LL-09 | [domains/report/api/reportApi.ts:17](../frontend/src/domains/report/api/reportApi.ts#L17) |
| `getProductionStatistics` | `GET /reports/production-statistics` | KHỚP BE | AC-13 bản 15 (UC-AC-14 cũ), GBR-AC-12 | [domains/report/api/reportApi.ts:21](../frontend/src/domains/report/api/reportApi.ts#L21) |
| `getProductionSources` | `GET /reports/production-statistics/sources` | KHỚP BE | AC-13 step 6.1 | [domains/report/api/reportApi.ts:25](../frontend/src/domains/report/api/reportApi.ts#L25) |
| `exportProductionStatistics` | `GET /reports/production-statistics/export` | KHỚP BE | UC-AC-12, GBR-AC-12 | [domains/report/api/reportApi.ts:29](../frontend/src/domains/report/api/reportApi.ts#L29) |

### `warranty` (warrantyApi.ts)

| Hàm FE | Endpoint (sau /api/v1) | Trạng thái | UC / luật | Vị trí |
|---|---|---|---|---|
| `withMediaFiles` | `GET /warranty-requests/{requestId}/media/{attachmentId}` | KHỚP BE | UC-QC-05, UC-LL-12, UC-CS-06 | [domains/warranty/api/warrantyApi.ts:37](../frontend/src/domains/warranty/api/warrantyApi.ts#L37) |
| `getRequests` | `GET /warranty-requests` | KHỚP BE | GBR-SL-36, UC-QC-05, UC-LL-12 | [domains/warranty/api/warrantyApi.ts:67](../frontend/src/domains/warranty/api/warrantyApi.ts#L67) |
| `getRequest` | `GET /warranty-requests/{requestId}` | BE THIẾU FIELD: physicalLensRequest, release.productionMode | GBR-SL-35, UC-QC-05, UC-LL-12, UC-CS-14 | [domains/warranty/api/warrantyApi.ts:73](../frontend/src/domains/warranty/api/warrantyApi.ts#L73) |
| `createRequest` | `POST /warranty-requests` | KHỚP BE | UC-SL-11 | [domains/warranty/api/warrantyApi.ts:77](../frontend/src/domains/warranty/api/warrantyApi.ts#L77) |
| `cancelRequest` | `POST /warranty-requests/{requestId}/cancel` | KHỚP BE | UC-SL-16 | [domains/warranty/api/warrantyApi.ts:86](../frontend/src/domains/warranty/api/warrantyApi.ts#L86) |
| `accept` | `POST /warranty-requests/{requestId}/accept` | KHỚP BE | UC-CS-11 | [domains/warranty/api/warrantyApi.ts:90](../frontend/src/domains/warranty/api/warrantyApi.ts#L90) |
| `reject` | `POST /warranty-requests/{requestId}/reject` | KHỚP BE | UC-CS-11 | [domains/warranty/api/warrantyApi.ts:92](../frontend/src/domains/warranty/api/warrantyApi.ts#L92) |
| `update` | `PUT /warranty-requests/{requestId}` | KHỚP BE | UC-CS-06 | [domains/warranty/api/warrantyApi.ts:94](../frontend/src/domains/warranty/api/warrantyApi.ts#L94) |
| `markOldLensSentBack` | `POST /warranty-requests/{requestId}/old-lens/sent-back` | KHỚP BE | UC-CS-06 | [domains/warranty/api/warrantyApi.ts:103](../frontend/src/domains/warranty/api/warrantyApi.ts#L103) |
| `markOldLensReceived` | `POST /warranty-requests/{requestId}/old-lens/received` | KHỚP BE | UC-CS-06, GBR-CS-02 | [domains/warranty/api/warrantyApi.ts:106](../frontend/src/domains/warranty/api/warrantyApi.ts#L106) |
| `createWarrantyOrder` | `POST /warranty-requests/{requestId}/warranty-order` | KHỚP BE | UC-CS-14 bản 23/11 | [domains/warranty/api/warrantyApi.ts:114](../frontend/src/domains/warranty/api/warrantyApi.ts#L114) |
| `declineChargeable` | `POST /warranty-requests/{requestId}/decline-chargeable` | KHỚP BE | UC-CS-14 bước 3.1 | [domains/warranty/api/warrantyApi.ts:118](../frontend/src/domains/warranty/api/warrantyApi.ts#L118) |
| `verify` | `POST /warranty-requests/{requestId}/qc-verification` | KHỚP BE | UC-QC-05, GBR-QC-12 | [domains/warranty/api/warrantyApi.ts:123](../frontend/src/domains/warranty/api/warrantyApi.ts#L123) |
| `requestPhysicalLens` | `POST /warranty-requests/{requestId}/request-physical-lens` | KHỚP BE | UC-QC-05 | [domains/warranty/api/warrantyApi.ts:126](../frontend/src/domains/warranty/api/warrantyApi.ts#L126) |
| `release` | `POST /warranty-requests/{requestId}/release` | BE THIẾU: bỏ qua productionMode, blankId; không chuyển đơn gốc sang WARRANTY_IN_PROGRESS | UC-LL-12 | [domains/warranty/api/warrantyApi.ts:132](../frontend/src/domains/warranty/api/warrantyApi.ts#L132) |
| `getTickets` | `GET /warranty-tickets` | KHỚP BE | UC-CS-05, GBR-CS-01 | [domains/warranty/api/warrantyApi.ts:139](../frontend/src/domains/warranty/api/warrantyApi.ts#L139) |
| `getTicket` | `GET /warranty-tickets/{ticketId}` | KHỚP BE | UC-CS-07 | [domains/warranty/api/warrantyApi.ts:141](../frontend/src/domains/warranty/api/warrantyApi.ts#L141) |
| `create` | `POST /rx-orders/{orderId}/warranty-tickets` | KHỚP BE | UC-CS-04 | [domains/warranty/api/warrantyApi.ts:144](../frontend/src/domains/warranty/api/warrantyApi.ts#L144) |
| `remove` | `DELETE /warranty-tickets/{ticketId}` | KHỚP BE | UC-CS-07 (xoá mềm, DR-08) | [domains/warranty/api/warrantyApi.ts:147](../frontend/src/domains/warranty/api/warrantyApi.ts#L147) |

## Tra theo mã UC / luật

| Mã | Màn và API liên quan |
|---|---|
| AC-04 | API `account.getEmployees` (GET /employees) |
| AC-05 | Kế toán: `/finance/credit-requests` Yêu cầu tín dụng |
| AC-08 | Kế toán: `/finance/payments` Yêu cầu thanh toán |
| AC-12 | Kế toán: `/reports/production` Thống kê sản xuất<br>Giám đốc: `/reports/production` Thống kê sản xuất |
| AC-13 | API `report.getProductionStatistics` (GET /reports/production-statistics)<br>API `report.getProductionSources` (GET /reports/production-statistics/sources) |
| AC-14 | Kế toán: `/dealers/verification` Xác minh mã đại lý |
| GBR-AC-04 | API `dealer.updateCreditTerms` (PUT /dealers/{id}/credit-terms)<br>API `finance.approveCreditRequest` (POST /credit-requests/{id}/approve) |
| GBR-AC-05 | API `dealer.reassignSales` (POST /dealers/{id}/sales-assignment) |
| GBR-AC-08 | API `finance.getCreditRequests` (GET /credit-requests)<br>API `finance.approveCreditRequest` (POST /credit-requests/{id}/approve)<br>API `finance.rejectCreditRequest` (POST /credit-requests/{id}/reject) |
| GBR-AC-09 | API `finance.confirmRequest` (POST /payment-requests/{id}/confirm)<br>API `finance.rejectRequest` (POST /payment-requests/{id}/reject)<br>API `finance.previewAllocation` (GET /payment-requests/{id}/allocation-preview) |
| GBR-AC-10 | API `finance.getRequests` (GET /payment-requests) |
| GBR-AC-11 | API `finance.exportRequests` (GET /payment-requests/export) |
| GBR-AC-12 | API `report.getProductionStatistics` (GET /reports/production-statistics)<br>API `report.exportProductionStatistics` (GET /reports/production-statistics/export) |
| GBR-AC-14 | API `dealer.verifyCode` (PUT /dealers/{id}/verify-code) |
| GBR-CM-02 | API `catalog.getTechnicalLimits` (GET /catalog/technical-limits)<br>API `catalog.updateTechnicalLimit` (PUT /catalog/technical-limits/{id})<br>API `catalog.deleteTechnicalLimit` (DELETE /catalog/technical-limits/{id}?version=)<br>API `catalog.updateService` (PUT /catalog/additional-services/{id})<br>API `catalog.deleteService` (DELETE /catalog/additional-services/{id}?version=)<br>API `production.getSetup` (GET /rx-orders/{orderId}/production-setup) |
| GBR-CM-08 | API `catalog.getServices` (GET /additional-services)<br>API `catalog.updateService` (PUT /catalog/additional-services/{id})<br>API `catalog.deleteService` (DELETE /catalog/additional-services/{id}?version=)<br>API `order.getOrder` (GET /rx-orders/{id}) |
| GBR-CM-11 | API `dealer.getMyDealer` (GET /dealers/me)<br>API `dealer.getDealerBranches` (GET /dealers/{dealerId}/branches) |
| GBR-CM-13 | API `order.submit` (POST /rx-orders/submit)<br>API `order.resubmit` (POST /rx-orders/{id}/resubmit) |
| GBR-CM-14 | API `catalog.getLensProducts` (GET /lens-products) |
| GBR-CM-20 | API `finance.approveCreditRequest` (POST /credit-requests/{id}/approve)<br>API `finance.rejectCreditRequest` (POST /credit-requests/{id}/reject)<br>API `order.submit` (POST /rx-orders/submit)<br>API `order.receive` (POST /rx-orders/{id}/receive) |
| GBR-CM-23 | API `order.getOrders` (GET /rx-orders)<br>API `order.resubmit` (POST /rx-orders/{id}/resubmit) |
| GBR-CM-24 | API `order.getOrders` (GET /rx-orders) |
| GBR-CM-25 | API `dealer.getBranchOrderSummary` (GET /branches/{id}/order-summary) |
| GBR-CM-26 | API `quality.decide` (POST /defect-reports/{reportId}/disposition) |
| GBR-CS-01 | API `warranty.getTickets` (GET /warranty-tickets) |
| GBR-CS-02 | API `warranty.markOldLensReceived` (POST /warranty-requests/{requestId}/old-lens/received) |
| GBR-CS-04 | API `order.exportOrders` (GET /rx-orders/export) |
| GBR-DE-01 | API `order.requestRecall` (POST /rx-orders/{id}/recall-requests) |
| GBR-DE-02 | API `order.requestRecall` (POST /rx-orders/{id}/recall-requests) |
| GBR-DE-03 | API `order.decideRecall` (POST /rx-orders/recall-requests/{requestId}/decide) |
| GBR-DE-04 | API `dealer.getBranches` (GET /branches) |
| GBR-DE-06 | API `dealer.getBranches` (GET /branches) |
| GBR-DE-07 | API `dealer.getBranchOrderSummary` (GET /branches/{id}/order-summary) |
| GBR-DE-12 | API `order.resubmit` (POST /rx-orders/{id}/resubmit) |
| GBR-DR-02 | API `report.getOverview` (GET /dashboard/overview) |
| GBR-DR-03 | API `report.getOverview` (GET /dashboard/overview) |
| GBR-DR-04 | API `report.getOverview` (GET /dashboard/overview)<br>API `report.getProducts` (GET /dashboard/products) |
| GBR-DR-05 | API `report.getProducts` (GET /dashboard/products) |
| GBR-DR-06 | API `report.getBlanks` (GET /dashboard/blanks) |
| GBR-DR-07 | API `report.getRxTechnical` (GET /dashboard/rx-technical) |
| GBR-LL-10 | API `production.getSetup` (GET /rx-orders/{orderId}/production-setup)<br>API `production.saveSetup` (PUT /rx-orders/{orderId}/production-setup)<br>API `production.release` (POST /rx-orders/{orderId}/release) |
| GBR-LL-18 | API `quality.decide` (POST /defect-reports/{reportId}/disposition) |
| GBR-LL-20 | API `production.reportCannotProduce` (POST /rx-orders/{orderId}/cannot-produce)<br>API `production.getReasonCategories` (GET /catalog/reason-categories) |
| GBR-LL-21 | API `quality.decide` (POST /defect-reports/{reportId}/disposition) |
| GBR-QC-07 | API `production.getProcessLogs` (GET /process-logs) |
| GBR-QC-11 | API `quality.getDefectGroups` (GET /catalog/defect-groups) |
| GBR-QC-12 | API `warranty.verify` (POST /warranty-requests/{requestId}/qc-verification) |
| GBR-SA-01 | API `production.getBlanks` (GET /blanks) |
| GBR-SA-02 | API `account.assignRoles` (PUT /users/{id}/roles)<br>API `account.activateUser` (POST /users/{id}/activate)<br>API `account.deactivateUser` (POST /users/{id}/deactivate) |
| GBR-SA-04 | API `account.resetPassword` (POST /users/{id}/reset-password) |
| GBR-SA-07 | API `production.updateStep` (PUT /production-steps/{id})<br>API `production.setStepActive` (POST /production-steps/{id}/{activate|deactivate}) |
| GBR-SA-08 | API `quality.getDefectCodes` (GET /catalog/defect-codes)<br>API `quality.updateDefectCode` (PUT /catalog/defect-codes/{id})<br>API `quality.setDefectCodeActive` (POST /catalog/defect-codes/{id}/{activate|deactivate}) |
| GBR-SL-02 | API `dealer.getCreationDefaults` (GET /dealers/creation-defaults) |
| GBR-SL-08 | API `dealer.createDealer` (POST /dealers) |
| GBR-SL-14 | API `finance.getFactoryBankAccount` (GET /settings/factory-bank-account) |
| GBR-SL-18 | API `finance.getRequests` (GET /payment-requests) |
| GBR-SL-22 | API `finance.cancelRequest` (POST /payment-requests/{id}/cancel) |
| GBR-SL-32 | API `finance.createDiscountRequest` (POST /approval-requests) |
| GBR-SL-35 | API `warranty.getRequest` (GET /warranty-requests/{requestId}) |
| GBR-SL-36 | API `warranty.getRequests` (GET /warranty-requests) |
| GBR-WK-01 | API `production.batchStart` (POST /jobs/batch-start)<br>API `production.batchComplete` (POST /jobs/batch-complete) |
| GBR-WK-02 | API `auth.employeeLogin` (POST /auth/pin-login) |
| UC-AC-01 | Kế toán: `/dealers` Đại lý<br>API `dealer.getDealers` (GET /dealers) |
| UC-AC-03 | API `dealer.updateCreditTerms` (PUT /dealers/{id}/credit-terms) |
| UC-AC-04 | API `dealer.reassignSales` (POST /dealers/{id}/sales-assignment) |
| UC-AC-05 | API `finance.getCreditRequests` (GET /credit-requests) |
| UC-AC-06 | API `finance.getCreditRequest` (GET /credit-requests/{id}) |
| UC-AC-07 | API `finance.approveCreditRequest` (POST /credit-requests/{id}/approve)<br>API `finance.rejectCreditRequest` (POST /credit-requests/{id}/reject) |
| UC-AC-08 | API `finance.getRequests` (GET /payment-requests) |
| UC-AC-09 | API `finance.getRequest` (GET /payment-requests/{id}) |
| UC-AC-10 | API `finance.confirmRequest` (POST /payment-requests/{id}/confirm)<br>API `finance.rejectRequest` (POST /payment-requests/{id}/reject)<br>API `finance.previewAllocation` (GET /payment-requests/{id}/allocation-preview) |
| UC-AC-11 | API `finance.exportRequests` (GET /payment-requests/export) |
| UC-AC-12 | API `report.exportProductionStatistics` (GET /reports/production-statistics/export) |
| UC-AC-14 | API `dealer.getDealers` (GET /dealers)<br>API `dealer.verifyCode` (PUT /dealers/{id}/verify-code)<br>API `report.getProductionStatistics` (GET /reports/production-statistics) |
| UC-AU-01 | API `auth.changeOwnPassword` (POST /auth/change-password)<br>API `auth.refresh` (POST /auth/refresh)<br>API `auth.login` (POST /auth/login)<br>API `auth.employeeLogin` (POST /auth/pin-login) |
| UC-AU-04 | API `auth.getPersonalProfile` (GET /auth/profile) |
| UC-AU-05 | API `auth.savePersonalProfile` (PATCH /auth/profile) |
| UC-CS-01 | API `order.receive` (POST /rx-orders/{id}/receive)<br>API `order.returnOrder` (POST /rx-orders/{id}/return) |
| UC-CS-02 | API `order.getOrders` (GET /rx-orders)<br>API `order.decideRecall` (POST /rx-orders/recall-requests/{requestId}/decide) |
| UC-CS-03 | API `delivery.recordSuccess` (POST /deliveries/{id}/success)<br>API `delivery.recordFail` (POST /deliveries/{id}/fail)<br>API `order.getDeliveryPhoto` (GET /rx-orders/{id}/deliveries/{deliveryId}/photos/{photoId}) |
| UC-CS-04 | CS / Lab: `/warranties` Phiếu bảo hành<br>API `warranty.create` (POST /rx-orders/{orderId}/warranty-tickets) |
| UC-CS-05 | API `warranty.getTickets` (GET /warranty-tickets) |
| UC-CS-06 | API `warranty.withMediaFiles` (GET /warranty-requests/{requestId}/media/{attachmentId})<br>API `warranty.update` (PUT /warranty-requests/{requestId})<br>API `warranty.markOldLensSentBack` (POST /warranty-requests/{requestId}/old-lens/sent-back)<br>API `warranty.markOldLensReceived` (POST /warranty-requests/{requestId}/old-lens/received) |
| UC-CS-07 | API `warranty.getTicket` (GET /warranty-tickets/{ticketId})<br>API `warranty.remove` (DELETE /warranty-tickets/{ticketId}) |
| UC-CS-08 | CS / Lab: `/shipping` Giao hàng<br>API `account.lookupEmployees` (GET /employees/lookup)<br>API `delivery.create` (POST /deliveries) |
| UC-CS-09 | CS / Lab: `/orders` Đơn hàng |
| UC-CS-10 | API `order.getHistory` (GET /rx-orders/{id}/history) |
| UC-CS-11 | CS / Lab: `/warranties/requests` Yêu cầu bảo hành<br>API `warranty.accept` (POST /warranty-requests/{requestId}/accept)<br>API `warranty.reject` (POST /warranty-requests/{requestId}/reject) |
| UC-CS-12 | API `order.reject` (POST /rx-orders/{id}/reject) |
| UC-CS-13 | API `order.exportOrders` (GET /rx-orders/export) |
| UC-CS-14 | API `warranty.getRequest` (GET /warranty-requests/{requestId})<br>API `warranty.createWarrantyOrder` (POST /warranty-requests/{requestId}/warranty-order)<br>API `warranty.declineChargeable` (POST /warranty-requests/{requestId}/decline-chargeable) |
| UC-DE-01 | Đại lý / Chi nhánh: `/orders/new` Tạo đơn RX<br>Đại lý / Chi nhánh: `/dealer/catalog` Danh mục tròng kính<br>Sales: `/orders/new` Tạo đơn RX<br>API `catalog.getLensProducts` (GET /lens-products)<br>API `catalog.getTechnicalLimits` (GET /catalog/technical-limits)<br>API `catalog.getServices` (GET /additional-services)<br>API `dealer.getMyDealer` (GET /dealers/me)<br>API `dealer.getDealerBranches` (GET /dealers/{dealerId}/branches)<br>API `dealer.getDealerByCode` (GET /dealers/by-code?dealerCode=)<br>API `order.submit` (POST /rx-orders/submit) |
| UC-DE-02 | API `order.getOrder` (GET /rx-orders/{id})<br>API `order.getPhoto` (GET /rx-orders/{id}/photos/{photoId})<br>API `order.getDeliveryPhoto` (GET /rx-orders/{id}/deliveries/{deliveryId}/photos/{photoId})<br>API `order.getHistory` (GET /rx-orders/{id}/history) |
| UC-DE-03 | API `order.requestRecall` (POST /rx-orders/{id}/recall-requests) |
| UC-DE-04 | Đại lý / Chi nhánh: `/orders` Đơn hàng<br>Sales: `/orders` Đơn hàng<br>API `order.getOrders` (GET /rx-orders) |
| UC-DE-05 | Đại lý / Chi nhánh: `/dealer/credit` Tình trạng tín dụng<br>API `dealer.getCreditStatus` (GET /dealers/{dealerId}/credit-status) |
| UC-DE-06 | Đại lý / Chi nhánh: `/dealer/branches` Chi nhánh<br>API `dealer.getBranches` (GET /branches) |
| UC-DE-07 | API `dealer.getBranch` (GET /branches/{id})<br>API `dealer.getBranchOrderSummary` (GET /branches/{id}/order-summary) |
| UC-DE-09 | Đại lý / Chi nhánh: `/dealer/payments` Yêu cầu thanh toán<br>API `finance.getRequests` (GET /payment-requests) |
| UC-DE-10 | API `finance.getRequest` (GET /payment-requests/{id}) |
| UC-DE-13 | API `order.resubmit` (POST /rx-orders/{id}/resubmit)<br>API `order.returnOrder` (POST /rx-orders/{id}/return) |
| UC-DR-01 | Giám đốc: `/dashboard` Dashboard<br>API `report.getOverview` (GET /dashboard/overview)<br>API `report.getSources` (GET /dashboard/sources) |
| UC-DR-02 | API `report.getProducts` (GET /dashboard/products)<br>API `report.getSources` (GET /dashboard/sources) |
| UC-DR-03 | Trưởng Lab: `/dashboard` Dashboard<br>API `report.getBlanks` (GET /dashboard/blanks)<br>API `report.getSources` (GET /dashboard/sources) |
| UC-DR-04 | Trưởng Lab: `/dashboard` Dashboard<br>API `report.getRxTechnical` (GET /dashboard/rx-technical)<br>API `report.getSources` (GET /dashboard/sources) |
| UC-DR-05 | API `report.exportSelection` (GET /dashboard/{screen}/export) |
| UC-DR-06 | API `finance.getDiscountRequests` (GET /approval-requests) |
| UC-DR-07 | API `finance.getDiscountRequest` (GET /approval-requests/{id}) |
| UC-DR-08 | API `finance.approveApprovalRequest` (POST /approval-requests/{id}/approve)<br>API `finance.rejectApprovalRequest` (POST /approval-requests/{id}/reject) |
| UC-DR-09 | CS / Lab: `/catalog/lookup` Tra cứu tròng kính và phôi<br>Trưởng Lab: `/catalog/lookup` Tra cứu tròng kính và phôi<br>Kế toán: `/catalog/lookup` Tra cứu tròng kính và phôi<br>API `catalog.getLensProductsAdmin` (GET /lens-products?page=)<br>API `production.getBlanks` (GET /blanks) |
| UC-LL-01 | Trưởng Lab: `/production` Duyệt kỹ thuật Lab<br>API `order.getPhoto` (GET /rx-orders/{id}/photos/{photoId})<br>API `production.getLabOrders` (GET /lab-orders)<br>API `production.getSetup` (GET /rx-orders/{orderId}/production-setup)<br>API `production.saveSetup` (PUT /rx-orders/{orderId}/production-setup)<br>API `production.release` (POST /rx-orders/{orderId}/release)<br>API `production.getBlanks` (GET /blanks) |
| UC-LL-02 | API `order.getOrder` (GET /rx-orders/{id})<br>API `production.getLabOrders` (GET /lab-orders)<br>API `production.getSetup` (GET /rx-orders/{orderId}/production-setup) |
| UC-LL-03 | API `production.reportCannotProduce` (POST /rx-orders/{orderId}/cannot-produce) |
| UC-LL-04 | Trưởng Lab: `/quality/disposition` Xử lý lỗi<br>API `quality.getDefectReports` (GET /defect-reports) |
| UC-LL-05 | API `quality.decide` (POST /defect-reports/{reportId}/disposition) |
| UC-LL-07 | Trưởng Lab: `/production/items` Chi tiết tròng kính / JOB<br>QC: `/production/items` Chi tiết tròng kính / JOB<br>API `production.getJobs` (GET /jobs)<br>API `production.getJob` (GET /jobs/{jobId})<br>API `production.complete` (POST /jobs/{jobId}/complete) |
| UC-LL-09 | API `report.getWorkerStatistics` (GET /reports/worker-statistics) |
| UC-LL-10 | Trưởng Lab: `/orders` Đơn hàng<br>API `production.getLabOrders` (GET /lab-orders) |
| UC-LL-11 | Trưởng Lab: `/reports/production` Thống kê sản xuất<br>API `production.getProcessLogs` (GET /process-logs)<br>API `report.getWorkerStatistics` (GET /reports/worker-statistics) |
| UC-LL-12 | Trưởng Lab: `/warranties` Yêu cầu bảo hành<br>API `warranty.withMediaFiles` (GET /warranty-requests/{requestId}/media/{attachmentId})<br>API `warranty.getRequests` (GET /warranty-requests)<br>API `warranty.getRequest` (GET /warranty-requests/{requestId})<br>API `warranty.release` (POST /warranty-requests/{requestId}/release) |
| UC-LL-13 | API `production.recordWaitingBlank` (POST /rx-orders/{orderId}/waiting-blank) |
| UC-LL-14 | API `production.cancel` (POST /rx-orders/{orderId}/cancel)<br>API `production.restore` (POST /rx-orders/{orderId}/restore) |
| UC-QC-01 | QC: `/station/qc` Trạm kiểm định<br>API `production.qcPass` (POST /jobs/{jobId}/qc-pass) |
| UC-QC-02 | API `account.lookupEmployees` (GET /employees/lookup)<br>API `quality.getDefectCodes` (GET /catalog/defect-codes)<br>API `quality.setDefectCodeActive` (POST /catalog/defect-codes/{id}/{activate|deactivate})<br>API `quality.reportDefect` (POST /jobs/{jobId}/defect-reports) |
| UC-QC-03 | QC: `/production/items` Chi tiết tròng kính / JOB<br>API `production.getJobs` (GET /jobs)<br>API `production.getJob` (GET /jobs/{jobId})<br>API `production.complete` (POST /jobs/{jobId}/complete) |
| UC-QC-04 | QC: `/qc` Báo cáo QC |
| UC-QC-05 | QC: `/warranties/verification` Xác minh lỗi bảo hành<br>API `warranty.withMediaFiles` (GET /warranty-requests/{requestId}/media/{attachmentId})<br>API `warranty.getRequests` (GET /warranty-requests)<br>API `warranty.getRequest` (GET /warranty-requests/{requestId})<br>API `warranty.verify` (POST /warranty-requests/{requestId}/qc-verification)<br>API `warranty.requestPhysicalLens` (POST /warranty-requests/{requestId}/request-physical-lens) |
| UC-SA-01 | System Admin: `/roles` Vai trò và quyền<br>API `account.getRoles` (GET /roles)<br>API `account.createRole` (POST /roles)<br>API `account.updateRole` (PUT /roles/{id})<br>API `account.deleteRole` (DELETE /roles/{id}?version=)<br>API `account.getPermissions` (GET /permissions) |
| UC-SA-02 | System Admin: `/users` Tài khoản người dùng<br>API `account.getUsers` (GET /users)<br>API `account.getUser` (GET /users/{id})<br>API `account.createUser` (POST /users)<br>API `account.updateUser` (PUT /users/{id})<br>API `account.activateUser` (POST /users/{id}/activate)<br>API `account.deactivateUser` (POST /users/{id}/deactivate) |
| UC-SA-03 | API `account.assignRoles` (PUT /users/{id}/roles)<br>API `account.activateUser` (POST /users/{id}/activate)<br>API `account.deactivateUser` (POST /users/{id}/deactivate) |
| UC-SA-05 | API `account.resetPassword` (POST /users/{id}/reset-password)<br>API `account.resetPin` (POST /users/{id}/reset-pin) |
| UC-SA-06 | System Admin: `/employees` Nhân viên<br>API `account.getEmployees` (GET /employees)<br>API `account.getEmployee` (GET /employees/{id})<br>API `account.createEmployee` (POST /employees)<br>API `account.updateEmployee` (PUT /employees/{id}) |
| UC-SA-07 | System Admin: `/pricing` Bảng giá<br>API `catalog.getPriceLists` (GET /price-lists)<br>API `catalog.createPriceList` (POST /price-lists) |
| UC-SA-08 | API `catalog.getPriceList` (GET /price-lists/{id})<br>API `catalog.createPriceList` (POST /price-lists)<br>API `catalog.updatePriceList` (PUT /price-lists/{id})<br>API `catalog.publishPriceList` (POST /price-lists/{id}/publish) |
| UC-SA-09 | System Admin: `/catalog/technical-limits` Giới hạn kỹ thuật<br>API `catalog.getTechnicalLimits` (GET /catalog/technical-limits)<br>API `catalog.createTechnicalLimit` (POST /catalog/technical-limits)<br>API `catalog.updateTechnicalLimit` (PUT /catalog/technical-limits/{id})<br>API `catalog.deleteTechnicalLimit` (DELETE /catalog/technical-limits/{id}?version=) |
| UC-SA-10 | System Admin: `/catalog/additional-services` Dịch vụ bổ sung<br>API `catalog.getServicesAdmin` (GET /catalog/additional-services)<br>API `catalog.createService` (POST /catalog/additional-services)<br>API `catalog.updateService` (PUT /catalog/additional-services/{id})<br>API `catalog.deleteService` (DELETE /catalog/additional-services/{id}?version=) |
| UC-SA-11 | System Admin: `/catalog/products` Danh mục tròng kính<br>API `catalog.getAttributes` (GET /catalog/attributes)<br>API `catalog.getLensProductsAdmin` (GET /lens-products?page=)<br>API `catalog.createLensProduct` (POST /lens-products)<br>API `catalog.updateLensProduct` (PUT /lens-products/{id}) |
| UC-SA-12 | API `catalog.downloadLensTemplate` (GET /lens-products/import/template) |
| UC-SA-13 | System Admin: `/settings` Tham số hệ thống<br>API `production.getSystemParameter` (GET /system-parameters/{key})<br>API `production.getSystemParameters` (GET /system-parameters)<br>API `production.updateSystemParameter` (PUT /system-parameters/{key}) |
| UC-SA-14 | System Admin: `/catalog/blanks` Phôi và bảng quy đổi<br>API `catalog.getBlankImport` (GET /catalog/blank-imports/{id}) |
| UC-SA-15 | Trưởng Lab: `/production/configuration` Công đoạn và tuyến<br>System Admin: `/production/configuration` Công đoạn và tuyến<br>API `production.getStages` (GET /catalog/production-stages)<br>API `production.addStep` (POST /production-stages/{stageId}/steps)<br>API `production.updateStep` (PUT /production-steps/{id})<br>API `production.setStepActive` (POST /production-steps/{id}/{activate|deactivate}) |
| UC-SA-16 | Trưởng Lab: `/quality/defect-codes` Danh mục lỗi<br>System Admin: `/quality/defect-codes` Danh mục lỗi<br>API `quality.getDefectCodes` (GET /catalog/defect-codes)<br>API `quality.renameDefectGroup` (PUT /catalog/defect-groups/{id})<br>API `quality.createDefectCode` (POST /catalog/defect-codes)<br>API `quality.setDefectCodeActive` (POST /catalog/defect-codes/{id}/{activate|deactivate}) |
| UC-SL-01 | Sales: `/dealers` Đại lý<br>Kế toán: `/dealers` Đại lý<br>API `dealer.getDealers` (GET /dealers) |
| UC-SL-02 | API `dealer.getDealer` (GET /dealers/{id})<br>API `dealer.getBranches` (GET /branches)<br>API `finance.getCreditRequests` (GET /credit-requests) |
| UC-SL-03 | API `dealer.getCreationDefaults` (GET /dealers/creation-defaults)<br>API `dealer.createDealer` (POST /dealers)<br>API `dealer.issueDealerTemporaryPassword` (POST /dealers/{id}/temporary-password) |
| UC-SL-04 | API `dealer.createBranch` (POST /branches)<br>API `dealer.issueBranchTemporaryPassword` (POST /branches/{id}/temporary-password) |
| UC-SL-05 | Sales: `/finance/debts` Công nợ đại lý<br>API `dealer.getDealers` (GET /dealers) |
| UC-SL-07 | API `finance.createRequest` (POST /payment-requests) |
| UC-SL-08 | Sales: `/finance/payments` Yêu cầu thanh toán<br>API `finance.getRequests` (GET /payment-requests) |
| UC-SL-09 | API `finance.getRequest` (GET /payment-requests/{id}) |
| UC-SL-10 | API `finance.submitEvidence` (POST /payment-requests/{id}/evidence) |
| UC-SL-11 | CS / Lab: `/warranties/requests` Yêu cầu bảo hành<br>API `warranty.createRequest` (POST /warranty-requests) |
| UC-SL-12 | API `dealer.getCreationDefaults` (GET /dealers/creation-defaults)<br>API `finance.createCreditLimitRequest` (POST /credit-requests) |
| UC-SL-13 | API `finance.getCreditRequest` (GET /credit-requests/{id}) |
| UC-SL-14 | API `finance.createDiscountRequest` (POST /approval-requests) |
| UC-SL-16 | API `warranty.cancelRequest` (POST /warranty-requests/{requestId}/cancel) |
| UC-SL-17 | API `finance.cancelRequest` (POST /payment-requests/{id}/cancel) |
| UC-WK-01 | Công nhân (trạm): `/station/production` JOB và công đoạn |
| UC-WK-02 | API `production.getJobs` (GET /jobs)<br>API `production.start` (POST /jobs/{jobId}/start)<br>API `production.complete` (POST /jobs/{jobId}/complete) |
| UC-WK-03 | API `account.lookupEmployees` (GET /employees/lookup)<br>API `quality.reportDefect` (POST /jobs/{jobId}/defect-reports) |
| UC-WK-05 | Công nhân (trạm): `/production/packing` Đóng gói / Sẵn sàng giao<br>API `production.getPackingOrders` (GET /packing-orders)<br>API `production.markReadyToDelivery` (POST /rx-orders/{orderId}/ready-to-delivery) |
