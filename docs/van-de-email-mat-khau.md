# Email, mật khẩu tạm, quên mật khẩu: hiện trạng và rủi ro

Ghi 26/11/2026, đối chiếu BE develop `5419ae0`, FE nhánh `minhpd`, Report 3 bản 23/11.
Liên quan: file 00 §10.9, [be-missing-for-review.md](be-missing-for-review.md) mục 30–32, [viec-can-lam-minhpd.md](viec-can-lam-minhpd.md).

## 1. Email của tài khoản nằm ở đâu

Email đăng nhập là `user_account.email`: duy nhất trong toàn hệ thống. Dùng để **đăng nhập** (nhập username hoặc email đều được) và là **địa chỉ nhận mail**.

| Tài khoản | Ai nhập | Lưu ở đâu | Username | Ai sửa được sau khi tạo |
|---|---|---|---|---|
| Nhân viên nội bộ | Admin, lúc tạo tài khoản (UC-SA-02, bắt buộc) | Chỉ `user_account.email`; bảng `employee` không có email | Admin đặt | Admin (UC-SA-02 bước 6.2) |
| Đại lý (trụ sở) | Sales, form tạo đại lý (UC-SL-03) | `dealer.email` **và** `user_account.email` (chép lúc tạo) | Mã đại lý | **Không ai** |
| Chi nhánh | Sales, form tạo chi nhánh (UC-SL-04) | `branch.email` **và** `user_account.email` | `branch-{dealerId}-{mã chi nhánh}` | **Không ai** |

## 2. Mật khẩu tạm và PIN: ai sinh, giao thế nào (cập nhật develop `5dd11ca`)

| Lúc nào | Tài khoản | Ai làm | Cách giao |
|---|---|---|---|
| Tạo tài khoản (UC-SA-02) | Nội bộ | Admin | Hiện một lần (BE `5dd11ca` trả `temporaryPassword`, bỏ mail) |
| Đặt lại mật khẩu (UC-SA-05) | Nội bộ | Admin | Hiện một lần (BE `5dd11ca`) |
| Tạo / đặt lại PIN trạm (4 số) | Nội bộ | Admin | Hiện một lần |
| Tạo đại lý / chi nhánh (UC-SL-03/04) | Đại lý, chi nhánh | Sales | Hiện một lần (BE `3a0b706`) |
| Giám đốc duyệt đại lý chờ duyệt (UC-DR-08) | Đại lý, chi nhánh | Hệ thống | Không gửi ai; Sales bấm "Cấp mật khẩu tạm" |
| Nút "Cấp mật khẩu tạm" | Đại lý, chi nhánh | Sales | Hiện một lần; **chỉ khi chưa đổi mật khẩu lần đầu** |
| Quên mật khẩu (khôi phục 26/11) | Đại lý, chi nhánh | Người dùng tự làm | Link qua email (BE chưa làm, FE chạy mock) |

Admin **không** đặt lại được mật khẩu đại lý / chi nhánh (`getInternalUser` → `INTERNAL_ACCOUNT_REQUIRED`).

## 3. Rủi ro đang có ngay bây giờ (BE thật)

1. ~~**Tài khoản nhân viên mới không đăng nhập bằng mật khẩu được.**~~ **Đã sửa** (develop `5dd11ca`, 26/11): BE trả `temporaryPassword`, không gửi mail. Ghi chú cũ:
   - BE sinh mật khẩu tạm, chỉ gửi qua email, không trả về.
   - `backend/.env` không có `MAIL_USERNAME` / `MAIL_PASSWORD`, nên mail lỗi và chỉ ghi log (`EmailService.send` chạy nền, nuốt lỗi).
   - Kết quả: không ai biết mật khẩu. Admin đặt lại mật khẩu cũng vậy.
   - **Sửa:** BE trả `temporaryPassword` (mục 31), hoặc cấu hình SMTP thật.
