# IPOMS – Nghiệp vụ role Dealer / Branch

Nguồn: Report 3 (SRS, bản Project), trích theo từng UC; luật GBR/MSG/DR được tra nội dung đầy đủ. **Đọc `00-quyet-dinh-moi-nhat.md` trước**: chỗ nào trong file này mâu thuẫn với file đó thì theo file 00. Mục ⚠ ở đầu mỗi UC là các điểm đã biết là spec cũ/sai.

## UC-DE-01 Create RX Order

**Actor chính:** Dealer (Branch account / Head Office account) Sales

**Actor phụ:** None

**Mô tả:** Allows the Dealer (Head Office account), the Branch or the Sales to create and submit an RX order. A Head Office account places orders for any branch of its chain, a Branch account places orders for its own branch only, and a Sales places orders for the dealers assigned to them, with the additional option to enter a discount. The user selects the lens product, enters the RX data of each eye, the frame and fitting data, the tint, additional services and notes. The system validates the data, calculates the prices, checks the discount and the dealer's credit, generates the order code and saves the order with a price snapshot. The order is sent to the CS/Lab queue, or held until the required discount or credit approval is given. The order can also be saved as a draft and submitted later.

**Tiền điều kiện:** User has logged in with the Dealer or Sales role. Dealer account is active. For Sales, at least one dealer is assigned to them. Lens catalog, price list, additional service catalog and technical limit tables have been configured.

**Luồng chính:**

**Create RX Order** User selects "Create RX Order" from the main menu or the Order List screen. System displays the RX Order form and auto-fills the order header (GBR-CM-11, GBR-CM-12): Dealer code and name Branch Tax code Sales in charge Order date Created-by account User selects the lens product in order. At each level, the system only shows options valid for the previous selections (GBR-CM-14): Material → index → lens type → design (→ vision zone, corridor for progressive lenses) Coating Photochromic feature and colour, Polar X Once the product is identified, the system shows the lens retail price (GBR-CM-15). User enters RX data for each eye (R/L): SPH, CYL, AXIS, ADD PD far, PD near, decentration Base curve, diameter and quantity Prism (PRISM) and base direction (B.I, B.O, B.U, B.D) – optional System validates the RX data of each eye as it is entered (GBR-CM-13, GBR-CM-02). User enters frame and fitting data: Frame type, frame shape A, B, C, D, FH (R/L) BVD, pantoscopic tilt and Z-tilt User selects a tint and ticks additional services. System only shows services compatible with the selected lens, each with its unit price (GBR-CM-14). User enters special notes, attaches product photo(s) (optional) and enters the name of the store staff placing the order. System calculates and displays the retail total (GBR-CM-15). The Dealer sees retail prices only (GBR-CM-08). User clicks "Submit Order". System asks for confirmation (MSG-CM-26), and the user confirms. System re-validates the whole order on the server: mandatory fields, input format, product combination and discount (GBR-CM-03, GBR-CM-11 to GBR-CM-15, GBR-CM-19). System checks the dealer's credit status (GBR-CM-17). The dealer is within the credit limit. System generates the order code (GBR-CM-16), saves the order with the price snapshot (GBR-CM-07) and sets the status to "Pending". From now on, the Dealer and Sales cannot edit the order (GBR-CM-09). System records the order creation in the Audit Log. System pushes the order to the CS/Lab order queue. System shows MSG-CM-11 and opens the Order Detail screen.

**Luồng phụ:**

- **Step 1.1_Sales creates the order on behalf of a dealer** Sales selects "Create RX Order". System displays the form with a Dealer dropdown that lists only the dealers assigned to this Sales (GBR-CM-11). Sales selects the dealer and branch. System fills in the dealer name and tax code, sets Sales in charge to the logged-in Sales, and loads the dealer's price list and default discount. Return to step 3, with these differences: Step 9: System also shows the Discount area. Sales enters a discount % or the net amount after discount. System calculates the wholesale total (GBR-CM-15) and checks the discount (GBR-CM-19). Step 13: The order code includes the Sales code (GBR-CM-16). Creator, dealer and Sales in charge are stored as separate fields. 
  - **Step 2.1_Head Office account places the order** System shows a Branch dropdown listing all branches of the chain. User selects the branch the order belongs to (the delivery destination) (GBR-CM-11). Return to step 3. 
  - **Step 2.3_Cancel** At any step from step 2 to step 12, user clicks "Cancel". System asks for confirmation (MSG-CM-36), discards the entered data and returns to the Order List. The use case ends. 
  - **Step 5.1_RX data exceeds the production limit** System highlights the affected eye and shows warning MSG-CM-06. The order is not blocked. System automatically adds the note "Quá giới hạn sản xuất, đề nghị xưởng xem xét để phản hồi" and ticks the mandatory service "Over-spec processing" (code 015027), which cannot be unticked while the data stays over the limit (GBR-CM-02). System marks the order "Over production limit". After submission, the order is highlighted in the CS/Lab queue for a production feasibility review. Return to step 6. 
  - **Step 5.3_No technical limit configured for the selected lens** System shows warning MSG-CM-29. The order is not blocked. System marks the order for a CS/Lab feasibility review. Return to step 6. 
  - **Step 10.1_Save as Draft** At any point after step 2, user clicks "Save Draft" instead of "Submit Order". System saves the order with status "Draft" and no order code, and shows MSG-CM-25 (GBR-CM-18). Later, the user opens the draft. System displays the form with the saved data. Return to step 3. 
  - **Step 10.2_User does not confirm submission** User closes the MSG-CM-26 dialog. System returns to the form and saves nothing. Return to step 9. 
  - **Step 11.2_Discount exceeds the allowed maximum (Sales only)** System shows MSG22 and requires Sales to enter the reason for the special discount (GBR-19). Sales enters the reason and confirms submission. If Sales cancels, return to step 9 to adjust the discount. The flow continues at step 12 with the order total after discount, so the order can also receive the credit flag (GBR-17). The following steps change: At step 13, the order is saved as "Pending" with the flag "On hold - Discount". The discount, the reason and the Sales are stored with the order, and a discount approval request is created for the Director (GBR-19). At step 15, the order is not pushed to the CS/Lab queue while it has a hold flag (GBR-20). At step 16, the system shows MSG37 instead of MSG11. The flag "On hold - Discount" is removed when the Director approves the discount. The order enters the CS/Lab queue only when no hold flag remains (GBR-20). Return to step 12. 
  - **Step 12.1_Credit warning (debt at 80–99% of the limit)** System shows MSG-CM-33 (for information only). System notifies the Sales in charge and Accountant. Return to step 13. 
  - **Step 12.2_Credit limit exceeded, debt overdue more than 3 months or bad debt (GBR-CM-17)** System shows MSG-CM-34. User confirms submission. Return to step 13, with these differences: Step 13: The order is saved as "Pending" with the flag "On Hold – Credit", and a credit request is created for the Accountant(UC-AC-08). Step 15: The order is not pushed to the CS/Lab queue (GBR-CM-20); it is sent to the Accountant for credit approval (UC "Update status out of credit order"). Step 16: System shows MSG-CM-37 instead of MSG-CM-11. *The flag **"**On hold - Credit**"** is removed when the Accountant approves the request. If the order also has the flag **"**On hold - Discount**"** (flow 11.2), it enters the CS/Lab queue only after both flags are removed (GBR-CM-20). * If the user does not confirm, system saves the order with status "Draft" and no order code (GBR-CM-18) and shows MSG-CM-35. The use case ends.

**Ngoại lệ:**

- **Step 2.2_Dealer has no tax code** System shows MSG-CM-05 and disables "Save Draft" and "Submit Order" (GBR-CM-12). The use case ends. 
  - **Step 3.1_No active product or price for the selected options** System shows MSG-CM-21 under the lens section (GBR-CM-14). User chooses other options. Return to step 3. 
  - **Step 5.2_Invalid RX value** System shows an error under the invalid field (GBR-CM-13): A required value is empty, including the base direction when a prism value is entered: MSG-CM-02 SPH, CYL or ADD is missing its sign, does not have 2 decimals, or is not a multiple of 0.25: MSG-CM-03 A value is out of its allowed range, e.g. AXIS outside 0–180: MSG-CM-04 CYL ≠ 0 but AXIS is empty: MSG-CM-07 The quantity of both eyes is 0: MSG-CM-38 User corrects the value. Return to step 4. 
  - **Step 11.1_Invalid or missing data** System highlights the invalid fields with MSG-CM-02, MSG-CM-03, MSG-CM-04, MSG-CM-07 or MSG-CM-08. User corrects the data. Return to the corresponding step. 
  - **Step 11.3_Dealer outside the Sales' scope** The order is for a dealer that is not assigned to this Sales. The server rejects the request with MSG-CM-23 (GBR-CM-03, GBR-CM-11). Nothing is saved. The use case ends.

