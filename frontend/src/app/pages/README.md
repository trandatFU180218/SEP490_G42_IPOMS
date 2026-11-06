# Trang trạng thái

- `StatusPage.tsx`: trang 403, 404 và lỗi route dùng palette/font/token chung.
- Trang 404 riêng: logo dẫn về home, minh họa 404/thấu kính SVG, nút về home và quay lại.
  Không có card lớn; minh họa xếp trên nội dung ở mobile, hai cột ở desktop.
  Nếu không có lịch sử điều hướng nội bộ, nút Quay lại đưa về home.
- Trang 404 truy cập được khi chưa đăng nhập; home tiếp tục qua guard và HomeRedirect theo role.
  Không hiển thị đường dẫn lỗi hoặc thông tin kỹ thuật nội bộ trong nội dung trang.