2. ~~**Đặt lại mật khẩu đổi mật khẩu trước rồi mới gửi mail**~~ **Hết** sau `5dd11ca` (không gửi mail nữa); nhớ áp cho quên mật khẩu: (`sendCredentialAfterCommit`). Mail lỗi thì mật khẩu cũ đã mất, người dùng bị khoá ngoài. Phải dùng `sendAndReport` và rollback khi gửi lỗi.
3. ~~**Hai cách giao mật khẩu tạm song song**~~ **Đã chốt 26/11** (§7, file 00 §10.10). Ghi chú cũ:: phía Admin gửi mail, phía Sales hiện một lần. Lệch với quyết định 25/11 và lệch giữa các UC.
4. **Đại lý đã đổi mật khẩu rồi quên**: hiện chỉ trông vào quên mật khẩu, mà BE chưa làm. Trước khi BE làm xong thì không có đường nào.
5. **Email đại lý / chi nhánh không sửa được.**
   - Nhập sai lúc tạo, hoặc đại lý đổi hộp thư: không nhận được link quên mật khẩu, cũng không có chỗ sửa.
   - Nếu sau này làm chức năng sửa, phải sửa **cả hai bản** (`dealer.email` / `branch.email` và `user_account.email`) trong cùng một transaction.
6. **Email duy nhất toàn hệ thống**: trụ sở và chi nhánh, hoặc hai chi nhánh, không dùng chung một email được. Đại lý nhỏ chỉ có một hộp thư sẽ phải tạo thêm email.
7. **Tài khoản mẫu dùng email giả `@ipoms.test`**: test gửi mail thật phải đổi sang hộp thư thật của nhóm.

## 4. Rủi ro khi BE làm quên mật khẩu qua link

| Rủi ro | Cách chặn |
|---|---|
| Dò xem email nào có tài khoản | Luôn trả cùng một câu, cùng thời gian xử lý, dù email có tồn tại hay không |
| Spam mail vào hộp thư người khác (bấm gửi liên tục) | Giới hạn theo tài khoản (ví dụ 1 lần/phút, 5 lần/giờ) và theo IP |
| Lộ token (log máy chủ, lịch sử trình duyệt) | Chỉ lưu bản băm của token; dùng một lần; hết hạn ngắn (15 phút, PENDING); link mới huỷ link cũ |
| Tài khoản không được phép đặt lại | Chỉ DEALER / BRANCH đang ACTIVE **và** đại lý đang ACTIVE. Đại lý chờ duyệt (tài khoản LOCKED), ngừng hoạt động hoặc nhân viên nội bộ: không gửi |
| Phiên cũ vẫn chạy sau khi đặt lại | Huỷ mọi phiên và refresh token (`authValidAfter`) |
| Cờ khoá / đếm sai còn sót | Đặt lại xong: bỏ `must_change_password`; xoá `failed_login_count`, `locked_until` (khi có chức năng khoá) |
| BE không biết địa chỉ FE để tạo link | Thêm cấu hình, ví dụ `app.frontend-url` |
| Mail vào thư rác, Gmail giới hạn ~500 thư/ngày | Dùng tài khoản Gmail riêng của dự án + App Password; nhắc người dùng xem thư rác (FE đã có câu này) |
| Lộ mật khẩu SMTP | Chỉ để trong `.env`, không commit |
| Ghi log email người nhận (`EmailService` log `to` khi lỗi) | Chấp nhận được cho đồ án; nếu cần thì che bớt địa chỉ |

## 5. Lệch với Report 3 cần sửa

- UC-SA-02 / 05, GBR-SA-04, SC-05: đang ghi "gửi email". Sửa theo cách giao nhóm chốt ở mục 6.
- UC-SL-03 bước 11, UC-SL-04 bước 9, GBR-SL-07, MSG-SL-08: "gửi thông tin đăng nhập qua email". Hiện BE hiện một lần.
- Quên mật khẩu: Report 3 chỉ có ở **backlog** ("Reset Password (e-mail link)"). Cần viết UC, đề xuất UC-AU-06.
- PIN 4 chữ số: chưa ghi trong SRS.
- Khoá tài khoản khi đăng nhập sai (UC-AU-01, GBR-AU-03, UC-SA-13, JOB-02): SRS có, BE chưa làm.

## 6. Nhóm cần chốt

1. ~~**Cách giao mật khẩu tạm**~~ **Đã chốt 26/11:** hiện một lần khi người khác cấp; link email khi tự làm (quên mật khẩu). Ghi chú cũ:: (a) hiện một lần cho người thao tác, hay (b) gửi email. Nếu chọn (b) thì phải cấu hình SMTP trước.
2. **Ai sửa email đại lý / chi nhánh**. Đề xuất: Sales sửa trong chi tiết đại lý; sửa cả hai bản cùng lúc.
3. **Nút "Cấp mật khẩu tạm" của Sales**: giữ điều kiện "chưa đổi mật khẩu lần đầu", hay cho dùng bất kỳ lúc nào (dự phòng khi email sai)?
4. **Thời hạn link quên mật khẩu** và giới hạn số lần gửi.
5. **Có cho trụ sở và chi nhánh dùng chung email không**. Nếu có thì phải bỏ ràng buộc email duy nhất, và đăng nhập bằng email sẽ không còn xác định được một tài khoản.
6. **Khoá tài khoản khi đăng nhập sai**: làm hay bỏ khỏi SRS.