**Hậu điều kiện (trạng thái sau):** A new RX order is saved with a unique order code (GBR-CM-16). Its status is "Pending" in the CS/Lab queue, or with the flag "On Hold – Discount" in flow 12.2; or "Draft" (without an order code) in flow 10.1. In flows 5.1 and 5.3, the order is also marked for a CS/Lab feasibility review. The price snapshot (retail price, services, discount, wholesale price) is stored with the order. Later price list changes do not affect it (GBR-CM-07). The Dealer and Sales cannot edit or delete the submitted order, except when CS/Lab returns it for correction (GBR-CM-09). It is cancelled only through a recall request approved by CS/Lab before production, or by the Lab Leader for force majeure (GBR-CM-10). The order is visible to the Dealer (branch or head office, according to data scope) and the Sales in charge. A "Pending Approval" order appears in the CS/Lab queue; an "On Hold" order reaches CS/Lab only after approval (GBR-CM-20). The Audit Log has recorded the creation. In flows 11.2 and 12.2, the approvers have been notified.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-11**: The order header is filled from the login account. A Branch account is fixed to its dealer and branch. A Head Office account selects one branch of its chain. A Sales account selects only among its assigned dealers. Tax code and Sales in charge come from dealer master data. _(Áp dụng: Order entry)_
- **GBR-CM-12**: An RX order cannot be saved or submitted for a dealer without a tax code. _(Áp dụng: Order entry, draft)_
- **GBR-CM-14**: Only valid product combinations can be ordered. Each level shows only options valid for the previous selections and with an active price. Photochromic hides tint. Services are filtered by lens type and index. Corridor shows only the values mapped to the selected design. _(Áp dụng: Order entry)_
- **GBR-CM-15**: Retail total = lens retail price + Σ selected service prices. Order total = retail total × (1 − discount %), or the net amount entered by Sales. Prices on the order include VAT (A3). A Dealer's own order uses the dealer's default discount. _(Áp dụng: Pricing)_
- **GBR-CM-13**: SPH and CYL accept 0 or 0.00 without a sign. Non-zero values need a +/− sign and 2 decimals, in 0.25 D steps. ADD is 0 or positive (+), in 0.25 D steps. AXIS is required when CYL ≠ 0 and must be an integer from 0 to 180. Quantity per eye defaults to 1, and at least one eye must be > 0. If a prism value is entered, a base direction is required. _(Áp dụng: Order entry)_
- **GBR-CM-02**: An eye is over the technical limit when SPH or CYL is outside the range for the selected lens type × index, or SPH + CYL goes beyond Mcomp. Such an eye is accepted only with the mandatory over-spec service and an automatic lab note, and the order is marked "Over production limit" for CS/Lab review. _(Áp dụng: Order entry)_
- **GBR-CM-08**: Dealer screens show retail prices only; discount and net amount are visible to Sales, Accounting and Management. _(Áp dụng: Order form, list, detail)_
- **MSG-CM-26** [Confirmation dialog] khi _Before submitting an order_: "Submit this order? After submission you can no longer edit it; contact CS/Lab for changes."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-19**: A Sales discount up to the permitted maximum (system parameter, default 65%) is accepted automatically. A higher discount requires a reason; the order is submitted with the flag "On Hold – Discount" and an approval request is created for the Director (GBR-DR-09). _(Áp dụng: Pricing (Sales))_
- **GBR-CM-17**: At submission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount; (2) the credit check on that total. The order is held when at least one of these is true: (a) the dealer's current debt including this order reaches or exceeds the credit limit; (b) the dealer has remaining debt overdue more than 3 months (GBR-AC-07); (c) the last debt import marks the dealer as bad debt. The order is still submitted. It is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director. The request records the reasons (a, b, c) and a snapshot of the order total, current debt, credit limit and overdue amount (GBR-AC-08). If none of these is true but the current debt including this order reaches the warning level (system parameter, default 80% of the limit), the system only shows MSG-CM-33. The credit check never blocks submission. _(Áp dụng: Order submission)_
- **GBR-CM-16**: Order code = {DealerCode}[_{BranchCode}][-{SalesCode}]-{YYMM}-{Seq}[-GAP│BH│MAI]. Seq counts the orders of the factory in the month (3 digits, length is a system parameter) and resets on day 1 of each month. The code is generated only at submission and is unique system-wide. A free warranty order created after 1 month uses the original order code + "-BH" (GBR-LL-32). _(Áp dụng: Order submission)_
- **GBR-CM-07**: Prices and discounts in effect at submission are frozen in the order; catalog changes apply only to new orders. _(Áp dụng: Pricing)_
- **GBR-CM-09**: A submitted order is never edited in place by the Dealer, Sales or the factory; corrections go through Return (entrant corrects) or cancel-and-reorder. _(Áp dụng: Order lifecycle)_
- **MSG-CM-11** [Toast] khi _Order submitted_: "Order {code} has been submitted."
- **MSG-CM-36** [Confirmation dialog] khi _Cancel order entry_: "Discard this order? All entered data will be lost."
- **MSG-CM-06** [Banner (warning)] khi _Eye over the technical limit_: "{eye}: │SPH│ + │CYL│ = {value} exceeds the limit {mcomp} for {lens type} {index}. Service {code} has been added; the Lab will confirm feasibility."
- **MSG-CM-29** [Banner (warning)] khi _No technical limit configured_: "No technical limit is configured for {lens type} {index}; the Lab will check feasibility."
- **MSG-CM-25** [Toast] khi _Draft saved_: "Draft saved. The order code will be assigned when you submit."
- **GBR-CM-18**: A draft has no order code and is not sent to CS/Lab. Only its creator can view, edit, delete or submit it. Submitting a draft runs the full validation. _(Áp dụng: Draft)_
- **MSG-CM-33** [Banner (warning)] khi _Dealer debt at 80–99% of the credit limit_: "Dealer debt has reached {x}% of the credit limit."
- **MSG-CM-34** [Confirmation dialog] khi _Credit limit exceeded or debt overdue more than 3 months_: "The dealer has exceeded the credit limit, has debt overdue more than 3 months or is marked as bad debt. This order will be put on hold until the Accountant or the Director approves it. Continue?"
- **GBR-CM-20**: The hold flags are set at submission (GBR-CM-17, GBR-CM-19) and are removed by different deciders. "On Hold – Discount" is removed by the Director (UC-DR-08). "On Hold – Credit" is removed by the Accountant or the Director (UC-AC-08). The two decisions are independent: neither waits for the other, and they can be given in either order. The order enters the CS/Lab queue only when no hold flag remains. CS/Lab and the Lab Leader never decide holds. When one request is rejected, the other pending request of the same order becomes "Closed". A rejected credit request sets the order to "Rejected". A rejected discount request sets the order to "Returned for Clarification". When the Sales resubmits, GBR-CM-19 and GBR-CM-17 run again on the new total, and new requests are created if needed. _(Áp dụng: Order lifecycle)_
- **MSG-CM-37** [Toast] khi _Order submitted but on hold_: "Order {code} has been submitted and is waiting for {discount / credit} approval."
- **MSG-CM-35** [Toast] khi _Order over credit limit not submitted, kept as draft_: "The order has not been submitted. It has been saved as a draft so you can submit it later without entering it again."
- **MSG-CM-05** [Banner (error)] khi _Dealer without tax code on the order form_: "The dealer has no tax code. Please update the tax code before creating the order."
- **MSG-CM-21** [In red, under the lens section] khi _No active product/price for the options_: "This combination is not available for sale. Please choose other options."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-04** [In red, under the field] khi _Value out of range_: "{field} must be between {min} and {max}."
- **MSG-CM-07** [In red, under AXIS] khi _CYL ≠ 0 and AXIS empty_: "AXIS is required when CYL is not 0."
- **MSG-CM-38** [In red, under QTY] khi _Both eye quantities are 0_: "At least one eye must have a quantity greater than 0."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **GBR-CM-10**: CS/Lab cancels an order before production only by approving a recall request (UC-CS-02). The Lab Leader cancels an order in production for force majeure (over capacity, machine breakdown, out of blanks) with a mandatory reason (UC-LL-14). Cancelled orders can be restored. _(Áp dụng: Order cancel)_


## UC-DE-02 View Order Detail

**Actor chính:** Dealer (Branch account / Head Office account) Sales

**Actor phụ:** None

**Mô tả:** Allows the Branch, the Dealer (Head Office account) or the Sales to view all information of an RX order within their data scope: order information, lens product and RX data of each eye, additional services, price information according to the user's role, delivery information and recall requests. A Branch account sees retail prices only, a Head Office account also sees the paid amount, and a Sales also sees the discount and wholesale total. From this screen the user can recall the order while production has not started. No data is changed.

**Tiền điều kiện:** User has logged in with the Dealer or Sales role. User is on the order list (UC "View list order").

**Luồng chính:**

**View order details** User selects an order in the order list. System retrieves the order and checks that it is within the user's data scope (GBR-CM-03, GBR-CM-23). System displays the Order Detail screen (GBR-CM-22): Order information: order code, order date, order status, dealer, branch and Sales in charge Lens product of each order item: lens name, brand, lens type, design, refractive index, material, colour, photochromic / Polar X and coating RX data of each eye, labelled R and L (GBR-CM-01): SPH, CYL, AXIS, ADD, PD far, PD near, decentration, base curve, diameter and quantity Additional services of each order item Price information according to the user's role (GBR-CM-08, GBR-CM-25) Delivery information: delivery code, delivery method, carrier, delivered at, proof image and fail reason Recall requests of the order: request type, status and description The use case ends. Extension point "Recall order": at step 3, the user selects "Recall order".

**Luồng phụ:**

- **Step 2.1_The order is a draft** The selected order has status "Draft". Only its creator can open it (GBR-CM-18). System opens the draft in the RX Order form so that the user can continue (UC "Create RX Order", flow 10.1). The use case ends. 
  - **Step 3.1_The order is on hold** The order status is "On Hold – Discount" or "On Hold – Credit". System shows the status with the note that the order is waiting for approval and has not been sent to CS/Lab yet (GBR-CM-20). Return to step 3. 
  - **Step 3.2_The order has not been delivered** The order has no delivery record yet. System shows "Not delivered yet" in the delivery section. Return to step 3. 
  - **Step 3.3_View proof image** User selects the proof image in the delivery section. System displays the image in full size. User closes it. Return to step 3. 
  - **Step 3.4_Back to the order list** User selects "Back". System returns to the order list with the previous search criteria (UC "View list order"). The use case ends.

**Ngoại lệ:**

