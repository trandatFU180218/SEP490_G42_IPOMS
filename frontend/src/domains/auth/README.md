# Auth

Đọc [README frontend](../../../README.md) trước khi sửa. Tài liệu này mô tả nghiệp vụ xác thực và tài khoản cá nhân.

## Phạm vi và vị trí code

- Trang: `src/roles/public/pages/` (đăng nhập, quên mật khẩu, đặt lại mật khẩu) và `src/roles/common/pages/AccountPage.tsx` (mọi role).
- `components/` (domain này): form Dealer, form nội bộ trong card lật và các thành phần hỗ trợ.
- `hooks/`: xử lý form và các luồng xác thực; `api/`: hàm API của domain.
- Layout dùng chung cho các trang xác thực: `src/layouts/AuthLayout.tsx`.
- Nhận diện và minh họa: `src/components/common/BrandLogo.tsx`, `AuthBrand.tsx`.
- Nội dung Việt/Anh: `src/locales/{vi,en}/auth.json`; dữ liệu mẫu qua `src/services/mock/`.

## Thiết kế màn hình đăng nhập

- Bỏ split hero cũ; toàn màn hình dùng ảnh gốc `public/Image/login1.jpg`, `login2.jpg`, `login3.jpg` (`object-fit: cover`).
- Một card kính giữa màn hình, rộng tối đa 460px, bo 4px; nền trắng/tím 96–99%, blur 24px, viền sáng/bóng mềm.
  Giữ logo Zenoptic nhỏ trong card và bộ chọn ngôn ngữ góc phải. Tiêu đề hai mặt căn giữa. Tiêu đề, nút đăng nhập và viền focus dùng xanh thương hiệu ở mặt đại lý và tím trầm (xấp xỉ #704DC9) ở mặt nhân viên. Mỗi mặt có dòng “Phát triển bởi” cùng logo VNOPTICTECH nhỏ ở cuối card.
- `src/layouts/hooks/useAuthBackground.ts` chọn ảnh một lần khi AuthLayout được mount, luân phiên 1→2→3 khi reload thật hoặc vào lại khu vực auth sau khi đã rời đi; lưu index trong sessionStorage.
  Login ↔ forgot/reset, nút Back, browser Back/Forward và lật form giữ cùng ảnh/cùng phần tử nền; không tạo lần đổi ảnh mới.
  StrictMode không tăng hai lần. Thiếu storage dùng ảnh đầu, không ảnh hưởng đăng nhập.
- Dealer/password ở mặt trước; Employee/PIN ở mặt sau qua `rotateY(180deg)`, 560ms. Thay modal nội bộ bằng cùng form trong card.
- Mặt không hoạt động dùng `inert` + `aria-hidden`, không nhận Tab/click; chuyển focus sang field sau khi lật.
  Reduced-motion chuyển mặt tức thời. Hai form giữ state khi lật; validation/mutation/redirect không đổi.
- Forgot/reset dùng cùng nền ảnh. Chuyển thẻ bằng hiệu ứng mờ và dịch nhẹ, khoảng 290ms cho cả lượt ra và vào. Support dialog và các modal khác vẫn nền đặc.
- Khi xác thực thành công, frontend lưu phiên và hiện lời chào qua thông báo chung. Mặt thẻ mở rộng trong 420ms và việc chuyển trang chạy theo thời gian cố định. Trang hiển thị trạng thái tải khi đang mở màn đích. Lời chào có tên với tài khoản nội bộ và chỉ có lời chào với Dealer/Branch. Reduced-motion bỏ qua hiệu ứng mở rộng.
- Đăng xuất qua LogoutDialog: role nội bộ trở về mặt Employee/PIN, Dealer/Branch trở về mặt Dealer/password. Ghi lựa chọn UI vào services/loginPreference trước khi xóa phiên, đồng thời truyền employeeLogin trong navigation state; route guard dùng cùng lựa chọn để tránh ghi đè mặt form. sessionStorage chỉ lưu employee/dealer, không chứa thông tin đăng nhập; reload trang login giữ đúng mặt. Vẫn có thể lật thủ công giữa hai form.

## API và dữ liệu mẫu


API thật: `/auth/login` nhận `{ login, password }`; `/auth/pin-login` nhận `{ employeeCode, pin }`.
Nhân viên đăng nhập bằng mặt sau card lật ngang, PIN 4–6 chữ số. Axios gửi Bearer token; phiên hết hạn/401 thì đăng xuất.
Backend chưa có `/auth/me`, forgot/reset password hoặc thu hồi JWT. Màn quên mật khẩu đã có form email và form đặt mật khẩu mới;
chế độ API thật báo chưa hỗ trợ khi gửi, không gọi endpoint chưa tồn tại.

Chế độ `dev:mock` đọc `src/data/mock-data.json` qua `services/mock/mockAdapter.ts`:

| Cách đăng nhập | Tài khoản / mã nhân viên | Mật khẩu / PIN |
| --- | --- | --- |
| Mặt đăng nhập nội bộ | `admin`, `director`, `accountant`, `sales`, `cs`, `lablead`, `qc`, `worker` | PIN `1234` |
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
  Role nội bộ không có header; cụm avatar/tên/vai trò ở đáy sidebar mở /account, bên dưới có Đăng xuất. Dealer/Branch giữ dropdown ở góc phải. Đăng xuất dùng chữ đỏ;
  modal yêu cầu xác nhận, Hủy/đóng/Escape giữ nguyên phiên, Xác nhận xóa thông tin phiên và về login.
- `/account` chỉ yêu cầu đăng nhập, mọi role đều truy cập được, kể cả Worker/QC và Dealer/Branch.
  `AccountPage.tsx` có Hồ sơ cá nhân, Bảo mật và Tùy chọn; ngôn ngữ được chuyển vào Tùy chọn.
  Login vẫn có bộ chọn ngôn ngữ để người chưa đăng nhập sử dụng.
- Chỉ tên hiển thị và điện thoại được sửa; avatar cố định là icon UserRound, không viền/nền khung và không có tải lên/đổi/xóa ảnh. ID, username, email, mã nhân viên và role chỉ đọc.
  Điện thoại để trống hoặc 10 chữ số bắt đầu bằng 0.
  Đổi tab/rời trang khi có dữ liệu chưa lưu cần xác nhận; lưu hồ sơ cập nhật tên trong cụm tài khoản.
- Không tạo endpoint mới. API thật hiện chỉ có login/pin-login: hồ sơ hiển thị dữ liệu phiên,
  trường chưa có ghi Chưa có thông tin; chỉnh sửa và đổi mật khẩu bị khóa kèm thông báo.
  Không tự suy đoán phòng ban, máy/trạm, tên cửa hàng, tier hoặc địa chỉ từ role/ID.
- `dev:mock`: `services/mock/mockProfile.ts` đọc tài khoản hiện tại từ token, chỉ trả dữ liệu hồ sơ,
  lưu tên/điện thoại tại `ipoms.mock.profiles`, kiểm tra version khi lưu. Không sửa JSON gốc.
  Đổi mật khẩu xác nhận mật khẩu hiện tại, áp dụng 8–64 ký tự có chữ và số; lưu qua
  `ipoms.mock.accountPasswords` dùng chung với recovery. Không đổi PIN.
  Chưa mô phỏng hash, khóa sau nhiều lần sai, thu hồi các phiên khác hoặc xử lý bảo mật của backend.
- Kiểm tra: mở menu bằng chuột/bàn phím, Hủy và Xác nhận đăng xuất; đổi ngôn ngữ tại Tùy chọn;
  lưu/hủy hồ sơ, điện thoại sai, đổi mật khẩu sai/đúng;
  xác minh tài khoản khác không thấy dữ liệu cá nhân và Worker/QC quay về đúng trạm.

### Bố cục tài khoản

- Trang `/account` dùng toàn chiều ngang với lề responsive, không giới hạn max-width hoặc bọc hai vùng trong card.
  Điều hướng cá nhân bên trái, nội dung bên phải ngăn bằng một đường viền mảnh; mobile dùng menu xuống dòng.
  Form, ảnh đại diện và định danh được chia bằng khoảng cách và đường phân cách; bộ chọn ngôn ngữ không nằm trong card.
- Nội bộ: logo ở đầu sidebar, cụm nhân viên mở cài đặt ở đáy; không có header. Dealer/Branch giữ header logo và dropdown người dùng.
  Logo là liên kết `/`, qua HomeRedirect để về đúng màn hình của role; cảnh báo thay đổi chưa lưu vẫn hoạt động.
  MainLayout và StationLayout dùng chung quy tắc bố cục nội bộ; mobile bấm logo mở drawer.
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

### Bề mặt và trạng thái tài khoản

- Dropdown Dealer/Branch trắng đặc, viền 4px, bóng nhẹ; nội bộ có avatar/tên/role ở đáy sidebar.
- Cụm nhân viên mở Quản lý tài khoản / Đăng xuất nội bộ ở đáy sidebar, có divider; avatar và icon giữ trục x=36px.
- Trang tài khoản giữ menu cá nhân + vùng nội dung thoáng, không thêm card bao toàn trang.
- Skeleton/error/empty, pending-save, unsaved-changes, hồ sơ/mật khẩu và i18n giữ luồng đã mô tả ở trên.
- Chỉ giữ bộ màu IPOMS Enterprise; Tùy chọn chỉ còn ngôn ngữ. Không còn picker/palette/hook/service đổi màu.
- Các test liên quan: login Dealer/Employee (flip), recovery/reset, profile/save/password, language, logout/expiry và responsive.

- Glass login: panel minh họa trắng 48–72%, blur 20px, viền/phản chiếu sáng; mảng xanh/tím tĩnh phía sau tạo độ xuyên sáng. Form và modal không áp dụng hiệu ứng này; góc bo 4px giữ nguyên.

- Ngoại lệ glass cho auth: card/form login có nền trong nhẹ; form/bảng nghiệp vụ sau đăng nhập vẫn giữ nền đặc.

- Hai logo dùng bộ lọc SVG để loại nền trắng, giữ nguyên PNG gốc. Lớp kính của card lật nằm riêng với nội dung để logo hiển thị đúng. Không dùng translateZ trên mặt card ở trạng thái nghỉ để giữ chữ sắc nét.

### Tinh chỉnh logo, ảnh và nút

- Logo ở chính giữa cả hai mặt; bỏ overline Dealer Portal/nội bộ, giữ heading nhận biết form.
- Primary Sign in và secondary chuyển mặt đều 48px, cùng style Dealer/Employee; nội bộ có divider OR tương ứng.
- Quên mật khẩu/hỗ trợ là text action: hover chỉ gạch chân, không bật nền/khung hoặc scale như nút; focus bàn phím giữ rõ.
- Ảnh không có CSS blur; lớp tint ngoài card giảm còn 0–4%. Chỉ card có blur. Ảnh JPG gốc được giữ nguyên;
  khi cover màn hình lớn, độ nét giới hạn bởi độ phân giải file gốc (~734–735px chiều ngang).

- Có thể bấm vùng trống/heading/logo của card để đổi mặt; bỏ qua form, input, label, checkbox, link và button, không lật khi đang chọn chữ. Giữ nút đổi mặt như cách dùng thay thế. Card có focus và hỗ trợ Enter/Space; Enter trong ô nhập vẫn gửi form.

- Typography theo quy chuẩn chung: heading login/recovery/modal Plus Jakarta Sans 600; nội dung và input Inter 400; label/button/menu Inter 500.


- `UserAvatar` dùng icon mặc định thống nhất cho sidebar, header Dealer/Branch và hồ sơ, bỏ khung vuông. Không đọc ảnh cũ để hiển thị và không còn input file/handler upload; schema dữ liệu cũ vẫn tương thích. Logo sidebar/mobile giữ biểu tượng + chữ ZEN OPTIC, chỉ cắt slogan qua `withoutSlogan`, không thay PNG gốc hoặc logo đầy đủ ở login/header Dealer.

- Thông báo lỗi/thành công dùng popup toàn cục FeedbackNotice, gọn ở đầu màn hình và tự ẩn trong 3 giây. Không dòng lỗi/nút Thử lại nội tuyến; validation và thao tác nghiệp vụ giữ nguyên. Bố cục/button/status theo components/common/README.md.
