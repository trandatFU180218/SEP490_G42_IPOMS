# IPOMS – Luồng, trạng thái và luật dùng chung (Report 3)

Trích nguyên văn Report 3 mục I.2 (luồng chính, trạng thái) và I.3.3 (DR). Đọc kèm `00-quyet-dinh-moi-nhat.md` – một số bảng ở đây còn tên công đoạn cũ (Tapping, Tinting, Stamping) và QC2 'sau AR'.


The committed scope is described by the end-to-end flows below. Each flow is a swimlane diagram; the lane "IPOMS" shows what the system does automatically. The order status lifecycle that ties the flows together is given in 2.7 and the order item status lifecycle in 2.8.

### 2.1 RX Order Intake (BF-01)

**Trigger: A Dealer (Head Office or Branch) or a Sales staff member on its behalf selects ****"****Create RX Order****"****.**

**End condition: The order is Pending in the CS/Lab queue; or it is Pending with the flag ****"****On Hold – Credit****"**** or ****"****On Hold – Discount****"**** waiting for a credit or discount decision (GBR-CM-17, GBR-CM-19); or it remains a Draft.**

*Figure 2.1: BF-01 – RX order intake*

### 2.2 Order Confirmation & Production Preparation (BF-02)

**Trigger: An RX order is Pending in the CS/Lab queue after RX Order Intake (no hold flag remains).**

**End condition:**

- **Received: CS/Lab has checked the order information and passes the order to the Lab Leader for the technical review (UC-CS-01).**

- **Waiting Blank: during the technical review the Lab Leader finds that the blank is not available and records the expected date UC-LL-01 (Waiting Blank); CS/Lab informs the dealer and returns the order to its entrant if the dealer does not wait (UC-CS-12).**

- **Returned (recall): CS/Lab accepts a recall request sent before production (UC-CS-02); the entrant corrects and resubmits the order (UC-DE-13).**

*Figure 2.2: BF-02 –** **Order Confirmation **&** Production Preparation*

### 2.3 Lab Technical Review & Job Release (BF-03)

**Trigger: CS/Lab has received an order (status Received).**

**End condition: Ready for Production (JOB numbers, blank code and route recorded – UC-LL-01), Waiting Blank (UC-LL-13) or Cannot Produce, after which CS/Lab returns the order to its entrant (UC-LL-03, UC-CS-12).**

*Figure 2.3.1: Order approvement workflow*

*Figure 2.3.2: Create rejection report workflow*

### 2.4 Production Progress Tracking (BF-04)

**Trigger:** A worker scans a LensWare JOB ticket after the Lab Leader has released the order with its JOB numbers and production route (Ready for Production).

**End condition:**The assigned stage is In Progress after Start, or Finished after Complete, with processing results saved and the JOB advanced according to its production route.



*Figure 2.4: BF-04 – Production progress tracking*

### 2.5 QC Inspection & Defective Lens Handling

**Trigger: **

**-An order item reaches a required QC1 or QC2 inspection checkpoint, or a Production Worker reports a defective lens during production (UC-WK-03).**

**End Conditions:**

**- QC Pass: The lens passes the required inspection and continues to the next applicable production stage. After QC2, the lens proceeds to the final production stage and becomes eligible for packing and delivery according to the approved production route.**

**- QC Fail: QC records a defect report with the inspection checkpoint, defect group, responsible production stage, responsible worker, and recommended corrective action.**

**- Rework: The Lab Leader approves corrective processing on the existing lens. The lens retains its original blank and returns to an eligible earlier production stage.**

**- Remake: The Lab Leader approves complete reproduction using a new blank. A new production attempt begins at Stage 1 (Tapping).**

**- Cancelled: the Lab Leader stops production of the item permanently with a mandatory reason; the order is Cancelled (final, non-restorable) when no active JOB remains in production, and CS/Lab receives the reason to inform the dealer (UC-LL-08).**

**Only the Lab Leader may approve the final corrective action. QC provides the inspection result and recommendation but does not independently authorize Rework or Remake.**



*Figure 2.5.1: Confirm QC pass workflow*

*Figure 2.5.2: Create QC report workflow*

*Figure 2.5.3: Update order item status workflow*

### 2.6 Order Delivery Status Management

**Trigger: The stage 5 worker has packed the pairs of an order (Ready to Delivery, UC-WK-05).**

**End condition: The order is On Delivering (UC-CS-08), Success Delivery with at least one proof photo, or Fail Delivery with the reason (UC-CS-03); several deliveries per order are allowed with complete pairs only (DR-13). Every change is kept in the audit log.**



*Figure 2.6: Order delivery status management*

### 2.7 Order Status Lifecycle

The Order Status Lifecycle represents the overall business and operational state of an RX Order, from order creation through order review, production, and delivery.

Order Status is distinct from Production Stage, Stage Execution Status, QC Inspection Result, and Item Disposition Status. These concepts are managed at different levels and must not be treated as interchangeable statuses.

Some order status transitions are explicitly performed by authorized users, while others are derived by IPOMS from the production progress, QC results, packing records, and delivery records of the order's items.

An RX Order may contain multiple Order Items, and each Order Item may contain multiple lens pairs or eye quantities. The order-level status therefore represents the overall state of the order and must be derived consistently from its underlying items and operational records.

Credit and discount approval holds are maintained as separate order-level conditions. An order with a pending hold remains in Pending status and cannot enter the CS/Lab processing queue until all required approvals have been completed.

Warranty requests have their own lifecycle (RequestStatus and ProcessingStatus). Only a free warranty Rework that reuses the original order sets the order to Warranty In Progress (GBR-LL-32); otherwise the original order keeps its delivery status.

Table 2.7 defines the supported order statuses, their business meanings, and the actors or system events responsible for their transitions.

*Figure 2.7: RX order status lifecycle*

