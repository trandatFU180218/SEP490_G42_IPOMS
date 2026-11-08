# Orders

Đọc [README frontend](../../../README.md) trước khi sửa.

Hiện có trang danh sách đơn (`pages/OrderListPage.tsx`, nạp qua `screens.ts` → `loadOrderListPage`), hook truy vấn và hai hàm API đọc danh sách/chi tiết.
Trang này dùng chung: SALES, CS, LAB_LEAD (có menu), DEALER (trang chủ), ADMIN, DIRECTOR (không có menu) – xem `roles/*/routes.ts`.
Khi một role cần giao diện khác, tạo page riêng trong `roles/<role>/pages/` và khai báo cùng path; phần API/hook/badge vẫn ở domain này.
Theo API Catalog, các endpoint này hiện là FE only; chưa có handler đơn hàng trong mock và `orders` vẫn rỗng.

Giao diện Enterprise dùng HeroUI: toolbar/bảng nền trắng đặc, header nhạt, divider mảnh, skeleton khi tải và cuộn ngang an toàn.
Các trạng thái dùng chữ + icon và semantic chung (processing xanh, pending hổ phách, delivered xanh lá, cancelled đỏ, draft xám).
Số tiền căn phải, số liệu tabular; giữ nguyên cột, tìm kiếm, phân trang, query và schema. Không thêm sort hay trạng thái mới.
