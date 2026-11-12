# Hướng dẫn làm việc với frontend IPOMS

Áp dụng cho mọi nhiệm vụ thiết kế, tạo, sửa hoặc review màn hình và component frontend, kể cả màn chưa triển khai. Thực hiện các bước sau trước khi đề xuất thiết kế hoặc sửa code, ngay cả khi prompt không gọi tên skill.

1. Đọc [README frontend](frontend/README.md) để nắm kiến trúc, quy ước UI và các thành phần dùng chung.
2. Áp dụng **thiết kế hiện hành** cho mọi màn, kể cả màn làm sau: giao diện tham chiếu "IPOMS Control Center" trong [reference.css](frontend/src/styles/reference.css) và mục "Quy chuẩn giao diện chung" của README frontend (Manrope, khối trắng viền xám bo 9px, nút chính navy `#0b3a75`, xanh `#0369a1` cho link / mục chọn, bảng tiêu đề in hoa, thanh lọc gộp với bảng, form RX 4 bước, chữ đạt tương phản 4.5:1, không gạch dài, chuyển động animate-ui). Dùng component chung (`PageHeader`, `Section`, `StatStrip`, `FilterBar`, `FilterSelect`, `DataTable`, `Pagination`, `DateInput`); không tự tô màu hay cỡ chữ trong màn. Header Dealer và sidebar giữ kiểu của IPOMS. Kiểm tra màn thật bằng mock (`npm run dev:mock`).
3. Đọc README của role hoặc domain liên quan và kiểm tra màn hình, layout hoặc component hiện có trước khi triển khai.