Table 2.7 lists the order statuses used in all use cases (confirmed by the business in E9, 27/10, with the warranty rules of 29/10):

| **Order status** | **Meaning and rules** | **Transition Trigger ** |
| --- | --- | --- |
| Draft | The order has not been submitted and has no official order code. Only its creator may access the draft. | Dealer / Branch / Sales |
| Pending | The order has been submitted and is awaiting CS/Lab review. If credit or discount approval is required, the order remains Pending with the corresponding hold flag and is not available for CS/Lab processing until the hold is cleared. | Order submission; approval resolution |
| Received | CS/Lab has accepted the order for technical review by the Lab Leader. The order has not yet been released for production. | CS/Lab — UC-CS-01 |
| Waiting Blank | The Lab Leader has identified that a required blank is unavailable and recorded an expected availability date. Production cannot begin until the required blank is available and the order is released. | Lab Leader — UC-LL-13 |
| Returned | The order has been returned to its entrant before production because information needs clarification, a recall was accepted, the order cannot be fulfilled (UC-CS-12), or a required approval was rejected. The entrant can correct and resubmit it or withdraw it (UC-DE-13). | CS/Lab — UC-CS-01, UC-CS-02, UC-CS-12; Accountant/Director — rejected approvals |
| Cancelled | The order has been discontinued by the Lab Leader (UC-LL-08 defect cancellation — final, non-restorable; or UC-LL-14 force majeure — restorable unless Cannot Produce / UC-LL-08 exists) or withdrawn by the entrant before production (UC-DE-13). A mandatory reason, actor, and timestamp are recorded. | Lab Leader — UC-LL-08 / UC-LL-14; Dealer/Branch/Sales — UC-DE-13 |
| Ready for production | The Lab Leader has completed the technical review and recorded the required LensWare JOB numbers, blank codes, and approved production routes for the applicable order items. Production has not started yet. | Lab Leader — UC-LL-01 |
| In Process | Production has started for at least one required item, and the order has not yet met the conditions for Ready to Delivery. Individual production stages, QC results, and corrective actions are tracked at the item/JOB level. | System — production events |
| Ready to Delivery | All required deliverable pairs of the order have completed production, passed the required final QC checkpoint, and been packed. | System — QC and packing completion |
| On Delivering | At least one shipment has been dispatched, and the order has not yet been completely delivered. The system maintains shipment-level information and delivery results. | CS/Lab — UC-CS-08 |
| Success Delivery | All required deliverable pairs have been successfully delivered and the required proof of delivery has been recorded. The delivery date is retained for warranty eligibility. | System — UC-CS-03 delivery results |
| Fail Delivery | A delivery attempt has failed, and the required failure reason has been recorded. The undelivered pairs remain eligible for another delivery attempt according to the delivery workflow. | CS/Lab — UC-CS-03 |
| Returned for clarification | The order has been returned to the authorized order entrant for correction. The original order code is retained. The entrant may update the permitted order information and resubmit it through the full validation, pricing, discount, and credit-check process. | CS/Lab — UC-CS-01 / UC-CS-02; UC-DE-13 for resubmission |

### 2.8 Production Stage Lifecycle

The Production Stage Lifecycle defines the sequence of manufacturing stages such as Tapping, Surface, Tinting, Hard Coat, AR Coat, and Stamping. Some stages may be skipped depending on the lens product, coating, and additional services.



*Figure 2.8: RX Production Stage lifecycle*

| **Status** | **Meaning and rules** | **Set by** |
| --- | --- | --- |
| Tapping | Lens blank is taped with surface protective film and blocked before entering CNC machining. Triggered when the blank is received at the machining floor (Receive order item area), or re-queued after Remake or Rework request be approved | Worker(UC-WK-02 Record Process Status) |
| [^c6]Surface | Lens blank is unblocked and mounted onto CNC generator tooling for physical surfacing and polishing to create the required RX prescription power. | Worker(UC-WK-02 Record Process Status) |
| Tinting | Lens is immersed in heated dye vats for custom solid or gradient tinting. Applicable only to orders requiring fashion tints after passing checkpoint 1 | Worker (UC-WK-02 Record Process Status) |
| Hard coat | A thermal scratch-resistant hard coat (HC) is applied by dip-coating and cured in thermal ovens. Performed after Tinting or when entering the re-coating process through Remake. | Worker (UC-WK-02 Record Process Status) |
| AR COAT | Multi-layer anti-reflective and hydrophobic coating is deposited in a high-vacuum chamber using a planetary carousel. | Worker (UC-WK-02 Record Process Status) |
| Stamping | Final finishing stage involving optical center stamping, progressive laser alignment marking, and pouch packaging. Performed after passing quality inspection after surface or AR COAT. | Worker (UC-WK-02 Record Process Status) |

### 2.9 Stage Execution Status

Sub-state belong to each each production stage lifecycle

| **Status** | **Meaning and rules** | **Updated By ** |
| --- | --- | --- |
| Not stated | The assigned production stage has not been started. No active execution is currently running for this stage. | Lab leader (UC-LL-01) |
| In process | An authorized Production Worker has started the stage. The start time and responsible workers are recorded. | Employee (UC-WK-02) |
| Finished | The stage has been completed and its production result has been recorded. The completion time, responsible worker, and applicable OK/NG quantities are saved. | Employee (UC-WK-02) |
| Stopped | The current stage execution has been suspended or stopped due to an operational issue or a reported defect. The stop reason and responsible actor are recorded when applicable. | Production Worker / System |

### 2.10 QC Inspection Result

A QC Inspection records the result of a quality verification performed at a designated checkpoint 1 after production surface and checkpoint 2 after AR COAT.



