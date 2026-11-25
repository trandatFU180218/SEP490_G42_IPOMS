# IPOMS – Nghiệp vụ role Accountant

Nguồn: Report 3 (SRS, bản Project), trích theo từng UC; luật GBR/MSG/DR được tra nội dung đầy đủ. **Đọc `00-quyet-dinh-moi-nhat.md` trước**: chỗ nào trong file này mâu thuẫn với file đó thì theo file 00. Mục ⚠ ở đầu mỗi UC là các điểm đã biết là spec cũ/sai.

## Công nợ theo đơn (thay công thức trong spec) [DN: Report 3 bản 15 (12/11) sửa theo review 12/11; cô Thu 02/11, 10/11; chốt vòng 3–4 29/10]

Xem file 00 §6 – bản đó là chuẩn. Tóm tắt:

```
Còn nợ của đơn  = tổng đơn (cố định lúc gửi, gồm VAT, sau CK) − tiền đã phân bổ
Current debt    = Σ còn nợ các đơn đã giao − trả trước chưa phân bổ
Open orders     = Σ đơn đã gửi chưa giao (trừ Draft, On Hold – Credit, Returned, Rejected, Cancelled)
Credit used     = Current debt + Open orders
Available       = Credit limit − Credit used (được âm)
Due date        = ngày giao (lần đầu On Delivering) + payment term (trống = 30 ngày, tham số)
```

- Credit status: Overdue → Over limit → Near limit (mặc định 80%) → Normal. Không còn "Bad debt", "Overdue > 3 months".
- Đơn quá hạn không giữ đơn mới; chỉ chạm hạn mức (tính cả đơn đang gửi) mới bật On Hold – Credit.
- Thanh toán Confirmed phân bổ FIFO vào đơn đã giao còn nợ, dư thành trả trước.
- Ngày giao, due date, số ngày quá hạn tính theo ngày lịch Asia/Ho_Chi_Minh. Payment term **cố định vào đơn lúc giao** (đổi kỳ hạn đại lý sau đó chỉ áp cho đơn giao sau).
- **Ghi chú cho BE:** phải **lưu bảng phân bổ thanh toán** (payment × đơn × số tiền) lúc xác nhận thanh toán. Mock FE tính lại FIFO từ toàn bộ thanh toán mỗi lần đọc, chỉ để thử màn hình; BE không được làm vậy (sửa / huỷ dữ liệu cũ sẽ làm phân bổ cũ chạy lại).
- **Đã bỏ hẳn**: import công nợ, ngày chốt (cut-off), Bad debt, Overdue > 3 months. Mọi GBR / MSG trong spec bên dưới nói tới các khái niệm này (GBR-AC-03 bản cũ, GBR-AC-06, GBR-AC-07 bản cũ, DR-17, MSG-AC-12/13/15/16/17/40/41) **không áp dụng**.
- Mã UC đang được nhóm đánh lại: code và commit gọi UC theo **tên**; tiêu đề dưới đây ghi tên + mã bản 15 + mã cũ.

## View Dealer List (AC-01 bản 15; cũ UC-AC-01)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Mặc định đại lý Active, sắp theo mã tăng dần, 20 dòng/trang. Cột: mã, tên, Sales phụ trách, hạn mức, current debt, credit status (badge), trạng thái, số đơn quá hạn + tổng tiền quá hạn; mã tạm gắn tag "Code to verify".
> - Ô đếm theo credit status, bấm để lọc. Từ khóa: mã, tên, MST (≤ 100). Lọc: Sales, credit status, code status, trạng thái. Lọc Tier để sau // PENDING (tier có thể bị bỏ).
> - Bỏ Step 1.1 (mở từ kết quả import).

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant and the Director to view, search and filter all dealers with their Sales in charge, credit limit, current debt and credit status, and to open a dealer's detail. Dealers whose code is still provisional are marked for verification.

**Tiền điều kiện:** User has logged in with the Accountant or Director role.

**Luồng chính:**

**View Dealer List** User selects "Dealers" from the main menu. The system loads all dealers (GBR-AC-01). Default view (GBR-AC-02, GBR-CM-21): Status = Active Sorted by dealer code, ascending 20 rows per page System displays the list (GBR-CM-22). Each row shows: dealer code, dealer name, Sales in charge, credit limit, current debt, credit status and status (GBR-AC-03, GBR-AC-07). The credit status is shown as a colour badge, and dealers whose code is still provisional show the tag "Code to verify" (GBR-AC-14). Above the list, the system shows the number of dealers by credit status; clicking a number applies that filter. User enters a search keyword (dealer code, dealer name or tax code) and/or selects filters (GBR-AC-02): Sales in charge Tier Credit status (Normal, Near limit, Over limit, Overdue > 3 months) Code status (Verified, To verify) Status (Pending Approval, Active, Rejected, Inactive) User clicks "Search". System validates the filters (GBR-AC-02) and reloads the list from page 1. User may sort by a column or move between pages (GBR-CM-21). User selects a dealer. System opens the Dealer Detail screen (UC-AC-02).

**Luồng phụ:**

- **Step 1.1_Open from the debt import result** After an import (UC-AC-05), user clicks "View dealers over the limit". System displays the list filtered by Credit status = Over limit and Blocked – overdue debt. Return to step 3. 
  - **Step 3.1_No dealer found** System shows MSG-CM-01 in the list area. User changes the keyword or filters. Return to step 4. 
  - **Step 4.1_Clear filters** User clicks "Clear filters". System resets the keyword and filters to the default view (GBR-AC-02). Return to step 2. 
  - **Step 7.1_Verify a new dealer code** The user is an Accountant and selects a dealer with the tag "Code to verify". System opens the Verify Dealer Code screen (UC-AC-16). The use case ends.

**Ngoại lệ:**

- **Step 2.1_Data cannot be loaded** System shows MSG-CM-40 and an empty list. User can reload the page. Return to step 2. 
  - **Step 2.2_Action not permitted** The account no longer has the Accountant or Director role. The server rejects the request with MSG-CM-23 (GBR-CM-03). The use case ends. 
  - **Step 5.1_Invalid filter** The keyword exceeds 100 characters. System shows MSG-CM-08 under the field (GBR-AC-02). User corrects the keyword. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The list shows all dealers matching the criteria, with credit figures calculated at the time of loading (GBR-AC-03). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-AC-01**: The Accountant sees all dealers, payment transactions and credit requests, including dealer commercial and debt data. The Accountant does not create, edit or submit RX orders. _(Áp dụng: Dealer, payment, credit screens)_
- **GBR-AC-02**: The default dealer list shows Active dealers sorted by dealer code ascending. The keyword matches dealer code, dealer name or tax code; it is partial, case-insensitive and ≤ 100 characters. Filters: Sales in charge, credit status, code status, status. The keyword and all filters are combined (AND). _(Áp dụng: Dealer list)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **GBR-AC-14**: A dealer created by Sales gets a provisional code "TMP" + 5 digits and the code status "To verify". Only the Accountant replaces it with the official code from the sales software: digits only, up to 10 digits, unique among dealers; the code status becomes "Verified". Orders submitted before the verification keep their order codes. Dealer approval by the Director does not wait for the code verification. _(Áp dụng: Dealer code verification, debt import)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


## View Dealer Detail (AC-02 bản 15; cũ UC-AC-02)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Đầu trang: hạn mức, current debt, available, badge credit status, thanh % đã dùng.
> - Tab Chung; tab Tín dụng (limit, payment term, 4 số, các đơn đã giao còn nợ: mã, ngày giao, due date, tổng đơn, đã phân bổ, còn nợ, số ngày quá hạn; phân bổ thanh toán); tab Sales phụ trách (lịch sử); tab Chi nhánh; tab Lịch sử thay đổi. Nút tới Payment / Credit Request đã lọc theo đại lý.
> - Đại lý không Active: ẩn "Update Credit Terms"; Rejected / Inactive: ẩn thêm "Change Sales". Bỏ Step 2.1 (chưa import). Director xem chỉ đọc.

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant and the Director to view a dealer's profile, how its current debt is made up from the imported balance, orders and confirmed payments, its Sales in charge history, branches and change history. The Accountant can start the credit limit, Sales in charge and dealer code actions from this screen; the Director views it read-only.

**Tiền điều kiện:** User has logged in with the Accountant or Director role. The dealer exists in the system.

**Luồng chính:**

**View Dealer Detail** User selects a dealer on the Dealer List screen (UC-AC-01). System loads the dealer (GBR-AC-01) and displays the Dealer Detail screen (GBR-CM-22): Credit summary at the top: credit limit, current debt, available credit, credit status badge and a bar showing the % of the limit used (GBR-AC-03, GBR-AC-07) Tab General: dealer code and code status, dealer name, tax code, head office address, phone, email, tier, default discount %, status, created by (Sales) and created at Tab Credit: the debt breakdown on one line "Debt at cut-off date + Orders not yet dispatched at cut-off date − Confirmed payments after cut-off date = Current debt", with the cut-off date; allowed credit days; remaining debt overdue more than 3 months; payments pending reconciliation, shown separately and not deducted (GBR-AC-03) Tab Sales in charge: current Sales with the start time, and previous assignments with start time, end time and reason (GBR-AC-05) Tab Branches: branch code, branch name, address and status Tab History: changes of credit limit, Sales in charge, dealer code and status, and the debt imports of this dealer, with user, time, old value, new value and reason (GBR-AC-13) User reviews the information. The use case ends.

**Luồng phụ:**

- **Step 2.1_No debt balance imported yet** The dealer has no imported debt balance. The Credit tab shows "No debt import yet" and the debt at cut-off date is 0 (GBR-AC-03). Return to step 3. 
  - **Step 2.2_Director views the dealer** The user has the Director role. System displays the screen in read-only mode; "Update Credit Limit", "Change Sales in Charge" and "Verify Code" are hidden (I.4.4, GBR-CM-03). Return to step 3. 
  - **Step 2.3_Dealer not active** The dealer is "Pending Approval", "Rejected" or "Inactive". System hides "Update Credit Limit" (GBR-AC-04). For a "Rejected" or "Inactive" dealer, it also hides "Change Sales in Charge" (GBR-AC-05). Return to step 3. 
  - **Step 3.1_Update the credit limit** User clicks "Update Credit Limit". System starts UC-AC-03. The use case ends. 
  - **Step 3.2_Change the Sales in charge** User clicks "Change Sales in Charge". System starts UC-AC-04. The use case ends. 
  - **Step 3.3_Verify the dealer code** The dealer has a provisional code. User clicks "Verify Code". System starts UC-AC-16. The use case ends. 
  - **Step 3.4_Open the source records** User clicks an amount in the debt breakdown, or "View Payments" or "View Credit Requests". System opens the related list filtered by this dealer: the order list, the Payment Transaction List (UC-AC-09) or the Credit Request List (UC-AC-06). The use case ends

**Ngoại lệ:**

- **Step 2.3_Dealer not found** The dealer does not exist. System shows MSG-CM-24 and returns to the Dealer List. The use case ends. 
  - **Step 2.5_Data cannot be loaded** System shows MSG-CM-40. User reloads the page. Return to step 2.