## 7. Hướng giải quyết (nguyên tắc đã chốt 26/11)

**Nguyên tắc chung (nhóm chốt 26/11, file 00 §10.10):**
- **Người thao tác cấp cho người khác → hiện một lần** trên màn của người thao tác: Admin tạo hoặc đặt lại mật khẩu / PIN; Sales tạo hoặc cấp lại mật khẩu đại lý. Không phụ thuộc mail.
- **Người dùng tự làm → link qua email**: quên mật khẩu.
- Mật khẩu **không bao giờ** nằm trong nội dung email; email chỉ chứa link đặt lại.

| # | Vấn đề | Hướng giải quyết | Ai | Ưu tiên |
|---|---|---|---|---|
| 1 ✔ (BE `5dd11ca`) | Nhân viên mới không biết mật khẩu | `POST /users` và `POST /users/{id}/reset-password` trả `temporaryPassword`, bỏ gửi mail (`sendCredentialAfterCommit`). FE đã đọc sẵn field này | BE | **Cao, làm ngay** |
| 2 | Đổi mật khẩu rồi mới gửi mail | Hết khi làm mục 1. Riêng quên mật khẩu: lưu token, gửi bằng `sendAndReport`, gửi lỗi thì xoá token; mật khẩu chỉ đổi khi người dùng bấm link | BE | Cao |
| 3 | Hai cách giao lệch nhau | Áp nguyên tắc chung ở trên; sửa SRS theo (mục 5) | Nhóm | Cao |
| 4 | Đại lý quên mật khẩu không có đường | (a) BE làm 3 endpoint quên mật khẩu (mục 4, `be-missing-for-review.md` mục 30). (b) Dự phòng khi email sai: bỏ điều kiện "chưa đổi mật khẩu lần đầu" ở nút "Cấp mật khẩu tạm" của Sales | BE | Cao |
| 5 | Email đại lý / chi nhánh không sửa được | Thêm "Sửa thông tin liên hệ" cho Sales ở chi tiết đại lý (email, SĐT, người liên hệ; chi nhánh: email, SĐT, người nhận, địa chỉ). Một transaction cập nhật cả `dealer` / `branch` và `user_account`; kiểm tra email trùng; ghi audit. Viết thêm bước vào UC-SL-02 | Nhóm → BE → FE | Trung bình |
| 6 | Email duy nhất toàn hệ thống | Giữ duy nhất (đăng nhập bằng email cần điều này). Đại lý chỉ có một hộp thư thì dùng địa chỉ phụ, ví dụ `ten+cn1@gmail.com` (Gmail coi là khác nhau nhưng thư về cùng một hộp). Ghi vào SRS | Nhóm | Thấp |
| 7 | Email mẫu giả | Tạo Gmail của dự án; seed dùng địa chỉ phụ `ipoms.g42+dealer@gmail.com`, `+branch`, `+sales`…: email vẫn khác nhau nhưng mọi thư về một hộp để test | Nhóm / BE | Thấp |
| 8 | Cấu hình mail | Gmail riêng + bật xác minh 2 bước + App Password; điền `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` vào `.env` (không commit); thêm `app.frontend-url` cho link. Demo có thể dùng Mailtrap / MailHog | Nhóm / BE | Trung bình (cần trước khi demo quên mật khẩu) |
| 9 | Khoá khi đăng nhập sai | Nên làm: DB đã có `failed_login_count`, `locked_until`; tham số ngưỡng và thời gian khoá đã có (UC-SA-13). Đăng nhập kiểm tra `locked_until > now` là đủ, không cần JOB-02. Thêm mã lỗi `ACCOUNT_LOCKED` (MSG-CM-10). Không kịp thì chuyển GBR-AU-03 và JOB-02 sang backlog | BE | Trung bình |
| 10 | SRS lệch | Sửa theo mục 5 + nguyên tắc chung; viết UC-AU-06 quên mật khẩu; thêm PIN 4 số vào GBR-SA-04 | Nhóm | Trung bình |

**Thứ tự làm:** 1 → 4b → 8 → 4a → 5 → 9 → 6, 7, 10.