| **Status** | **Meaning and rules** | **Set by** |
| --- | --- | --- |
| Pass | Lens passes the post-surfacing QC 1 inspection. Optical power (SPH, CYL, AXIS) and center thickness must comply with ISO 8980-1 standards, with no surface cracks. Lens passes the post-coating / finishing QC 2 inspection. AR reflection color, adhesion peel test, tint uniformity, and visual cosmetic criteria must be approved. | QC (UC-QC-01) |
| Fail | Lens fails the post-surfacing QC 1 inspection due to optical deviations exceeding ISO tolerances or physical defects such as edge chips or breakages. QC must log a defect ticket for Lab Leader triage. Lens fails the post-coating / finishing QC 2 inspection due to defects such as delamination, pinholes, haze, thermal cracking, or color mismatch. | QC(UC-QC-02) |

### 2.11 Item Disposition Status

These status belong to report Rework or Remake by QC and Workers

| **Status** | **Meaning and rules** | **Decided by** |
| --- | --- | --- |
| Remake | Complete reproduction using a new blank. The defective lens is discarded, and a new production attempt begins from Stage 1 (Tapping). Previous attempts and defect records are preserved. | [^c8]Lab Leader (UC-LL-08) |
| Cancelled | Further production of the affected item is permanently stopped. A mandatory reason and the responsible Lab Leader must be recorded. The effect on the parent order is determined separately according to the Order Status Lifecycle. | Lab Leader (UC-LL-08, UC-LL-05 if the UC is renamed) |
| Rework | Corrective processing on the existing lens using the original blank. The lens returns to an eligible earlier production stage. The existing blank is not replaced. Prohibited operations, including repeated AR coating, must not be performed. | [^c9]Lab Leader (UC-LL-08) |

## 3. Conceptual Data Model


| **Rule** | **Description** | **Enforced On** |
| --- | --- | --- |
| DR-01 Unique business codes | Dealer code, branch code (within dealer), username, e-mail, employee code, Daisy code, service code, order code, JOB no. and shipment no. are unique. | Create / update of the record |
| DR-02 Separate roles on an order | Dealer, order creator (account + store staff name) and sales in charge are stored as three separate fields on every order. | Order creation |
| DR-03 Tax code before ordering | An RX order cannot be saved for a dealer whose tax code is empty. | Save draft / submit order |
| DR-04 R/L structure | An order item holds at most one R and one L eye; a single-eye item holds only the chosen eye. OD/OS never appear. | Order entry, print, export |
| DR-05 AXIS only with CYL | AXIS is stored per eye, required when CYL ≠ 0 and must be empty when CYL = 0. | Order entry |
| DR-06 Price snapshot | Unit prices, service prices, discount and net amount are copied into the order at submission and never recalculated by later catalog changes. | Order submission |
| DR-07 No edit after submit | Once submitted an order cannot be edited by the Dealer, Branch or Sales except in status Returned for Clarification; factory roles never edit RX data. | Order update API |
| DR-08 Soft delete | Orders, JOBs, stage logs, QC records, shipments and master data are never physically deleted; cancel/deactivate keeps history and the actor/reason. | Delete / cancel actions |
| DR-09 Monthly sequence | The sequence in the order code counts the orders of the factory in the month, is incremented atomically and restarts at 1 on the first day of each month (BD-P0-03). | Order submission |
| DR-10 JOB before production | An order cannot move to Ready for Production without a LensWare JOB number, a blank code and a route on each item to be produced (GBR-LL-03). | Lab review |
| DR-11 One record per event | Each stage execution, QC inspection and lab/credit decision is a new record; previous records are never overwritten. | Production, QC, review |
| DR-12 Corrective Production and Output Counting | Rework and Remake operations must be tracked separately from the original production attempt. Rework corrects the existing lens without consuming a replacement blank. Remake reproduces the lens using a new blank and creates a separate production attempt. Neither Rework nor Remake creates an additional sales order or additional commercial revenue by itself. Production output, corrective-action counts, blank usage, defect rates, and worker performance statistics must be calculated from the relevant production attempts and QC records without double-counting the same delivered lens. | Statistics |
| DR-13 Complete pairs only | A pair is delivered only when both eyes are Ready to Delivery; a multi-pair order may be delivered in several deliveries. | Shipment creation |
| DR-14 Proof before Delivered | A shipment can be confirmed Delivered only with ≥ 1 proof photo, delivery method and delivered date. | Delivery confirmation |
| DR-15 Money precision | Money and quantities are stored as decimals (no floating point); money is rounded to whole VND. | All calculations |
| DR-16 Audit trail | Changes to RX parameters, order status, prices/discount, lab decisions, QC results, delivery data and permissions are written to the audit log with before/after values. | Every such change |
| DR-17 Debt import batch | Each debt import creates one batch (cut-off date, file name, number of rows, importer, import time) and one balance row per dealer in the file. Batches are never overwritten or deleted; the dealer's current imported balance is the row of its latest batch (latest cut-off date, then latest import time). | Debt import |
| DR-18 Sales assignment history | A dealer has exactly one current Sales assignment (no end time). Assignment periods of a dealer never overlap; ended assignments are kept with their start time, end time and reason. | Sales reassignment, data scope |
| DR-19 Payment transaction | Amount is a whole VND number greater than 0. Status is Pending, Confirmed or Rejected. A decided transaction stores the decider and decision time, and the decider differs from the recorder; a Confirmed transaction stores its actual receipt date; a Rejected transaction stores the reason. A confirmed bank reference number is unique. Transactions are never hard-deleted. | Payment recording and confirmation |
| DR-20 Credit limit per dealer | Each dealer stores its own credit limit as a whole VND number ≥ 0 (default 5,000,000 at creation). Every change is kept in the audit log with the old value, new value and reason. | Dealer creation, credit limit update, credit request |
| DR-21 Credit request | Type is "Release held order" (linked to one order) or "Raise credit limit" (with the proposed limit). Status is Pending, Approved, Rejected or Closed. The credit figures at request time are stored with the request. A decided request stores the decider, decision time and note or reason and is never changed afterwards. An order has at most one pending request; a dealer has at most one pending raise request. | Credit control |
| DR-22 Derived debt | Current debt, available credit, remaining overdue debt and credit status are calculated from the imported balance, orders and confirmed payments (GBR-AC-03); they are never entered or edited by hand. | All debt displays and the credit check |
| DR-23 Dealer code | Each dealer has one code, unique system-wide, with code status "To verify" (provisional) or "Verified". Only verified codes are matched by the debt import. | New dealer review, debt import |
| DR-24 Credit check concurrency | When an order is submitted, the dealer's credit is checked and the order saved in one transaction that locks the dealer, so two orders submitted at the same time cannot both pass the limit. | Order submission |
| DR-25 Approval request | Type is "New dealer terms" (linked to one dealer) or "Order discount" (linked to one order). Status is Pending, Approved, Rejected or Closed. The request stores the requested discount %, the permitted maximum % at request time and, for a new dealer, the requested and default credit limit. A decided request stores the decider, decision time and note or reason and is never changed afterwards. A dealer or an order has at most one pending request. | Discount approval |
| DR-26 System parameter | Each parameter has a unique key, a value, a valid range, updated by and updated at. Changes are written to the audit log and apply to new calculations and new requests only; existing requests keep their snapshot. | Dashboard thresholds, discount maximum, default credit limit, technical ranges |
| DR-27 Derived dashboard figures | Dashboard figures are calculated from orders, order lines, JOBs, QC results, Rework and Remake orders, warranty requests and deliveries; they are never entered by hand. A summary table, if used for performance, is a cache that can be rebuilt from the source data. | All dashboards |
| DR-28 Revenue snapshot | Revenue uses the price, discount and total frozen on the order at submission (GBR-CM-07); later catalog or discount changes do not change past revenue. | Overview and product dashboards |

