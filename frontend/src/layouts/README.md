# Điều hướng và layout dùng chung

Đọc `frontend/README.md` trước khi chỉnh giao diện. Nguồn: Report 3, phần I.4.1 Actors, I.4.2 Use Cases,
I.4.4 Permission Matrix và phần II mô tả UC theo role. Sidebar là danh sách màn hình/nhóm nghiệp vụ, không phải mỗi thao tác CRUD một mục.

- `WorkspaceLayout.tsx` dùng chung cho MainLayout, StationLayout và AccountLayout.
- 8 role nội bộ có sidebar; Dealer/Branch (`DEALER`) không có sidebar và không có nút ba gạch.
- Desktop: sidebar chiếm toàn chiều cao từ đỉnh màn hình (`top: 0`, `100svh`), gồm hàng nút ba gạch cao 64px và menu bên dưới.
  Header/logo nằm trong cột nội dung bên phải sidebar; nút ba gạch chuyển 256px ↔ 72px; chế độ gọn chỉ còn icon, có title/aria-label.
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

- Header nền sáng `--surface`, chữ/icon theo màu chủ đạo, logo màu gốc. Sidebar dùng nền chủ đạo đậm `--sidebar`,
  chữ trắng, nhãn phụ `--sidebar-muted`, viền `--sidebar-border` và hover `--sidebar-accent` riêng cho nền tối.
  Mục đang chọn dùng `--sidebar-selected`, chữ sáng, icon và vạch màu `--highlight`; focus có ring màu nhấn.
  Áp dụng đồng bộ cả 7 palette, sidebar thu gọn và drawer mobile; nút đóng drawer có hover/focus trên nền tối.
- Không có nhãn Sản xuất bởi hoặc logo VNOPTICTECH ở đáy sidebar, cả chế độ mở rộng và thu gọn.
- PageHeader dùng đường nhấn ngắn 32 × 2px dưới tiêu đề theo `--highlight`, không thêm thanh dọc hoặc đường ngang dài. Trang khung dùng trạng thái trống không viền,
  không kéo giãn một card lớn chỉ để hiển thị thông báo đang phát triển. Card vẫn dùng khi cần nhóm dữ liệu thật.

- Đáy sidebar thay cụm trạng thái phiên bằng Quản lý tài khoản và Đăng xuất. Mỗi ô cao 44px, cùng trục icon menu;
  thu gọn chỉ hiện icon có title/aria-label, nhãn vẫn fade theo sidebar. Menu nghiệp vụ cuộn riêng, hai mục luôn ở đáy.
- Role nội bộ: header chỉ hiện avatar/tên tĩnh, không có dropdown hoặc chevron. Dealer/Branch giữ dropdown hiện tại.
- `LogoutDialog.tsx` dùng chung cho dropdown Dealer/Branch và sidebar nội bộ. Drawer mobile đóng trước khi mở modal;
  Hủy/Escape giữ phiên, xác nhận đăng xuất xóa phiên và về login. Màu đỏ sáng `--sidebar-danger` bảo đảm dễ đọc trên nền tối.

- Kiểm tra màu cả 7 palette trên sidebar mở/gọn, drawer mobile, heading và CTA; giữ nguyên header sáng và quyền điều hướng.

## Chuyển động thu gọn sidebar

- Giữ nút ba gạch và icon menu cùng tọa độ ngang, không chuyển giữa căn trái/căn giữa.
- Nhãn menu luôn có trong DOM, không xuống dòng; fade-out 100ms khi đóng, fade-in sau 100ms khi mở.
- Giữ chiều cao hàng 44px, nhãn nhóm 16px và footer hai hàng cố định ở cả hai trạng thái để menu không nhảy dọc.
- Chiều rộng chuyển 256 ↔ 72px trong 280ms, easing giảm tốc; nhãn dài bị cắt trong lúc khung đang co.
- `prefers-reduced-motion` tắt animation và delay; title/aria-label của menu gọn vẫn đầy đủ.

- Chế độ gọn: ô menu và nút ba gạch cùng 44 × 44px, lề ngang 14px; tâm icon menu và hai thao tác tài khoản cùng trục x=36px. Giữ nguyên trục khi mở rộng.