- **Step 2.2_Order not found or outside the user's scope** The order no longer exists or is not in the user's data scope (GBR-CM-23). System shows MSG-CM-24 and returns to the order list. The use case ends. 
  - **Step 2.3_Data cannot be loaded** System shows MSG-CM-40. The user can reload the page (return to step 2) or go back to the order list. The use case ends.

**Hậu điều kiện (trạng thái sau):** Success: the system displays all information of the order according to the user's data scope (GBR-CM-23) and role (GBR-CM-08, GBR-CM-25). Failure: the order detail is not displayed and an error message is shown. In both cases, no data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-23**: Order list data scope: a Branch account sees only the orders of its own branch; a Head Office account sees the orders of all branches of its dealer; a Sales sees the orders of the dealers assigned to them. Draft orders are visible only to their creator (GBR-CM-18). _(Áp dụng: Order list, order detail)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-CM-01**: Eyes are always labelled R (right) and L (left); OD/OS are never used. _(Áp dụng: All screens, prints, exports)_
- **GBR-CM-08**: Dealer screens show retail prices only; discount and net amount are visible to Sales, Accounting and Management. _(Áp dụng: Order form, list, detail)_
- **GBR-CM-25**: Price and credit information on the order screens depends on the role: a Branch account sees retail prices and the retail total only; a Head Office account also sees the dealer's credit status and current debt; Sales, Accountant and Director also see the discount % and the order total (wholesale). Payments are not allocated to orders, so no paid amount is shown per order. _(Áp dụng: Order detail, order list)_
- **GBR-CM-18**: A draft has no order code and is not sent to CS/Lab. Only its creator can view, edit, delete or submit it. Submitting a draft runs the full validation. _(Áp dụng: Draft)_
- **GBR-CM-20**: The hold flags are set at submission (GBR-CM-17, GBR-CM-19) and are removed by different deciders. "On Hold – Discount" is removed by the Director (UC-DR-08). "On Hold – Credit" is removed by the Accountant or the Director (UC-AC-08). The two decisions are independent: neither waits for the other, and they can be given in either order. The order enters the CS/Lab queue only when no hold flag remains. CS/Lab and the Lab Leader never decide holds. When one request is rejected, the other pending request of the same order becomes "Closed". A rejected credit request sets the order to "Rejected". A rejected discount request sets the order to "Returned for Clarification". When the Sales resubmits, GBR-CM-19 and GBR-CM-17 run again on the new total, and new requests are created if needed. _(Áp dụng: Order lifecycle)_
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-DE-03 Recall Order

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - **Giữ Recall Order** theo Report 3 bản 23/11 (nhóm chốt 25/11); phương án Request Order Change (file chốt 07/11 C.8) đã bỏ – xem ghi chú UC-CS-02.