### 4. User Requirements

---

## GBR-CM (dùng chung)

- **GBR-CM-01**: Eyes are always labelled R (right) and L (left); OD/OS are never used. _(Áp dụng: All screens, prints, exports)_
- **GBR-CM-02**: An eye is over the technical limit when SPH or CYL is outside the range for the selected lens type × index, or SPH + CYL goes beyond Mcomp. Such an eye is accepted only with the mandatory over-spec service and an automatic lab note, and the order is marked "Over production limit" for CS/Lab review. _(Áp dụng: Order entry)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-CM-04**: A failed sign-in never reveals whether the username exists or the password was wrong. _(Áp dụng: Sign-in)_
- **GBR-CM-05**: Factory-side roles never receive dealer commercial data (name, phone, tax code, prices, discount, debt). _(Áp dụng: Order, dealer, delivery APIs)_
- **GBR-CM-06**: Passwords are stored only as salted hashes and must meet the password policy. _(Áp dụng: Accounts)_
- **GBR-CM-07**: Prices and discounts in effect at submission are frozen in the order; catalog changes apply only to new orders. _(Áp dụng: Pricing)_
- **GBR-CM-08**: Dealer screens show retail prices only; discount and net amount are visible to Sales, Accounting and Management. _(Áp dụng: Order form, list, detail)_
- **GBR-CM-09**: A submitted order is never edited in place by the Dealer, Sales or the factory; corrections go through Return (entrant corrects) or cancel-and-reorder. _(Áp dụng: Order lifecycle)_
- **GBR-CM-10**: CS/Lab returns an order before production by approving a recall request (UC-CS-02) or via UC-CS-12 (Cannot Produce / dealer declines Waiting Blank → `Returned`). During production, the Lab Leader cancels an order permanently via UC-LL-08 when a failed item cannot be remade/dealer declines delay (final, non-restorable; CS/Lab informs dealer using `closeReason`), or cancels for force majeure via UC-LL-14 (restorable unless Cannot Produce / UC-LL-08 applies). _(Áp dụng: Order cancel)_
- **GBR-CM-11**: The order header is filled from the login account. A Branch account is fixed to its dealer and branch. A Head Office account selects one branch of its chain. A Sales account selects only among its assigned dealers. Tax code and Sales in charge come from dealer master data. _(Áp dụng: Order entry)_
- **GBR-CM-12**: An RX order cannot be saved or submitted for a dealer without a tax code. _(Áp dụng: Order entry, draft)_
- **GBR-CM-13**: SPH and CYL accept 0 or 0.00 without a sign. Non-zero values need a +/− sign and 2 decimals, in 0.25 D steps. ADD is 0 or positive (+), in 0.25 D steps. AXIS is required when CYL ≠ 0 and must be an integer from 0 to 180. Quantity per eye defaults to 1, and at least one eye must be > 0. If a prism value is entered, a base direction is required. _(Áp dụng: Order entry)_
- **GBR-CM-14**: Only valid product combinations can be ordered. Each level shows only options valid for the previous selections and with an active price. Photochromic hides tint. Services are filtered by lens type and index. Corridor shows only the values mapped to the selected design. _(Áp dụng: Order entry)_
- **GBR-CM-15**: Retail total = lens retail price + Σ selected service prices. Order total = retail total × (1 − discount %), or the net amount entered by Sales. Prices on the order include VAT (A3). A Dealer's own order uses the dealer's default discount. _(Áp dụng: Pricing)_
- **GBR-CM-16**: Order code = {DealerCode}[_{BranchCode}][-{SalesCode}]-{YYMM}-{Seq}[-GAP│BH│MAI]. Seq counts the orders of the factory in the month (3 digits, length is a system parameter) and resets on day 1 of each month. The code is generated only at submission and is unique system-wide. A free warranty order created after 1 month uses the original order code + "-BH" (GBR-LL-32). _(Áp dụng: Order submission)_
- **GBR-CM-17**: At submission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount; (2) the credit check on that total. The order is held when at least one of these is true: (a) the dealer's current debt including this order reaches or exceeds the credit limit; (b) the dealer has remaining debt overdue more than 3 months (GBR-AC-07); (c) the last debt import marks the dealer as bad debt. The order is still submitted. It is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director. The request records the reasons (a, b, c) and a snapshot of the order total, current debt, credit limit and overdue amount (GBR-AC-08). If none of these is true but the current debt including this order reaches the warning level (system parameter, default 80% of the limit), the system only shows MSG-CM-33. The credit check never blocks submission. _(Áp dụng: Order submission)_
- **GBR-CM-18**: A draft has no order code and is not sent to CS/Lab. Only its creator can view, edit, delete or submit it. Submitting a draft runs the full validation. _(Áp dụng: Draft)_
- **GBR-CM-19**: A Sales discount up to the permitted maximum (system parameter, default 65%) is accepted automatically. A higher discount requires a reason; the order is submitted with the flag "On Hold – Discount" and an approval request is created for the Director (GBR-DR-09). _(Áp dụng: Pricing (Sales))_
- **GBR-CM-20**: The hold flags are set at submission (GBR-CM-17, GBR-CM-19) and are removed by different deciders. "On Hold – Discount" is removed by the Director (UC-DR-08). "On Hold – Credit" is removed by the Accountant or the Director (UC-AC-08). The two decisions are independent: neither waits for the other, and they can be given in either order. The order enters the CS/Lab queue only when no hold flag remains. CS/Lab and the Lab Leader never decide holds. When one request is rejected, the other pending request of the same order becomes "Closed". A rejected credit or discount request sets the order to "Returned". When the entrant resubmits, GBR-CM-19 and GBR-CM-17 run again on the new total, and new requests are created if needed. _(Áp dụng: Order lifecycle)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-CM-23**: Order list data scope: a Branch account sees only the orders of its own branch; a Head Office account sees the orders of all branches of its dealer; a Sales sees the orders of the dealers assigned to them. Draft orders are visible only to their creator (GBR-CM-18). _(Áp dụng: Order list, order detail)_
- **GBR-CM-24**: The default order list shows orders with order date in the current month, sorted by order date (newest first), then by order code (descending). The keyword matches order code or customer name; it is partial, case-insensitive and ≤ 100 characters. The "from" date cannot be later than the "to" date. The keyword and all filters are combined (AND). _(Áp dụng: Order list)_
- **GBR-CM-25**: Price and credit information on the order screens depends on the role: a Branch account sees retail prices and the retail total only; a Head Office account also sees the dealer's credit status and current debt; Sales, Accountant and Director also see the discount % and the order total (wholesale). Payments are not allocated to orders, so no paid amount is shown per order. _(Áp dụng: Order detail, order list)_
- **GBR-CM-26**: AR coating (stage 4) cannot be repeated on the same lens. A Remake route never includes stage 4 again; an AR-coated lens that is defective can only be remade with a new blank or rejected. _(Áp dụng: Production routing, shop-floor stations, defect handling)_

