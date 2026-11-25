# Việc cần làm: Dealer, Branch, Sales, CS, Admin và phần chung

minhpd, 25/11/2026. Đối chiếu Report 3 (SRS v1.6, bản 23/11) với BE develop `fb1b5d3` và FE nhánh `minhpd`.
Phần BE còn thiếu cho Lab Leader, QC, Worker, Director, Accountant: xem [be-missing-longht-roles.md](be-missing-longht-roles.md).
Chi tiết từng field / endpoint: [be-missing-for-review.md](be-missing-for-review.md) (mục 28–32).

Người làm: **FE** = nhánh minhpd · **BE** = nhóm backend · **Nhóm** = cần cả nhóm chốt / sửa tài liệu · **Test** = thử tay khi chạy BE thật.

## 0. Việc chung

| Việc | Người làm | Ghi chú |
|---|---|---|
| Commit + push phần đang làm dở (toast form đặt đơn, gỡ quên mật khẩu, mật khẩu tạm hiện một lần, PIN 4 số ở mock) | FE | Đang ở working tree |
| Thử tay toàn bộ phần đã nối với BE thật | Test | Đến 25/11 mới chạy trên mock; Docker / BE tắt |
| Cập nhật `docs/business/00-quyet-dinh-moi-nhat.md` và `06-cs.md` theo SRS 23/11 | Nhóm | File 00 cũ hơn SRS ở các điểm Recall, UC-CS-14 |
| Sửa SRS theo các quyết định 25/11: không gửi email (mật khẩu tạm hiện một lần), PIN 4 số, bỏ quên mật khẩu | Nhóm | GBR-SA-04, UC-SA-02/05, UC-SL-03/04 đang ghi "gửi email" |

## 1. Mọi role (Authentication)

| UC | Việc | Người làm |
|---|---|---|
| UC-AU-01 Log In | Khoá tài khoản sau nhiều lần đăng nhập sai (`AuthServiceImpl` còn TODO); mã lỗi riêng cho "tài khoản đang bị khoá" (MSG-CM-10) và "lỗi hệ thống" (MSG-AU-04). FE hiện báo chung "Thông tin đăng nhập không chính xác" | BE (FE hiển thị khi có mã) |
| UC-AU-02 Log Out | Mã lỗi "Admin đã kết thúc phiên" (MSG-AU-01); FE hiện báo hết phiên chung (MSG-CM-12) | BE |
| UC-AU-03 Change Password | Đã nối `POST /auth/change-password`, gồm màn bắt đổi mật khẩu tạm | Test |
| UC-AU-04 / 05 Hồ sơ cá nhân | Đã nối `GET/PATCH /auth/profile`, chỉ sửa SĐT | Test |
| Quên mật khẩu | **Đã bỏ** (nhóm chốt 25/11): quên mật khẩu thì nhờ Admin đặt lại (UC-SA-05) | — |

## 2. Admin

| UC | Việc | Người làm |
|---|---|---|
| UC-SA-05 Reset Password or PIN | Mật khẩu tạm **hiện một lần cho Admin** thay vì gửi email: `POST /users/{id}/reset-password` trả `{ temporaryPassword }`. FE đã làm, đang chờ BE | BE |
| UC-SA-05 | PIN trạm **4 chữ số**: `UserAccountServiceImpl` dòng 191 và 310, `generateSecret(6, …)` → `4`. Mock đã đổi | BE |
| UC-SA-02 Manage User Accounts | Tạo tài khoản trả thêm `temporaryPassword` (cạnh `pin`). FE đã làm | BE |

## 3. Sales

