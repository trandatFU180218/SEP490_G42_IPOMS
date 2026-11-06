# Điều hướng và layout dùng chung

Đọc `frontend/README.md` trước khi chỉnh giao diện. Nguồn: Report 3, phần I.4.1 Actors, I.4.2 Use Cases,
I.4.4 Permission Matrix và phần II mô tả UC theo role. Sidebar là danh sách màn hình/nhóm nghiệp vụ, không phải mỗi thao tác CRUD một mục.

- `WorkspaceLayout.tsx` dùng chung cho MainLayout, StationLayout và AccountLayout.
- 8 role nội bộ có sidebar; Dealer/Branch (`DEALER`) không có sidebar và không có nút ba gạch.
- Desktop: chỉ dành cố định 72px cho rail. Nút ba gạch chiếm ô 72 × 64px; menu bên dưới dùng absolute, rộng 72/256px và mở đè lên nội dung từ dưới header.
  Logo nằm trên header bên phải sidebar, thay breadcrumb/context; không lặp logo trong sidebar; nút ba gạch chuyển 256px ↔ 72px; chế độ gọn chỉ còn icon, có title/aria-label.
  Lựa chọn được nhớ riêng theo tài khoản và chế độ mock/thật. Chuyển trang/đến tài khoản vẫn giữ lựa chọn.
- Mobile: nút mở drawer HeroUI có focus trap, đóng bằng nút X, Escape hoặc bấm ra ngoài; chọn menu tự đóng.
  Hiệu ứng chiều rộng tôn trọng reduced-motion. Menu dài có vùng cuộn riêng.
- `navigation.ts`: role nhiều quyền nhận hợp các mục, không lặp đường dẫn; Admin chỉ có quản trị/danh mục,
  Worker/QC không có thương mại/công nợ. Hai mục Quản lý tài khoản / Đăng xuất nằm cố định dưới sidebar, ngăn bằng đường viền với menu nghiệp vụ; ngôn ngữ nằm trong Tùy chọn tài khoản.
- Không đưa backlog KPI chấm điểm, Audit Log Viewer hoặc quản lý kho ngoài hệ thống vào menu v1.
- Các đường dẫn mới hiện mở trang thông báo đang phát triển, chưa triển khai API/nghiệp vụ.
  Đây là khung điều hướng, không có dữ liệu mẫu mới hay lời gọi endpoint mới. Không thay đổi backend.
- Guard role của route mới và việc ẩn menu chỉ bảo vệ UI; backend vẫn phải xác thực quyền/data scope.

## Ánh xạ menu – Report 3

| Menu key | Đường dẫn | Role | UC / Phạm vi |
| --- | --- | --- | --- |
| users | /users | ADMIN | UC-SA-02…05 |
| roles | /roles | ADMIN | UC-SA-01 |
| employees | /employees | ADMIN | UC-SA-06 |
| products | /catalog/products | ADMIN | UC-SA-11…12 |
| blanks | /catalog/blanks | ADMIN | System Admin actor / Master Data |
| conversions | /catalog/conversions | ADMIN | System Admin actor / Master Data |
| prices | /pricing | ADMIN | UC-SA-07…08 |
| limits | /catalog/technical-limits | ADMIN | UC-SA-09 |
| services | /catalog/additional-services | ADMIN | UC-SA-10 |
| stages | /production/configuration | ADMIN | System Admin actor / Master Data |
| defectCodes | /quality/defect-codes | ADMIN | System Admin actor / Master Data |
| settings | /settings | ADMIN | System Admin actor / Master Data |
| dealers | /dealers | SALES, ACCOUNTANT, DIRECTOR | UC-SL-01…04; UC-AC-01…04 |
| createOrder | /orders/new | SALES | UC-DE-01 |
| orders | /orders | SALES, CS, LAB_LEAD | UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10 |
| recalls | /orders/recall-requests | CS | UC-CS-02 |
| shipping | /shipping | CS, SALES | UC-CS-03/08; Sales actor |
| production | /production | LAB_LEAD | UC-LL-07/10 |
| workerStation | /station/production | WORKER | UC-WK-01…04 |
| packing | /production/packing | WORKER | UC-WK-05 |
| qcStation | /station/qc | QC | UC-QC-01…02 |
| orderItems | /production/items | LAB_LEAD, QC | UC-LL-07; UC-QC-03 |
| qc | /qc | QC | UC-QC-04 |
| defects | /quality/disposition | LAB_LEAD | UC-LL-08 |
| remakes | /quality/remakes | LAB_LEAD | UC-LL-04…05 |
| rework | /quality/rework | LAB_LEAD | UC-LL-06 |
| warrantyRequests | /warranties/requests | SALES, CS | UC-SL-11/16; UC-CS-11 |
| warrantyTickets | /warranties | CS, LAB_LEAD | UC-CS-04…07; UC-LL-12 |
| warrantyVerification | /warranties/verification | QC | UC-QC-05 |
| verifyDealer | /dealers/verification | ACCOUNTANT | UC-AC-16 |
| debts | /finance/debts | SALES, ACCOUNTANT | UC-SL-05…07; UC-AC-02/05 |
| debtImport | /finance/debt-import | ACCOUNTANT | UC-AC-05 |
| payments | /finance/payments | SALES, ACCOUNTANT | UC-SL-08…10; UC-AC-09…12 |
| creditRequests | /finance/credit-requests | SALES, ACCOUNTANT, DIRECTOR | UC-SL-12…13; UC-AC-06…08 |
| discountRequests | /finance/discount-requests | SALES | UC-SL-14…15 |
| approvals | /finance/approvals | DIRECTOR | UC-DR-06…08 |
| overview | /reports/overview | DIRECTOR | UC-DR-01/05 |
| productAnalytics | /reports/products | DIRECTOR | UC-DR-02 |
| blankAnalytics | /reports/blanks | DIRECTOR, LAB_LEAD | UC-DR-03 |
| technicalAnalytics | /reports/rx-technical | DIRECTOR, LAB_LEAD | UC-DR-04 |
| productionStatistics | /reports/production | ACCOUNTANT, DIRECTOR, LAB_LEAD | UC-AC-13…14; UC-LL-11 |
| lookup | /catalog/lookup | DIRECTOR, ACCOUNTANT, CS, LAB_LEAD | UC-DR-09 |