## MSG-CM (dùng chung)

- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-04** [In red, under the field] khi _Value out of range_: "{field} must be between {min} and {max}."
- **MSG-CM-05** [Banner (error)] khi _Dealer without tax code on the order form_: "The dealer has no tax code. Please update the tax code before creating the order."
- **MSG-CM-06** [Banner (warning)] khi _Eye over the technical limit_: "{eye}: │SPH│ + │CYL│ = {value} exceeds the limit {mcomp} for {lens type} {index}. Service {code} has been added; the Lab will confirm feasibility."
- **MSG-CM-07** [In red, under AXIS] khi _CYL ≠ 0 and AXIS empty_: "AXIS is required when CYL is not 0."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-09** [In line (login)] khi _Wrong credentials or inactive account_: "Incorrect username or password. Please check again."
- **MSG-CM-10** [In line (login)] khi _Account locked after failures_: "Your account is temporarily locked. Try again after {minutes} minutes or contact the System Admin."
- **MSG-CM-11** [Toast] khi _Order submitted_: "Order {code} has been submitted."
- **MSG-CM-12** [In line (login)] khi _Session expired or revoked_: "Your session has expired. Please sign in again."
- **MSG-CM-13** [In red, under the field] khi _Wrong current password_: "The current password is incorrect."
- **MSG-CM-14** [In red, under the field] khi _Password policy not met_: "The new password must have at least 8 characters with letters and digits and differ from the current password."
- **MSG-CM-15** [In red, under the field] khi _Confirmation mismatch_: "The password confirmation does not match."
- **MSG-CM-16** [In red, under the field] khi _Duplicate unique value_: "{field} “{value}” already exists."
- **MSG-CM-17** [Toast] khi _Record saved_: "Saved successfully."
- **MSG-CM-18** [Confirmation dialog] khi _Lock / deactivate / activate_: "Do you want to {action} {object}?"
- **MSG-CM-19** [Banner (error)] khi _Import file has errors_: "{n} rows contain errors. Fix the file and validate again."
- **MSG-CM-20** [Toast] khi _Import completed_: "Import completed: {created} created, {updated} updated."
- **MSG-CM-21** [In red, under the lens section] khi _No active product/price for the options_: "This combination is not available for sale. Please choose other options."
- **MSG-CM-22** [Banner (error)] khi _Discount above the permitted maximum_: "The discount exceeds {max}%. Please enter a reason; the order will be sent to the Director for approval."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-25** [Toast] khi _Draft saved_: "Draft saved. The order code will be assigned when you submit."
- **MSG-CM-26** [Confirmation dialog] khi _Before submitting an order_: "Submit this order? After submission you can no longer edit it; contact CS/Lab for changes."
- **MSG-CM-27** [Toast] khi _Password changed_: "Your password has been changed. Other sessions have been signed out."
- **MSG-CM-28** [Toast (error)] khi _Forbidden self/last-admin or default-role change_: "This change is not allowed for {object}."
- **MSG-CM-29** [Banner (warning)] khi _No technical limit configured_: "No technical limit is configured for {lens type} {index}; the Lab will check feasibility."
- **MSG-CM-30** [In line (login)] khi _After log out_: "You have signed out."
- **MSG-CM-31** [Toast (success)] khi _Recall request sent_: "Your recall request for {order code} has been sent to the factory."
- **MSG-CM-32** [In line (station login)] khi _Wrong employee code / PIN_: "Employee code or PIN is incorrect."
- **MSG-CM-33** [Banner (warning)] khi _Dealer debt at 80–99% of the credit limit_: "Dealer debt has reached {x}% of the credit limit."
- **MSG-CM-34** [Confirmation dialog] khi _Credit limit exceeded or debt overdue more than 3 months_: "The dealer has exceeded the credit limit, has debt overdue more than 3 months or is marked as bad debt. This order will be put on hold until the Accountant or the Director approves it. Continue?"
- **MSG-CM-35** [Toast] khi _Order over credit limit not submitted, kept as draft_: "The order has not been submitted. It has been saved as a draft so you can submit it later without entering it again."
- **MSG-CM-36** [Confirmation dialog] khi _Cancel order entry_: "Discard this order? All entered data will be lost."
- **MSG-CM-37** [Toast] khi _Order submitted but on hold_: "Order {code} has been submitted and is waiting for {discount / credit} approval."
- **MSG-CM-38** [In red, under QTY] khi _Both eye quantities are 0_: "At least one eye must have a quantity greater than 0."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."