**Actor chính:** Dealer (Head Office account / Branch

**Actor phụ:** CS

**Mô tả:** Allows the Dealer, Branch or Sales to send a recall request for a submitted RX order that is wrong, with a mandatory reason and an optional description of what is wrong. The request asks CS to return the order for correction; it does not change the order data. When CS accepts the request, the order status becomes "Returned for Clarification" and the user can then edit the order and submit it again. A recall is possible only before production starts.

**Tiền điều kiện:** User has logged in with the Dealer, Branch or Sales role. The RX order is within the user's data scope (GBR-CM-23). The order has been submitted and production has not started (GBR-DE-01).

**Luồng chính:**

**Recall order** On the Order Detail screen, opened from the order list, user selects "Recall order". System displays the Recall Request form: order code, branch, order date and order status (read-only). User enters the recall reason and, if any, a description of what is wrong with the order (GBR-DE-02). System validates each field as it is entered (GBR-DE-02). User clicks "Send request". System asks for confirmation (MSG-DE-01), and the user confirms. System re-validates on the server: permission, data scope, order status, mandatory fields and field limits (GBR-CM-03, GBR-CM-23, GBR-DE-01, GBR-DE-02). System checks that the order has no pending recall request (GBR-DE-02). No pending request is found. System saves the recall request with status "Pending", the reason, the description, the requesting account and the request time, linked to the order. The order data and status are not changed (GBR-DE-03). System notifies CS of the new recall request (GBR-DE-03). System records the request in the Audit Log. System shows MSG-CM-31, and the Order Detail screen shows the label "Recall requested" on the order.

**Luồng phụ:**

- **Step 1.1_Recall from the order list** On the order list, user selects "Recall order" in the action menu of an order. The flow continues at step 2. 
  - **Step 2.1_Cancel** At any step from step 2 to step 5, user clicks "Cancel". If data has been entered, system asks for confirmation (MSG-DE-04). System discards the entered data and returns to the Order Detail screen. The use case ends. 
  - **Step 5.1_User does not confirm** User closes the MSG-DE-01 dialog. System returns to the form and sends nothing. Return to step 3.

**Ngoại lệ:**

- **Step 4.1_Invalid input** System shows an error under the invalid field: The recall reason is empty: MSG-CM-02 A text field exceeds its maximum length: MSG-CM-08 (GBR-DE-02) User corrects the value. Return to step 3. 
  - **Step 6.1_Order outside the user's scope** The order does not belong to the user's branch, dealer or assigned dealers (GBR-CM-23). The server rejects the request with MSG-CM-23 (GBR-CM-03). Nothing is saved. The use case ends. 
  - **Step 6.2_Order is already**"***In process****"** Since the form was opened, the order has moved to status "In process": production has started (GBR-DE-01). System shows MSG-DE-02. Nothing is saved. The use case ends. 
  - **Step 7.1_Recall request already pending** The order already has a recall request waiting for CS (GBR-DE-02). System shows MSG-DE-03. Nothing is saved. The use case ends. 
  - **Step 8.1_System error** The recall request cannot be saved. System shows MSG-DE-05 and saves nothing. The entered data is kept on the form. User can retry. Return to step 5. 
  - **Step 8.2_Session expired** At any step, the user's session has expired. System shows MSG-CM-12 and redirects to the Sign-in screen. The use case ends.

**Hậu điều kiện (trạng thái sau):** A recall request with status "Pending" is saved and linked to the order, with the reason, the description and the requesting account (GBR-DE-03). The order data and status are not changed by this use case; CS has been notified. When CS accepts the request, the order status becomes "Returned for Clarification". The order can then be edited and submitted again (UC-DE-13 Edit returned order); the resubmission runs the full validation, price, discount and credit checks again (GBR-CM-17, GBR-CM-19). When CS declines the request with a reason, the order stays unchanged. The order shows the label "Recall requested" to the Dealer, Branch and Sales who can view it. The Audit Log has recorded the request.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-23**: Order list data scope: a Branch account sees only the orders of its own branch; a Head Office account sees the orders of all branches of its dealer; a Sales sees the orders of the dealers assigned to them. Draft orders are visible only to their creator (GBR-CM-18). _(Áp dụng: Order list, order detail)_
- **GBR-DE-01**: A recall request can be sent only for a submitted order whose production has not started. Once the order is "In process", it can no longer be recalled. A draft is not recalled; its creator deletes it instead (GBR-CM-18). _(Áp dụng: Recall order)_
- **GBR-DE-02**: The recall reason is required and limited to 255 characters; the description is optional and limited to 255 characters. An order can have only one pending recall request at a time. _(Áp dụng: Recall order)_
- **MSG-DE-01** [Confirmation dialog] khi _Before sending a recall request_: "Send a recall request for order {order code}? If CS accepts it, the order will be returned to you for correction."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-DE-03**: A recall request is a request to return the order for correction; it does not change the order data or status. It is saved with status "Pending", the requesting account and time, and CS is notified. Only CS decides it: when CS accepts it, the order status becomes "Returned for Clarification", and the order can be edited and submitted again by a user within its data scope; the resubmission runs the full validation, price, discount and credit checks again (GBR-CM-17, GBR-CM-19). When CS declines it with a reason, the order stays unchanged. _(Áp dụng: Recall order)_
- **MSG-CM-31** [Toast (success)] khi _Recall request sent_: "Your recall request for {order code} has been sent to the factory."
- **MSG-DE-04** [Confirmation dialog] khi _Cancel the recall request form_: "Discard this recall request? All entered data will be lost."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-DE-02** [Banner (error)] khi _Order is already "In process"_: "Order {order code} is already in process and can no longer be recalled. Please contact CS for support."
- **MSG-DE-03** [Banner (error)] khi _A recall request is already open_: "Order {order code} already has a recall request in progress."
- **MSG-DE-05** [Banner (error)] khi _Recall request cannot be saved_: "Unable to send the recall request. Please try again."
- **MSG-CM-12** [In line (login)] khi _Session expired or revoked_: "Your session has expired. Please sign in again."
- **GBR-CM-17**: At submission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount; (2) the credit check on that total. The order is held when at least one of these is true: (a) the dealer's current debt including this order reaches or exceeds the credit limit; (b) the dealer has remaining debt overdue more than 3 months (GBR-AC-07); (c) the last debt import marks the dealer as bad debt. The order is still submitted. It is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director. The request records the reasons (a, b, c) and a snapshot of the order total, current debt, credit limit and overdue amount (GBR-AC-08). If none of these is true but the current debt including this order reaches the warning level (system parameter, default 80% of the limit), the system only shows MSG-CM-33. The credit check never blocks submission. _(Áp dụng: Order submission)_
- **GBR-CM-19**: A Sales discount up to the permitted maximum (system parameter, default 65%) is accepted automatically. A higher discount requires a reason; the order is submitted with the flag "On Hold – Discount" and an approval request is created for the Director (GBR-DR-09). _(Áp dụng: Pricing (Sales))_


## UC-DE-04 View Order List

**Actor chính:** Dealer (Branch account / Head Office account) Sales

**Actor phụ:** None

**Mô tả:** Allows the Branch, the Dealer (Head Office account) or the Sales to view, search and filter the RX orders within their data scope. A Branch account sees the orders of its own branch, a Head Office account sees the orders of all branches of its dealer, and a Sales sees the orders of the dealers assigned to them. Each order shows its code, order date, dealer and branch, customer name, lens product, total, status and Sales in charge, with price columns according to the user's role. Draft orders are visible only to their creator. The user can open an order to view its details. No data is changed.

**Tiền điều kiện:** User has logged in with the Dealer or Sales role. Dealer account is active. For Sales, at least one dealer is assigned to them.

**Luồng chính:**

View list order User selects "Orders" from the main menu. System retrieves the orders within the user's data scope (GBR-CM-03, GBR-CM-23), using the default view (GBR-CM-24): Order date in the current month Sorted by order date, newest first 20 rows per page (GBR-CM-21) System displays the order list (GBR-CM-22). Each row shows: order code, order date, dealer & branch, customer name, lens product, total, order status and Sales in charge. Price columns follow the user's role (GBR-CM-08). The use case ends. Extension point "View order details": at step 3, the user selects an order.

**Luồng phụ:**

- **Step 1.1_Sales opens the orders of one assigned dealer** On the "View list dealer be assigned" screen, Sales selects "View Orders" for a dealer. System uses the selected dealer as the filter, with no date limit. Return to step 2. 
  - **Step 3.1_Search and filter** User enters a keyword (order code or customer name) and/or selects filters: order date from – to, order status (GBR-CM-24). User selects "Search". Return to step 2 with the new criteria, starting from page 1 (GBR-CM-21). 
  - **Step 3.2_Sales filters by dealer and branch** Sales selects a dealer from the list of dealers assigned to them (GBR-CM-23). System loads the branches of the selected dealer into the Branch filter. Sales may select a branch, then selects "Search". Return to step 2 with the new criteria. 
  - **Step 3.3_Head Office account filters by branch** User selects a branch of their dealer from the Branch filter. The Branch filter is not available to a Branch account (GBR-CM-23). User selects "Search". Return to step 2 with the new criteria. 
  - **Step 3.4_Sort or change page** User sorts by a column or moves to another page (GBR-CM-21). Return to step 2 with the same criteria. 
  - **Step 3.5_Clear filters** User selects "Clear filters". System resets the keyword and filters to the default view (GBR-CM-24). Return to step 2. 
  - **Step 3.6_No order found** No order matches the criteria. System shows MSG-CM-01 in the list area. User can change the criteria (flow 3.1 to 3.3) or leave the screen. The use case ends.

**Ngoại lệ:**

- **Step 2.1_Invalid search criteria** The criteria entered in flow 3.1 to 3.3 are invalid (GBR-CM-24): The "from" date is later than the "to" date: MSG-CM-39. The keyword exceeds the maximum length: MSG-CM-08. System shows the error under the invalid field and keeps the current list. Return to step 3. 
  - **Step 2.2_Dealer or branch outside the user's scope** The criteria contain a dealer or branch that is not in the user's data scope. The server rejects the request with MSG-CM-23 (GBR-CM-03, GBR-CM-23). System keeps the current list. Return to step 3. 
  - **Step 2.3_Data cannot be loaded** System shows MSG-CM-40 and an empty list. The user can reload the page (return to step 2) or leave the screen. The use case ends.

**Hậu điều kiện (trạng thái sau):** Success: the system displays the orders that are within the user's data scope (GBR-CM-23) and match the selected criteria. Failure: no order list is displayed and an error message is shown. In both cases, no data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-23**: Order list data scope: a Branch account sees only the orders of its own branch; a Head Office account sees the orders of all branches of its dealer; a Sales sees the orders of the dealers assigned to them. Draft orders are visible only to their creator (GBR-CM-18). _(Áp dụng: Order list, order detail)_
- **GBR-CM-24**: The default order list shows orders with order date in the current month, sorted by order date (newest first), then by order code (descending). The keyword matches order code or customer name; it is partial, case-insensitive and ≤ 100 characters. The "from" date cannot be later than the "to" date. The keyword and all filters are combined (AND). _(Áp dụng: Order list)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-CM-08**: Dealer screens show retail prices only; discount and net amount are visible to Sales, Accounting and Management. _(Áp dụng: Order form, list, detail)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-DE-13 Edit Returned Order

> ⚠ **Cập nhật 13/11 (nhóm chốt, Report 3 bản 15, GBR-DE-03, GBR-CM-17, GBR-CM-19):**
> - **Đơn Returned for Clarification không tính vào credit cho tới khi gửi lại; gửi lại chạy lại kiểm chiết khấu và hạn mức; CS thấy các trường đã sửa (nhóm chốt 13/11, UC-DE-13).**
> - Dealer Head Office, Branch (đơn của chi nhánh mình) hoặc Sales được giao sửa và gửi lại. "Lưu nháp" giữ trạng thái Returned; "Gửi lại" chạy lại dữ liệu RX, giá, chiết khấu, hạn mức (MSG-CM-34 nếu sẽ bị giữ), giữ mã đơn.
> - Màn sửa hiện lý do, người trả, thời gian; đánh dấu các trường đã đổi so với lúc bị trả về. CS / Lab thấy bảng trường đã sửa (cũ → mới) khi xét lại đơn.
> - Dealer / Branch không thấy giá sau chiết khấu, công nợ (GBR-CM-25). Đơn Sales có chiết khấu vượt mức: chỉ Sales sửa được chiết khấu.

**Actor chính:** Dealer (Head Office account / Branch)

**Actor phụ:** None

**Mô tả:** Allows the Dealer, Branch or Sales to edit an RX order that CS has returned for correction and submit it again. The user sees the reason given by CS, corrects the lens, RX data, frame and fitting, services and notes, and resubmits the order. The system validates the order again, recalculates the prices, checks the discount and the dealer's credit, and saves the changes under the same order code with a new price snapshot. The order goes back to the CS queue, or is held until the required approval is given.

**Tiền điều kiện:** User has logged in with the Dealer, Branch or Sales role. The order has status "Returned for Clarification" (GBR-DE-12). The order is within the user's data scope (GBR-CM-23). User is on the Order Detail screen of the order (UC-DE-02).

**Luồng chính:**

**Edit returned order** User selects "Edit order". System opens the RX order form pre-filled with the current order data and shows the return reason from CS. The order header is read-only (GBR-DE-12): Order code and order date Dealer, branch and Sales in charge User changes the order data (GBR-DE-12): Lens product RX data of each eye Frame and fitting data Tint and additional services Special notes and product photos System validates each changed field as it is entered (GBR-CM-02, GBR-CM-13, GBR-CM-14) and recalculates the retail total (GBR-CM-15). Changed fields are highlighted. User clicks "Resubmit Order". System asks for confirmation (MSG-DE-20), and the user confirms. System re-validates the whole order on the server: permission, data scope, order status, mandatory fields, input format, product combination and discount (GBR-CM-03, GBR-CM-11 to GBR-CM-15, GBR-CM-19, GBR-DE-12). System checks the dealer's credit with the new order total (GBR-CM-17). The dealer is within the credit limit. System saves the changes under the same order code with a new price snapshot (GBR-CM-07) and sets the status to "Pending" (GBR-DE-12). System records the change in the Audit Log with the old and new values (GBR-DE-12). System pushes the order back to the CS queue and notifies CS. System shows MSG-DE-21 and opens the Order Detail screen.

**Luồng phụ:**

- **Step 2.1_Sales edits the order** The user is the Sales in charge of the dealer. System also shows the Discount area. Sales may change the discount % or the net amount after discount; system recalculates the wholesale total (GBR-CM-15). Return to step 3. 
  - **Step 2.2_Cancel** At any step from step 2 to step 5, user clicks "Cancel". If data has been changed, system asks for confirmation (MSG-DE-22). System discards the changes and returns to the Order Detail screen. The order stays "Returned for Clarification". The use case ends. 
  - **Step 4.1_RX data exceeds the production limit** System highlights the affected eye and shows warning MSG-CM-06 (GBR-CM-02). The order is not blocked. System adds the mandatory over-spec service and marks the order "Over production limit". Return to step 5. 
  - **Step 5.1_User does not confirm** User closes the MSG-DE-20 dialog. System returns to the form and saves nothing. Return to step 3. 
  - **Step 6.1_Discount exceeds the permitted maximum (Sales only)** System shows MSG-CM-22 and requires Sales to enter the reason (GBR-CM-19). If Sales cancels, return to step 3. Sales enters the reason and confirms. Return to step 7. At step 8, the order is saved as "Pending" with the flag "On Hold – Discount", and an approval request is created for the Director. At step 10, the order is not pushed to the CS queue (GBR-CM-20). 
  - **Step 7.1_Credit warning (debt at the warning level)** System shows MSG-CM-33 (for information only). Return to step 8. 
  - **Step 7.2_Credit limit exceeded, overdue debt or bad debt** System shows MSG-CM-34, and the user confirms. If the user does not confirm, return to step 3. At step 8, the order is saved as "Pending" with the flag "On Hold – Credit", and a credit request is created for the Accountant or the Director (GBR-CM-17). At step 10, the order is not pushed to the CS queue (GBR-CM-20).

**Ngoại lệ:**

Step 4.2_Invalid input 1. System shows an error under the invalid field: • A required value is empty: MSG-CM-02 • A value is not in a valid format: MSG-CM-03 • A value is out of its allowed range: MSG-CM-04 • CYL ≠ 0 but AXIS is empty: MSG-CM-07 • A text field exceeds its maximum length: MSG-CM-08 • The selected options are not available for sale: MSG-CM-21 • The quantity of both eyes is 0: MSG-CM-38 2. User corrects the value. Return to step 3. Step 6.1_Order outside the user's scope 1. The order does not belong to the user's branch, dealer or assigned dealers (GBR-CM-23). 2. The server rejects the request with MSG-CM-23 (GBR-CM-03). Nothing is saved. The use case ends. Step 6.2_Order is no longer returned 1. Since the form was opened, the order status is no longer "Returned for Clarification" (GBR-DE-12). 2. System shows MSG-DE-23. Nothing is saved. The use case ends. Step 8.1_System error 1. The changes cannot be saved. System shows MSG-DE-24 and saves nothing. The entered data is kept on the form. 2. User can retry. Return to step 5. Step 8.2_Session expired 1. At any step, the user's session has expired. System shows MSG-CM-12 and redirects to the Sign-in screen. The use case ends.

**Hậu điều kiện (trạng thái sau):** The order keeps its order code and has the corrected data with a new price snapshot (GBR-CM-07, GBR-DE-12). The order status is "Pending": back in the CS queue, or with the flag "On Hold – Discount" (flow 6.1) and/or "On Hold – Credit" (flow 7.2) until the required approval is given (GBR-CM-20). The old values are kept in the Audit Log. CS has been notified when the order is back in the CS queue.

**Luật / thông báo được tham chiếu:**

- **GBR-DE-12**: An order can be edited only while its status is "Returned", by a user within its data scope (GBR-CM-23). The order code, order date, dealer, branch and Sales in charge cannot be changed. The return reason from CS is shown on the form. Resubmission runs the full validation, price, discount and credit checks again (GBR-CM-13 to GBR-CM-19) and saves a new price snapshot (GBR-CM-07). The old values are kept in the audit log. After resubmission the status becomes "Pending" or “Waiting” and the order goes back to the CS queue unless a hold flag is set (GBR-CM-20). _(Áp dụng: Edit returned order)_
- **GBR-CM-23**: Order list data scope: a Branch account sees only the orders of its own branch; a Head Office account sees the orders of all branches of its dealer; a Sales sees the orders of the dealers assigned to them. Draft orders are visible only to their creator (GBR-CM-18). _(Áp dụng: Order list, order detail)_
- **GBR-CM-02**: An eye is over the technical limit when SPH or CYL is outside the range for the selected lens type × index, or SPH + CYL goes beyond Mcomp. Such an eye is accepted only with the mandatory over-spec service and an automatic lab note, and the order is marked "Over production limit" for CS/Lab review. _(Áp dụng: Order entry)_
- **GBR-CM-13**: SPH and CYL accept 0 or 0.00 without a sign. Non-zero values need a +/− sign and 2 decimals, in 0.25 D steps. ADD is 0 or positive (+), in 0.25 D steps. AXIS is required when CYL ≠ 0 and must be an integer from 0 to 180. Quantity per eye defaults to 1, and at least one eye must be > 0. If a prism value is entered, a base direction is required. _(Áp dụng: Order entry)_
- **GBR-CM-14**: Only valid product combinations can be ordered. Each level shows only options valid for the previous selections and with an active price. Photochromic hides tint. Services are filtered by lens type and index. Corridor shows only the values mapped to the selected design. _(Áp dụng: Order entry)_
- **GBR-CM-15**: Retail total = lens retail price + Σ selected service prices. Order total = retail total × (1 − discount %), or the net amount entered by Sales. Prices on the order include VAT (A3). A Dealer's own order uses the dealer's default discount. _(Áp dụng: Pricing)_
- **MSG-DE-20** [Confirmation dialog] khi _Before resubmitting a returned order_: "Resubmit order {order code} with your changes? It will be sent back to CS."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-11**: The order header is filled from the login account. A Branch account is fixed to its dealer and branch. A Head Office account selects one branch of its chain. A Sales account selects only among its assigned dealers. Tax code and Sales in charge come from dealer master data. _(Áp dụng: Order entry)_
- **GBR-CM-19**: A Sales discount up to the permitted maximum (system parameter, default 65%) is accepted automatically. A higher discount requires a reason; the order is submitted with the flag "On Hold – Discount" and an approval request is created for the Director (GBR-DR-09). _(Áp dụng: Pricing (Sales))_
- **GBR-CM-17**: At submission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount; (2) the credit check on that total. The order is held when at least one of these is true: (a) the dealer's current debt including this order reaches or exceeds the credit limit; (b) the dealer has remaining debt overdue more than 3 months (GBR-AC-07); (c) the last debt import marks the dealer as bad debt. The order is still submitted. It is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director. The request records the reasons (a, b, c) and a snapshot of the order total, current debt, credit limit and overdue amount (GBR-AC-08). If none of these is true but the current debt including this order reaches the warning level (system parameter, default 80% of the limit), the system only shows MSG-CM-33. The credit check never blocks submission. _(Áp dụng: Order submission)_
- **GBR-CM-07**: Prices and discounts in effect at submission are frozen in the order; catalog changes apply only to new orders. _(Áp dụng: Pricing)_
- **MSG-DE-21** [Toast] khi _Returned order resubmitted_: "Order {order code} has been resubmitted."
- **MSG-DE-22** [Confirmation dialog] khi _Cancel editing a returned order_: "Discard your changes to order {order code}? The order will stay returned."
- **MSG-CM-06** [Banner (warning)] khi _Eye over the technical limit_: "{eye}: │SPH│ + │CYL│ = {value} exceeds the limit {mcomp} for {lens type} {index}. Service {code} has been added; the Lab will confirm feasibility."
- **MSG-CM-22** [Banner (error)] khi _Discount above the permitted maximum_: "The discount exceeds {max}%. Please enter a reason; the order will be sent to the Director for approval."
- **GBR-CM-20**: The hold flags are set at submission (GBR-CM-17, GBR-CM-19) and are removed by different deciders. "On Hold – Discount" is removed by the Director (UC-DR-08). "On Hold – Credit" is removed by the Accountant or the Director (UC-AC-08). The two decisions are independent: neither waits for the other, and they can be given in either order. The order enters the CS/Lab queue only when no hold flag remains. CS/Lab and the Lab Leader never decide holds. When one request is rejected, the other pending request of the same order becomes "Closed". A rejected credit request sets the order to "Rejected". A rejected discount request sets the order to "Returned for Clarification". When the Sales resubmits, GBR-CM-19 and GBR-CM-17 run again on the new total, and new requests are created if needed. _(Áp dụng: Order lifecycle)_
- **MSG-CM-33** [Banner (warning)] khi _Dealer debt at 80–99% of the credit limit_: "Dealer debt has reached {x}% of the credit limit."
- **MSG-CM-34** [Confirmation dialog] khi _Credit limit exceeded or debt overdue more than 3 months_: "The dealer has exceeded the credit limit, has debt overdue more than 3 months or is marked as bad debt. This order will be put on hold until the Accountant or the Director approves it. Continue?"
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-04** [In red, under the field] khi _Value out of range_: "{field} must be between {min} and {max}."
- **MSG-CM-07** [In red, under AXIS] khi _CYL ≠ 0 and AXIS empty_: "AXIS is required when CYL is not 0."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-21** [In red, under the lens section] khi _No active product/price for the options_: "This combination is not available for sale. Please choose other options."
- **MSG-CM-38** [In red, under QTY] khi _Both eye quantities are 0_: "At least one eye must have a quantity greater than 0."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-DE-23** [Banner (error)] khi _Order is no longer returned_: "Order {order code} can no longer be edited because its status is {status}."
- **MSG-DE-24** [Banner (error)] khi _Changes cannot be saved_: "Unable to save your changes. Please try again."
- **MSG-CM-12** [In line (login)] khi _Session expired or revoked_: "Your session has expired. Please sign in again."


## UC-DE-05 View credit status

**Actor chính:** Dealer (Head Office account)

**Actor phụ:** None

**Mô tả:** Allows the Dealer to view the current credit status of their dealer account: credit limit, current debt, available credit, debt overdue more than 3 months, credit status and debt warning, together with the payments that are pending confirmation. The figures are calculated by the system from the data of the factory's accounting and cannot be edited. Only the Head Office account can view this information.

**Tiền điều kiện:** User has logged in with the Dealer role (Head Office account) (GBR-DE-04). The dealer account is active.

**Luồng chính:**

**View Credit Status** User selects "Credit Status" from the main menu. System checks that the account is the Head Office account of the dealer (GBR-CM-03, GBR-DE-04). System calculates the credit figures of the dealer (GBR-DE-05). System displays the credit status (GBR-CM-22, GBR-DE-05): Credit limit Current debt Available credit Debt overdue more than 3 months Credit status Last cut-off date System displays the payments that are pending confirmation: Transaction code Payment date Amount The use case ends.

**Luồng phụ:**

- **Step 3.1_No debt balance imported yet** No debt balance has been imported for the dealer yet. System counts the imported balance as 0 and shows MSG-DE-11 (GBR-DE-05). Return to step 4. 
  - **Step 4.1_Dealer has a debt warning** The dealer has debt overdue more than 3 months or a debt warning (GBR-DE-05). System shows MSG-DE-12 above the credit status. Return to step 5. 
  - **Step 5.1_No pending payment** The dealer has no pending payment. System shows MSG-CM-01 in the pending payments area. Return to step 6. 
  - **Step 5.2_Open a pending payment** User selects a pending payment. System opens the Payment Transaction Detail screen (UC-DE-10). The use case ends.

**Ngoại lệ:**

- **Step 2.1_Branch account** The account is a Branch account (GBR-DE-04). The server rejects the request with MSG-CM-23 (GBR-CM-03). The use case ends. 
  - **Step 3.2_Data cannot be loaded** System shows MSG-CM-40. User can reload the page. Return to step 3.

**Hậu điều kiện (trạng thái sau):** The Head Office account views the credit status of its own dealer, calculated at the time of loading (GBR-DE-05). Pending payments are shown but not deducted from the debt. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DE-04**: Debt, credit and payment information is visible only to the Head Office account of the dealer and only for its own dealer. A Branch account cannot open the credit status, branch list, payment or payment history screens. A Head Office account sees only the branches, orders and payments of its own dealer. _(Áp dụng: Credit status, branches, payments)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-DE-05**: The credit figures shown to the dealer are calculated by the system and cannot be edited: credit limit, current debt, available credit (= credit limit − current debt, can be negative), debt overdue more than 3 months, credit status (Normal, Near limit, Over limit, Overdue > 3 months, Bad debt) and the last cut-off date. Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. The debt warning stays visible as long as the last import shows an overdue amount or a warning. _(Áp dụng: Credit status)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-DE-11** [Banner (info)] khi _No debt balance imported yet_: "No debt balance has been imported yet. The imported balance is counted as 0."
- **MSG-DE-12** [Banner (warning)] khi _Dealer has a debt warning_: "Debt warning ({cut-off date}): overdue more than 3 months {amount} VND. Please contact your Sales to arrange payment."
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-DE-06 View Branch List

**Actor chính:** Dealer (Head Office account)

**Actor phụ:** None

**Mô tả:** Allows the Dealer to view, search and filter the list of branches of their dealer, with each branch's code, name, delivery address, receiver, phone, email and status. Branch accounts are created and maintained by the Sales in charge; the Dealer can only view them. Branches of other dealers are not displayed, and no data is changed.

**Tiền điều kiện:** User has logged in with the Dealer role (Head Office account) (GBR-DE-04). The dealer account is active.

**Luồng chính:**

**View Branch List** User selects "Branch list" from the main menu. System retrieves the branches of the user's dealer (GBR-CM-03, GBR-DE-04). Default view (GBR-DE-06, GBR-CM-21): All statuses Sorted by branch code, ascending 20 rows per page System displays the list (GBR-CM-22). Each row shows: Branch code Branch name Delivery address Receiver name Phone Email Status (Active / Inactive) User enters a search keyword (branch code or branch name) and/or selects filters (GBR-DE-06): Status User clicks "Search". System validates the filters and reloads the list from page 1 (GBR-CM-21). User may sort by a column or move between pages (GBR-CM-21). User selects a branch. System opens the Branch Detail screen (UC-DE-07). The use case ends.

**Luồng phụ:**

- **Step 2.1_Dealer has no branch** The dealer has no branch. System shows MSG-CM-01 and the note "Please contact your Sales to create a branch." The use case ends. 
  - **Step 5.1_No branch found** No branch matches the keyword or filters. System shows MSG-CM-01 in the list area. User changes the keyword or filters. Return to step 4. 
  - **Step 5.2_Clear filters** User clicks "Clear filters". System resets the keyword and filters to the default view (GBR-DE-06). Return to step 2.

**Ngoại lệ:**

- **Step 2.2_Branch account** The account is a Branch account (GBR-DE-04). The server rejects the request with MSG-CM-23 (GBR-CM-03). The use case ends. 
  - **Step 2.3_Data cannot be loaded** System shows MSG-CM-40 and an empty list. User can reload the page. Return to step 2. 
  - **Step 5.3_Invalid filter** The keyword exceeds the maximum length. System shows MSG-CM-08 under the field (GBR-DE-06). User corrects the keyword. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The list shows only the branches of the user's dealer that match the criteria (GBR-DE-04). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DE-04**: Debt, credit and payment information is visible only to the Head Office account of the dealer and only for its own dealer. A Branch account cannot open the credit status, branch list, payment or payment history screens. A Head Office account sees only the branches, orders and payments of its own dealer. _(Áp dụng: Credit status, branches, payments)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-DE-06**: The default branch list shows all branches of the dealer sorted by branch code, ascending. The keyword matches branch code or branch name; it is partial, case-insensitive and ≤ 100 characters. Filter: status. The keyword and the filter are combined (AND). _(Áp dụng: Branch list)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


## UC-DE-07 View Branch Detail

**Actor chính:** Dealer (Head Office account)

**Actor phụ:** None

**Mô tả:** Allows the Dealer to view the details of one of their branches in three tabs: branch information, order summary and order list. The order summary shows the number of orders by status, the retail total and the paid amount; the order list shows the RX orders of the branch. Prices follow the dealer's display rules, and no data is changed.

**Tiền điều kiện:** User has logged in with the Dealer role (Head Office account) (GBR-DE-04). User is on the Branch List screen (UC-DE-06).

**Luồng chính:**

**View Branch Detail** User selects a branch in the branch list. System retrieves the branch and checks that it belongs to the user's dealer (GBR-CM-03, GBR-DE-04). System displays the Branch Detail screen with 3 tabs: "Branch information", "Order summary" and "Order list". The "Branch information" tab is opened by default (GBR-DE-07). System displays the branch information (GBR-CM-22): Branch code Branch name Delivery address Receiver name Phone Email Status (Active / Inactive) Branch login account (user name) The use case ends.

**Luồng phụ:**

- **Step 4.1_View tab****"****Order summary****"** User selects the "Order summary" tab. System displays the order summary of the branch (GBR-DE-07, GBR-CM-25): Total number of RX orders Number of orders by status Retail total Paid amount Return to step 5. 
  - **Step 4.2_View tab****"****Order list****"** User selects the "Order list" tab. System displays the RX orders of the branch, newest first, 20 rows per page (GBR-DE-07, GBR-CM-21). Each row shows: Order code Order date Customer name Retail total Paid amount Order status User may select an order. System opens the Order Detail screen (UC-DE-02). The use case ends. 
  - **Step 4.3_Branch has no order** The branch has no RX order. The "Order summary" tab shows all values as 0, and the "Order list" tab shows MSG-CM-01. Return to step 5. 
  - **Step 5.1_Back to the branch list** User selects "Back". System returns to the Branch List with the previous search criteria (UC-DE-06). The use case ends.

**Ngoại lệ:**

- **Step 2.1_Branch not found or outside the user's scope** The branch does not exist or does not belong to the user's dealer (GBR-DE-04). System shows MSG-CM-24 and returns to the Branch List. The use case ends. 
  - **Step 2.2_Data cannot be loaded** System shows MSG-CM-40 in the current tab. User can reload the page. Return to step 2.

**Hậu điều kiện (trạng thái sau):** The Head Office account views the information, order summary and order list of one of its branches (GBR-DE-07). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DE-04**: Debt, credit and payment information is visible only to the Head Office account of the dealer and only for its own dealer. A Branch account cannot open the credit status, branch list, payment or payment history screens. A Head Office account sees only the branches, orders and payments of its own dealer. _(Áp dụng: Credit status, branches, payments)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-DE-07**: The branch detail has three tabs: Branch information, Order summary and Order list. The order summary counts all submitted orders of the branch by status and shows the retail total and paid amount (GBR-CM-25). The order list shows the orders of the branch, newest first. Draft orders are not counted. _(Áp dụng: Branch detail)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-CM-25**: Price and credit information on the order screens depends on the role: a Branch account sees retail prices and the retail total only; a Head Office account also sees the dealer's credit status and current debt; Sales, Accountant and Director also see the discount % and the order total (wholesale). Payments are not allocated to orders, so no paid amount is shown per order. _(Áp dụng: Order detail, order list)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-DE-09 View payment transaction list

**Actor chính:** Dealer (Head Office account)

**Actor phụ:** None

**Mô tả:** Allows the Dealer to view, search and filter the payment transactions recorded for their dealer by the Sales, in all statuses (Pending, Confirmed, Rejected), with a summary of the number and total amount by status. The Dealer uses the list to find the transactions to pay and to follow whether each payment has been confirmed. Transactions of other dealers are not displayed, and no data is changed.

**Tiền điều kiện:** User has logged in with the Dealer role (Head Office account) (GBR-DE-04). The dealer account is active.

**Luồng chính:**

**View Payment Transaction List** User selects "Payments" from the main menu. System loads the payment transactions of the user's dealer (GBR-CM-03, GBR-DE-04). Default view (GBR-DE-08, GBR-CM-21): Payment date in the current month Sorted by payment date, newest first 20 rows per page System displays the list (GBR-CM-22). Above the list, the system shows the number and total amount of the filtered transactions by status (GBR-DE-08). Each row shows: Transaction code Amount Payment method Payment date Status (Pending / Confirmed / Rejected) Paid by dealer (Yes / No) User enters a search keyword (transaction code or bank reference number) and/or selects filters (GBR-DE-08): Status Payment method Payment date from – to User clicks "Search". System validates the filters (GBR-DE-08), reloads the list from page 1 and updates the summary. User may sort by a column or move between pages (GBR-CM-21). User selects a transaction. System opens the Payment Transaction Detail screen (UC-DE-10). The use case ends.

**Luồng phụ:**

- **Step 3.1_No transaction found** System shows MSG-CM-01 in the list area. The summary shows 0. User changes the keyword or filters. Return to step 4. 
  - **Step 4.1_Clear filters** User clicks "Clear filters". System resets the keyword and filters to the default view (GBR-DE-08). Return to step 2. 
  - **Step 7.1_Pay a pending transaction** User selects "Pay" on a transaction with status "Pending" that is not yet marked as paid (GBR-DE-10). System starts UC-DE-11. The use case ends.

**Ngoại lệ:**

- **Step 2.1_Branch account** The account is a Branch account (GBR-DE-04). The server rejects the request with MSG-CM-23 (GBR-CM-03). The use case ends. 
  - **Step 2.2_Data cannot be loaded** System shows MSG-CM-40 and an empty list. User can reload the page. Return to step 2. 
  - **Step 5.1_Invalid filter** System shows an error under the invalid field (GBR-DE-08): The "from" date is later than the "to" date: MSG-CM-39 The keyword exceeds the maximum length: MSG-CM-08 User corrects the filter. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The list shows only the payment transactions of the user's dealer that match the criteria (GBR-DE-04). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DE-04**: Debt, credit and payment information is visible only to the Head Office account of the dealer and only for its own dealer. A Branch account cannot open the credit status, branch list, payment or payment history screens. A Head Office account sees only the branches, orders and payments of its own dealer. _(Áp dụng: Credit status, branches, payments)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-DE-08**: The default payment list shows the transactions of the dealer with payment date in the current month, newest first. The keyword matches transaction code or bank reference number; it is partial, case-insensitive and ≤ 100 characters. Filters: status, payment method, payment date from – to; the "from" date cannot be later than the "to" date. All are combined (AND). Above the list, the system shows the number and total amount of the filtered transactions by status. _(Áp dụng: Payment list)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **GBR-DE-10**: A transaction can be paid only when it belongs to the dealer, has status "Pending", payment method "Bank transfer" and is not yet marked as paid. The transfer date is required and cannot be later than today. The bank reference number is optional, ≤ 50 characters. The transfer receipt is optional: JPG, PNG or PDF, ≤ 5 MB. Marking as paid does not change the status or the debt; the Sales in charge and Accounting are notified, and Accounting confirms the payment against the bank statement. _(Áp dụng: Pay transaction)_
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


## UC-DE-10 View payment transaction detail

**Actor chính:** Dealer (Head Office account)

**Actor phụ:** None

**Mô tả:** Allows the Dealer to view all information of a payment transaction of their dealer: transaction code, transfer content, amount, payment method, payment date, status and payment proof. For a pending transaction the screen shows how to pay; for a confirmed transaction it shows the actual receipt date; for a rejected transaction it shows the reason. No data is changed.

**Tiền điều kiện:** User has logged in with the Dealer role (Head Office account) (GBR-DE-04). User is on the Payment Transaction List (UC-DE-09), the Credit Status screen (UC-DE-05) or the Payment History screen (UC-DE-12).

**Luồng chính:**

**View Payment Transaction Detail** User selects a payment transaction. System retrieves the transaction and checks that it belongs to the user's dealer (GBR-CM-03, GBR-DE-04). System displays the Payment Transaction Detail screen (GBR-CM-22, GBR-DE-09): Transaction code Transfer content Amount and amount in words Payment method Payment date Status (Pending / Confirmed / Rejected) Payment proof (if any) Created at The use case ends.

**Luồng phụ:**

- **Step 3.1_Transaction is pending** The status is "Pending". System also shows the payment instructions (GBR-DE-09): Factory bank account (bank name, account number, account holder) Transfer content to enter in the bank transfer Note that the amount is deducted from the debt only after Accounting confirms it If the transaction is not yet marked as paid, system shows the button "Pay" (GBR-DE-10). Return to step 4. 
  - **Step 3.2_Transaction is marked as paid** The dealer has already marked the transaction as paid (UC-DE-11). System also shows the transfer date, bank reference number and proof entered by the dealer, and the note "Waiting for confirmation" (GBR-DE-09). Return to step 4. 
  - **Step 3.3_Transaction is confirmed** The status is "Confirmed". System also shows the actual receipt date (GBR-DE-09). Return to step 4. 
  - **Step 3.4_Transaction is rejected** The status is "Rejected". System also shows the reason (GBR-DE-09). Return to step 4. 
  - **Step 3.5_Copy transfer content** User clicks "Copy" next to the transfer content. System copies the transfer content and shows MSG-DE-10. Return to step 3. 
  - **Step 3.6_View payment proof** User selects the payment proof. System displays the image or PDF in full size. User closes it. Return to step 3. 
  - **Step 3.7_Pay the transaction** User clicks "Pay". System starts UC-DE-11. The use case ends.

**Ngoại lệ:**

- **Step 2.1_Transaction not found or outside the user's scope** The transaction does not exist or does not belong to the user's dealer (GBR-DE-04). System shows MSG-CM-24 and returns to the previous screen. The use case ends. 
  - **Step 2.2_Data cannot be loaded** System shows MSG-CM-40. User can reload the page. Return to step 2. 
  - **Step 3.8_Payment proof cannot be opened** The proof file cannot be loaded. System shows MSG-DE-13. User closes the message. Return to step 3.

**Hậu điều kiện (trạng thái sau):** The Head Office account views all information of the payment transaction according to its status (GBR-DE-09). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DE-04**: Debt, credit and payment information is visible only to the Head Office account of the dealer and only for its own dealer. A Branch account cannot open the credit status, branch list, payment or payment history screens. A Head Office account sees only the branches, orders and payments of its own dealer. _(Áp dụng: Credit status, branches, payments)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-DE-09**: The payment detail shows the status-dependent information: payment instructions (factory bank account, transfer content) for "Pending"; transfer date, bank reference number and receipt entered by the dealer when marked as paid; actual receipt date for "Confirmed"; reason for "Rejected". Internal notes of the factory are not shown. _(Áp dụng: Payment detail)_
- **GBR-DE-10**: A transaction can be paid only when it belongs to the dealer, has status "Pending", payment method "Bank transfer" and is not yet marked as paid. The transfer date is required and cannot be later than today. The bank reference number is optional, ≤ 50 characters. The transfer receipt is optional: JPG, PNG or PDF, ≤ 5 MB. Marking as paid does not change the status or the debt; the Sales in charge and Accounting are notified, and Accounting confirms the payment against the bank statement. _(Áp dụng: Pay transaction)_
- **MSG-DE-10** [Toast] khi _Transfer content copied_: "The transfer content has been copied."
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-DE-13** [Toast (error)] khi _Payment proof cannot be opened_: "The file cannot be opened. Please try again later."


## UC-DE-11 Submit payment evidence

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - **Backlog**: theo cô Thu không cần, đại lý không gửi chứng từ thanh toán [file chốt 07/11 C.9].

**Actor chính:** Dealer (Head Office account)

**Actor phụ:** None

**Mô tả:** Allows the head-office account to submit the proof of a bank transfer it has made to the company, with the transfer file, amount, transfer date, bank reference and a note, so that the Sales in charge can record the payment from it. The evidence is for reference only: it does not create a payment transaction and does not change the dealer's current debt or available credit.

**Tiền điều kiện:** The user has signed in with a head-office dealer account (UC-AU-01). The dealer account is active and has a Sales in charge. The dealer has made a bank transfer to the company.

**Luồng chính:**

**Submit payment evidence** The head-office account selects "Payments" from the main menu and selects "Submit Payment Evidence". System displays the evidence form with the dealer code, dealer name and Sales in charge (read-only), and the fields: amount, transfer date, bank reference, note and evidence files. The head-office account enters the amount, transfer date and bank reference, attaches at least one evidence file, optionally enters a note, and selects "Submit". System validates the required fields, the amount, the transfer date and the attached files (GBR-DE-xx). System checks that the dealer account is still active and has a Sales in charge. System saves the evidence with the status "Submitted", the files, the submitting account and the time, and notifies the Sales in charge. System shows MSG-CM-17 and displays the submitted evidence. The use case ends.

**Luồng phụ:**

- **Step 3.1_Remove or replace a file** The head-office account removes an attached file or attaches another file before submitting. System updates the attached file list. Return to step 3. 
  - **Step 3.2_Cancel the form** The head-office account selects "Cancel". System closes the form without saving. The use case ends.

**Ngoại lệ:**

- **Step 4.1_Required information missing or invalid** A required field is empty: System shows MSG-CM-02 under the field. The amount is not greater than zero or the transfer date is in the future: System shows MSG-DE-xx under the field. The note is longer than 255 characters: System shows MSG-CM-08. Return to step 3. 
  - **Step 4.2_Invalid evidence file** A file is not JPG, PNG or PDF, is larger than the allowed size, or more files are attached than allowed (GBR-DE-xx). System shows MSG-DE-xx and does not attach the file. Return to step 3. 
  - **Step 5.2_Account no longer allowed** The dealer account has been deactivated or has no Sales in charge. System shows MSG-DE-xx and saves nothing. The use case ends. 
  - **Step 6.1_Data cannot be saved** System shows an error message and saves neither the evidence nor the files. The head-office account can try again. Return to step 3.

**Hậu điều kiện (trạng thái sau):** Success: the evidence is saved with the status "Submitted", its files, the submitting account and the time, and the Sales in charge is notified. The evidence does not create a payment transaction and does not change the dealer's current debt or available credit; only a payment recorded by Sales and confirmed by the Accountant does. Failure or cancel: no evidence is saved.

**Luật / thông báo được tham chiếu:**

- **MSG-CM-17** [Toast] khi _Record saved_: "Saved successfully."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


---

## UC-SL-18 Update Warranty Request

> ⚠ **UC mới (SRS bản 08/12, BE develop 3447217).** SRS còn lỗi, cần báo nhóm sửa; code làm theo BE:
> - **Luồng chính trong SRS chép nhầm** từ UC huỷ yêu cầu thanh toán ("Cancel Request", MSG-SL-61…). Luồng dưới đây viết lại theo phần mô tả, GBR-SL-35 và BE.
> - **AWAITING_QC:** SRS / GBR-SL-35 chỉ cho thêm ảnh/video; BE cho thêm cả ghi chú (nối vào mô tả) lẫn ảnh. FE theo BE.
> - **Người sửa:** mô tả và GBR-SL-35 ghi "only the Sales in charge", actor ghi Sales, Dealer, Branch; BE cho cả ba (Dealer theo đại lý, Branch theo chi nhánh, Sales theo đại lý đang được giao).

**Actor chính:** Sales, Dealer, Branch

**Actor phụ:** None

**Mô tả:** Allows the Sales in charge to correct a warranty request of an assigned dealer before CS/Lab reviews it, after confirming with the dealer outside the system, and to add photos or videos while the request waits for QC. Once QC has recorded the warranty result, the request is read-only.

**Tiền điều kiện:** User has signed in with the Sales, Dealer or Branch role (UC-AU-01). The warranty request is within the user's data scope. Request status is Submitted, or request status is Accepted and processing status is Awaiting QC.

**Luồng chính (viết lại theo BE, SRS chép nhầm):**

1. User opens the order detail and the warranty request (UC-SL-16), then selects "Update Request Information".
2. System displays the fields that can be updated:
   - Submitted: order item (of the same order), affected eye (R, L or both, only eyes the item has), defect group, description (≤ 255 characters), add photos or videos. Saved photos are not removed; at least one photo or video must remain.
   - Accepted + Awaiting QC, before QC records a result: an additional note and added photos or videos; what was submitted cannot be edited or removed.
3. User updates the information and selects "Save".
4. System rechecks permission, data scope, request status, processing status and version, validates the input, and saves. An order item and eye can have only one open request (WARRANTY_REQUEST_OPEN).
5. System shows MSG-CM-17 and displays the updated request.

**Ngoại lệ:**

- Status changed while the form was open, or QC has already recorded the result: `WARRANTY_REQUEST_UPDATE_NOT_ALLOWED`; stale version: 409. Nothing is saved; the request is reloaded.
- Request outside the user's scope: 404 `RESOURCE_NOT_FOUND`.
- Missing or invalid input: MSG-CM-02 / MSG-CM-03 / MSG-CM-08 under the field.

**Hậu điều kiện (trạng thái sau):** Request status and processing status are not changed. The ticket, the original order and the warranty period are not changed.

**Luật được tham chiếu:** GBR-SL-35 (sau khi gửi: Submitted sửa toàn bộ, Awaiting QC chỉ thêm ảnh/video, QC có kết quả thì chỉ đọc).

## Phụ lục: toàn bộ GBR / MSG của actor này (Report 3, mục V)

### GBR-DE

- **GBR-DE-01**: A recall request can be sent only for a submitted order whose production has not started. Once the order is "In process", it can no longer be recalled. A draft is not recalled; its creator deletes it instead (GBR-CM-18). _(Áp dụng: Recall order)_
- **GBR-DE-02**: The recall reason is required and limited to 255 characters; the description is optional and limited to 255 characters. An order can have only one pending recall request at a time. _(Áp dụng: Recall order)_
- **GBR-DE-03**: A recall request is a request to return the order for correction; it does not change the order data or status. It is saved with status "Pending", the requesting account and time, and CS is notified. Only CS decides it: when CS accepts it, the order status becomes "Returned for Clarification", and the order can be edited and submitted again by a user within its data scope; the resubmission runs the full validation, price, discount and credit checks again (GBR-CM-17, GBR-CM-19). When CS declines it with a reason, the order stays unchanged. _(Áp dụng: Recall order)_
- **GBR-DE-04**: Debt, credit and payment information is visible only to the Head Office account of the dealer and only for its own dealer. A Branch account cannot open the credit status, branch list, payment or payment history screens. A Head Office account sees only the branches, orders and payments of its own dealer. _(Áp dụng: Credit status, branches, payments)_
- **GBR-DE-05**: The credit figures shown to the dealer are calculated by the system and cannot be edited: credit limit, current debt, available credit (= credit limit − current debt, can be negative), debt overdue more than 3 months, credit status (Normal, Near limit, Over limit, Overdue > 3 months, Bad debt) and the last cut-off date. Pending payments are shown separately and never deducted. If no balance has been imported, the imported part is 0. The debt warning stays visible as long as the last import shows an overdue amount or a warning. _(Áp dụng: Credit status)_
- **GBR-DE-06**: The default branch list shows all branches of the dealer sorted by branch code, ascending. The keyword matches branch code or branch name; it is partial, case-insensitive and ≤ 100 characters. Filter: status. The keyword and the filter are combined (AND). _(Áp dụng: Branch list)_
- **GBR-DE-07**: The branch detail has three tabs: Branch information, Order summary and Order list. The order summary counts all submitted orders of the branch by status and shows the retail total and paid amount (GBR-CM-25). The order list shows the orders of the branch, newest first. Draft orders are not counted. _(Áp dụng: Branch detail)_
- **GBR-DE-08**: The default payment list shows the transactions of the dealer with payment date in the current month, newest first. The keyword matches transaction code or bank reference number; it is partial, case-insensitive and ≤ 100 characters. Filters: status, payment method, payment date from – to; the "from" date cannot be later than the "to" date. All are combined (AND). Above the list, the system shows the number and total amount of the filtered transactions by status. _(Áp dụng: Payment list)_
- **GBR-DE-09**: The payment detail shows the status-dependent information: payment instructions (factory bank account, transfer content) for "Pending"; transfer date, bank reference number and receipt entered by the dealer when marked as paid; actual receipt date for "Confirmed"; reason for "Rejected". Internal notes of the factory are not shown. _(Áp dụng: Payment detail)_
- **GBR-DE-10**: A transaction can be paid only when it belongs to the dealer, has status "Pending", payment method "Bank transfer" and is not yet marked as paid. The transfer date is required and cannot be later than today. The bank reference number is optional, ≤ 50 characters. The transfer receipt is optional: JPG, PNG or PDF, ≤ 5 MB. Marking as paid does not change the status or the debt; the Sales in charge and Accounting are notified, and Accounting confirms the payment against the bank statement. _(Áp dụng: Pay transaction)_
- **GBR-DE-11**: The payment history shows only confirmed payments of the dealer, sorted by receipt date, newest first; by default the last 12 months. The "from" date cannot be later than the "to" date. Above the list, the system shows the number of payments and the total amount paid in the period. _(Áp dụng: Payment history)_
- **GBR-DE-12**: An order can be edited only while its status is "Returned", by a user within its data scope (GBR-CM-23). The order code, order date, dealer, branch and Sales in charge cannot be changed. The return reason from CS is shown on the form. Resubmission runs the full validation, price, discount and credit checks again (GBR-CM-13 to GBR-CM-19) and saves a new price snapshot (GBR-CM-07). The old values are kept in the audit log. After resubmission the status becomes "Pending" or “Waiting” and the order goes back to the CS queue unless a hold flag is set (GBR-CM-20). _(Áp dụng: Edit returned order)_

### MSG-DE

- **MSG-DE-01** [Confirmation dialog] khi _Before sending a recall request_: "Send a recall request for order {order code}? If CS accepts it, the order will be returned to you for correction."
- **MSG-DE-02** [Banner (error)] khi _Order is already "In process"_: "Order {order code} is already in process and can no longer be recalled. Please contact CS for support."
- **MSG-DE-03** [Banner (error)] khi _A recall request is already open_: "Order {order code} already has a recall request in progress."
- **MSG-DE-04** [Confirmation dialog] khi _Cancel the recall request form_: "Discard this recall request? All entered data will be lost."
- **MSG-DE-05** [Banner (error)] khi _Recall request cannot be saved_: "Unable to send the recall request. Please try again."
- **MSG-DE-06** [Confirmation dialog] khi _Before marking a transaction as paid_: "Confirm that you have transferred {amount} VND with the content "{transfer content}"? Accounting will check it against the bank statement."
- **MSG-DE-07** [Toast] khi _Transaction marked as paid_: "Payment {code} has been marked as paid. Accounting will confirm it after checking the bank statement."
- **MSG-DE-08** [Banner (error)] khi _Transaction can no longer be paid_: "Transaction {code} can no longer be paid because its status is {status}."
- **MSG-DE-09** [Banner (error)] khi _Transaction already marked as paid_: "Transaction {code} has already been marked as paid."
- **MSG-DE-10** [Toast] khi _Transfer content copied_: "The transfer content has been copied."
- **MSG-DE-11** [Banner (info)] khi _No debt balance imported yet_: "No debt balance has been imported yet. The imported balance is counted as 0."
- **MSG-DE-12** [Banner (warning)] khi _Dealer has a debt warning_: "Debt warning ({cut-off date}): overdue more than 3 months {amount} VND. Please contact your Sales to arrange payment."
- **MSG-DE-13** [Toast (error)] khi _Payment proof cannot be opened_: "The file cannot be opened. Please try again later."
- **MSG-DE-14** [In red, under the field] khi _Invalid receipt file_: "The file must be JPG, PNG or PDF and not larger than 5 MB."
- **MSG-DE-15** [Confirmation dialog] khi _Cancel the Pay form_: "Discard the payment information you entered?"
- **MSG-DE-16** [Banner (error)] khi _Payment information cannot be saved_: "Unable to save the payment information. Please try again."
- **MSG-DE-17** [In red, under the field] khi _Transfer date later than today_: "The transfer date cannot be later than today."
- **MSG-DE-20** [Confirmation dialog] khi _Before resubmitting a returned order_: "Resubmit order {order code} with your changes? It will be sent back to CS."
- **MSG-DE-21** [Toast] khi _Returned order resubmitted_: "Order {order code} has been resubmitted."
- **MSG-DE-22** [Confirmation dialog] khi _Cancel editing a returned order_: "Discard your changes to order {order code}? The order will stay returned."
- **MSG-DE-23** [Banner (error)] khi _Order is no longer returned_: "Order {order code} can no longer be edited because its status is {status}."
- **MSG-DE-24** [Banner (error)] khi _Changes cannot be saved_: "Unable to save your changes. Please try again."
