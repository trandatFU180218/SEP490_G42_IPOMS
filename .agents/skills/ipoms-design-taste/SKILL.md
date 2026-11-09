---
name: ipoms-design-taste
description: Rà soát và tinh chỉnh thiết kế UI của IPOMS, ưu tiên bố cục, phân cấp thông tin và thao tác trên màn nghiệp vụ. Dùng khi thiết kế hoặc review giao diện frontend IPOMS.
---

# IPOMS Design Taste

## Hồ sơ thiết kế mặc định

Các mức 1–10 hướng dẫn Codex khi thiết kế hoặc rà UI. Áp dụng cùng quy chuẩn repo và yêu cầu của từng màn.

| Thông số | Mức | Cách áp dụng tại IPOMS |
| --- | --- | --- |
| `DESIGN_VARIANCE` | 3/10 | Dùng bố cục quen thuộc và lề thống nhất. Đặt tiêu đề, bộ lọc, bảng và phân trang theo thứ tự dễ đoán. Chỉ đổi bố cục khi luồng công việc cần, như đặt vùng quét JOB ở đầu màn trạm. |
| `MOTION_INTENSITY` | 5/10 chuyển cảnh · 3/10 thao tác lặp | Dùng fade hoặc trượt nhẹ 180–300ms cho chuyển form xác thực, modal và nội dung tab. Hiệu ứng mở rộng thẻ sau đăng nhập giữ 420ms. Quét JOB, lọc bảng và cập nhật trạng thái phản hồi ngay, với điểm nhấn ngắn khi cần. Hover sidebar chỉ đổi nền. Giữ blur cố định và tôn trọng `prefers-reduced-motion`. |
| `VISUAL_DENSITY` | 6/10 | Ưu tiên bảng đủ thông tin để so sánh và thao tác, với mã chính dễ thấy và thông tin phụ rõ. Chừa thêm chỗ cho form và màn trạm cảm ứng. Dùng cuộn ngang cho bảng rộng trên màn nhỏ. |

Đọc `frontend/README.md` và README của role hoặc component liên quan. Dùng quy chuẩn IPOMS làm nguồn chính cho layout, bộ màu, typography, HeroUI và chuyển động. Phạm vi thay đổi do yêu cầu hiện tại quyết định.

1. Khi có thể, mở màn hiện tại với đúng role và dữ liệu mẫu. Xác định thao tác chính và dữ liệu người dùng cần nhìn ngay. Kiểm tra phân cấp, căn lề, độ tương phản và khoảng cách trước khi sửa.
2. Chọn thay đổi nhỏ có tác động trực tiếp. Tái dùng `PageHeader`, `Toolbar`, `DataTable`, `StatusBadge` và `AppModal` khi phù hợp. Với màn nghiệp vụ, dùng tiêu đề, khoảng cách và divider để phân nhóm. Giữ nền đặc cho bảng và form dài. Đặt thao tác hàng sát phải và giữ thông tin quan trọng khi bảng cuộn ngang.
3. Giữ giao diện Enterprise SaaS của IPOMS. Ưu tiên đọc nhanh và thao tác nhanh. Dùng motion nhẹ theo quy chuẩn repo, sidebar đứng yên và chỉ chuyển nền khi hover. Chỉ áp dụng ý tưởng như hero, ảnh lớn hoặc hiệu ứng trang trí khi người dùng yêu cầu chúng cho màn phù hợp.
4. Sau khi sửa UI, kiểm tra màn ở desktop và ít nhất một kích thước nhỏ phù hợp. So sánh trước và sau về bố cục và thao tác chính. Kiểm tra focus, tràn nội dung, nhãn Việt/Anh và các trạng thái liên quan nếu thay đổi chạm tới chúng. Báo rõ nếu chỉ kiểm tra được mã nguồn.

Tham khảo [Taste Skill của Leonxlnx](https://github.com/Leonxlnx/taste-skill) cho cách rà thiết kế trên trình duyệt và giữ một hệ thống thiết kế nhất quán.