**Hậu điều kiện (trạng thái sau):** The dealer information and credit figures are displayed (GBR-AC-03). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-AC-01**: The Accountant sees all dealers, payment transactions and credit requests, including dealer commercial and debt data. The Accountant does not create, edit or submit RX orders. _(Áp dụng: Dealer, payment, credit screens)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **GBR-AC-05**: The new Sales in charge must be an active user with the Sales role and different from the current Sales. Reassignment needs a reason (≤ 500 characters) and ends the current assignment and starts the new one at the same moment. Orders keep the Sales in charge recorded when they were created; payments and credit requests keep the Sales who recorded them. From the change, new orders, payments, credit requests and debt follow-up belong to the new Sales (GBR-CM-23). Rejected or Inactive dealers cannot be reassigned. _(Áp dụng: Sales reassignment)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-AC-04**: A credit limit is a whole VND number from 0 to 999,999,999,999 and is changed only for an Active dealer, with a reason (≤ 500 characters). A limit lower than the current debt is allowed with a warning. A new limit applies to orders submitted afterwards; orders already submitted or "On Hold – Credit" are not changed and are released only through a credit request decision. _(Áp dụng: Credit limit update, raise-limit approval)_
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## Update Dealer Credit Terms (AC-03 bản 15; cũ UC-AC-03 Update Dealer Credit Limit)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Chỉ đại lý Active. Sửa hạn mức (số nguyên VND, min / max là tham số) và/hoặc payment term (1–365 hoặc trống = mặc định). Lý do bắt buộc (≤ 500). Không đổi gì → báo lỗi.
> - Xem trước available và credit status mới; hạn mức mới < nợ hiện tại thì cảnh báo, không chặn.
> - Hạn mức mới áp cho đơn gửi sau; term mới áp cho đơn giao sau. Ghi lịch sử. 409 nếu người khác vừa sửa.
> - **Theo Report 3 v1.7 (GBR-AC-16):** hạn mức **tăng** thì tự gỡ đơn On Hold – Credit, cũ nhất trước, dừng ở đơn đầu tiên không vừa; hiện MSG-AC-42 cùng MSG-AC-03 (Step 7.1 bên dưới).
> - Hạn mức riêng từng đại lý, **không theo cấp A/B/C** (bỏ ghi chú cũ về cấp).

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to change the credit limit of an active dealer with a mandatory reason. The new limit applies to orders submitted afterwards, the dealer's available credit and credit status are recalculated, and the change is recorded in the audit log.

**Tiền điều kiện:** User has logged in with the Accountant role. The dealer has status "Active". User is on the Dealer Detail screen of the dealer (UC-AC-02).

**Luồng chính:**

**Update Dealer Credit Limit** User selects "Update Credit Limit". System displays the Credit Limit form: Dealer code and name, current credit limit, current debt and available credit (read-only) New credit limit (filled with the current value) Reason User enters the new credit limit and the reason (GBR-AC-04). System validates each field as it is entered (GBR-AC-04) and previews the new available credit and credit status (GBR-AC-03, GBR-AC-07). User clicks "Save". System asks for confirmation (MSG-AC-01), and the user confirms. System re-validates on the server: permission, dealer status, mandatory fields, value range, and that the dealer has not been changed since the form was opened (GBR-CM-03, GBR-AC-04). System saves the new credit limit and recalculates the dealer's credit status (GBR-AC-07). System records the change in the Audit Log with the old value, new value and reason (GBR-AC-13). System shows MSG-AC-03 and returns to the Dealer Detail screen with the updated Credit tab.

**Luồng phụ:**

- **Step 2.1_Cancel** At any step from step 2 to step 5, user clicks "Cancel". If data has been changed, system asks for confirmation (MSG-AC-08). System discards the entered data and returns to the Dealer Detail screen. The use case ends. 
  - **Step 4.1_New limit lower than the current debt** System shows warning MSG-AC-02 in the preview (GBR-AC-04). Saving is not blocked. User keeps the value or changes it. Return to step 5. 
  - **Step 5.1_User does not confirm** User closes the MSG-AC-01 dialog. System returns to the form and saves nothing. Return to step 3.
  - **Step 7.1_Held orders released** (Report 3 v1.7) After a limit increase, one or more held orders now fit within the credit limit. System releases them (GBR-AC-16) and shows MSG-AC-42 together with MSG-AC-03. Return to step 8.

**Ngoại lệ:**

- **Step 4.2_Invalid input** System shows an error under the invalid field: The new credit limit or the reason is empty: MSG-CM-02. The new credit limit is not a whole number: MSG-CM-03. The new credit limit is out of range: MSG-CM-04 (GBR-AC-04). The new credit limit is the same as the current one: MSG-AC-04. The reason exceeds its maximum length: MSG-CM-08. User corrects the value. Return to step 3. 
  - **Step 6.1_Dealer no longer editable** Since the form was opened, the dealer was deactivated. System shows MSG-CM-24. Nothing is saved. The use case ends. 
  - **Step 6.2_Dealer changed by another user** The credit limit was changed by another user since the form was opened. System shows MSG-AC-09. Nothing is saved. User reloads the screen. Return to step 1. 
  - **Step 7.1_System error** The change cannot be saved. System shows MSG-AC-10 and saves nothing. The entered data is kept on the form. User can retry from step 5.

