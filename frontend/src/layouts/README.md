# Điều hướng và layout dùng chung

Đọc frontend/README.md trước khi sửa (mục Khung làm việc). Menu theo Report 3, không thêm chức năng hoặc đổi quyền.

## Bố cục

- `AppShell` (`MainLayout`, `AccountLayout`, và `StationLayout` với `station`): **role nội bộ chỉ có sidebar, không thanh trên**; nội dung `app-content` (lề 16/24/32px, tối đa 1440px). Màn con không tự thêm lề trang.
- Sidebar (`components/Sidebar.tsx`): logo + IPOMS dẫn về trang chủ theo role; menu nhóm theo `NAVIGATION_GROUPS`; mục đang mở nền `accent-soft`; khi thu gọn, nhãn nhóm ẩn và một vạch ngắn ngăn các nhóm; icon menu, avatar và Đăng xuất cùng nằm trên một trục dọc; đáy là cụm avatar/tên/vai trò dẫn tới /account và nút Đăng xuất (LogoutDialog xác nhận).
- Góc trên bên phải vùng nội dung (`.app-corner`, đối xứng nút quay lại bên trái), thêm vào chứ không thay đáy sidebar: `UserMenu compact` (avatar; nút chuông thông báo đã bỏ 29/11). Rê chuột vào avatar mở menu, chuyển chuột sang dropdown vẫn giữ mở; rời cả hai vùng thì đóng sau 120ms để đi qua khoảng cách không nhấp nháy. Dropdown mở bằng scale + fade 200ms và thu về phía avatar, mờ dần trong 180ms trước khi gỡ khỏi DOM; tắt hiệu ứng khi bật giảm chuyển động. Dùng chung cho Dealer/Branch và avatar nội bộ; cảm ứng vẫn chạm để mở, bàn phím vẫn dùng Enter/ArrowDown và Escape. Menu có tên + vai trò, "Cài đặt" (icon bánh răng, /account), "Đăng xuất" (icon, chữ đỏ, LogoutDialog xác nhận). Điện thoại: cố định góc phải, đối diện nút mở menu.
- Tự ẩn: desktop luôn giữ chỗ rail 72px (chỉ icon, nhãn còn trong aria-label/title); rê chuột hoặc focus bàn phím vào thì panel mở 248px đè lên nội dung (250ms), không đẩy layout; Rê chuột ổn định 140ms mới mở; chỉ thu sau 180ms khi cả chuột lẫn focus bàn phím đã ra ngoài, hoặc thu ngay khi chọn màn. Khi rời tab/cửa sổ thì xóa trạng thái mở tạm; quay lại không mở do khôi phục focus hay con trỏ đang nằm sẵn trên rail, cần rời rail rồi rê vào lại (bàn phím Tab/Arrow vẫn mở được). Đổi qua breakpoint desktop/mobile đặt lại trạng thái mở tạm và đóng drawer cũ. Thiết bị cảm ứng (`hover: none`): luôn mở 248px. **Nút ghim** bên phải chữ IPOMS (chỉ desktop, không cảm ứng): ghim thì sidebar luôn mở 248px và nội dung co lại nằm cạnh (không bị đè), bỏ ghim thì về tự ẩn; lựa chọn lưu theo máy ở localStorage `ipoms.sidebarPinned`. Dưới 1024px: nút menu nổi (`.sidebar-trigger`, góc trái trên) mở sidebar dạng Drawer (HeroUI: focus trap, Escape, bấm ngoài), chọn menu tự đóng.
- Không breadcrumb; màn chi tiết dùng nút quay lại tròn ở góc trên bên trái (`PageHeader` `back`). Ngôn ngữ của nhân viên đổi ở /account.
- Dealer/Branch: không sidebar; header một hàng: logo trái, `DealerNavigation` ở giữa, tài khoản bên phải. Tạo đơn RX có cùng kiểu với các mục khác (chỉ gạch chân khi đang mở), không nền xanh cố định. Dưới 1440px, menu thu vào nút ba gạch để không cắt nhãn. Không đặt chọn ngôn ngữ trên header; đổi trong /account. Màn /orders/new độc lập, không có nút quay lại.
- Màn trạm (`layout: 'station'`): cùng sidebar; `.station-content` tăng kích thước control; `AppShell` render `StationIdleGuard` một lần cho mọi màn trạm, màn cần dọn dữ liệu khi hết giờ gọi `useStationTimeout(callback)`. CSS riêng của màn ở `styles/station.css`.
- Trang lỗi 403/404 dùng `app-shell` (nền đặc), không có khung điều hướng.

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

- Giao diện theo HeroUI mặc định, nền đặc; không gradient, không kính mờ.
- Sidebar thu/mở 250ms, nhãn mờ dần 120ms; hover menu chỉ đổi nền 150ms. Tôn trọng reduced-motion.
- `hooks/useAuthBackground.ts` quản lý ảnh nền của AuthLayout.


### Header theo hướng cuộn (Dealer/Branch)

`components/DealerHeader.tsx`: cuộn xuống quá 80px thì header trượt lên; đảo hướng lên 8px thì hiện lại, về đầu trang luôn hiện. Có ngưỡng để tránh rung khi cuộn nhẹ. Giữ header khi người dùng đang focus điều hướng / mở menu hoặc dialog. Đổi route khởi tạo header hiện; hỗ trợ bàn phím và reduced-motion.
CSS `--dealer-header-offset` đồng bộ thanh điều hướng phần của form RX khi header ẩn/hiện (220ms), không để trống khoảng phía trên. Scroll listener passive + requestAnimationFrame; chỉ cập nhật state khi hướng dẫn tới thay đổi trạng thái, không animate bảng/dòng dữ liệu.