## Bảng UC (Report 3 mục I.4.2, các actor liên quan)

| --- | --- | --- | --- | --- |
| UC-DE-01 | Create RX Order | Order management | Dealer, Branch or Sales enters an RX order (end customer, lens chosen by attributes, R/L data, services, frame and fitting data) and saves it as a draft or submits it; the system validates, prices, assigns the order code and checks credit and discount. | It1 |
| UC-DE-02 | View Order Detail | Order management | Dealer, Branch or Sales views an order within their data scope with its items, R/L data, prices allowed for the role, status history and simplified progress. | It1 |
| UC-DE-03 | Recall Order | Order management | Dealer, Branch or Sales sends a recall request with a reason for a wrong order before production starts; CS/Lab processes it (UC-CS-02). | It1 |
| UC-DE-04 | View Order List | Order management | Dealer and Branch view and search their orders; Sales views the orders of the dealers assigned to them (GBR-CM-23). | It1 |
| UC-DE-05 | View Credit Status | Credit control | The head-office account views the dealer's credit limit, current debt, available credit and credit status (GBR-CM-25, GBR-AC-03). | It3 |
| UC-DE-06 | View Branch List | Dealer management | The head-office account views the branches of its dealer with their accounts and status. | It2 |
| UC-DE-07 | View Branch Detail | Dealer management | The head-office account views the information of one branch (code, name, delivery address, contact, account status). | It2 |
| UC-DE-09 | View Payment Transaction List | Payment | The head-office account views the payments recorded for its dealer with their status (Pending, Confirmed, Rejected). | It3 (CR-07) |
| UC-DE-10 | View Payment Transaction Detail | Payment | The head-office account views one payment with its amount, method, date, status and the reason if rejected. | It3 (CR-07) |
| UC-DE-11 | Submit payment evidence | Payment | Dealers send a file and description about their payment to prove. | It3 |
| UC-CS-01 | Process Pending Order | Order management | CS/Lab receives a Pending order and passes it to the Lab Leader, or returns it to its entrant with a reason for correction and resubmission. | It2 |
| UC-CS-02 | Process Recall Request | Order management | CS/Lab checks a recall request against the actual production state and either approves it so the order is cancelled, or declines it with a reason so the order continues from its current status. | It2 |
| UC-CS-03 | Record Delivery Result | Delivery management | CS/Lab records the result of a delivery: success with at least one proof photo and the delivered date, or failure with the reason; the order becomes Success delivery when all its pairs are delivered. | It3 |
| UC-CS-04 | Create Warranty Ticket | Warranty management | CS/Lab issues the warranty ticket of a successfully delivered order, with its covered items and eyes and the 12-month warranty period from the delivered date. | It3 (CR-03) |
| UC-CS-05 | View Warranty Ticket | Warranty management | CS/Lab views warranty tickets with new or ongoing request indicators and opens each linked request within Ticket Detail. | It3 (CR-03) |
| UC-CS-06 | Update Warranty Request Information | Warranty management | CS/Lab adds a note to a linked warranty request and records the old lens status; the dealer's submission and evidence are read-only. | It3 (CR-03) |
| UC-CS-07 | Delete Warranty Ticket | Warranty management | CS/Lab deletes an incorrectly issued or duplicate ticket that has no linked warranty request, with a reason. | It3 (CR-03) |
| UC-CS-08 | Record On Delivering | Delivery management | CS/Lab records the dispatch of a delivery with the pairs, the delivery method, shipper and waybill number, or the Sales who delivers in person. | It3 |
| UC-CS-09 | View Order List | Order management | CS/Lab searches, filters and views the orders to process, from Pending to delivery. | It2 |
| UC-CS-10 | View Order Detail | Order management | CS/Lab views an order with its items, R/L data, deliveries and status history, and the actions allowed for its status. | It2 |
| UC-CS-11 | Verify Warranty Request | Warranty management | CS/Lab accepts a submitted warranty request for QC verification or rejects its reception with a reason. | It3 (CR-03) |
| UC-CS-12 | Return Order (Cannot Produce) | Order management | CS/Lab returns to its entrant an order that the Lab Leader cannot produce or that the dealer does not accept to wait for, after informing the dealer. | It2 |
| UC-CS-13 | Print Order Form and Export Order List | Order management | CS/Lab or Sales prints the A4 order form of one or several orders and exports the filtered order list to Excel. | It3 |
| UC-LL-01 | Approve Order | Order processing | Allows the Lab Leader to inspect the optical prescription feasibility of an order (after CS/Lab has received the order; the blank is checked with the warehouse outside IPOMS), approve the order for manufacturing, configure the 5-stage production routing workflow, assign unique LensWare (LW) codes obtained from the external LensWare machine system, and commit the order into 'Ready for Production' for workers. | It2 |
| UC-LL-02 | View Order Detail | Order processing | Allows the Lab Leader to inspect comprehensive order specifications, optical refraction values (R/L diopters) and integrated production routing options to assess technical feasibility before approving, waiting blank, or reporting Cannot Produce (UC-LL-03). | It2 |
| UC-LL-03 | Record Cannot Produce Report | Order processing | Allows the Lab Leader to record that an RX Order cannot be produced due to technical infeasibility, with a mandatory category and technical explanation. Recording this stops the technical review without changing order status; CS/Lab returns the order to its entrant (UC-CS-12). | It2 |
| UC-LL-04 | View Remake Request | QC & Rework | Allows the Lab Leader to view and review defect reports for which corrective processing on the existing lens has been recommended or requested. The Lab Leader can inspect the original prescription, current production stage, QC failure details, responsible worker, existing blank, LensWare JOB number, and previous corrective actions. A Rework request concerns corrective processing using the original blank. It must not be treated as a request to replace the blank or restart a new-blank production attempt. | It3 |
| UC-LL-05 | Approve Rework Item | QC & Rework | Allows the Lab Leader to officially approve a confirmed Remake request for an unrecoverable/scrapped lens pair , clear and archive old process records, configure a new 5-stage production routing workflow from raw blank surfacing, and input the LensWare (LW) code | It3 |
| UC-LL-06 | View Rework Log | Production Tracking | Allows the Lab Leader to view and monitor order items that have been approved for complete reproduction using a new blank. The Remake Log displays the original defective JOB, defect report, discarded blank, replacement blank, associated new production attempt, current production stage, responsible workers, and progress of the replacement lens. Each Remake operation is linked to its original production attempt to support traceability, blank usage analysis, defect statistics, and worker performance reporting. Viewing the Remake Log does not change the production state of an item. | It3 |
| UC-LL-07 | View Order Item Detail | Production Tracking | Allows the Lab Leader to inspect the comprehensive optical prescription, physical blank specifications, coating requirements, and manufacturing progress of a specific order item. | It2 |
| UC-LL-08 | Decide Defective Item Disposition | QC & Rework | Allows the Lab Leader to review a confirmed defect report and decide whether the affected lens should undergo Rework using its existing blank, Remake using a new blank, or permanent rejection of further production. | It3 |
| UC-LL-09 | Evaluate Worker | Workforce KPI | Allows the Lab Leader to evaluate workers' performance by reviewing monthly/shift production statistics, calculating composite KPI scores, recording supervisor feedback, and exporting finalized KPI performance records to the factory's external Payroll/KPI application. | Backlog |
| UC-LL-10 | View Order List | Order processing | Lab Leader views, searches and filters orders by status, priority, dealer code and date to prioritise production. | It2 |
| UC-LL-11 | View Worker Statistics | Workforce Statistics | Allows the Lab Leader to monitor, analyze, and export comprehensive quantitative production statistics and quality defect rates for workers across the 5 core manufacturing stages. Synthesizing barcode scan logs and inspection checkpoint records (QC1/QC2), the system computes actual output versus targets, first-pass yield, scrap/Remake counts, cycle time versus standard benchmark minutes. | It3 |
| UC-LL-12 | Approve Warranty Request | Warranty management | Allows the Lab Leader to review technical warranty verification reports from QC, examine original manufacturing records, and render a final decision among 2 warranty outcomes | It3 (CR-03) |
| UC-QC-01 | Confirm QC Pass | Quality control | QC records PASS at QC1 or QC2; the lens moves to the next stage of its route. | It2 |
| UC-QC-02 | Create QC Report | Quality control | QC records a defect report for a failed lens with the defect group, responsible stage and worker and a recommendation (Remake or Rework); the lens becomes FAIL 1 / FAIL 2. | It2 |
| UC-QC-03 | View Order Item Detail | Quality control | QC scans a JOB or selects a lens to view the R/L data, coating, route and history before inspection. | It2 |
| UC-QC-04 | View QC Report | Quality control | QC searches and views the QC reports recorded at QC1 and QC2. | It2 |
| UC-QC-05 | Verify Warranty Defect | Warranty management | Allows QC Technician to inspect, measure, and verify technical defect nature of warranty claim lenses returned by dealers. QC classifies into 4 standardized warranty symptom groups ; and creates a Warranty Technical Verification Report for Lab Leader approval. | It3 (CR-03) |
| UC-WK-01 | View JOB List | Production Tracking | Workers scan the JOB tickets at the station and view the scanned JOBs with their current stage and available action. | It2 |
| UC-WK-02 | Record Process Status | Production Tracking | Workers record stage Start/Complete of the scanned JOBs, with the machine and OK/NG quantities. | It2 |
| UC-WK-03 | Report Defective Lens | Production Tracking | Workers stop a JOB and report a defective lens found before QC for QC confirmation; the Lab Leader then decides the handling. | It2 |
| UC-WK-04 | Remove JOB from Scan List | Production Tracking | Workers remove a JOB scanned by mistake from the scanned JOB list at the station. | It2 |
| UC-WK-05 | Record Ready to Delivery | Delivery management | The stage 5 worker records that the items of an order have been packed and are ready to be sent. | It3 |
| UC-AC-01 | View Dealer List | Dealer management | Accountant views, searches and filters all dealers with their Sales in charge, credit limit, current debt and credit status. | It1 |
| UC-AC-02 | View Dealer Detail | Dealer management | Accountant views a dealer's profile, how its current debt is made up (debt at the last cut-off date, orders not yet dispatched at that date, confirmed payments after it), its Sales in charge history, branches and change history. | It1 |
| UC-AC-03 | Update Dealer Credit Limit | Credit control | Accountant changes the credit limit of an active dealer with a mandatory reason; the new limit applies to orders submitted afterwards and the change is recorded in the audit log. | It1 |
| UC-AC-04 | Reassign Sales in Charge | Dealer management | Accountant changes the Sales in charge of a dealer with a reason; existing orders, payments and credit requests keep their original Sales and the assignment history is kept. | It1 |
| UC-AC-05 | Import Dealer Debt Balance | Credit control | Accountant imports the monthly dealer debt file exported from the accounting software (dealer code, debt at the cut-off date, allowed credit days, debt overdue more than three months); the file is validated as a whole and the credit status of every dealer is recalculated. | It3 (CR-02) |
| UC-AC-06 | View Credit Request List | Credit control | Accountant and Director view in one list the orders held for credit and the credit limit increases proposed by Sales, filtered by type, status, dealer and Sales. | It3 (CR-02) |
| UC-AC-07 | View Credit Request Detail | Credit control | Accountant and Director view a credit request with the dealer's credit figures when it was requested and now, the held order or the proposed limit, and the Sales proposal. | It3 (CR-02) |
| UC-AC-08 | Review Credit Request | Credit control | Accountant or Director approves a credit request (releases the held order or sets the new credit limit) or rejects it with a mandatory reason; the decision, decider and time are recorded. | It3 (CR-02) |
| UC-AC-09 | View Payment Transaction List | Payment | Accountant views the payments recorded by Sales for all dealers, filtered by dealer, Sales, status, method and payment date, with totals by status. | It3 (CR-07) |
| UC-AC-10 | View Payment Transaction Detail | Payment | Accountant views a payment with its amount, method, dates, bank reference, proof, debt snapshot, status and history. | It3 (CR-07) |
| UC-AC-11 | Reconcile Payment Transaction | Payment | Accountant checks a pending payment against the bank statement or cash fund and confirms it, reducing the dealer's current debt, or rejects it with a mandatory reason; the person who recorded a payment cannot reconcile it. | It3 (CR-07) |
| UC-AC-12 | Export Payment Transactions | Payment | Accountant exports the filtered payment list to Excel for reconciliation with the accounting software. | It3 (CR-07) |
| UC-AC-13 | Export Production Statistics | Workforce Statistics | Accountant exports the production statistics of the selected period and comparison period, with the source records, to Excel for payroll and KPI evaluation. | It3 |
| UC-AC-14 | View Production Statistics | Workforce Statistics | Accountant views output, Remake, first-pass QC yield and time against standard per employee and main production stage for a period, compared with a previous period, and drills down to the source JOBs. | It3 |
| UC-AC-16 | Verify Dealer Code | Dealer management | Accountant checks a dealer account created by Sales against its business registration and replaces the provisional dealer code with the official code from the sales software. | It1 |
| UC-DR-01 | View Overview Dashboard | Dashboard | Director views lenses produced, revenue, average price per pair, warranty cases and defect rate for a period compared with another period, the defect rate trend against the target, output by lens group, the main defect groups, revenue by design and the product groups with an unusual defect rate, and drills down to the source orders and JOBs. | It3 (CR-05) |
| UC-DR-02 | View Product Analytics | Dashboard | Director views, for each finished-product attribute (lens type, design, index, material, colour, feature, coating), the quantity sold, average price, defect rate and warranty cases, the risky attribute combinations, and the defective JOBs behind each figure. | It3 (CR-05) |
| UC-DR-03 | View Blank Usage Analytics | Dashboard | Director and Lab Leader view the blanks used by index, base, diameter, ADD and brand, and the blanks lost to Reworks by blank family, from the blank codes recorded on JOBs. | It3 (CR-05) |
| UC-DR-04 | View RX Order Technical Statistics | Dashboard | Director and Lab Leader view RX orders by power range and index, high-cylinder share, over-spec orders, Smart Thin orders and Smart Thin over the limit, prism orders by power and base direction, tint orders by type and density, and special coating orders. | It3 (CR-05) |
| UC-DR-05 | Export Dashboard Data | Dashboard | Director exports the data of a dashboard table or chart, with the current filters, period value, comparison value, difference and % change, to Excel. | It3 (CR-05) |
| UC-DR-06 | View Approval Request List | Discount approval | Director views in one list the new dealer accounts waiting for approval of their discount or credit limit and the orders on hold because the Sales discount exceeds the permitted maximum, filtered by type, status, dealer and Sales. | It3 (CR-01) |
| UC-DR-07 | View Approval Request Detail | Discount approval | Director views an approval request with the requested discount or credit limit, the permitted maximum or default, the Sales reason, the dealer information or the held order, and the dealer's previous requests. | It3 (CR-01) |
| UC-DR-08 | Review Approval Request | Discount approval | Director approves or rejects an approval request with a mandatory reason when rejecting; an approved dealer is activated and an approved order continues to the factory, the result is sent to the Sales and the Accountant, and the decision is recorded in the audit log. | It3 (CR-01) |
| UC-DR-09 | Look Up Finished Lenses and Blanks | Catalog lookup | Director, Accountant, CS and Lab Leader filter finished lenses and blanks by their attributes, with the shared attributes synchronised between the two lists and the blanks mapped to each finished lens. | It3 (CR-06) |
| --- | --- | --- | --- | --- | --- |