# Auth

Đọc [README frontend](../../../README.md) trước khi sửa. Tài liệu này chỉ mô tả feature xác thực.

## Phạm vi và vị trí code

- `pages/`: đăng nhập đại lý, quên mật khẩu, đặt lại mật khẩu và các trang xác thực liên quan.
- `components/`: form đăng nhập, modal nhân viên và các thành phần hỗ trợ.
- `hooks/`: xử lý form và các luồng xác thực; `api/`: hàm API của feature.
- Layout dùng chung cho các trang xác thực: `src/layouts/AuthLayout.tsx`.
- Nhận diện và minh họa: `src/components/common/BrandLogo.tsx`, `AuthBrand.tsx`, `OpticalVisual.tsx`.
- Nội dung Việt/Anh: `src/locales/{vi,en}/auth.json`; dữ liệu mẫu qua `src/services/mock/`.

## Thiết kế màn hình đăng nhập

Login chia hai cột phủ màn hình (desktop: trái 50%, phải 50%), không có header; form bên phải giới hạn 440px, không khung/bóng đổ. Dropdown ngôn ngữ đứng riêng ở góc trên phải. Cột trái không giới hạn bằng container: ô thương hiệu nhỏ 84 × 64px, nền trong suốt hòa cùng nền Deep Ocean Navy `#0A2540` (Zenoptic ở trên, “Sản xuất bởi VNOPTICTECH” ở dưới) đặt cạnh tên IPOMS, slogan hai dòng cùng mô tả ở giữa; minh họa thấu kính SVG có tâm và tia sáng cyan `#00D2FF` trên nền trong nhẹ liên kết ba chức năng Đơn hàng / Sản xuất / Chất lượng. Dùng đường phân cách mảnh, không thêm số liệu hoặc chứng nhận chưa được xác nhận. Mobile đưa logo vào phía trên form. Nhân viên vẫn đăng nhập bằng modal.

Control đăng nhập cao 48px. Cột trái dùng nền Deep Ocean Navy `#0A2540`, heading trắng sáng, mô tả sáng dịu; cyan `#00D2FF` tập trung ở nhãn giới thiệu, icon, tâm và tia sáng thấu kính; nhãn chức năng dùng chữ sáng trung tính; nút CTA dùng nền Deep Ocean Navy, chữ trắng. Cụm logo giữ tỉ lệ PNG gốc, dùng `onDark` để chuyển sang đơn sắc sáng khi hiển thị; không thêm nền trắng bao quanh.
Slogan hiển thị hai dòng: “See the world” và “better than now”. Tuân theo palette, font và token chung của frontend.

## API và dữ liệu mẫu


API thật: `/auth/login` nhận `{ login, password }`; `/auth/pin-login` nhận `{ employeeCode, pin }`.
Nhân viên đăng nhập bằng modal, PIN 4–6 chữ số. Axios gửi Bearer token; phiên hết hạn/401 thì đăng xuất.
Backend chưa có `/auth/me`, forgot/reset password hoặc thu hồi JWT. Màn quên mật khẩu đã có form email và form đặt mật khẩu mới;
chế độ API thật báo chưa hỗ trợ khi gửi, không gọi endpoint chưa tồn tại.

Chế độ `dev:mock` đọc `src/data/mock-data.json` qua `services/mock/mockAdapter.ts`:

| Cách đăng nhập | Tài khoản / mã nhân viên | Mật khẩu / PIN |
| --- | --- | --- |
| Modal nhân viên | `admin`, `director`, `accountant`, `sales`, `cs`, `lablead`, `qc`, `worker` | PIN `1234` |
| Form đại lý | `dealer` (Head Office), `branch` (chi nhánh) | Mật khẩu `Test1234` |

JSON chỉ có `accounts` (10 tài khoản theo 10 nhóm actor ở Report 3) và `orders: []`.
Mỗi nhân viên có một tài khoản. Head Office và Branch dùng role `DEALER`, phân biệt bằng `branchId`;
cùng `dealerId=1`, Head Office có `branchId=null`, Branch có `branchId=1`.
Tất cả tài khoản mẫu cũng có mật khẩu `Test1234` để test API login bằng username/email.
CS dùng mã role frontend `CS`; chưa triển khai đầy đủ permission matrix hoặc phạm vi dữ liệu trong SRS.
Đây chỉ là fixture đăng nhập, không phải bản sao schema MySQL. Chưa có schema hay mock API đơn hàng.
Thao tác chưa hỗ trợ trả `MOCK_NOT_IMPLEMENTED`, không gọi backend thật. Sửa JSON rồi reload để cập nhật mẫu.
Phiên mock (`ipoms.mock.*`) tách khỏi phiên thật (`ipoms.*`). Không đưa thông tin thật vào JSON mẫu.

### Test khôi phục mật khẩu đại lý

- `dev:mock`: nhập email `dealer@ipoms.test` hoặc `branch@ipoms.test` tại Quên mật khẩu.
  Mở DevTools → Application → Local Storage → `ipoms.mock.mailbox`, lấy `resetUrl` trong thư mẫu.
  Không gửi email thật và không hiển thị link test trên UI.
- Liên kết có hiệu lực 15 phút, chỉ dùng một lần; yêu cầu mới thay liên kết cũ. Chỉ tài khoản Dealer/Branch active được reset.
  Email không tồn tại hoặc email nhân viên vẫn nhận thông báo chung, không tạo thư reset.
- Mật khẩu mới 8–64 ký tự, gồm chữ và số, khác mật khẩu cũ; xác nhận phải khớp.
  Mock lưu ghi đè tại `ipoms.mock.accountPasswords` để đăng nhập được sau reload; không sửa JSON gốc/MySQL.
  Xóa các key `ipoms.mock.accountPasswords`, `ipoms.mock.passwordResets`, `ipoms.mock.mailbox` để trở về mẫu ban đầu.