**Hậu điều kiện (trạng thái sau):** The dealer has the new credit limit; its available credit and credit status are recalculated (GBR-AC-03, GBR-AC-07). The new limit applies to orders submitted from now on. If it is lower than the current debt, new orders of the dealer are submitted with the flag "On Hold – Credit" (GBR-CM-17). Orders already submitted are not changed (GBR-AC-04); after a limit increase, orders on hold for credit that now fit are released (GBR-AC-16, Report 3 v1.7). The Audit Log has recorded the old value, new value, reason, user and time (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-04**: A credit limit is a whole VND number from 0 to 999,999,999,999 and is changed only for an Active dealer, with a reason (≤ 500 characters). A limit lower than the current debt is allowed with a warning. A new limit applies to orders submitted afterwards; orders already submitted or "On Hold – Credit" are not changed and are released only through a credit request decision. _(Áp dụng: Credit limit update, raise-limit approval)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **MSG-AC-01** [Confirmation dialog] khi _Before updating a credit limit_: "Change the credit limit of {dealer} from {old} VND to {new} VND? The new limit applies to orders submitted from now on."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-03** [Toast] khi _Credit limit updated_: "The credit limit of {dealer} has been updated."
- **MSG-AC-08** [Confirmation dialog] khi _Leaving a form with unsaved changes_: "Discard your changes? The entered data will be lost."
- **MSG-AC-02** [Banner (warning)] khi _New credit limit lower than the current debt_: "The new credit limit is lower than the dealer's current debt ({debt} VND). New orders of this dealer will be put on hold for credit approval."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-04** [In red, under the field] khi _Value out of range_: "{field} must be between {min} and {max}."
- **MSG-AC-04** [In red, under the field] khi _New value equals the current value_: "The new value is the same as the current value."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-AC-09** [Banner (error)] khi _Record changed by another user_: "This record was changed by {user} at {time}. Please reload to see the latest data."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."
- **GBR-CM-17** (bản 15, nội dung theo file 00 §6 – thay bản cũ có import / nợ xấu / quá hạn 3 tháng): At submission and resubmission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount, frozen on the order; (2) the credit check on that total. The order is held when the dealer's credit used (current debt + open orders) including this order reaches or exceeds the credit limit; overdue orders do not hold new orders. The order is still submitted: it is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director, with a snapshot of the order total, credit limit, current debt, open orders, credit used, available credit, overdue count and overdue amount. If the order is not held but the credit used including it reaches the warning level (system parameter, default 80% of the limit), the system only returns the warning CREDIT_WARNING (MSG-CM-33). The credit check never blocks submission. _(Áp dụng: Order submission)_


## Reassign Sales in Charge (AC-04 bản 15; cũ UC-AC-04)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Sales mới: Active, có role Sales, khác Sales hiện tại. Lý do bắt buộc. Đóng phân công cũ và mở phân công mới cùng thời điểm.
> - **Theo DB V11 (16/11):** lý do ≤ 255 (`sales_assignment.reason`). Xem be-missing-for-review.md § G mục 22.
> - Đơn, thanh toán, đề xuất cũ giữ Sales cũ. Còn thanh toán chờ đối chiếu hoặc credit request chờ duyệt → cảnh báo, không chặn.

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to change the Sales in charge of a dealer with a mandatory reason. The current assignment is closed and a new one starts at the same time; earlier orders, payments and credit requests keep their original Sales, and the dealer moves to the new Sales' data scope.

**Tiền điều kiện:** User has logged in with the Accountant role. The dealer has status "Active" or "Pending Approval". User is on the Dealer Detail screen of the dealer (UC-AC-02).

**Luồng chính:**

**Reassign Sales In Charge** User selects "Change Sales in Charge". System displays the Reassign form: Dealer code and name, current Sales in charge and start date (read-only) Number of open orders, pending payments and pending credit requests of the dealer (read-only) New Sales in charge (dropdown listing active users with the Sales role, except the current Sales) (GBR-AC-05) Reason User selects the new Sales and enters the reason. User clicks "Save". System asks for confirmation (MSG-AC-05), and the user confirms. System re-validates on the server: permission, dealer status, new Sales still active with the Sales role, mandatory fields, and that the assignment has not been changed since the form was opened (GBR-CM-03, GBR-AC-05). System saves in one transaction (GBR-AC-05): Ends the current assignment (end date = now) Creates the new assignment (start date = now) System records the change in the Audit Log with the old Sales, new Sales and reason (GBR-AC-13). System shows MSG-AC-07 and returns to the Dealer Detail screen with the updated Sales in charge tab.

**Luồng phụ:**

- **Step 2.1_Dealer has pending items** The dealer has payments pending reconciliation or pending credit requests. System shows warning MSG-AC-34 on the form. Saving is not blocked. Return to step 3. ** ** 
  - **Step 3.1_Cancel** At any step from step 2 to step 4, user clicks "Cancel". If data has been changed, system asks for confirmation (MSG-AC-08). System discards the entered data and returns to the Dealer Detail screen. The use case ends.

**Ngoại lệ:**

- **Step 3.2_Invalid input** The new Sales or the reason is empty: MSG-CM-02. The reason exceeds its maximum length: MSG-CM-08. User corrects the value. Return to step 3. 
  - **Step 4.1_User does not confirm** User closes the MSG-AC-05 dialog. System returns to the form and saves nothing. Return to step 3.

**Hậu điều kiện (trạng thái sau):** The dealer has exactly one current Sales in charge; the previous assignment is kept with its start time, end time and reason (DR-18). Records created before the change keep their original Sales: orders keep their Sales in charge, and payments and credit requests keep the Sales who recorded them. Pending payments and credit requests are still reconciled or decided by the Accountant or Director (GBR-AC-05). From now on, new orders, payments, credit requests and debt follow-up of the dealer belong to the new Sales, and the previous Sales no longer sees the dealer (GBR-CM-23, GBR-AC-05). The Audit Log has recorded the change (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-05**: The new Sales in charge must be an active user with the Sales role and different from the current Sales. Reassignment needs a reason (≤ 500 characters) and ends the current assignment and starts the new one at the same moment. Orders keep the Sales in charge recorded when they were created; payments and credit requests keep the Sales who recorded them. From the change, new orders, payments, credit requests and debt follow-up belong to the new Sales (GBR-CM-23). Rejected or Inactive dealers cannot be reassigned. _(Áp dụng: Sales reassignment)_
- **MSG-AC-05** [Confirmation dialog] khi _Before reassigning the Sales in charge_: "Change the Sales in charge of {dealer} from {old Sales} to {new Sales}? {old Sales} will no longer see this dealer. Existing orders and payments keep their original Sales."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-07** [Toast] khi _Sales in charge changed_: "{new Sales} is now in charge of {dealer}."
- **MSG-AC-34** [Banner (warning)] khi _Reassigning a dealer with pending items_: "{dealer} has {n} payments pending reconciliation and {m} pending credit requests. They keep their original Sales and will still be decided by Accounting."
- **MSG-AC-08** [Confirmation dialog] khi _Leaving a form with unsaved changes_: "Discard your changes? The entered data will be lost."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **DR-18**: Sales assignment history – A dealer has exactly one current Sales assignment (no end time). Assignment periods of a dealer never overlap; ended assignments are kept with their start time, end time and reason.
- **GBR-CM-23**: Order list data scope: a Branch account sees only the orders of its own branch; a Head Office account sees the orders of all branches of its dealer; a Sales sees the orders of the dealers assigned to them. Draft orders are visible only to their creator (GBR-CM-18). _(Áp dụng: Order list, order detail)_


## ~~Import Dealer Debt Balance~~ (cũ UC-AC-05) – ĐÃ BỎ

> ⚠ **UC này đã bỏ** theo bản 15 (công nợ tính theo đơn, không import). Giữ nội dung dưới chỉ để tra cứu, **không code**.
>
> Ghi chú cũ:
> - File công nợ: spec ghi 4 cột; đề xuất nhóm 5 cột (thêm 'Cảnh báo nợ' / Bad debt) [Nhóm, file 02/11]. Lấy cột nợ nào (đã trừ tồn ký gửi hay sổ 131 gồm ký gửi): **chưa biết**. File mẫu có giao dịch tiền mặt TK 1111 – cần hỏi lại cô Thu.

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to import the monthly dealer debt file exported from the accounting software (dealer code, debt at the cut-off date, allowed credit days, debt overdue more than three months). The file is validated as a whole and saved as a new batch only if every row is valid, and the credit status of every dealer is recalculated.

**Tiền điều kiện:** User has logged in with the Accountant role. User has the dealer debt file in the agreed template (GBR-AC-06).

**Luồng chính:**

**Import Dealer Debt Balance** User selects "Import Debt Balance" from the main menu. System displays the Import screen: Last imported cut-off date, imported by and imported at (read-only) Link to download the template Cut-off date (default = last day of the previous month) File selection User enters the cut-off date, selects the file and clicks "Validate". System checks the cut-off date, the file type and size, and the column headers (GBR-AC-06). System checks every row (GBR-AC-06): The dealer code exists and has been verified (DR-23) Debt at cut-off date, allowed credit days and debt overdue more than 3 months are present, numeric and not negative Each dealer code appears only once in the file System displays the preview (GBR-CM-22): Summary: number of dealers in the file, total debt, number of dealers whose credit status changes, and number of dealers that will be Over limit or Overdue > 3 months Table of the dealers whose credit status changes, with a switch to show all rows: dealer code, dealer name, previous and new debt at cut-off date, debt overdue more than 3 months, credit status before and after (GBR-AC-03, GBR-AC-07) . User clicks "Import". System asks for confirmation (MSG-AC-16), and the user confirms. System re-validates the file on the server (GBR-CM-03, GBR-AC-06). System saves in one transaction (DR-17): The import batch: cut-off date, file name, number of rows, importer and import time One debt balance row per dealer in the file System recalculates the credit status of every dealer (JOB-05, GBR-AC-07) and records the import in the Audit Log as one summary entry (GBR-AC-13). System shows MSG-AC-17 and the import result, with the link "View dealers over the limit" (UC-AC-01).

**Luồng phụ:**

- **Step 2.1_Download the template** User clicks the template link. System downloads the empty 4-column template (GBR-AC-06). Return to step 2. . ** ** 
  - **Step 3.1_Cancel** At any step from step 2 to step 7, user clicks "Cancel". System discards the file and saves nothing. The use case ends. 
  - **Step 6.1_Active dealers not in the file** Some active dealers are not in the file. System shows warning MSG-AC-14 with the list of these dealers. Import is not blocked. Their previous debt balance is kept (GBR-AC-06). Return to step 7. 
  - **Step 6.1_Cut-off date already imported** A batch with the same cut-off date already exists. System shows warning MSG-AC-15. If the user continues, the new batch becomes the current balance and the previous batch is kept as history (DR-17). Return to step 7. 
  - **Step 7.1_User does not confirm** User closes the MSG-AC-16 dialog. System returns to the preview and saves nothing. Return to step 6.

**Ngoại lệ:**

- **Step 4.1_Invalid cut-off date** System shows an error under the field: The cut-off date is empty: MSG-CM-02 The cut-off date is in the future or earlier than the last imported cut-off date: MSG-AC-13 (GBR-AC-06) User corrects the date. Return to step 3. 
  - **Step 4.2_Invalid file** System shows an error: The file is not .xlsx or exceeds the size limit: MSG-AC-11 The column headers do not match the template: MSG-AC-12 User selects another file. Return to step 3. 
  - **Step 5.1_Rows with errors** System shows MSG-CM-19 and the list of errors by row number: unknown or unverified dealer code, empty value, non-numeric value, negative value, duplicate dealer code (GBR-AC-06). User can download the error list. Nothing is imported (GBR-AC-06). User fixes the file or verifies the dealer codes (UC-AC-16). Return to step 3. 
  - **Step 9.1_System error** The batch cannot be saved. System rolls back the transaction, shows MSG-AC-10 and saves nothing. User can retry. Return to step 7.

**Hậu điều kiện (trạng thái sau):** A new import batch with one debt balance row per dealer in the file is saved; previous batches are kept (DR-17). Dealers marked "Nợ xấu" are shown as "Bad debt"; their new orders are held The current debt, available credit and credit status of every dealer are recalculated (GBR-AC-03, GBR-AC-07). Orders dispatched before the cut-off date are now counted in the imported balance and are not counted twice. Dealers with remaining debt overdue more than 3 months are shown as "Overdue > 3 months"; their new orders are submitted with the flag "On Hold – Credit" and need a credit request decision (GBR-CM-17, GBR-AC-07). The Audit Log has recorded the import (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-06**: The debt file is .xlsx, ≤ 5 MB, first sheet, one header row and five columns: Dealer code, Debt at cut-off date (VND), Allowed credit days, Debt overdue more than 3 months (VND), Debt warning. Columns 1–4 are required, numeric and ≥ 0. Debt warning is optional; when filled it must be "Nợ vượt hạn" or "Nợ xấu". Every value is required, numeric and ≥ 0; each dealer code must exist, be verified and appear once. The cut-off date is required, not in the future and not earlier than the last imported cut-off date. The import is all-or-nothing. Active dealers missing from the file keep their previous balance. _(Áp dụng: Debt import)_
- **DR-23**: Dealer code – Each dealer has one code, unique system-wide, with code status "To verify" (provisional) or "Verified". Only verified codes are matched by the debt import.
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **MSG-AC-16** [Confirmation dialog] khi _Before importing debt balances_: "Import the debt balances at {date} for {n} dealers? The credit status of all dealers will be recalculated."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **DR-17**: Debt import batch – Each debt import creates one batch (cut-off date, file name, number of rows, importer, import time) and one balance row per dealer in the file. Batches are never overwritten or deleted; the dealer's current imported balance is the row of its latest batch (latest cut-off date, then latest import time).
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-17** [Toast] khi _Debt import completed_: "Debt balances at {date} imported for {n} dealers: {x} over the credit limit, {y} with debt overdue more than 3 months."
- **MSG-AC-14** [Banner (warning)] khi _Active dealers missing from the debt file_: "{n} active dealers are not in the file. Their previous debt balance will be kept."
- **MSG-AC-15** [Banner (warning)] khi _Cut-off date already imported_: "Debt balances at {date} were already imported on {import time} by {user}. This import will replace them as the current balances."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-AC-13** [In red, under the field] khi _Invalid cut-off date_: "The cut-off date cannot be in the future or earlier than the last imported cut-off date ({date})."
- **MSG-AC-11** [In red, under the file field] khi _Wrong file type or size_: "Only .xlsx files up to 5 MB are accepted."
- **MSG-AC-12** [Banner (error)] khi _File does not match the debt template_: "The file does not match the debt balance template. Required columns: Dealer code, Debt at cut-off date, Allowed credit days, Debt overdue more than 3 months."
- **MSG-CM-19** [Banner (error)] khi _Import file has errors_: "{n} rows contain errors. Fix the file and validate again."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."
- **GBR-CM-17** (bản 15, nội dung theo file 00 §6 – thay bản cũ có import / nợ xấu / quá hạn 3 tháng): At submission and resubmission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount, frozen on the order; (2) the credit check on that total. The order is held when the dealer's credit used (current debt + open orders) including this order reaches or exceeds the credit limit; overdue orders do not hold new orders. The order is still submitted: it is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director, with a snapshot of the order total, credit limit, current debt, open orders, credit used, available credit, overdue count and overdue amount. If the order is not held but the credit used including it reaches the warning level (system parameter, default 80% of the limit), the system only returns the warning CREDIT_WARNING (MSG-CM-33). The credit check never blocks submission. _(Áp dụng: Order submission)_


## View Credit Request List (AC-05 bản 15; cũ UC-AC-06)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Dùng chung Kế toán + Giám đốc. Hai loại: "Release held order" (tự tạo khi đơn bị On Hold – Credit) và "Raise credit limit" (Sales đề xuất; // PENDING: UC-SL-12 vẫn ghi tier).
> - Mặc định Pending, cũ nhất trước; đếm số chờ theo loại; đại lý có đơn quá hạn gắn tag "Overdue".

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant and the Director to view in one list the orders held for credit and the credit limit increases proposed by Sales, by default the pending requests oldest first, and to search and filter them by type, status, dealer, Sales and request date.

**Tiền điều kiện:** User has logged in with the Accountant or Director role.

**Luồng chính:**

**View Credit Request List** User selects "Credit Requests" from the main menu. System loads all credit requests (GBR-AC-08). Default view (GBR-CM-21): Status = Pending Sorted by request date, oldest first 20 rows per page System displays the list (GBR-CM-22). Each row shows: request code, type (Release held order / Raise credit limit), dealer code and name, Sales, amount (order amount for a release, proposed limit for a raise), requested at, waiting time and status. Requests of dealers with debt overdue more than 3 months show the tag "Overdue > 3 months" (GBR-AC-07). Above the list, the system shows the number of pending requests by type. User enters a search keyword (request code, order code, dealer code or name) and/or selects filters: Type Status (Pending, Approved, Rejected, Closed) Sales in charge Requested date from – to User clicks "Search". System validates the filters, reloads the list from page 1 and updates the summary. User may sort by a column or move between pages (GBR-CM-21). User selects a request. System opens the Credit Request Detail screen (UC-AC-07).

**Luồng phụ:**

- **Step 1.1_Open from the Dealer Detail screen** User clicks "View Credit Requests" on the Dealer Detail screen (UC-AC-02). System displays the list filtered by that dealer, all statuses. Return to step 3. 
  - **Step 3.1_No request found** System shows MSG-CM-01 in the list area. The summary shows 0. User changes the keyword or filters. Return to step 4. 
  - **Step 4.1_Clear filters** User clicks "Clear filters". System resets the keyword and filters to the default view. Return to step 2.

**Ngoại lệ:**

- **Step 2.1_Data cannot be loaded** System shows MSG-CM-40 and an empty list. User can reload the page. Return to step 2. 
  - **Step 5.1_Invalid filter** The "from" date is later than the "to" date: MSG-CM-39. The keyword exceeds the maximum length: MSG-CM-08. User corrects the filter. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The list shows the credit requests matching the criteria. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-AC-08**: A credit request of type "Release held order" is created automatically when an order is held "On Hold – Credit"; Sales may add a proposal note. Sales create "Raise credit limit" requests for their dealers (UC-SL-12). An order has at most one pending request and a dealer at most one pending raise request. The Accountant or Director decides a pending request; the first decision is final. Rejecting needs a reason (≤ 500 characters). Approving a release removes the credit hold and the order stays Pending for CS/Lab unless another hold remains (GBR-CM-20); rejecting it sets the order to Rejected. Approving a raise sets the dealer's limit to the approved amount. A request whose order is cancelled or recalled becomes Closed. _(Áp dụng: Credit requests)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


## View Credit Request Detail (AC-06 bản 15; cũ UC-AC-07)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Số tín dụng 2 cột "Lúc tạo" / "Hiện tại", đơn bị giữ hoặc hạn mức đề xuất, 5 request gần nhất của đại lý.

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant and the Director to view a credit request with the dealer's credit figures at request time and now, the held order or the proposed limit, the Sales proposal and the dealer's recent requests, before deciding it.

**Tiền điều kiện:** User has logged in with the Accountant or Director role. The credit request exists.

**Luồng chính:**

**View Credit Request Detail** User selects a request on the Credit Request List screen (UC-AC-06). System displays the Credit Request Detail screen (GBR-CM-22): Request: request code, type, status, requested by, requested at, Sales proposal note and attachments Dealer credit in two columns, "When requested" and "Now": credit limit, current debt, available credit, % of the limit used and remaining debt overdue more than 3 months; payments pending reconciliation are shown separately (GBR-AC-03, GBR-AC-07, DR-21) Release type: order code, branch, order date, wholesale total, number of pairs and a link to the order detail Raise type: current credit limit and proposed credit limit The last 5 credit requests of this dealer with their decisions User reviews the information. The use case ends.

**Luồng phụ:**

- **Step 2.1_Request already decided** The request is "Approved", "Rejected" or "Closed". System displays the screen in read-only mode with the decision, decider, decision time and note or reason. "Approve" and "Reject" are hidden. Return to step 3. ** ** 
  - **Step 2.2_Open the held order** User clicks the order code. System opens the order detail screen in read-only mode. Return to step 3. 
  - **Step 3.1_Decide the request** The request is "Pending". User clicks "Approve" or "Reject". System starts UC-AC-08. The use case ends.

**Ngoại lệ:**

- **Step 2.3_Request not found** System shows MSG-CM-24 and returns to the Credit Request List. The use case ends. 
  - **Step 2.4_Data cannot be loaded** System shows MSG-CM-40. User can reload the page. Return to step 2.

**Hậu điều kiện (trạng thái sau):** The credit request and the dealer's credit figures are displayed. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **DR-21**: Credit request – Type is "Release held order" (linked to one order) or "Raise credit limit" (with the proposed limit). Status is Pending, Approved, Rejected or Closed. The credit figures at request time are stored with the request. A decided request stores the decider, decision time and note or reason and is never changed afterwards. An order has at most one pending request; a dealer has at most one pending raise request.
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## Review Credit Request (AC-07 bản 15; cũ UC-AC-08)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Vượt hạn mức vẫn gửi được, đơn Pending + cờ **On Hold – Credit**; Kế toán hoặc Giám đốc duyệt. **Bỏ** nhánh nợ quá 3 tháng / nợ xấu. Cờ Credit và Discount độc lập; hết cờ thì đơn vào hàng chờ CS.
> - Approve – Release: bỏ cờ Credit; còn cờ Discount thì báo "vẫn chờ duyệt chiết khấu". Approve – Raise: đặt hạn mức được duyệt (sửa được, mặc định = số đề xuất).
> - Reject: lý do bắt buộc (≤ 500). Release → đơn Rejected; approval request chiết khấu đang chờ của đơn → Closed.
> - Quyết định lần đầu là cuối cùng (409 nếu đã có người quyết). Đơn bị huỷ / thu hồi / trả về → request Closed.

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant or the Director to approve or reject a pending credit request. Approving releases the held order to the CS/Lab queue or sets the dealer's new credit limit; rejecting requires a reason and rejects the held order. The first decision is final and is recorded with the decider and time.

**Tiền điều kiện:** User has logged in with the Accountant or Director role. The credit request has status "Pending". User is on the Credit Request Detail screen (UC-AC-07).

**Luồng chính:**

**Review Credit Request** User clicks "Approve". System displays the Approve dialog: Release type: order code and order amount (read-only), decision note Raise type: approved credit limit (filled with the proposed limit), decision note User checks or changes the values. System validates each field as it is entered (GBR-AC-04, GBR-AC-08). User clicks "Confirm". System asks for confirmation (MSG-AC-18), and the user confirms. System re-validates on the server: permission, request still "Pending", the order still carries the flag "On Hold – Credit" (release type) and the approved limit (raise type) (GBR-CM-03, GBR-AC-04, GBR-AC-08). System saves in one transaction (GBR-AC-08): Release type: the flag "On Hold – Credit" is removed and the order (status Pending) enters the CS/Lab queue (GBR-CM-20) Raise type: the dealer's credit limit = approved limit, and its credit status is recalculated (GBR-AC-07) The request: status "Approved", decided by, decided at and the note System records the decision in the Audit Log (GBR-AC-13). System shows MSG-AC-20 and returns to the Credit Request List with the default view.

**Luồng phụ:**

- **Step 1.1_Reject the request** User clicks "Reject". System displays the Reject dialog with a mandatory reason (GBR-AC-08). If the order also has a pending discount approval request, that request becomes "Closed" (GBR-CM-20) User enters the reason and clicks "Confirm". System asks for confirmation (MSG-AC-19), and the user confirms. System re-validates as in step 5 and saves in one transaction: Release type: the order status = "Rejected" with the reason Raise type: the credit limit is not changed The request: status "Rejected", decided by, decided at and the reason The flow continues at step 7. 
  - **Step 2.1_Dealer has debt overdue more than 3 months** Release type: the dealer still has remaining debt overdue more than 3 months or is marked as bad debt. (GBR-AC-07). System shows warning MSG-AC-23 in the dialog, and the decision note becomes mandatory. Return to step 3. 
  - **Step 4.1_User does not confirm** User closes the MSG-AC-18 or MSG-AC-19 dialog. System returns to the dialog and saves nothing. Return to step 3. 
  - **Step 6.1_Order also waiting for discount approval** The order also carries the flag "On Hold – Discount" (GBR-CM-19, GBR-CM-20). The request is approved, but the order stays on hold until the Director approves the discount (UC-DR-08). System shows MSG-AC-21 instead of MSG-AC-20. Return to step 7.

**Ngoại lệ:**

- **Step 3.1_Invalid input** System shows an error under the invalid field: The approved credit limit, the reject reason or a mandatory decision note is empty: MSG-CM-02 The approved credit limit is not a whole number: MSG-CM-03 The approved credit limit is out of range: MSG-CM-04 (GBR-AC-04) The note or reason exceeds its maximum length: MSG-CM-08 User corrects the value. Return to step 3. 
  - **Step 5.1_Request already decided** Since the screen was opened, the request was decided by another user (Accountant or Director). System shows MSG-AC-22. Nothing is saved. System reloads the request in read-only mode. The use case ends. 
  - **Step 5.2_Order no longer on hold** The order was cancelled, recalled or returned for clarification since the request was created. System sets the request to "Closed" and shows MSG-AC-24. The use case ends. 
  - **Step 6.2_System error** The decision cannot be saved. System rolls back the transaction, shows MSG-AC-10 and saves nothing. User can retry from step 4.

**Hậu điều kiện (trạng thái sau):** The request is "Approved" or "Rejected" with the decider, time and note or reason; it can no longer be changed (GBR-AC-08). Release approved: the order is in the CS/Lab queue, unless it is still waiting for discount approval (GBR-CM-20). Release rejected: the order is "Rejected". Raise approved: the dealer's credit limit and credit status are updated. The Audit Log has recorded the decision (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-04**: A credit limit is a whole VND number from 0 to 999,999,999,999 and is changed only for an Active dealer, with a reason (≤ 500 characters). A limit lower than the current debt is allowed with a warning. A new limit applies to orders submitted afterwards; orders already submitted or "On Hold – Credit" are not changed and are released only through a credit request decision. _(Áp dụng: Credit limit update, raise-limit approval)_
- **GBR-AC-08**: A credit request of type "Release held order" is created automatically when an order is held "On Hold – Credit"; Sales may add a proposal note. Sales create "Raise credit limit" requests for their dealers (UC-SL-12). An order has at most one pending request and a dealer at most one pending raise request. The Accountant or Director decides a pending request; the first decision is final. Rejecting needs a reason (≤ 500 characters). Approving a release removes the credit hold and the order stays Pending for CS/Lab unless another hold remains (GBR-CM-20); rejecting it sets the order to Rejected. Approving a raise sets the dealer's limit to the approved amount. A request whose order is cancelled or recalled becomes Closed. _(Áp dụng: Credit requests)_
- **MSG-AC-18** [Confirmation dialog] khi _Before approving a credit request_: "Approve request {code}? {Order {order code} will be released to the factory. / The credit limit of {dealer} will be set to {amount} VND.}"
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-20**: The hold flags are set at submission (GBR-CM-17, GBR-CM-19) and are removed by different deciders. "On Hold – Discount" is removed by the Director (UC-DR-08). "On Hold – Credit" is removed by the Accountant or the Director (UC-AC-08). The two decisions are independent: neither waits for the other, and they can be given in either order. The order enters the CS/Lab queue only when no hold flag remains. CS/Lab and the Lab Leader never decide holds. When one request is rejected, the other pending request of the same order becomes "Closed". A rejected credit request sets the order to "Rejected". A rejected discount request sets the order to "Returned for Clarification". When the Sales resubmits, GBR-CM-19 and GBR-CM-17 run again on the new total, and new requests are created if needed. _(Áp dụng: Order lifecycle)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-20** [Toast] khi _Credit request decided_: "Request {code} has been {approved / rejected}."
- **MSG-AC-19** [Confirmation dialog] khi _Before rejecting a credit request_: "Reject request {code}? {Order {order code} will be rejected. / The credit limit stays at {amount} VND.} This cannot be undone."
- **MSG-AC-23** [Banner (warning)] khi _Releasing an order of a dealer with debt overdue more than 3 months_: "{dealer} still has {amount} VND of debt overdue more than 3 months / is marked as bad debt. Please enter a decision note before approving."
- **GBR-CM-19**: A Sales discount up to the permitted maximum (system parameter, default 65%) is accepted automatically. A higher discount requires a reason; the order is submitted with the flag "On Hold – Discount" and an approval request is created for the Director (GBR-DR-09). _(Áp dụng: Pricing (Sales))_
- **DR-08**: Soft delete – Orders, JOBs, stage logs, QC records, shipments and master data are never physically deleted; cancel/deactivate keeps history and the actor/reason.
- **MSG-AC-21** [Toast] khi _Credit approved but order still on hold for discount_: "Request {code} has been approved. Order {order code} is still waiting for discount approval."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-04** [In red, under the field] khi _Value out of range_: "{field} must be between {min} and {max}."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-AC-22** [Banner (error)] khi _Request or payment already decided_: "This {object} has already been {status} by {user} at {time}."
- **MSG-AC-24** [Banner (error)] khi _Held order no longer on hold_: "Order {order code} is no longer on hold ({status}). The request has been closed."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."


## View Payment Request List (AC-08 bản 15; cũ UC-AC-09 View Payment Transaction List)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Tên Payment Request / Transaction chưa chốt // PENDING. Trạng thái: Waiting for evidence → Evidence submitted → Confirmed / Rejected; Cancelled (Sales).
> - Kế toán xử lý request Evidence submitted. Mặc định cũ nhất trước, có tổng số lượng + số tiền theo trạng thái. Không lọc phương thức (chỉ chuyển khoản).

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to view the payments recorded by Sales for all dealers, by default the pending ones oldest first, to search and filter them by dealer, Sales, status, method and payment date, and to see the number and total amount by status.

**Tiền điều kiện:** User has logged in with the Accountant role.

**Luồng chính:**

**View Payment Transaction List** User selects "Payment Transactions" from the main menu. System loads the payment transactions of all dealers (GBR-AC-01). Default view (GBR-AC-10, GBR-CM-21): Status = Pending Sorted by payment date, oldest first 20 rows per page System displays the list (GBR-CM-22). Each row shows: transaction code, dealer code and name, amount, payment method, payment date, recorded by (Sales) and status. Above the list, the system shows the number of transactions and the total amount by status; clicking a status applies that filter (GBR-AC-10). User enters a search keyword (transaction code, bank reference number, dealer code or name) and/or selects filters (GBR-AC-10): Dealer Sales (recorded by) Status (Pending, Confirmed, Rejected) Payment method Payment date from – to User clicks "Search". System validates the filters, reloads the list from page 1 and updates the summary. User may sort by a column or move between pages (GBR-CM-21). User selects a transaction. System opens the Payment Transaction Detail screen (UC-AC-10).

**Luồng phụ:**

- **Step 1.1_Open from the Dealer Detail screen** User selects "View Payments" on a dealer's Dealer Detail screen (UC-AC-02). System displays the list filtered by that dealer, all statuses and all payment dates. Return to step 3. ** ** 
  - **Step 3.1_No transaction found** System shows MSG-CM-01 in the list area. The summary shows 0. User changes the keyword or filters. Return to step 4. 
  - **Step 4.1_Clear filters** User clicks "Clear filters". System resets the keyword and filters to the default view. Return to step 2. 
  - **Step 6.1_Export the list** User clicks "Export Excel". System starts UC-AC-12. The use case ends.

**Ngoại lệ:**

- **Step 2.1_Data cannot be loaded** System shows MSG-CM-40 and an empty list. User can reload the page. Return to step 2. 
  - **Step 5.1_Invalid filter** The "from" date is later than the "to" date: MSG-CM-39. The keyword exceeds the maximum length: MSG-CM-08. User corrects the filter. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The list shows the payment transactions matching the criteria with totals by status. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-AC-01**: The Accountant sees all dealers, payment transactions and credit requests, including dealer commercial and debt data. The Accountant does not create, edit or submit RX orders. _(Áp dụng: Dealer, payment, credit screens)_
- **GBR-AC-10**: The default payment list for the Accountant shows Pending transactions of all dealers sorted by payment date, oldest first. The keyword matches transaction code, bank reference number, dealer code or name (partial, case-insensitive, ≤ 100 characters). Filters: dealer, Sales, status, payment method, payment date from – to; all combined (AND). The summary shows the number and total amount of the filtered transactions by status. _(Áp dụng: Payment list)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


## View Payment Request Detail (AC-09 bản 15; cũ UC-AC-10 View Payment Transaction Detail)

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to view a payment transaction with its amount, method, dates, bank reference, proof, dealer debt snapshot, status and change history, in order to check it against the bank statement or cash fund.

**Tiền điều kiện:** User has logged in with the Accountant role. The payment transaction exists.

**Luồng chính:**

**View Payment Transaction Detail** User selects a transaction on the Payment Transaction List screen (UC-AC-09). System displays the Payment Transaction Detail screen (GBR-CM-22): Transaction: transaction code, dealer code and name, amount and amount in words, payment method, payment date, payer name, bank reference number, transfer content and note Proof: the attached file, which the user can view or download Debt: dealer debt when the payment was recorded, and current debt (GBR-AC-03) Status: status, recorded by and recorded at, decided by, decided at, actual receipt date and reason (if any) History: changes made to the transaction (GBR-AC-13) User reviews the information. The use case ends.

**Luồng phụ:**

- **Step 2.1_No proof attached** System shows "No proof attached" in the Proof section. Return to step 3. ** ** 
  - **Step 2.2_Transaction already decided** The transaction is Confirmed or Rejected. System displays the screen in read-only mode; "Confirm" and "Reject" are hidden (GBR-AC-09). Return to step 3. 
  - **Step 3.1_Reconcile the transaction** The transaction is "Pending" and was not recorded by the user. User clicks "Confirm" or "Reject". System starts UC-AC-11. The use case ends.

**Ngoại lệ:**

- **Step 2.3_Transaction not found** System shows MSG-CM-24 and returns to the Payment Transaction List. The use case ends. 
  - **Step 2.4_Data or proof cannot be loaded** System shows MSG-CM-40. User can reload the page. Return to step 2.

**Hậu điều kiện (trạng thái sau):** The payment transaction is displayed with its proof and history. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **GBR-AC-09**: A payment transaction is Pending until the Accountant confirms or rejects it. The person who recorded a payment cannot confirm or reject it. Confirming requires the actual receipt date (not later than today) and, for bank transfers, the bank reference number, which must not belong to another confirmed transaction. A confirmed payment is locked and reduces the dealer's total debt from its actual receipt date, without allocation to orders; if that date is on or before the last cut-off date, it is already in the imported balance. A rejected payment needs a reason (≤ 500 characters) and does not change the debt. _(Áp dụng: Payment reconciliation)_
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## Reconcile Payment Request (AC-10 bản 15; cũ UC-AC-11 Reconcile Payment Transaction)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - **100% chuyển khoản** [DN: cô Thu 06/11] – bỏ 'cash fund'.
> - Confirm: ngày nhận thực tế (≤ hôm nay), số tiền thực nhận (mặc định = số yêu cầu), mã tham chiếu ngân hàng (bắt buộc, không trùng request đã confirm khác), ghi chú; dialog xem trước phân bổ.
> - Sau confirm: khoá request; **phân bổ FIFO** vào đơn đã giao còn nợ (giao sớm nhất trước), dư thành trả trước; tính lại công nợ / credit status. Đơn quá hạn trả đủ thì hết cảnh báo; đại lý về trong hạn mức thì **tự gỡ** đơn On Hold – Credit, cũ nhất trước, dừng ở đơn đầu tiên không vừa (GBR-AC-16, Report 3 v1.7; MSG-AC-42).
> - Reject: lý do bắt buộc (≤ 500), không đổi nợ. Người nộp chứng từ không được tự confirm / reject. Bỏ Step 4.1 (ngày nhận trước cut-off, MSG-AC-40).
> - **Theo Report 3 v1.6:** FIFO theo mốc giao sớm nhất (trùng mốc: mã đơn nhỏ nhất); lý do từ chối ≤ 255; không có cột ghi chú xác nhận (PENDING); mã tham chiếu điền sẵn mã Sales đã khai. Xem be-missing-for-review.md § G mục 20.

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to confirm a pending payment after checking it against the bank statement or cash fund, or to reject it with a mandatory reason. A confirmed payment is locked and reduces the dealer's total debt from its actual receipt date; the person who recorded a payment cannot reconcile it.

**Tiền điều kiện:** User has logged in with the Accountant role. The payment transaction has status "Pending" and was recorded by another user (GBR-AC-09). User is on the Payment Transaction Detail screen (UC-AC-10).

**Luồng chính:**

**Reconcile Payment Transaction** User checks the transaction against the bank statement or cash fund outside the system. User clicks "Confirm". System displays the Confirm dialog (GBR-AC-09): Amount (read-only) Actual receipt date (default = payment date) Bank reference number (required when the method is Bank transfer; filled with the value recorded by Sales) Reconciliation note (optional) User checks or enters the values. System validates each field as it is entered (GBR-AC-09). User clicks "Confirm". System asks for confirmation (MSG-AC-25), and the user confirms. System re-validates on the server: permission, transaction still Pending and unchanged since the screen was opened, user is not the person who recorded it, bank reference number not used by another confirmed transaction (GBR-CM-03, GBR-AC-09). System saves in one transaction (GBR-AC-09): Status = "Confirmed", confirmed by, confirmed at, actual receipt date, bank reference number and note The transaction is locked; Sales can no longer edit or delete it System recalculates the dealer's current debt and credit status; the payment counts from its actual receipt date (GBR-AC-03, GBR-AC-07). System records the decision in the Audit Log (GBR-AC-13). System shows MSG-AC-27 and returns to the Payment Transaction List with the default view.

**Luồng phụ:**

- **Step 2.1_Reject the transaction** The amount, date or reference does not match the bank statement or cash fund. User clicks "Reject". System displays the Reject dialog with a mandatory reason (GBR-AC-09). User enters the reason and clicks "Confirm". System asks for confirmation (MSG-AC-26), and the user confirms. System re-validates as in step 6 and saves: status = "Rejected", rejected by, rejected at and the reason. The dealer's debt is not changed. The flow continues at step 9. ** ** 
  - **Step 4.1_Receipt date on or before the last cut-off date** The actual receipt date is on or before the last imported cut-off date. System shows warning MSG-AC-40. Saving is not blocked. The confirmed payment will not reduce the current debt, because it is already included in the imported balance (GBR-AC-03). Return to step 5. 
  - **Step 5.1_User does not confirm** User closes the MSG-AC-25 or MSG-AC-26 dialog. System returns to the dialog and saves nothing. Return to step 4. 
  - **Step 8.1_Held orders released** (theo Report 3 v1.7 / GBR-AC-16; thay bản cũ "Dealer back within the credit limit" + MSG-AC-29) After the recalculation, held-for-credit orders of the dealer are released oldest first while credit used stays below the limit; their pending release requests are closed by the system. System shows MSG-AC-42 (released order codes) together with MSG-AC-27. Return to step 9. 
  - **Step 8.2_Overdue debt covered** After the recalculation, the remaining debt overdue more than 3 months is 0 (GBR-AC-07). System shows information MSG-AC-33 together with MSG-AC-27; new orders of the dealer are no longer held for overdue debt. Return to step 9.

**Ngoại lệ:**

- **Step 4.2_Invalid input** A required field is empty (actual receipt date, bank reference number for bank transfer, reject reason): MSG-CM-02. The actual receipt date is later than today: MSG-CM-04. The bank reference number, note or reason exceeds its maximum length: MSG-CM-08. User corrects the value. Return to step 4. 
  - **Step 6.1_User recorded the transaction** The user is the person who recorded the payment (GBR-AC-09). The server rejects the request with MSG-AC-28. Nothing is saved. The use case ends. 
  - **Step 6.2_Transaction changed or already decided** Since the screen was opened, the transaction was edited or deleted by Sales, or decided by another Accountant. System shows MSG-AC-22 (or MSG-AC-09 if it was edited). Nothing is saved. System reloads the transaction. Return to step 1. 
  - **Step 6.3_Bank reference number already used** The bank reference number already belongs to another confirmed transaction (GBR-AC-09). System shows MSG-CM-16 under the field and blocks saving. User checks the transaction again or rejects it. Return to step 4. 
  - **Step 7.1_System error** The decision cannot be saved. System rolls back the transaction, shows MSG-AC-10 and saves nothing. User can retry from step 5.

**Hậu điều kiện (trạng thái sau):** Confirmed: the transaction is locked, the amount is deducted from the dealer's total debt (not allocated to individual orders) and the credit status is recalculated (GBR-AC-03, GBR-AC-09). Rejected: the transaction is closed with the reason; the dealer's debt is not changed; Sales sees the reason and records a new payment if needed (GBR-AC-09). The transaction is never hard-deleted (DR-19). The Audit Log has recorded the decision (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-09**: A payment transaction is Pending until the Accountant confirms or rejects it. The person who recorded a payment cannot confirm or reject it. Confirming requires the actual receipt date (not later than today) and, for bank transfers, the bank reference number, which must not belong to another confirmed transaction. A confirmed payment is locked and reduces the dealer's total debt from its actual receipt date, without allocation to orders; if that date is on or before the last cut-off date, it is already in the imported balance. A rejected payment needs a reason (≤ 500 characters) and does not change the debt. _(Áp dụng: Payment reconciliation)_
- **MSG-AC-25** [Confirmation dialog] khi _Before confirming a payment_: "Confirm payment {code} of {amount} VND? It will be deducted from the debt of {dealer} and can no longer be edited."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-27** [Toast] khi _Payment decided_: "Payment {code} has been {confirmed / rejected}."
- **MSG-AC-26** [Confirmation dialog] khi _Before rejecting a payment_: "Reject payment {code}? The Sales will see your reason and must record a new payment if needed."
- **MSG-AC-40** [Banner (warning)] khi _Payment received on or before the last cut-off date_: "The receipt date is on or before the last debt cut-off date ({date}). This payment is already included in the imported balance and will not reduce the current debt again."
- **MSG-AC-29** [Banner (info)] khi _Dealer back within the limit with held orders_: "{dealer} is now within the credit limit. Its orders on hold still need a decision in Credit Requests."
- **MSG-AC-33** [Banner (info)] khi _Overdue debt covered by confirmed payments_: "The debt overdue more than 3 months of {dealer} has been covered. New orders of this dealer are no longer held for overdue debt."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-04** [In red, under the field] khi _Value out of range_: "{field} must be between {min} and {max}."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-AC-28** [Toast (error)] khi _User tries to decide their own payment_: "You recorded this payment, so you cannot confirm or reject it."
- **MSG-AC-22** [Banner (error)] khi _Request or payment already decided_: "This {object} has already been {status} by {user} at {time}."
- **MSG-AC-09** [Banner (error)] khi _Record changed by another user_: "This record was changed by {user} at {time}. Please reload to see the latest data."
- **MSG-CM-16** [In red, under the field] khi _Duplicate unique value_: "{field} “{value}” already exists."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."
- **DR-19**: Payment transaction – Amount is a whole VND number greater than 0. Status is Pending, Confirmed or Rejected. A decided transaction stores the decider and decision time, and the decider differs from the recorder; a Confirmed transaction stores its actual receipt date; a Rejected transaction stores the reason. A confirmed bank reference number is unique. Transactions are never hard-deleted.


## Export Payment Requests (AC-11 bản 15; cũ UC-AC-12 Export Payment Transactions)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Excel theo bộ lọc (mọi trang, tối đa 10.000 dòng), kèm phân bổ. Export do server làm (GBR-AC-11/12); FE mock tạo file tạm // PENDING(BE export).

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to export all payment transactions matching the current filters to an Excel file for reconciliation with the accounting software and the bank statement. The export is recorded in the audit log.

**Tiền điều kiện:** User has logged in with the Accountant role. User is on the Payment Transaction List screen (UC-AC-09).

**Luồng chính:**

**Export Payment Transactions** User sets the keyword and filters on the Payment Transaction List (UC-AC-09). User clicks "Export Excel". System counts the transactions matching the current keyword and filters (all pages) and checks the export limit (GBR-AC-11). System creates the .xlsx file (GBR-AC-11): Header: exported by, exported at and the filters used One row per transaction: transaction code, dealer code, dealer name, Sales, amount, payment method, payment date, actual receipt date, bank reference number, transfer content, status, decided by, decided at and reason Totals by status System records the export in the Audit Log (GBR-AC-13). The browser downloads the file.

**Luồng phụ:**

None

**Ngoại lệ:**

- **Step 3.1_No data to export** No transaction matches the filters. System shows MSG-AC-30. No file is created. The use case ends. 
  - **Step 3.2_Too many rows** The number of transactions exceeds the export limit (GBR-AC-11). System shows MSG-AC-31. No file is created. User narrows the filters. Return to step 1. 
  - **Step 4.1_File cannot be created** System shows MSG-AC-32. No file is downloaded. User can retry from step 2.

**Hậu điều kiện (trạng thái sau):** An Excel file with the filtered payment transactions is downloaded; amounts are numbers and dates are DD/MM/YYYY (GBR-CM-22, GBR-AC-11). No payment data is changed. The Audit Log has recorded the export (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-11**: The payment export contains all transactions matching the current keyword and filters (not only the current page), up to 10,000 rows. File name: IPOMS_Payments_YYYYMMDD_HHmm.xlsx. Amounts are exported as numbers and dates as DD/MM/YYYY. _(Áp dụng: Payment export)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-30** [Toast (error)] khi _Nothing to export_: "There is no data to export for the selected filters."
- **MSG-AC-31** [Toast (error)] khi _Export over the row limit_: "The export is limited to {max} rows. Please narrow the filters."
- **MSG-AC-32** [Toast (error)] khi _Export file cannot be created_: "The file could not be created. Please try again."
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_


## Export Production Statistics (AC-12 bản 15; cũ UC-AC-13)

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - 2 sheet Summary / Details, tối đa 50.000 dòng. Dùng chung Kế toán + Giám đốc.
> - Mục đích 'payroll and KPI evaluation': chấm điểm KPI là Backlog (UC-LL-09); chỉ xuất thống kê.

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant and the Director to export the production statistics being viewed, for the selected period and comparison period and with their source records, to an Excel file used for payroll and KPI evaluation. The export is recorded in the audit log.

**Tiền điều kiện:** User has logged in with the Accountant or Director role. User is on the Production Statistics screen with a result displayed (UC-AC-14).

**Luồng chính:**

**Export Production Statistics** User clicks "Export Excel". System checks that there is data for the current filters and that the number of source records is within the export limit (GBR-AC-12). System creates the .xlsx file (GBR-AC-12): Header: exported by, exported at, period, comparison period and filters Sheet "Summary": one row per employee and main stage, with the period value, comparison value, difference and % change of each figure Sheet "Details": one row per stage record: JOB number, order code, stage, employee, finish time, quantity, Remake flag and QC result System records the export in the Audit Log (GBR-AC-13). The browser downloads the file.

**Luồng phụ:**

None

**Ngoại lệ:**

- **Step 2.1_No data to export** System shows MSG-AC-30. No file is created. The use case ends. 
  - **Step 2.2_Too many rows** The number of source records exceeds the export limit (GBR-AC-12). System shows MSG-AC-31. No file is created. User selects a shorter period on the Production Statistics screen. The use case ends. 
  - **Step 6.1_File cannot be created** System shows MSG-AC-32. No file is downloaded. User can retry. Return to step 1.

**Hậu điều kiện (trạng thái sau):** An Excel file with the summary and the source records is downloaded; numbers are exported as numbers and dates as DD/MM/YYYY (GBR-CM-22, GBR-AC-12). No production data is changed. The Audit Log has recorded the export (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-12**: Production statistics are calculated per employee and main production stage from recorded stage and QC data, in the output unit of the stage (lenses or batches). Remake is counted separately and never as output. First-pass QC yield = lenses passing QC at the first inspection / lenses inspected. Periods: day, week, month, quarter, year or custom range; comparison: previous period or same period last year. Each figure shows the period value, comparison value, difference and % change; a comparison value of 0 is shown as "New". The export keeps all these columns and the source records, up to 50,000 source rows. _(Áp dụng: Production statistics)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-30** [Toast (error)] khi _Nothing to export_: "There is no data to export for the selected filters."
- **MSG-AC-31** [Toast (error)] khi _Export over the row limit_: "The export is limited to {max} rows. Please narrow the filters."
- **MSG-AC-32** [Toast (error)] khi _Export file cannot be created_: "The file could not be created. Please try again."
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_


## View Production Statistics (AC-13 bản 15; cũ UC-AC-14)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Theo nhân viên × công đoạn chính: sản lượng (đơn vị của công đoạn: tròng hoặc mẻ), số Remake (riêng, không cộng sản lượng), tỷ lệ đạt QC lần đầu, thời gian thực tế so với định mức, số lần quét quá nhanh.
> - Kỳ: ngày / tuần / tháng / quý / năm / tùy chọn; so với kỳ trước hoặc cùng kỳ năm trước; so sánh = 0 hiện "New". Drill-down tới JOB.

**Actor chính:** Accountant Director

**Actor phụ:** None

**Mô tả:** Allows the Accountant and the Director to view output, Remake quantity, first-pass QC yield and time against standard per employee and main production stage for a selected period, compared with a previous period, and to drill down to the source JOBs and stage records.

**Tiền điều kiện:** User has logged in with the Accountant or Director role. Production stages and QC results are recorded in the system.

**Luồng chính:**

**View Production Statistics** User selects "Production Statistics" from the main menu. System displays the filter panel. Default: period = previous month, comparison = previous period (GBR-AC-12): Period type: day, week, month, quarter, year or custom range Comparison: previous period or same period last year Main production stage Employee User selects the filters and clicks "View". System calculates for each employee and main production stage (GBR-AC-12): Quantity completed, in the output unit of the stage (lenses or batches) Remake quantity, counted separately and not as output First-pass QC yield Actual time compared with the standard time Number of scans flagged as unusually fast System displays (GBR-CM-22): Summary tiles: total output, first-pass QC yield and Remake quantity, each with the comparison value and % change with an up or down arrow Table by employee: value in the period, comparison value, difference and % change for each figure; each employee row can be expanded to show the figures by stage User reviews the figures and may sort the table. The use case ends.

**Luồng phụ:**

- **Step 4.1_Comparison value is 0** The comparison value of a figure is 0. System shows "New" instead of the % change (GBR-AC-12). Continue at step 5. 
  - **Step 5.1_No data for the period** System shows MSG-CM-01 and disables "Export Excel". User changes the filters. Return to step 3. 
  - **Step 6.1_View source records** User clicks a figure in the table. System shows the records the figure is calculated from: JOB number, order code, stage, employee, start and finish time, quantity and QC result. Return to step 6. 
  - **Step 6.2_Export the statistics** User clicks "Export Excel". System starts UC-AC-13. The use case ends.

**Ngoại lệ:**

- **Step 3.1_Invalid period** The start date of a custom range is later than the end date. System shows MSG-CM-39. User corrects the period. Return to step 3 
  - **Step 4.2_Data cannot be loaded** System shows MSG-CM-40. User can retry. Return to step 3.

**Hậu điều kiện (trạng thái sau):** The production statistics of the selected period and comparison period are displayed (GBR-AC-12). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-AC-12**: Production statistics are calculated per employee and main production stage from recorded stage and QC data, in the output unit of the stage (lenses or batches). Remake is counted separately and never as output. First-pass QC yield = lenses passing QC at the first inspection / lenses inspected. Periods: day, week, month, quarter, year or custom range; comparison: previous period or same period last year. Each figure shows the period value, comparison value, difference and % change; a comparison value of 0 is shown as "New". The export keeps all these columns and the source records, up to 50,000 source rows. _(Áp dụng: Production statistics)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## Verify Dealer Code (AC-14 bản 15; cũ UC-AC-16)

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Danh sách đại lý còn mã tạm ("TMP" + 5 số), cũ nhất trước; màn đối chiếu với ảnh giấy phép kinh doanh.
> - Mã chính thức: chỉ chữ số, ≤ 10 ký tự, không trùng. Lưu → code status Verified. Đơn cũ giữ mã đơn. Không duyệt chiết khấu hay hạn mức ở đây. Bỏ ý "debt import match" (không còn import).

**Actor chính:** Accountant

**Actor phụ:** None

**Mô tả:** Allows the Accountant to check a dealer account created by Sales against its business registration and replace its provisional code with the official code from the sales software. The dealer code becomes Verified and the dealer can then be matched by the monthly debt import.

**Tiền điều kiện:** User has logged in with the Accountant role. At least one dealer has a provisional code (GBR-AC-14).

**Luồng chính:**

**Verify Dealer Code** User selects "New Dealers" from the main menu. System displays the dealers with a provisional code, oldest first. Each row shows: provisional code, dealer name, tax code, Sales, created at and status. User selects a dealer. System displays the Verify screen (GBR-CM-22): Dealer data entered by the Sales: dealer name, tax code, head office address, contact person, phone, email and branches Business registration image, which the user can enlarge or download Dealer code: the provisional code and the field "Official dealer code" User compares the data with the business registration and the sales software, and enters the official dealer code. User clicks "Save Code". System asks for confirmation (MSG-AC-35), and the user confirms. System validates on the server: permission, code format, code not used by another dealer, and that the dealer has not been changed since the screen was opened (GBR-CM-03, GBR-AC-14). System saves the official code and sets the code status to "Verified", with verified by and verified at (GBR-AC-14). System records the change in the Audit Log with the old and new values (GBR-AC-13). System shows MSG-AC-38 and returns to step 2.

**Luồng phụ:**

- **Step 2.1_Nothing to review** System shows MSG-CM-01. The use case ends. ** ** 
  - **Step 5.1_Dealer data entered by Sales is wrong** The name, tax code or address does not match the business registration. User does not save the code and asks the Sales to correct the dealer data. The dealer stays in the list. The use case ends. ** ** 
  - **Step 6.1_Cancel** User clicks "Cancel". System discards the entered code and returns to step 2.

**Ngoại lệ:**

- **Step 7.1_Invalid code** System shows an error under the field: The official dealer code is empty: MSG-CM-02 The official dealer code is not in the required format: MSG-CM-03 (GBR-AC-14) User corrects the code. Return to step 5. 
  - **Step 7.2_Code already used** The code belongs to another dealer. System shows MSG-CM-16 under the field and blocks saving. User checks the code in the sales software. Return to step 5. 
  - **Step 7.3_Dealer changed by another user** System shows MSG-AC-09. Nothing is saved. System reloads the dealer. Return to step 4. 
  - **Step 8.1_System error** The change cannot be saved. System shows MSG-AC-10 and saves nothing. User can retry. Return to step 6.

**Hậu điều kiện (trạng thái sau):** The dealer has its official code with status "Verified"; debt imports now match this dealer (GBR-AC-06, GBR-AC-14). Orders submitted before the verification keep their order codes (GBR-CM-16); they stay linked to the dealer and are counted in its debt. The dealer status and terms are not changed; a dealer waiting for approval is decided by the Director (UC-DR-08). The Audit Log has recorded the change (GBR-AC-13).

**Luật / thông báo được tham chiếu:**

- **GBR-AC-14**: A dealer created by Sales gets a provisional code "TMP" + 5 digits and the code status "To verify". Only the Accountant replaces it with the official code from the sales software: digits only, up to 10 digits, unique among dealers; the code status becomes "Verified". Orders submitted before the verification keep their order codes. Dealer approval by the Director does not wait for the code verification. _(Áp dụng: Dealer code verification, debt import)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-AC-35** [Confirmation dialog] khi _Before saving the official dealer code_: "Replace code {old code} with {new code} for {dealer}? Orders already submitted keep their order codes."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **MSG-AC-38** [Toast] khi _Dealer code verified_: "The official code {code} has been saved for {dealer}."
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-16** [In red, under the field] khi _Duplicate unique value_: "{field} “{value}” already exists."
- **MSG-AC-09** [Banner (error)] khi _Record changed by another user_: "This record was changed by {user} at {time}. Please reload to see the latest data."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."
- **GBR-AC-06**: The debt file is .xlsx, ≤ 5 MB, first sheet, one header row and five columns: Dealer code, Debt at cut-off date (VND), Allowed credit days, Debt overdue more than 3 months (VND), Debt warning. Columns 1–4 are required, numeric and ≥ 0. Debt warning is optional; when filled it must be "Nợ vượt hạn" or "Nợ xấu". Every value is required, numeric and ≥ 0; each dealer code must exist, be verified and appear once. The cut-off date is required, not in the future and not earlier than the last imported cut-off date. The import is all-or-nothing. Active dealers missing from the file keep their previous balance. _(Áp dụng: Debt import)_
- **GBR-CM-16**: Order code = {DealerCode}[_{BranchCode}][-{SalesCode}]-{YYMM}-{Seq}[-GAP│BH│MAI]. Seq counts the orders of the factory in the month (3 digits, length is a system parameter) and resets on day 1 of each month. The code is generated only at submission and is unique system-wide. A free warranty order created after 1 month uses the original order code + "-BH" (GBR-LL-32). _(Áp dụng: Order submission)_
- **DR-08**: Soft delete – Orders, JOBs, stage logs, QC records, shipments and master data are never physically deleted; cancel/deactivate keeps history and the actor/reason.


---

## Phụ lục: toàn bộ GBR / MSG của actor này (Report 3, mục V)

### GBR-AC

- **GBR-AC-01**: The Accountant sees all dealers, payment transactions and credit requests, including dealer commercial and debt data. The Accountant does not create, edit or submit RX orders. _(Áp dụng: Dealer, payment, credit screens)_
- **GBR-AC-02**: The default dealer list shows Active dealers sorted by dealer code ascending. The keyword matches dealer code, dealer name or tax code; it is partial, case-insensitive and ≤ 100 characters. Filters: Sales in charge, credit status, code status, status. The keyword and all filters are combined (AND). _(Áp dụng: Dealer list)_
- **GBR-AC-03**: Current debt = debt at the last cut-off date (imported) + order total of orders not yet dispatched on the cut-off date − payments Confirmed with an actual receipt date after the cut-off date. Counted orders are submitted orders that are not Draft, On Hold – Credit, Rejected or Cancelled; an order is dispatched on the date of its first delivery. Available credit = credit limit − current debt (can be negative). Remaining debt overdue more than 3 months = max(0, imported overdue amount − payments Confirmed after the cut-off date). Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. These figures are calculated and never entered by hand. _(Áp dụng: Dealer screens, credit check, credit requests, payments)_
- **GBR-AC-04**: A credit limit is a whole VND number from 0 to 999,999,999,999 and is changed only for an Active dealer, with a reason (≤ 500 characters). A limit lower than the current debt is allowed with a warning. A new limit applies to orders submitted afterwards; orders already submitted or "On Hold – Credit" are not changed and are released only through a credit request decision. _(Áp dụng: Credit limit update, raise-limit approval)_
- **GBR-AC-05**: The new Sales in charge must be an active user with the Sales role and different from the current Sales. Reassignment needs a reason (≤ 500 characters) and ends the current assignment and starts the new one at the same moment. Orders keep the Sales in charge recorded when they were created; payments and credit requests keep the Sales who recorded them. From the change, new orders, payments, credit requests and debt follow-up belong to the new Sales (GBR-CM-23). Rejected or Inactive dealers cannot be reassigned. _(Áp dụng: Sales reassignment)_
- **GBR-AC-06**: The debt file is .xlsx, ≤ 5 MB, first sheet, one header row and five columns: Dealer code, Debt at cut-off date (VND), Allowed credit days, Debt overdue more than 3 months (VND), Debt warning. Columns 1–4 are required, numeric and ≥ 0. Debt warning is optional; when filled it must be "Nợ vượt hạn" or "Nợ xấu". Every value is required, numeric and ≥ 0; each dealer code must exist, be verified and appear once. The cut-off date is required, not in the future and not earlier than the last imported cut-off date. The import is all-or-nothing. Active dealers missing from the file keep their previous balance. _(Áp dụng: Debt import)_
- **GBR-AC-07**: Credit status is taken in this priority order: "Bad debt" when the last import marks the dealer "Nợ xấu"; otherwise "Overdue > 3 months" when the remaining debt overdue more than 3 months is > 0; otherwise "Over limit" when current debt ≥ credit limit; otherwise "Near limit" when current debt reaches the warning level; otherwise "Normal". A dealer that is Bad debt, Overdue > 3 months or Over limit can still submit orders. Each order is held "On Hold – Credit" and needs a decision by the Accountant or the Director, and the decision note is mandatory for Bad debt and Overdue > 3 months. "Overdue > 3 months" ends automatically when payments confirmed after the cut-off date cover the imported overdue amount; the dealer does not have to wait for the next file. "Bad debt" ends only when a later import no longer marks the dealer. Orders already held stay held until they are decided. **Debt warning:** as long as the last import shows an overdue amount > 0 or a debt warning, the warning stays visible to Sales, the Accountant and the Director. It shows the overdue amount in the file, the amount collected since the cut-off date, and the warning text. It appears on the dealer list and detail, the Sales debt list, the credit request detail and the Sales order form, including after the status has returned to normal. It disappears only when a later import no longer shows it. The status is recalculated after each debt import, credit limit change, confirmed payment, order submission and credit decision (JOB-05). _(Áp dụng: Credit check, dealer screens, credit requests)_
- **GBR-AC-08**: A credit request of type "Release held order" is created automatically when an order is held "On Hold – Credit"; Sales may add a proposal note. Sales create "Raise credit limit" requests for their dealers (UC-SL-12). An order has at most one pending request and a dealer at most one pending raise request. The Accountant or Director decides a pending request; the first decision is final. Rejecting needs a reason (≤ 500 characters). Approving a release removes the credit hold and the order stays Pending for CS/Lab unless another hold remains (GBR-CM-20); rejecting it sets the order to Rejected. Approving a raise sets the dealer's limit to the approved amount. A request whose order is cancelled or recalled becomes Closed. _(Áp dụng: Credit requests)_
- **GBR-AC-09**: A payment transaction is Pending until the Accountant confirms or rejects it. The person who recorded a payment cannot confirm or reject it. Confirming requires the actual receipt date (not later than today) and, for bank transfers, the bank reference number, which must not belong to another confirmed transaction. A confirmed payment is locked and reduces the dealer's total debt from its actual receipt date, without allocation to orders; if that date is on or before the last cut-off date, it is already in the imported balance. A rejected payment needs a reason (≤ 500 characters) and does not change the debt. _(Áp dụng: Payment reconciliation)_
- **GBR-AC-10**: The default payment list for the Accountant shows Pending transactions of all dealers sorted by payment date, oldest first. The keyword matches transaction code, bank reference number, dealer code or name (partial, case-insensitive, ≤ 100 characters). Filters: dealer, Sales, status, payment method, payment date from – to; all combined (AND). The summary shows the number and total amount of the filtered transactions by status. _(Áp dụng: Payment list)_
- **GBR-AC-11**: The payment export contains all transactions matching the current keyword and filters (not only the current page), up to 10,000 rows. File name: IPOMS_Payments_YYYYMMDD_HHmm.xlsx. Amounts are exported as numbers and dates as DD/MM/YYYY. _(Áp dụng: Payment export)_
- **GBR-AC-12**: Production statistics are calculated per employee and main production stage from recorded stage and QC data, in the output unit of the stage (lenses or batches). Remake is counted separately and never as output. First-pass QC yield = lenses passing QC at the first inspection / lenses inspected. Periods: day, week, month, quarter, year or custom range; comparison: previous period or same period last year. Each figure shows the period value, comparison value, difference and % change; a comparison value of 0 is shown as "New". The export keeps all these columns and the source records, up to 50,000 source rows. _(Áp dụng: Production statistics)_
- **GBR-AC-13**: Credit limit changes, Sales reassignments, debt imports (one summary entry), credit request decisions, payment decisions, dealer code verifications and payment/production exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Accountant actions)_
- **GBR-AC-14**: A dealer created by Sales gets a provisional code "TMP" + 5 digits and the code status "To verify". Only the Accountant replaces it with the official code from the sales software: digits only, up to 10 digits, unique among dealers; the code status becomes "Verified". Orders submitted before the verification keep their order codes. Dealer approval by the Director does not wait for the code verification. _(Áp dụng: Dealer code verification, debt import)_

### MSG-AC

- **MSG-AC-01** [Confirmation dialog] khi _Before updating a credit limit_: "Change the credit limit of {dealer} from {old} VND to {new} VND? The new limit applies to orders submitted from now on."
- **MSG-AC-02** [Banner (warning)] khi _New credit limit lower than the current debt_: "The new credit limit is lower than the dealer's current debt ({debt} VND). New orders of this dealer will be put on hold for credit approval."
- **MSG-AC-03** [Toast] khi _Credit limit updated_: "The credit limit of {dealer} has been updated."
- **MSG-AC-04** [In red, under the field] khi _New value equals the current value_: "The new value is the same as the current value."
- **MSG-AC-05** [Confirmation dialog] khi _Before reassigning the Sales in charge_: "Change the Sales in charge of {dealer} from {old Sales} to {new Sales}? {old Sales} will no longer see this dealer. Existing orders and payments keep their original Sales."
- **MSG-AC-06** [In red, under the field] khi _Selected Sales not valid_: "The selected user is not an active Sales or is already in charge of this dealer."
- **MSG-AC-07** [Toast] khi _Sales in charge changed_: "{new Sales} is now in charge of {dealer}."
- **MSG-AC-08** [Confirmation dialog] khi _Leaving a form with unsaved changes_: "Discard your changes? The entered data will be lost."
- **MSG-AC-09** [Banner (error)] khi _Record changed by another user_: "This record was changed by {user} at {time}. Please reload to see the latest data."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."
- **MSG-AC-11** [In red, under the file field] khi _Wrong file type or size_: "Only .xlsx files up to 5 MB are accepted."
- **MSG-AC-12** [Banner (error)] khi _File does not match the debt template_: "The file does not match the debt balance template. Required columns: Dealer code, Debt at cut-off date, Allowed credit days, Debt overdue more than 3 months."
- **MSG-AC-13** [In red, under the field] khi _Invalid cut-off date_: "The cut-off date cannot be in the future or earlier than the last imported cut-off date ({date})."
- **MSG-AC-14** [Banner (warning)] khi _Active dealers missing from the debt file_: "{n} active dealers are not in the file. Their previous debt balance will be kept."
- **MSG-AC-15** [Banner (warning)] khi _Cut-off date already imported_: "Debt balances at {date} were already imported on {import time} by {user}. This import will replace them as the current balances."
- **MSG-AC-16** [Confirmation dialog] khi _Before importing debt balances_: "Import the debt balances at {date} for {n} dealers? The credit status of all dealers will be recalculated."
- **MSG-AC-17** [Toast] khi _Debt import completed_: "Debt balances at {date} imported for {n} dealers: {x} over the credit limit, {y} with debt overdue more than 3 months."
- **MSG-AC-18** [Confirmation dialog] khi _Before approving a credit request_: "Approve request {code}? {Order {order code} will be released to the factory. / The credit limit of {dealer} will be set to {amount} VND.}"
- **MSG-AC-19** [Confirmation dialog] khi _Before rejecting a credit request_: "Reject request {code}? {Order {order code} will be rejected. / The credit limit stays at {amount} VND.} This cannot be undone."
- **MSG-AC-20** [Toast] khi _Credit request decided_: "Request {code} has been {approved / rejected}."
- **MSG-AC-21** [Toast] khi _Credit approved but order still on hold for discount_: "Request {code} has been approved. Order {order code} is still waiting for discount approval."
- **MSG-AC-22** [Banner (error)] khi _Request or payment already decided_: "This {object} has already been {status} by {user} at {time}."
- **MSG-AC-23** [Banner (warning)] khi _Releasing an order of a dealer with debt overdue more than 3 months_: "{dealer} still has {amount} VND of debt overdue more than 3 months / is marked as bad debt. Please enter a decision note before approving."
- **MSG-AC-24** [Banner (error)] khi _Held order no longer on hold_: "Order {order code} is no longer on hold ({status}). The request has been closed."
- **MSG-AC-25** [Confirmation dialog] khi _Before confirming a payment_: "Confirm payment {code} of {amount} VND? It will be deducted from the debt of {dealer} and can no longer be edited."
- **MSG-AC-26** [Confirmation dialog] khi _Before rejecting a payment_: "Reject payment {code}? The Sales will see your reason and must record a new payment if needed."
- **MSG-AC-27** [Toast] khi _Payment decided_: "Payment {code} has been {confirmed / rejected}."
- **MSG-AC-28** [Toast (error)] khi _User tries to decide their own payment_: "You recorded this payment, so you cannot confirm or reject it."
- **MSG-AC-29** [Banner (info)] khi _Dealer back within the limit with held orders_: "{dealer} is now within the credit limit. Its orders on hold still need a decision in Credit Requests."
- **MSG-AC-30** [Toast (error)] khi _Nothing to export_: "There is no data to export for the selected filters."
- **MSG-AC-31** [Toast (error)] khi _Export over the row limit_: "The export is limited to {max} rows. Please narrow the filters."
- **MSG-AC-32** [Toast (error)] khi _Export file cannot be created_: "The file could not be created. Please try again."
- **MSG-AC-33** [Banner (info)] khi _Overdue debt covered by confirmed payments_: "The debt overdue more than 3 months of {dealer} has been covered. New orders of this dealer are no longer held for overdue debt."
- **MSG-AC-34** [Banner (warning)] khi _Reassigning a dealer with pending items_: "{dealer} has {n} payments pending reconciliation and {m} pending credit requests. They keep their original Sales and will still be decided by Accounting."
- **MSG-AC-35** [Confirmation dialog] khi _Before saving the official dealer code_: "Replace code {old code} with {new code} for {dealer}? Orders already submitted keep their order codes."
- **MSG-AC-38** [Toast] khi _Dealer code verified_: "The official code {code} has been saved for {dealer}."
- **MSG-AC-40** [Banner (warning)] khi _Payment received on or before the last cut-off date_: "The receipt date is on or before the last debt cut-off date ({date}). This payment is already included in the imported balance and will not reduce the current debt again."
- **MSG-AC-41** [Banner (warning)] khi __: "Debt warning ({cut-off date}): overdue more than 3 months {amount} VND, collected since cut-off {amount} VND. {warning text}"
