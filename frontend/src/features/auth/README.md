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

Login chia hai cột phủ màn hình (desktop: trái 50%, phải 50%), không có header; form bên phải giới hạn 440px, không khung/bóng đổ. Dropdown ngôn ngữ đứng riêng ở góc trên phải. Cột trái không giới hạn bằng container: cụm thương hiệu 128 × 80px, nền trong suốt hòa cùng nền Cobalt `#173B70` (Zenoptic ở trên, “Sản xuất bởi VNOPTICTECH” ở dưới) đặt cạnh tên IPOMS, slogan hai dòng cùng mô tả ở giữa; minh họa thấu kính SVG có tâm và tia sáng sky blue `#60A5FA` trên nền trong nhẹ liên kết ba chức năng Đơn hàng / Sản xuất / Chất lượng. Dùng đường phân cách mảnh, không thêm số liệu hoặc chứng nhận chưa được xác nhận. Mobile đưa logo vào phía trên form. Nhân viên vẫn đăng nhập bằng modal.

Control đăng nhập cao 48px. Cột trái dùng nền Cobalt `#173B70`, heading trắng sáng, mô tả sáng dịu; sky blue `#60A5FA` tập trung ở nhãn giới thiệu, icon, tâm và tia sáng thấu kính; nhãn chức năng dùng chữ sáng trung tính; nút CTA dùng nền Cobalt, chữ trắng. Cụm logo giữ tỉ lệ PNG gốc, dùng `onDark` để chuyển sang đơn sắc sáng khi hiển thị; không thêm nền trắng bao quanh.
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

## Tài khoản cá nhân và header sau đăng nhập

- Report 3: UC-AU-02 (đăng xuất), UC-AU-03 (đổi mật khẩu), UC-AU-04/05 (xem/sửa hồ sơ), GBR-AU-02.
- `layouts/components/AppHeader.tsx` dùng chung cho MainLayout, StationLayout và AccountLayout.
  Role nội bộ dùng Quản lý tài khoản / Đăng xuất ở đáy sidebar; avatar/tên trên header chỉ hiển thị. Dealer/Branch giữ dropdown ở góc phải. Đăng xuất dùng chữ đỏ;
  modal yêu cầu xác nhận, Hủy/đóng/Escape giữ nguyên phiên, Xác nhận xóa thông tin phiên và về login.
- `/account` chỉ yêu cầu đăng nhập, mọi role đều truy cập được, kể cả Worker/QC và Dealer/Branch.
  `AccountPage.tsx` có Hồ sơ cá nhân, Bảo mật và Tùy chọn; ngôn ngữ được chuyển vào Tùy chọn.
  Login vẫn có bộ chọn ngôn ngữ để người chưa đăng nhập sử dụng.
- Chỉ tên hiển thị, điện thoại và avatar được sửa. ID, username, email, mã nhân viên và role chỉ đọc.
  Avatar JPG/PNG hợp lệ dưới 2 MB; điện thoại để trống hoặc 10 chữ số bắt đầu bằng 0.
  Đổi tab/rời trang khi có dữ liệu chưa lưu cần xác nhận; lưu hồ sơ cập nhật tên/avatar trên header.
- Không tạo endpoint mới. API thật hiện chỉ có login/pin-login: hồ sơ hiển thị dữ liệu phiên,
  trường chưa có ghi Chưa có thông tin; chỉnh sửa và đổi mật khẩu bị khóa kèm thông báo.
  Không tự suy đoán phòng ban, máy/trạm, tên cửa hàng, tier hoặc địa chỉ từ role/ID.
- `dev:mock`: `services/mock/mockProfile.ts` đọc tài khoản hiện tại từ token, chỉ trả dữ liệu hồ sơ,
  lưu tên/điện thoại/avatar tại `ipoms.mock.profiles`, kiểm tra version khi lưu. Không sửa JSON gốc.
  Đổi mật khẩu xác nhận mật khẩu hiện tại, áp dụng 8–64 ký tự có chữ và số; lưu qua
  `ipoms.mock.accountPasswords` dùng chung với recovery. Không đổi PIN.
  Chưa mô phỏng hash, khóa sau nhiều lần sai, thu hồi các phiên khác hoặc xử lý bảo mật của backend.
- Kiểm tra: mở menu bằng chuột/bàn phím, Hủy và Xác nhận đăng xuất; đổi ngôn ngữ tại Tùy chọn;
  lưu/hủy hồ sơ, ảnh sai định dạng/quá cỡ, điện thoại sai, đổi mật khẩu sai/đúng;
  xác minh tài khoản khác không thấy dữ liệu cá nhân và Worker/QC quay về đúng trạm.

### Bố cục tài khoản