| UC | Việc | Người làm |
|---|---|---|
| UC-SL-03 Create Dealer Account | Trả `temporaryPassword` khi tài khoản dùng được ngay (không gửi email). FE đã làm | BE |
| UC-SL-03 bước 11.1 | API **gửi lại thông tin đăng nhập** từ chi tiết đại lý, rồi FE thêm nút | BE → FE |
| UC-SL-03 | Migration `Migrate_Dealer_Phone_Unique.sql` lỗi nếu DB có hai đại lý trùng SĐT: dọn dữ liệu trước | BE / DB |
| UC-SL-03 + UC-DR-08 | Đại lý chờ Giám đốc duyệt (vượt chiết khấu): BE đang gửi mật khẩu tạm qua email lúc duyệt. Chốt **ai nhận mật khẩu** (Giám đốc lúc duyệt hay Sales xem lại) | Nhóm → BE / FE |
| UC-SL-04 Create Branch Account | Trả `temporaryPassword` như UC-SL-03. FE đã làm | BE |
| UC-SL-10 Submit Payment Evidence | Đã sửa theo SRS (chỉ file biên lai, hiện tài khoản ngân hàng) | Test |
| UC-SL-07…17 khác | Đã nối (huỷ phiếu, tăng hạn mức, chiết khấu, bảo hành) | Test |

## 4. Dealer (trụ sở) và Branch

| UC | Việc | Người làm |
|---|---|---|
| UC-DE-01 Create RX Order bước 12.2 | Không xác nhận đơn vượt hạn mức → lưu nháp phiên, hiện MSG-CM-35. Đã làm, đã thử trên mock | Test |
| UC-DE-03 Recall Order (cùng UC-CS-02) | File 00 ghi đã thay Recall bằng **Request Order Change**, nhưng SRS 23/11 vẫn giữ Recall; BE và FE đang làm Recall. Chốt một hướng | Nhóm |
| UC-DE-02, 05, 06, 07, 09, 10 | Đã nối (chi tiết đơn có lượt giao, tín dụng, chi nhánh, thanh toán) | Test |

## 5. CS

| UC | Việc | Người làm |
|---|---|---|
| UC-CS-14 Process Chargeable Remake | SRS 23/11: CS **tạo đơn bảo hành `-BH`** (nhập chiết khấu) hoặc ghi **"Dealer declined"**. BE đã có `/warranty-order`; FE còn luồng cũ (ghi giá, đại lý phản hồi). Chọn: (A) làm theo thân UC, hoặc (B) chờ sửa SRS (dòng 1153, 2077, UC-DR-06/08 vẫn ghi cách cũ) | Nhóm → FE |
| UC-CS-14 | API "Record Dealer Declined" (lý do, đóng yêu cầu) | BE |
| UC-CS-14 (nếu chọn A) | Bỏ đề xuất giá ưu đãi của Sales, loại duyệt `WARRANTY_PRICE` ở màn Giám đốc, sửa điều kiện cho sản xuất ở `WarrantyReleaseDialog` của Lab Leader | FE (CS, Sales) + Long (Director, Lab Leader) |
| UC-CS-12 / UC-CS-10 | SRS mâu thuẫn: UC-CS-12 chỉ trả đơn **chờ phôi**, UC-CS-10 vẫn có nút "Return (cannot produce)" cho đơn Received có nhãn "Không sản xuất được". FE và BE đang theo UC-CS-10 | Nhóm |
| UC-CS-10 View Order Detail | `changedByName` trong lịch sử đơn vẫn là tên đăng nhập, cần họ tên | BE |
| UC-CS-02 | Người yêu cầu thu hồi là tài khoản đại lý thì tên trả `null` | BE |
| UC-CS-01, 03, 04–09, 11, 13 | Đã nối (nhận / trả đơn, giao hàng kể cả gửi lại sau Fail delivery, phiếu bảo hành, xuất Excel) | Test |

## 6. Role khác (chỉ phần liên quan tới các quyết định trên)

| UC | Việc | Người làm |
|---|---|---|
| UC-DR-06 / 07 / 08 (Director) | Bỏ loại duyệt `WARRANTY_PRICE` nếu UC-CS-14 chọn (A); quyết định nhận mật khẩu tạm của đại lý chờ duyệt | Long + Nhóm |
| UC-LL-12 (Lab Leader) | Điều kiện cho sản xuất đơn bảo hành có phí nếu UC-CS-14 chọn (A) | Long |