## Bề mặt giao diện

- Enterprise: sidebar/header sáng với glass 68% + blur 20px, viền mảnh, bóng nhẹ. Sidebar cao hết viewport;
  logo gốc luôn nằm trên header và bấm để về home theo role. Không còn breadcrumb; tài khoản trên header giữ nguyên.
- Không thêm notification hoặc navigation khi chưa có chức năng. Dealer/Branch không sidebar, giữ logo trên header và dropdown.
- Active dùng nền Soft Blue trong 50%, hover trong 44%, vạch/icon Primary Blue; chữ slate/navy. Màu đỏ đăng xuất đủ tương phản trên nền sáng.
- PageHeader 24–28px Inter, mô tả rõ và đường nhấn ngắn. Giữ bố cục thoáng; trang khung vẫn báo trạng thái chưa triển khai.
- Đáy sidebar giữ riêng hai mục Quản lý tài khoản / Đăng xuất; header nội bộ có avatar, tên, role tĩnh.
  Không lặp nhãn nhà sản xuất ở sidebar. `LogoutDialog` dùng chung, xác nhận/hủy/escape giữ hành vi trước.
- StationLayout dùng cùng glass cho header/sidebar, vùng dữ liệu trạm vẫn đặc; nội dung trạm chưa triển khai vẫn giữ nguyên khung, không dựng luồng quét mới.
- Không thay đổi quyền route, thứ tự menu, nguồn dữ liệu hoặc luồng sản xuất. Các role chưa có dashboard thật không thêm KPI giả.

## Chuyển động thu gọn sidebar

- Giữ nút ba gạch và icon menu cùng tọa độ ngang, không chuyển giữa căn trái/căn giữa.
- Nhãn menu luôn có trong DOM, không xuống dòng; fade-out 100ms khi đóng, fade-in sau 100ms khi mở.
- Giữ chiều cao hàng 44px, nhãn nhóm 16px và footer hai hàng cố định ở cả hai trạng thái để menu không nhảy dọc.
- Chiều rộng chuyển 256 ↔ 72px trong 250ms, easing giảm tốc; nhãn dài bị cắt trong lúc khung đang co.
- `prefers-reduced-motion` tắt animation và delay; title/aria-label của menu gọn vẫn đầy đủ.

- Chế độ gọn: ô menu và nút ba gạch cùng 44 × 44px, lề ngang 14px; tâm icon menu và hai thao tác tài khoản cùng trục x=36px. Giữ nguyên trục khi mở rộng.

- `.workspace-shell::before` tạo nền xanh lam–tím nhạt tĩnh dùng chung mọi role, không bắt pointer hoặc tham gia layout. Station giữ nền xanh–tím và glass của khung điều hướng; form/bảng/modal vẫn đặc.

- Khung ngoài `[data-sidebar-shell]` luôn rộng 72px; chỉ menu `.workspace-rail` và Sidebar đổi rộng 72/256px. Header/logo và main giữ nguyên tọa độ/kích thước trong toàn bộ animation.

- Sidebar: mục thường và Đăng xuất dùng Inter 400; chỉ NavLink đang chọn dùng Inter 600, kèm nền/vạch/icon active. Hover không tăng độ đậm.

- Viền kính trắng 92%, phản chiếu mép nhẹ; drawer mobile dùng cùng glass. Form, bảng và modal xác nhận vẫn nền đặc, bo 4px.

## Bấm khoảng trống và hover sidebar

- Desktop: bấm khoảng trống của rail để đổi trạng thái cố định, tương tự nút ba gạch; lưu theo tài khoản như trước.
- Khi đang gọn, rê chuột vào bất kỳ vùng nào của sidebar (kể cả khoảng trống) sẽ mở tạm; rời rail sẽ thu lại.
- Hover không ghi localStorage. Nếu đã mở cố định thì rời chuột không thu; click vẫn theo trạng thái đang nhìn thấy.
- Click link/nút/input/label không kích hoạt toggle khoảng trống; chọn chữ cũng không gây toggle.
- Hover chỉ cho con trỏ mouse. Touch/mobile vẫn dùng drawer và nút mở/đóng; nút ba gạch giữ cách thao tác bằng bàn phím.

- Sidebar desktop overlay không có backdrop chặn toàn trang; khi hover tạm, rời vùng menu sẽ thu lại. Click khoảng trống/nút ba gạch đổi trạng thái ghim đã lưu, độc lập với hover. Mobile giữ drawer modal như trước.
