# Orders

Đọc [README frontend](../../../README.md) trước khi sửa.

Hiện có trang danh sách đơn (`pages/OrderListPage.tsx`), hook truy vấn và hai hàm API đọc danh sách/chi tiết.
Theo API Catalog, các endpoint này hiện là FE only; chưa có handler đơn hàng trong mock và `orders` vẫn rỗng.

Giao diện dùng HeroUI và palette chung: khối tìm kiếm nền xanh băng, bảng sáng, nhãn đang xử lý màu cobalt,
nhãn giao thành công màu teal; luôn giữ tên trạng thái đã dịch. Không thay đổi bộ lọc, trạng thái hay dữ liệu nghiệp vụ.
