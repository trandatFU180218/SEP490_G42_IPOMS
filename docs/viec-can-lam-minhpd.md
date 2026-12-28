# Việc cần làm: Dealer, Branch, Sales, CS, Admin và phần chung

minhpd, 25/11/2026. Đối chiếu Report 3 (SRS v1.6, bản 23/11) với BE develop `fb1b5d3` và FE nhánh `minhpd`.
Phần BE còn thiếu cho Lab Leader, QC, Worker, Director, Accountant: xem [be-missing-longht-roles.md](be-missing-longht-roles.md).
Chi tiết từng field / endpoint: [be-missing-for-review.md](be-missing-for-review.md) (mục 28–32).

Người làm: **FE** = nhánh minhpd · **BE** = nhóm backend · **Nhóm** = cần cả nhóm chốt / sửa tài liệu · **Test** = thử tay khi chạy BE thật.

## 0. Việc chung

| Việc | Người làm | Ghi chú |
|---|---|---|
| Validate các form: BE đã sửa theo FE (develop PR #22). **Còn:** Sales đặt hộ chưa bị bắt chọn chi nhánh (`be-missing-for-review.md` mục 33); mã role / luật 41001 / mã Daisy dịch vụ chờ nhóm chốt | BE + Nhóm | Đã thử với BE thật 26/11 |
| Thử tay toàn bộ phần đã nối với BE thật | Test | 26/11: DB local phải chạy `docs/db/Migrate_Rx_Order_Submitted_At.sql` (bỏ `rx_order.created_at`) rồi khởi động lại BE. Đã thử với BE thật: danh sách / chi tiết đơn (Sales, Dealer, CS), mã Daisy, nhập mã đại lý, validate mới |
| Cập nhật `docs/business/00-quyet-dinh-moi-nhat.md` và `06-cs.md` theo SRS 23/11 | Nhóm | File 00 cũ hơn SRS ở các điểm Recall, UC-CS-14 |
| Sửa SRS theo các quyết định 25/11: không gửi email (mật khẩu tạm hiện một lần), PIN 4 số. **Quên mật khẩu khôi phục 26/11**: viết UC mới (UC-AU-06, đang ở backlog) ; nguyên tắc giao mật khẩu đã chốt 26/11 (file 00 §10.10) | Nhóm | GBR-SA-04, UC-SA-02/05, UC-SL-03/04 đang ghi "gửi email" |

Email, mật khẩu tạm, quên mật khẩu (hiện trạng, rủi ro, việc nhóm cần chốt): [van-de-email-mat-khau.md](van-de-email-mat-khau.md).

## 1. Mọi role (Authentication)

| UC | Việc | Người làm |
|---|---|---|
| UC-AU-01 Log In | Khoá tài khoản sau nhiều lần đăng nhập sai (`AuthServiceImpl` còn TODO); mã lỗi riêng cho "tài khoản đang bị khoá" (MSG-CM-10) và "lỗi hệ thống" (MSG-AU-04). FE hiện báo chung "Thông tin đăng nhập không chính xác" | BE (FE hiển thị khi có mã) |
| UC-AU-02 Log Out | Mã lỗi "Admin đã kết thúc phiên" (MSG-AU-01); FE hiện báo hết phiên chung (MSG-CM-12) | BE |
| UC-AU-03 Change Password | Đã nối `POST /auth/change-password`, gồm màn bắt đổi mật khẩu tạm | Test |
| UC-AU-04 / 05 Hồ sơ cá nhân | Đã nối `GET/PATCH /auth/profile`, chỉ sửa SĐT | Test |
| Quên mật khẩu (đại lý / chi nhánh) | **Khôi phục 26/11** (file 00 §10.9): FE có lại màn `/forgot-password`, `/reset-password`, chạy mock. BE cần 3 endpoint `/auth/password-reset/{request,validate,confirm}` + bảng token + gửi mail. Nhân viên nội bộ vẫn nhờ Admin (UC-SA-05) | BE (FE xong) |

## 2. Admin

| UC | Việc | Người làm |
|---|---|---|
| UC-SA-05 Reset Password or PIN | Mật khẩu tạm **hiện một lần cho Admin**: BE đã trả `{ temporaryPassword }` (develop 5dd11ca). FE đã đọc | Test |
| UC-SA-05 | PIN trạm **4 chữ số**: BE đã sửa (develop d5d5a3b) | Test |
| UC-SA-02 Manage User Accounts | Tạo tài khoản trả `temporaryPassword` cạnh `pin` (develop 5dd11ca). FE đã đọc | Test |

## 3. Sales

| UC | Việc | Người làm |
|---|---|---|
| UC-SL-03 Create Dealer Account | BE trả `temporaryPassword`, không gửi email (develop 3a0b706). FE đã nối | Test |
| UC-SL-03 bước 11.1 | `POST /dealers/{id}/temporary-password`, `/branches/{id}/temporary-password` (develop 3a0b706). FE: nút "Cấp mật khẩu tạm" ở chi tiết đại lý (trụ sở + từng chi nhánh), đã thử trên mock | Test |
| UC-SL-03 | Migration `Migrate_Dealer_Phone_Unique.sql` lỗi nếu DB có hai đại lý trùng SĐT: dọn dữ liệu trước | BE / DB |
| UC-SL-03 + UC-DR-08 | Đại lý được Giám đốc duyệt: BE không gửi email nữa; **Sales cấp mật khẩu tạm** bằng nút ở chi tiết đại lý (develop 3a0b706) | Test |
| UC-SL-04 Create Branch Account | BE trả `temporaryPassword` như UC-SL-03. FE đã nối | Test |
| UC-SL-10 Submit Payment Evidence | Đã sửa theo SRS (chỉ file biên lai, hiện tài khoản ngân hàng) | Test |
| UC-SL-07…17 khác | Đã nối (huỷ phiếu, tăng hạn mức, chiết khấu, bảo hành) | Test |

## 4. Dealer (trụ sở) và Branch

| UC | Việc | Người làm |
|---|---|---|
| UC-DE-01 Create RX Order bước 12.2 | Không xác nhận đơn vượt hạn mức → lưu nháp phiên, hiện MSG-CM-35. Đã làm, đã thử trên mock | Test |
| UC-DE-03 Recall Order (cùng UC-CS-02) | **Đã chốt 25/11: giữ Recall** theo SRS; BE và FE đã làm. File 00 và docs/business đã cập nhật | Test |
| UC-DE-13 Lưu nháp đơn bị trả lại | Theo chốt 13/11, giữ `RETURNED`. FE lưu nội dung trong phiên tab; chỉ khi “Gửi lại” thành công mới lưu thay đổi của đơn lên BE | Test |
| UC-DE-13 Rút đơn do chính chi nhánh nhập | Bảng trạng thái trong file 08 mô tả `RETURNED` → `CANCELLED` do người đặt rút đơn, kèm lý do, người và thời điểm. Mã FE/BE hiện chưa có thao tác này cho `BRANCH`. Nhóm xác nhận phạm vi; khi có luồng, dùng tài khoản chi nhánh tự tạo đơn, để CS trả về rồi thử rút bằng chính tài khoản đó | Nhóm + Test |
| UC-DE-02, 05, 06, 07, 09, 10 | Đã nối (chi tiết đơn có lượt giao, tín dụng, chi nhánh, thanh toán) | Test |

## 5. CS

| UC | Việc | Người làm |
|---|---|---|
| UC-CS-14 Process Chargeable Remake | **Đã nối 26/11** theo SRS 23/11: CS tạo đơn `-BH` (`/warranty-order`, chiết khấu % / số tiền, hỏi lý do khi vượt mức) hoặc "Đại lý từ chối" (`/decline-chargeable`). Đã gỡ luồng cũ ghi giá / đại lý phản hồi. BE THIẾU FIELD: giá gốc từng mắt, đơn bảo hành đang gắn | Test + BE |
| UC-CS-14 | API "Record Dealer Declined": **BE đã có** (develop 4286f96) | — |
| UC-CS-14 (đã theo SRS 23/11) | Còn: bỏ đề xuất giá ưu đãi của Sales (nếu còn màn), loại duyệt `WARRANTY_PRICE` ở màn Giám đốc. Lab Leader: `WarrantyReleaseDialog` đã chỉ cho duyệt yêu cầu miễn phí (khớp BE 821ad70) | FE (Sales) + Long (Director) |
| UC-CS-12 / UC-CS-10 | SRS mâu thuẫn: UC-CS-12 chỉ trả đơn **chờ phôi**, UC-CS-10 vẫn có nút "Return (cannot produce)" cho đơn Received có nhãn "Không sản xuất được". FE và BE đang theo UC-CS-10 | Nhóm |
| UC-CS-10 View Order Detail | `changedByName` trong lịch sử đơn vẫn là tên đăng nhập, cần họ tên | BE |
| UC-CS-02 | Người yêu cầu thu hồi là tài khoản đại lý thì tên trả `null` | BE |
| UC-CS-01, 03, 04–09, 11, 13 | Đã nối (nhận / trả đơn, giao hàng kể cả gửi lại sau Fail delivery, phiếu bảo hành, xuất Excel) | Test |

## 6. Role khác (chỉ phần liên quan tới các quyết định trên)

| UC | Việc | Người làm |
|---|---|---|
| UC-DR-06 / 07 / 08 (Director) | Bỏ loại duyệt `WARRANTY_PRICE` nếu UC-CS-14 chọn (A); quyết định nhận mật khẩu tạm của đại lý chờ duyệt | Long + Nhóm |
| UC-LL-12 (Lab Leader) | Đã sửa 26/11: chỉ duyệt sản xuất yêu cầu miễn phí; yêu cầu có phí đi qua đơn `-BH` (Order Setup như đơn thường) | Test |
