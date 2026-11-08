# Điều hướng và layout dùng chung

Đọc frontend/README.md trước khi sửa. WorkspaceLayout dùng chung MainLayout, StationLayout và AccountLayout; menu theo Report 3, không thêm chức năng hoặc đổi quyền.

## Bố cục

- Lề nội dung do class workspace-content quản lý thống nhất Main/Station/Account: mobile 16px ngang/24px dọc, tablet 24px ngang, desktop 32px. Màn con không tự thêm container/lề trang lần nữa.

- Role nội bộ không có header; nút ba gạch nằm bên phải cụm logo trong sidebar desktop. Sidebar kính cao toàn viewport, logo biểu tượng + chữ ZEN OPTIC, chỉ bỏ slogan nhỏ ở đầu dẫn về home theo role.
- Desktop chưa ghim dành rail 72px; hover mở 256px overlay. Bấm nút ba gạch để ghim mở: dành 256px và nội dung thu lại tương ứng, chuyển 250ms; bỏ ghim trở về rail 72px. Logo giữ trục x=36px.
- Hover bất kỳ vùng rail khi gọn mở tạm; rời chuột thu lại. Nút ba gạch ghim/bỏ ghim; không toggle khi click khoảng trống. Lưu trạng thái ghim trong sessionStorage riêng theo tài khoản và chế độ API/mock để giữ khi chuyển layout trong cùng tab. Khi đã ghim, chọn menu, bấm ngoài hoặc Escape không bỏ ghim; chỉ đóng trạng thái hover/drawer.
- Rail nhận focus bàn phím; Enter/Space ghim/bỏ ghim khi focus chính rail. Giữ nhãn aria cho icon thu gọn.
- Mobile nội bộ: logo nhỏ phía trên mở drawer HeroUI, có X/Escape/bấm ngoài và focus trap; chọn menu tự đóng. Không có header kéo dài ngang trang.
- Dealer/Branch không có sidebar: giữ nguyên AppHeader, logo về home và dropdown tài khoản/đăng xuất.
- Đáy sidebar: cụm avatar/tên/vai trò thay mục Quản lý tài khoản. Cả cụm dẫn đến /account; trạng thái active xanh nhạt/chữ và icon primary blue, tên chỉ đậm khi chọn. Avatar là UserAvatar mặc định không có khung; tên cập nhật theo phiên sau khi lưu hồ sơ.
- Đăng xuất vẫn là nút riêng màu đỏ bên dưới, dùng LogoutDialog xác nhận. Divider tách tài khoản với menu nghiệp vụ.

## Ánh xạ menu – Report 3

Menu **không khai báo ở đây**: `navigation.ts` sinh `NAV_ITEMS` từ các màn hình có `nav` trong `src/roles/<role>/routes.ts`
(cùng path ở nhiều role được gộp, thứ tự theo `routes.ts` của từng role). Muốn thêm/sửa/bỏ menu thì sửa `routes.ts` của role đó.
Bảng dưới là ảnh chụp để tra cứu; bảng đầy đủ theo role ở [roles/README.md](../roles/README.md).

| Menu key | Đường dẫn | Role | UC / Phạm vi |
| --- | --- | --- | --- |
| users | /users | ADMIN | UC-SA-02…05 |
| roleManagement | /roles | ADMIN | UC-SA-01 |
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
| labReview | /production | LAB_LEAD | UC-LL-01 |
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

## Giao diện và chuyển động

- Sidebar kính trắng 68%, blur 20px, viền sáng; header Dealer/Branch giữ nguyên. Nền xanh–tím tĩnh chung; form/bảng/modal nền đặc bo 4px.
- Menu giữ hàng 44px, trục icon x=36px; nhãn nhóm giữ chiều cao cả khi gọn để không nhảy dọc. Cụm nhân viên cao 64px trong cả hai trạng thái.
- Chiều rộng 72↔256px chuyển 250ms; nhãn fade 100ms, không xuống dòng; tôn trọng reduced-motion.
- Chỉ mục được chọn Inter 600; mục thường và Đăng xuất Inter 350. Hover không tăng độ đậm.
- Link menu và cụm tài khoản dùng sidebar-hover: chỉ chuyển nền nhẹ 150ms khi hover, không nâng, scale hoặc đổ bóng. Giữ nguyên vị trí và độ đậm; chỉ mục được chọn mới đậm chữ và giữ nền active. Reduced-motion tắt transition.
- Menu dài cuộn riêng; tài khoản/đăng xuất cố định ở đáy. Không lặp nhãn nhà sản xuất, không thêm KPI hoặc dữ liệu giả.




- Mục đang chọn dùng nền xanh nhạt, chữ/icon primary blue và tên đậm; không có vạch dọc bên trái, gồm cả cụm tài khoản.

- Nhãn menu đặt weight trực tiếp: Inter 350 mặc định, Inter 600 chỉ cho link aria-current=page. Hover giữ nguyên weight; tiêu đề nhóm Inter 400. Tên nhân viên thường 350, khi ở /account là 600; vai trò vẫn 350.

- `hooks/useAuthBackground.ts` quản lý ảnh nền của AuthLayout (chỉ giao diện, không thuộc nghiệp vụ auth). Giữ nguyên ảnh khi chuyển login/forgot/reset và đổi ảnh khi mount lại khu vực auth.

- Menu Lab Lead theo màn hiện có: Đơn hàng và Duyệt kỹ thuật Lab. Các dòng ánh xạ dự kiến khác của Lab không hiện trên sidebar cho tới khi triển khai; quyền URL hiện tại giữ nguyên. Chi tiết luồng: roles/lab-lead/README.md.

- Sidebar sáng áp dụng thống nhất mọi role nội bộ và drawer mobile; không vạch dọc active. Logo không bọc ô nền riêng, avatar icon mặc định không khung. Font menu thường 350, chỉ mục chọn 600.
- Mặc định gọn khi chưa có lựa chọn ghim trong tab; không đọc preference localStorage cũ. Hover mở/rời chuột thu khi chưa ghim; nút ba gạch hoặc Enter/Space trên rail ghim/bỏ ghim. Chọn trang, bấm ngoài, Escape hoặc resize chỉ đóng phần mở tạm; trạng thái ghim giữ trong cùng tab theo tài khoản. Hover overlay không đổi nội dung; ghim mở sẽ chia lại bố cục.
