---
name: ipoms-design-taste
description: Rà soát và tinh chỉnh thiết kế UI của IPOMS, ưu tiên bố cục, phân cấp thông tin và thao tác trên màn nghiệp vụ. Dùng khi thiết kế hoặc review giao diện frontend IPOMS.
---

# IPOMS Design Taste

## Hồ sơ thiết kế mặc định

Các mức 1–10 hướng dẫn AI khi thiết kế hoặc rà UI. Áp dụng cùng quy chuẩn repo và yêu cầu của từng màn.

| Thông số | Mức | Cách áp dụng tại IPOMS |
| --- | --- | --- |
| `DESIGN_VARIANCE` | 5/10 | Bố cục có nhịp, không đơn điệu: tiêu đề → dải tóm tắt số liệu thật (nếu có) → bộ lọc → dữ liệu. Được dùng 2 cột, panel chi tiết bên phải (`DetailPanel`), thanh thao tác dính đáy, `Section` có tiêu đề để chia nhóm khi luồng công việc cần. Nhấn mạnh mã chính và trạng thái bằng cỡ chữ/độ đậm, không bằng màu trang trí. Màn trạm dùng layout riêng với vùng quét lớn. Không hero, ảnh lớn, hình minh hoạ hay KPI giả. |
| `MOTION_INTENSITY` | 5/10 chuyển cảnh · 3/10 thao tác lặp | Dùng fade hoặc trượt nhẹ 180–300ms cho modal, panel chi tiết, nội dung tab và chuyển màn. Quét JOB, lọc bảng và cập nhật trạng thái phản hồi ngay, với điểm nhấn ngắn khi cần. Hover sidebar chỉ đổi nền. Giữ blur cố định và tôn trọng `prefers-reduced-motion`. |
| `VISUAL_DENSITY` | 6/10 | Ưu tiên bảng đủ thông tin để so sánh và thao tác, với mã chính dễ thấy và thông tin phụ rõ. Chừa thêm chỗ cho form và màn trạm cảm ứng. Dùng cuộn ngang cho bảng rộng trên màn nhỏ. |

Đọc `frontend/README.md` và README của role hoặc component liên quan. Dùng quy chuẩn IPOMS làm nguồn chính cho layout, bộ màu, typography, HeroUI và chuyển động. Phạm vi thay đổi do yêu cầu hiện tại quyết định.

1. Khi có thể, mở màn hiện tại với đúng role và dữ liệu mẫu. Xác định thao tác chính và dữ liệu người dùng cần nhìn ngay. Kiểm tra phân cấp, căn lề, độ tương phản và khoảng cách trước khi sửa.
2. Dựng màn từ component chung: `PageHeader`, `StatStrip`, `FilterBar`, `Section`, `DescriptionList`, `DataTable`, `DetailPanel`, `StatusBadge`, `AppModal`. Chia nhóm bằng `Section` có tiêu đề hoặc khoảng cách; không lồng card trong card. Giữ nền đặc cho bảng, form và dữ liệu nghiệp vụ. Đặt thao tác hàng sát phải và giữ thông tin quan trọng khi bảng cuộn ngang.
3. Giữ hai phong cách IPOMS: **Enterprise** (dữ liệu nền đặc, dễ đọc, bo 8px panel / 6px control) và **Soft Glassmorphism** (kính mờ chỉ cho sidebar, topbar, thanh trạm; nền xanh–tím nhạt). Ưu tiên đọc nhanh và thao tác nhanh. Chỉ thêm yếu tố trang trí khi người dùng yêu cầu cho màn phù hợp.
4. Sau khi sửa UI, kiểm tra màn ở desktop và ít nhất một kích thước nhỏ phù hợp. So sánh trước và sau về bố cục và thao tác chính. Kiểm tra focus, tràn nội dung, nhãn Việt/Anh và các trạng thái liên quan nếu thay đổi chạm tới chúng. Báo rõ nếu chỉ kiểm tra được mã nguồn.

Tham khảo [Taste Skill của Leonxlnx](https://github.com/Leonxlnx/taste-skill) cho cách rà thiết kế trên trình duyệt và giữ một hệ thống thiết kế nhất quán.