- Trang `/account` dùng toàn chiều ngang với lề responsive, không giới hạn max-width hoặc bọc hai vùng trong card.
  Điều hướng cá nhân bên trái, nội dung bên phải ngăn bằng một đường viền mảnh; mobile dùng menu xuống dòng.
  Form, ảnh đại diện và định danh được chia bằng khoảng cách và đường phân cách; bộ chọn ngôn ngữ không nằm trong card.
- Header chỉ giữ logo Zenoptic nguyên cụm và avatar/tên (nội bộ) hoặc dropdown người dùng (Dealer/Branch); không có nút Về màn hình làm việc hoặc nhãn role/trạm cạnh logo.
  Logo là liên kết `/`, qua HomeRedirect để về đúng màn hình của role; cảnh báo thay đổi chưa lưu vẫn hoạt động.
  MainLayout và StationLayout dùng cùng header; sidebar không lặp lại logo.
- Favicon tại `public/favicon.svg` dùng phần biểu tượng của PNG Zenoptic gốc, thay icon kính cũ trên tab trình duyệt.

## Phiên đăng nhập hết hạn

- `AuthProvider` xóa token, thông tin phiên và query cache khi đến hạn hoặc request có Bearer token bị trả 401.
  `SessionFrame.tsx` giữ thông báo qua bước chuyển route để modal không bị mất khi về login.
- Dùng lại `AppModal` của modal đăng xuất: tiêu đề Phiên đăng nhập đã hết hạn, mô tả ngắn và nút Đăng nhập lại.
  Đóng/Escape/bấm ngoài cũng về login; không khôi phục quyền truy cập và không giữ dữ liệu riêng phía sau modal.
- 401 của đăng nhập ẩn danh không mở modal. Phản hồi 401 trễ của token cũ không làm mất phiên mới.
  Đăng xuất chủ động và đăng xuất đồng bộ từ tab khác không hiển thị thông báo hết hạn.
- Khi tải lại một phiên đã hết hạn, thông báo vẫn xuất hiện; khi quay lại tab bị treo, kiểm tra thời hạn ngay.
  Không thêm endpoint hoặc thay đổi backend.

### Bề mặt dropdown tài khoản

- Dropdown nền trắng `--menu-surface: #FFFFFF`, viền mảnh, bo 4px; bóng navy nhẹ `--shadow-menu` chỉ áp dụng cho menu này.
- Tên tài khoản và mục hồ sơ dùng navy, role xanh thép; hover/focus nền xanh băng.
- Đăng xuất chữ đỏ, hover/focus nền đỏ nhạt. Giữ nguyên modal xác nhận và hành vi bàn phím của HeroUI.

### Rà soát form và độ rõ nội dung

- Cụm thương hiệu login tăng lên 128 × 80px, logo Zenoptic 72px, nhãn nhà sản xuất 8px (microcopy nhận diện),
  tên hệ thống 20px và mô tả 13px. Giữ nguyên hai cột 50–50 và form 440px, không thêm khung card.
- Trang tài khoản dùng skeleton giữ chỗ trong lúc tải, trạng thái lỗi có tải lại và trạng thái không có dữ liệu.
  Lưu hồ sơ/đổi mật khẩu hiển thị spinner và nhãn đang xử lý; trường liên quan khóa trong lúc gửi.
  Khi sửa lại trường, xóa lỗi cũ của trường đó để không giữ thông báo đã lỗi thời. Không thêm độ trễ giả vào sản phẩm.

### Màu giao diện trong Tùy chọn

- `components/PalettePicker.tsx`: 7 lựa chọn HeroUI, ba mẫu màu, dấu tích và trạng thái `aria-pressed`.
- Áp dụng ngay trên toàn app, gồm login và modal, không cần nút Lưu; chọn lại Cobalt Ice để về mặc định.
- Lưu theo trình duyệt, dùng chung cho các tài khoản trên trình duyệt đó; không lưu trong mock JSON hoặc backend.
- Tùy chọn ngôn ngữ/màu vẫn dùng được khi hồ sơ đang tải hoặc API hồ sơ lỗi.
- Kiểm tra cả 7 palette, reload, đổi route, đồng bộ tab, vi/en, bàn phím và mobile.
- Mô tả cobalt/sky blue bên trên là Cobalt Ice mặc định; các palette khác dùng cùng bố cục và token tương ứng.

### Phân cấp màu trong trang tài khoản

- Menu cá nhân đang chọn dùng nền chủ đạo, chữ sáng và vạch nhấn; PageHeader có đường nhấn ngắn.
- Bảng màu đang chọn có nền nhấn nhạt, viền chủ đạo và dấu tích màu nhấn trên ô nền đậm để giữ tương phản.
- Các trường và vùng nội dung giữ nền sáng. Sidebar nội bộ dùng quy ước nền đậm tại `layouts/README.md`.

- Modal đăng xuất dùng chung `layouts/components/LogoutDialog.tsx`; drawer mobile đóng khi chọn Đăng xuất rồi mở xác nhận bên ngoài drawer.
