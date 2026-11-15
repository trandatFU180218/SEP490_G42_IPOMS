# Trang trạng thái

- `StatusPage.tsx`: trang 403, 404 và lỗi route dùng palette/font/token chung.
- Trang 404 riêng: logo dẫn về home, minh họa 404/thấu kính SVG, nút về home và quay lại.
  Không có card lớn; minh họa xếp trên nội dung ở mobile, hai cột ở desktop.
  Nếu không có lịch sử điều hướng nội bộ, nút Quay lại đưa về home.
- Trang 404 truy cập được khi chưa đăng nhập; home tiếp tục qua guard và HomeRedirect theo role.
  Không hiển thị đường dẫn lỗi hoặc thông tin kỹ thuật nội bộ trong nội dung trang.

- Trang lỗi route/403 dùng nền xanh–tím chung (`workspace-shell`), minh họa SVG thấu kính mặt buồn và các nét quang học nhẹ; không tải ảnh ngoài hoặc chạy animation. Nút về home và nội dung i18n giữ nguyên. Trang 404 cũng dùng nền chung này.

- Trang 404 bỏ nhãn phụ “404 · Lạc khỏi lộ trình”, câu gợi ý dưới nút, footer IPOMS · 404 và liên kết home ở góc trên; giữ logo, nội dung chính và hai nút điều hướng.
