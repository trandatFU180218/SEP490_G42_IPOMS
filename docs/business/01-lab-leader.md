# IPOMS – Nghiệp vụ role Lab Leader

Nguồn: Report 3 (SRS, bản Project), trích theo từng UC; luật GBR/MSG/DR được tra nội dung đầy đủ. **Đọc `00-quyet-dinh-moi-nhat.md` trước**: chỗ nào trong file này mâu thuẫn với file đó thì theo file 00. Mục ⚠ ở đầu mỗi UC là các điểm đã biết là spec cũ/sai.

## UC-LL-13 Record Waiting Blank (chưa có spec trong Report 3 – tổng hợp từ DN)

- **Actor:** Lab Leader, ghi trong lúc kiểm tra kỹ thuật (UC-LL-01) khi không có phôi phù hợp [DN: A6 cô My 'đúng' 19/10; E9 'Chờ phôi – Trưởng lab'; GBR-LL-11].
- **Tiền điều kiện:** đơn ở Received (đang kiểm tra kỹ thuật).
- **Dữ liệu:** ngày dự kiến có phôi (spec để **bắt buộc** – [Nhóm]; DN chỉ nói 'kèm ngày dự kiến'), ghi chú tùy chọn.
- **Trạng thái:** Received → **Waiting Blank**.
- **Sau đó:** CS báo đại lý **ngoài hệ thống**; hệ thống không ghi việc đại lý đồng ý chờ. Đại lý không chờ → CS Reject (UC-CS-12). Có phôi → Lab Leader mở lại đơn và làm tiếp UC-LL-01 ('Resume', [Nhóm] GBR-LL-11) → Ready for Production.
- Lưu ý: UC-CS-09 'Record Waiting Blank' của CS (change log 19/10) là bản cũ, đã bị thay. Làm rõ vòng 3 E3 từng đề xuất CS ghi 'đại lý đồng ý chờ' – bản sau (GBR-LL-11) đã bỏ.

## UC-LL-14 Cancel / Restore Order (chưa có spec trong Report 3 – tổng hợp từ DN)

- **Actor:** Lab Leader hủy khi bất khả kháng (quá công suất, hỏng máy, hết phôi), áp dụng từ `RECEIVED` / `WAITING_BLANK` / `READY_FOR_PRODUCTION` / `IN_PROCESS` (chặn khi có recall `PENDING`), bắt buộc lý do [DN: A13 chú Thế Anh 'đúng'; Branch 2B].
- **Khôi phục (Branch 2B):** Chỉ khôi phục được đơn hủy do bất khả kháng (`IN_PROCESS` → `READY_FOR_PRODUCTION`, các trạng thái trước sản xuất về lại trạng thái cũ). Đơn hủy do xử lý lỗi `UC-LL-08` (`LabDisposition CANCELLED`) hoặc đơn có `CannotProduceReport` **không** khôi phục được (`restorable = false`).
- Màn hình SC-28 'Cancelled Orders Log' (`CancelledOrdersTable`) ẩn nút Khôi phục đối với đơn hủy do lỗi.

## Điểm chưa có UC
- Lab Leader xem / xử lý cờ 'kết thúc nhanh hơn ½ thời gian chuẩn': chưa có UC. Thời gian chuẩn lấy theo bảng của Trưởng lab [DN: A10], nhập ở SC-18 Stage & Route Configuration (UC-SA-36 cũ – không còn tồn tại).
- Remake/Rework: spec đang đảo nhãn; xem ghi chú UC-LL-04.

## UC-LL-01 Approve Order

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Trạng thái sau khi lưu là **Ready for Production**, KHÔNG phải In Process. In Process chỉ được đặt khi thợ quét Start lần đầu [DN: E9; Table 2.7].
> - Lab Leader **không đặt Rejected**. Đơn không làm được thì ghi "Cannot produce" (UC-LL-03), CS mới là người Reject (UC-CS-12) [DN: E2, E9; B1].
> - Phôi: **chỉ chọn trong danh sách gợi ý** theo danh mục thành phẩm – phôi; phôi chưa có mã không đưa vào gợi ý [DN: F2, V2; F7 là đề xuất nhóm]. Không có phôi phù hợp thì ghi Waiting Blank (UC-LL-13).
> - Tuyến: hệ thống gợi ý theo lớp phủ – Coat One chỉ mạ HC (bỏ công đoạn 4 AR), lớp phủ khác HC + AR; Lab Leader được chỉnh khi đặc biệt [DN: E1, A9]. 5 công đoạn: Preparation → Surface (cuối có QC1; nhuộm nằm trong Surface) → Hard Coat → AR Coat (AR coating và QC2) → Printing & Packing (Stamping và Packing). Sau QC2 mới sang Stamping & Packing.
> - Base: đổi Base phải ghi lý do để CS báo KD [DN: F3; 'bắt buộc ghi lý do' là cách nhóm hiện thực]. Dia: 60/65/70, gợi ý 70 cho FT, Ultrathin, không có thông số gọng; không cài cứng max 70 [DN: F4; P0-05].
> - Đơn có Request Order Change đang chờ: không được bắt đầu sản xuất cho tới khi CS quyết (thay cho 'Recall' trong spec) [file chốt 07/11 C.8].
> - Số JOB: 1 cặp tròng = 1 JOB; số JOB chỉ duy nhất trong các JOB đang mở [DB v4 D-quyết định].

**Actor chính:** Lab Leader

**Actor phụ:** Customer Service (CS)

**Mô tả:** Allows the Lab Leader to inspect the optical prescription feasibility of an order (after CS/Lab has received the order; the blank is checked with the warehouse outside IPOMS), approve the order for manufacturing, configure the 5-stage production routing workflow, assign unique LensWare (LW) codes obtained from the external LensWare machine system, and commit the order into 'In Process' for worker.

**Tiền điều kiện:** The Lab Leader is logged into the IPOMS system with valid Lab Leader credentials. The order is in 'Received' status.

**Luồng chính:**

**Approve Order ** The Lab Leader opens the pending order backlog and inspects the optical diopters (SPH, CYL, AXIS, ADD, PD, Material, Index) of the order items. [GBR-LL-01] The Lab Leader verifies technical feasibility against CNC generator processing limits. The Lab Leader clicks the 'Approve' button on the order. The system opens the integrated Approval & Setup panel: Automated Blank Suggestion: System queries the Blank Catalog based on Index, Material, and Lens Features (Photochromic, Blue Cut) and suggests compatible blank_code options. Select Blank Code: System displays the suggestion blank based on the previous order data, Lab Leader selects the specific blank_code bound to each Order item. Select Base Curve & Diameter (Dia): Lab Leader selects Base curve (from prescription or diopter chart; changing Base from dealer request requires a mandatory reason for CS to notify dealer). Selects Diameter Dia. [GBR-LL-08, GBR-LL-09] Automated Coating Routing: System automatically configures stage routing The Lab Leader accesses the external LensWare machine software, inputs prescription diopters, prints physical job tickets (containing LW barcodes and CNC parameters), and obtains generated LW codes. The Lab Leader inputs the unique LensWare (LW Code) into IPOMS for each lens pair from job ticket data. Each pair must possess a unique LW code. [GBR-LL-04] The Lab Leader selects confirmation mode: 'Save Draft': Saves routing, blank code, and LW codes while keeping the order in pending state. 'Approve & Start' (In-process): Releases the order to the shop-floor line. [GBR-LL-03] The system validates workflow integrity and LW code uniqueness, binds LW codes and blank codes to order items, updates status to 'In Process', and automatically generates a unique JOB ID. The system dispatches the order into the workshop queue for technicians to pick raw blanks and physical LW tickets to start Stage 1 (Tapping).

**Luồng phụ:**

- **Step 2.1a - Prescription parameters exceed machine capability:** At step 2, the Lab Leader determines that M_comp exceeds the CNC generator's processing limits. The Lab Leader cancels approval and triggers Create rejection report with the reason 'Exceed machine limit'. The system sets the order status to 'Rejected' and notifies CS to contact the dealer. [GBR-LL-06] 
  - **Step 2.1b – Order Has a Pending Modification/Recall Request** At the moment the Lab Leader opens the order to inspect the blank and specifications, if the Dealer has already submitted a modification/recall request (Recall Requested): The system disables the action buttons: [Approve], [Reject], and [Save draft]. The system displays a warning banner: "This order has a pending recall/modification request from the Dealer." If CS approves the Dealer's request, the order is automatically removed from the Lab Leader's pending approval list. If CS rejects the Dealer's request, the approval buttons are re-enabled and normal approval can resume. 
  - **Step 4.1 - Blank out of stock ( Waiting Blank):** At step 4, Lab Leader discovers compatible blanks are temporarily out of stock. [GBR-LL-11] Lab Leader clicks 'Hold for Blank', inputs shortage reason and estimated arrival date (ETA). System updates status to 'Waiting Blank' and alerts CS to negotiate delivery extension with dealer. When the dealer agrees and blanks arrive, the Lab Leader opens the order, clicks 'Resume Production' and completes approval. 
  - **Step 7.1 - Save Draft configuration:** At step 7, the Lab Leader saves the draft setup while waiting to print or verify physical LW tickets. The order remains in approved staging without releasing it to the worker.

**Ngoại lệ:**

- **Step 6.1 - Invalid or duplicate LW Code format:** At step 6, the Lab Leader inputs an invalid LW Code format or a code already assigned to another active order item. The system flags the field with an inline warning [MSG-LL-03]: 'LensWare code is invalid or already assigned to another active job.' 
  - **Step 6.2 - Missing LW Code on order items:** At step 7, validation detects that one or more order items have blank LW Code fields. The system halts submission and displays inline error [MSG-LL-02]: 'Please enter a valid LensWare code (LW Code) for each lens pair before approving the order.' 
  - **Step 8.1 - Database transaction failure:** At step 8, a network drop or database error occurs. The system rolls back the transaction, reverts status, and displays error prompt [MSG-LL-08].

**Hậu điều kiện (trạng thái sau):** Lab Leader approves the order and assigns LensWare codes successfully The system updated the order and item status to 'In Process' and initialized the 5-stage production routing

**Luật / thông báo được tham chiếu:**

- **GBR-LL-01**: Each eye is checked against the technical limits of the lens type × index (GBR-CM-02); an eye over the limit needs the Lab Leader's technical decision. _(Áp dụng: Order approval)_
- **GBR-LL-08**: Blank suggestions come only from the conversion table (GBR-SA-01): BF lenses suggest FT/RT blanks with the ADD of the order; Dia 70 is suggested for FT, Ultrathin or missing frame data; the Base requested on the order is used when present. _(Áp dụng: Order approval, Rework)_
- **GBR-LL-09**: The Lab Leader chooses the Base from the order request, the SPH/CYL table, a special request, or a change when the blank Base is out of stock; a change of Base needs a reason so that CS/Lab can inform the Sales. _(Áp dụng: Order approval)_
- **GBR-LL-04**: A LensWare JOB number is unique among active JOBs. One JOB per pair; pairs with identical parameters in one order share one JOB (A7, B10). _(Áp dụng: Approval form)_
- **GBR-LL-03**: An order moves to Ready for Production only when every item has its LensWare JOB number(s), blank code and production route. _(Áp dụng: Order status)_
- **GBR-LL-06**: An eye over the technical limit (GBR-CM-02) or with the over-spec service is highlighted for technical review. _(Áp dụng: Order approval)_
- **GBR-LL-11**: If the blank is not available, the Lab Leader records Waiting Blank with the expected date (UC-LL-13). CS/Lab informs the dealer outside IPOMS; if the dealer does not wait, CS/Lab returns the order to its entrant (UC-CS-12); otherwise the Lab Leader continues the order when the blank arrives. _(Áp dụng: Blank shortage)_
- **MSG-LL-03** [In red, under the field] khi _Duplicate or invalid LensWare code_: "LensWare code {lw_code} is invalid or already assigned to active job {job_id}."
- **MSG-LL-02** [In red, under the field] khi _LensWare code is empty upon approval_: "Please enter a valid LensWare code (LW Code) for {item} before approving."
- **MSG-LL-08** [Toast (error)] khi _Remake process transaction failure_: "Failed to initialize Remake process for {item}: {error}. Please try again."


## UC-LL-02 View Order Detail

**Actor chính:** Lab Leader

**Actor phụ:** None

**Mô tả:** Allows the Lab Leader to inspect comprehensive order specifications, optical refraction values (R/L diopters) and integrated production routing options to assess technical feasibility before taking an approval or rejection decision.

**Tiền điều kiện:** The Lab Leader is logged into the IPOMS system with valid credentials. An order exists in the system and is selected from the order queue.

**Luồng chính:**

**View order detail** The Lab Leader opens the order management dashboard (View order list) and selects a specific order to inspect. The system retrieves and displays the integrated order inspection screen consisting of: Header Area: Order ID (#ORD-xxxxx), Dealer / Optical Shop name, submission timestamp, current lifecycle status, and priority level (Normal / Rush). Optical Prescription Specifications: Complete refraction data for each lens pair (Right/Left eye: SPH, CYL, AXIS, ADD, PD, fitting height, lens material, refractive index, diameter, base curve, and coating add-ons). Technical Feasibility Indicators: System-evaluated combined dioptric power () calculated against machine boundary thresholds. Action Footer: Action buttons including [Reject], [Save Draft], [Approve], and [View Stage Progress]. The Lab Leader reviews the prescription parameters, confirms blank and machine feasibility, and decides on the subsequent action.

**Luồng phụ:**

- **Step 2.1 – Order exceeds standard machine capacity (**** limit):** At step 2, the system flags the diopter in red, indicating that the power exceeds standard production thresholds. The system displays an "Over-spec Service Required" indicator. The Lab Leader determines whether specialized tooling can handle the prescription or if it must be rejected. 
  - **Step 3.1 – Proceed to Approve Order:** At step 3, the parameters are verified; the Lab Leader configures routing and enters LW codes, then clicks "Approve" (triggering Approve order). Step 3.2 – Proceed to Reject Order: At step 3, the order is unfeasible or lacks physical blanks; the Lab Leader clicks "Reject". 
  - **Step 3.3 – Track In-progress Stage Milestones:** For an order already released to the line, the Lab Leader clicks "View Stage Progress" (triggering View order item process stage).

**Ngoại lệ:**

- **Step 2.1 – Order data load failure or unauthorized scope:** At step 2, a network or authorization error occurs while retrieving order details. The system displays an error message: "Unable to load order details. Please check the network connection and try again." The system redirects the user back to the View order list.

**Hậu điều kiện (trạng thái sau):** Lab Leader views prescription order details and technical feasibility parameters successfully. No data is created or changed in the system .


## UC-LL-03 Record Cannot Produce Report

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Tên cũ trong SRS là 'Create Cancelled Report', nghiệp vụ thực tế là **Cannot produce**: Lab Leader ghi lý do, đơn KHÔNG đổi trạng thái; CS là người trả đơn về người đặt (`RETURNED`, `UC-CS-12`, gộp từ `Rejected` theo chốt 19/11) [DN: E2; Branch 1].
> - Chỉ áp dụng khi đơn `RECEIVED` / `WAITING_BLANK` và chưa vào sản xuất.

**Actor chính:** Lab Leader

**Actor phụ:** Customer Service (CS), Dealer)

**Mô tả:** Allows the Lab Leader to record that an RX Order cannot be produced due to technical infeasibility, with a mandatory rejection category and technical explanation. Recording this decision stops the technical review but does not automatically change the order status to Cancelled.

**Tiền điều kiện:** The Lab Leader is logged in and viewing the target order (in 'Received' state) or order item (in 'FAIL' state where customer refused delay). Technical or operational unfeasibility has been determined.

**Luồng chính:**

**Create Cancelled Report** Lab Leader determines order cannot be manufactured and clicks ' Cancel'. System opens 'Technical Infeasibility Report' dialog, pre-populating Order ID, Dealer Name, and Lab Leader Name. Lab Leader selects the reason category from the standardized list (e.g., Exceeds CNC Generator Capacity, Base Curve Incompatible with Diopter, Center Puncture Risk, No Compatible Blank Available). [GBR-LL-20] Lab Leader inputs detailed technical explanation and recommended parameter adjustment (e.g., switch to Base 4, change to Index 1.67) into reason field (mandatory >= 20 characters). [GBR-LL-21] Lab Leader optionally attaches calculation logs or profile simulation screenshots. Lab Leader clicks 'Submit'. The system validates mandatory fields, generates immutable technical report records, updates order status to 'Cancel', and suspends production routing. The system sends high-priority notification alerts to Customer Service (CS) dashboard. Dealer Coordination & Official canceled Decision: CS reviews technical explanations from the Lab Leader. CS calls dealers to explain technical reasons and propose recommended adjustments. The system officially updates status to 'Cancelled', logs reasons, and notifies dealers. [GBR-LL-22]

**Luồng phụ:**

- **Step 4.1 - Dismiss cancelled dialog:** At step 4, the Lab Leader decides not to cancel and clicks 'Cancel'. The dialog closes without saving changes.

**Ngoại lệ:**

- **Step 4.2 - Technical explanation under 20 characters:** At step 6, if the reason category is unselected or the explanation is under 20 characters, system displays [MSG-LL-05] and [MSG-LL-06]: 'Technical explanation must contain at least 20 characters to provide sufficient feedback for CS and dealer.' 
  - **Step 7.1 - Database transaction error:** Rollback transaction and alert: 'Failed to save technical report. Please try again.'

**Hậu điều kiện (trạng thái sau):** A Cannot Produce decision is recorded with the reason, Lab Leader, and timestamp. The order remains available to CS/Lab for the final cancellation process. CS/Lab is informed that the order cannot be produced. The order becomes cancelled only after CS/Lab completes UC-CS-12. No production JOB is released for the affected order.

**Luật / thông báo được tham chiếu:**

- **GBR-LL-20**: Cannot Produce reasons use a category from master data. _(Áp dụng: Rejection report)_
- **GBR-LL-21**: Rejection, warranty rejection and second-claim explanations need at least 20 characters. _(Áp dụng: Rejection, warranty)_
- **GBR-LL-22**: Recording Cannot Produce stops the technical review; the order becomes Rejected only when CS/Lab rejects it (UC-CS-12). _(Áp dụng: Order lifecycle)_
- **MSG-LL-05** [In red, under the field] khi _Rejection reason category empty_: "Please select a standardized rejection reason category."
- **MSG-LL-06** [In red, under the field] khi _Rejection explanation under 20 characters_: "Technical explanation must be at least 20 characters (currently {length})."


## UC-LL-04 View Remake Request

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Tên các UC LL-04/05/06 đang lẫn Remake/Rework (review 06/11). Nghĩa đúng [DN: A16, BD-P0-14]: **Remake = phôi mới, chạy lại từ công đoạn 1; Rework = sửa trên tròng cũ, quay về công đoạn 2 hoặc 3**. Nhóm có thể giữ nhãn đảo trong spec – code nên dùng mã theo ý nghĩa (NEW_BLANK / SAME_LENS) và ánh xạ nhãn ở một chỗ.

**Actor chính:** Lab Leader

**Actor phụ:** None

**Mô tả:** Allows the Lab Leader to view and review defect reports for which corrective processing on the existing lens has been recommended or requested. The Lab Leader can inspect the original prescription, current production stage, QC failure details, responsible worker, existing blank, LensWare JOB number, and previous corrective actions. A Rework request concerns corrective processing using the original blank. It must not be treated as a request to replace the blank or restart a new-blank production attempt.

**Tiền điều kiện:** 1. The Lab Leader is logged into the IPOMS system with valid credentials. 2. Remake requests have been submitted by QC and confirmed by CS with the dealer.

**Luồng chính:**

**View Remake request** 1. The Lab Leader navigates to the Remake management section and selects "View Remake request". 2. The system queries the database and displays the backlog table of confirmed Remake requests awaiting Lab Leader scheduling. 3. For each Remake item in the queue, the system renders summary operational attributes: 4. Remake Request Identifier: Unique Remake ID (#RWK-xxxxx) and linked Original Order Code (#ORD-xxxxx). 5. Dealer Information: Dealer / Optical Branch name and customer priority flag (Normal / Rush). 6. Optical Specifications: Target lens item, eye (R/L), dioptric values (SPH, CYL, AXIS, ADD), lens material, and refractive index. 7. Scrap Incident Summary: Defect code, defect category, scrap cause, and stage of origin (e.g., Generating, Polishing, Coating). 8. Accountability Data: Responsible technician and machine ID flagged by QC inspection. 9. CS Confirmation Status: Timestamp of customer agreement to wait and CS confirmation note. [BR_VRW_01] The Lab Leader reviews the queue, evaluates workload and machine availability, and selects a specific Remake request to inspect or execute.

**Luồng phụ:**

- **Step 3.1 – Filter and Search Remake Queue:** 1. At step 3, the Lab Leader applies filters: by Order ID, defect code, origin stage, or priority (Rush orders). 2. The system dynamically updates the grid to display matching Remake items. 
  - **Step 4.1 – Inspect Photographic Defect Evidence:** 1. At step 4, the Lab Leader clicks the defect log thumbnail. 2. The system displays high-resolution photos of the cracked/fractured lens alongside QC inspector notes. 
  - **Step 4.2 – Proceed to Process Remake:** 1. At step 4, the Lab Leader selects an item and clicks "Approve".

**Ngoại lệ:**

- **Step 2.1 – Data retrieval failure:** 1. At step 2, a network or database query error occurs while loading the Remake queue. 2. The system displays an error alert: "Unable to retrieve Remake requests. Please refresh or try again later." 3. The user remains on the dashboard.

**Hậu điều kiện (trạng thái sau):** The system displayed the list of Remake requests with defect origins and scrap causes


## UC-LL-05 Approve Remake Item

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Xem ghi chú Remake/Rework ở UC-LL-04.
> - Remake: số JOB **mặc định giữ số cũ**, Lab Leader được nhập số mới, lưu cả hai [DN: A16, B10; GBR-LL-18/26]. Phôi mới chọn từ danh sách gợi ý (GBR-LL-13).
> - Bước 'alerts CS to process an order refund' trong luồng phụ: không có nguồn DN, IPOMS không xử lý hoàn tiền.

**Actor chính:** Lab Leader

**Actor phụ:** Customer Service (CS)

**Mô tả:** Allows the Lab Leader to officially approve a confirmed Remake request for an unrecoverable/scrapped lens pair , clear and archive old process records, configure a new 5-stage production routing workflow from raw blank surfacing, and input the LensWare (LW) code .[GBR-LL-13], [GBR-LL-17], [GBR-CM-26]

**Tiền điều kiện:** The Lab Leader is logged in and viewing the target Remake item via View Remake request. The Remake item is in 'Remake ' status with verified customer agreement from CS.

**Luồng chính:**

**Approve Remake Item ** Lab Leader opens View Remake request and selects confirmed Remake item. Lab Leader reviews scrap cause (8 defect groups), original prescription, and verifies blank availability in catalog. Lab Leader clicks 'Approve Remake '. System opens Setup panel inheriting prescription diopters from original order item. Lab Leader selects replacement blank code (new_blank_code) from catalog. Lab Leader configures 5 stages; system auto-routes coating (Coat One bypasses AR). The Lab Leader inputs the LensWare (LW) Code: Standard factory practice: Re-uses the existing LW code and physical ticket if the defect was purely a machine/operator execution error rather than a prescription data error (per factory SOP). Or inputs a newly generated LW code from the external LensWare software if diopter parameters. [GBR-LL-18] Lab Leader clicks 'Confirm'. System validates stages, LW code, and blank code, updating status to 'In Process'. The system dispatches work orders to the shop floor for technicians to pick new blanks and start Stage 1 (Tapping).

**Luồng phụ:**

- **Step 2.1 – Reject Remake :** At step 2, the Lab Leader determines that the item cannot be remanufactured (e.g., required blank is permanently out of stock). The Lab Leader clicks 'Reject’, inputs a mandatory reason, marks the item as 'Remake Cancelled', and alerts CS to process an order refund for the dealer. 
  - **Step 6.1 - Save Remake Draft:** At step 6, the Lab Leader configures the routing but is awaiting the physical blank or LW ticket. The Lab Leader clicks 'Save Draft'. The item remains in pending approval state until the LW code is confirmed.

**Ngoại lệ:**

- **Step 8.1 - Database transaction failure:** At step 8, a system error occurs during commit. The system rolls back all updates and displays error message [MSG-LL-08]: 'Failed to initialize Remake production process. Please try again.'

**Hậu điều kiện (trạng thái sau):** Lab Leader approves and schedules the Remake item successfully The system updated the item status to 'In Process' and initialized a new 5-stage production routing with LensWare code

**Luật / thông báo được tham chiếu:**

- **GBR-LL-13**: Remake requires a valid replacement blank selected from the applicable blank suggestions. Rework retains the existing blank. _(Áp dụng: Rework approval)_
- **GBR-LL-17**: Remake restarts the production route at Stage 1 (Tapping) using a new blank. Rework resumes corrective processing from an eligible earlier production stage using the original blank. _(Áp dụng: Rework routing)_
- **GBR-CM-26**: AR coating (stage 4) cannot be repeated on the same lens. A Remake route never includes stage 4 again; an AR-coated lens that is defective can only be remade with a new blank or rejected. _(Áp dụng: Production routing, shop-floor stations, defect handling)_
- **GBR-LL-18**: Every Remake production attempt must have a valid LensWare JOB reference. The system retains the relationship between the original and replacement production attempts and records any change of JOB number. _(Áp dụng: Rework approval)_
- **MSG-LL-08** [Toast (error)] khi _Remake process transaction failure_: "Failed to initialize Remake process for {item}: {error}. Please try again."


## UC-LL-06 View Rework Log

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Xem ghi chú Remake/Rework ở UC-LL-04.
> - Không cần ghi 'khách đồng ý': kịp thời gian thì CS không làm gì, chỉ báo Sales khi đổi ngày giao [DN: A15].

**Actor chính:** lab Leader

**Actor phụ:** QC

**Mô tả:** Allows the Lab Leader to view the log of rework decisions, in which a defective lens is corrected on its original blank by repeating an eligible earlier stage, with the defect report, the corrective stage, the decider, the time and the QC result after the correction.

**Tiền điều kiện:** The Lab Leader is logged into the IPOMS management portal on their workstation. The QC technician has completed an inspection, submitted a defect report with recommendation set to "Remake", and the system has logged the order item into FAIL 1 or FAIL 2 status.

**Luồng chính:**

**View log stage Remake** 1. Review Rework proposals and authorize in-stage repair 2. The Lab Leader navigates to the Production Operations menu and clicks on "View Log Stage Remake". 3. The system queries the defect database and displays the Stage Rework Backlog & Log Dashboard, filtering exclusively for items with: 4. Status: FAIL 1 or FAIL 2. 5. QC Recommendation: Remake. 6. The system renders the backlog table containing the following fields for each entry: Order ID & LensWare (LW) Code: Identifies the lens pair and confirms the active original LW barcode. [GBR-QC-09] Inspection Checkpoint: Origin checkpoint where defect was spotted (QC1 or QC2). Target Repair Stage: The specific workstation where re-machining is proposed (e.g., Smoothing/Polishing for QC1, or Stripping & Re-tinting/Re-coating for QC2). Defect Code & Description: Standardized defect label (e.g., ERR_SURF_INSUFFICIENT_POWER, ERR_POLISH_HAZE). [GBR-QC-06] Responsible Technician & Machine: Operator who ran the stage that caused the defect. [GBR-QC-07] Defect Thumbnail: Photo captured by QC via the iPad camera. [GBR-QC-08] 14. The Lab Leader reviews the technical defect details and evaluates whether the lens can be safely repaired without violating optical specifications.

**Luồng phụ:**

- **Step 5.1: Customer rejects delayed delivery schedule (Customer Cancellation)** 1. At step 5, if CS contacts the dealer/customer and the customer refuses to wait (needs glasses urgently or cancels order): 2. CS physically notifies the Lab Leader of the customer's rejection. 3. The Lab Leader clicks the "Reject" button directly on that item row in View log stage Remake. 4. The system prompts for a mandatory rejection justification. 5. The Lab Leader inputs the technical/commercial reason: "Customer refused delivery delay following QC defect." [GBR-LL-21] 6. The system transitions the item status from FAIL 1 / FAIL 2 directly to Rejected [GBR-LL-22], terminating the production routing and notifying CS to initiate refund/cancellation procedures. 
  - **Step 3.1: Filtering and analytical search on the Rework Log** At step 3, the Lab Leader can filter records by: Date range . Worker . Origin stage. The system updates the grid dynamically.

**Ngoại lệ:**

**E1: Item already updated by another supervisor** At step 8, if another administrator or supervisor has already modified the item state or placed the order on hold, *the system alerts with *[MSG-LL-09] / [MSG-CM-24]*. Unauthorized requests are blocked with* [MSG-CM-40]*. Enforced by *[GBR-LL-14], [GBR-LL-19], [MSG-LL-07] .

**Hậu điều kiện (trạng thái sau):** The system displayed the Rework backlog with defect photos, responsible workers, and repair stages

**Luật / thông báo được tham chiếu:**

- **GBR-QC-09**: QC may recommend Rework to correct the existing lens or Remake to reproduce the lens using a new blank. The Lab Leader makes the final decision. _(Áp dụng: Defect triage)_
- **GBR-QC-06**: Defect reports use defect codes from the master list (UC-SA-37). _(Áp dụng: QC defect report)_
- **GBR-QC-07**: A defect report links the responsible stage and worker, suggested from the stage records; QC confirms or changes them. _(Áp dụng: QC defect report)_
- **GBR-QC-08**: A defect photo is optional. _(Áp dụng: QC defect report)_
- **GBR-LL-21**: Rejection, warranty rejection and second-claim explanations need at least 20 characters. _(Áp dụng: Rejection, warranty)_
- **GBR-LL-22**: Recording Cannot Produce stops the technical review; the order becomes Rejected only when CS/Lab rejects it (UC-CS-12). _(Áp dụng: Order lifecycle)_
- **MSG-LL-09** [Toast (warning)] khi _Status change attempted on non-FAIL item_: "Item {item} is in status {status}. Only FAIL 1 / FAIL 2 items can be transitioned."
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **GBR-LL-14**: Each stage execution of a JOB is recorded with the worker who starts it and the worker who completes it (GBR-WK-01). _(Áp dụng: Stage records)_
- **GBR-LL-19**: Only the Lab Leader may approve Rework, Remake, or rejection for an item with a confirmed QC defect. _(Áp dụng: Item status update)_
- **MSG-LL-07** [Modal (alert)] khi _Customer cancelled Remake in queue_: "Customer has cancelled order {order_code}. Remake approval for {item} aborted."


## UC-LL-07 View Order Item Detail

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Lab Leader không thấy giá, chiết khấu, công nợ, mã số thuế (GBR-CM / Brief §2).

**Actor chính:** Lab leader

**Actor phụ:** QC,Worker

**Mô tả:** Allows the Lab Leader to inspect the comprehensive optical prescription, physical blank specifications, coating requirements, and manufacturing progress of a specific order item

**Tiền điều kiện:** The Lab Leader is logged into the IPOMS management portal with valid administrative credentials.

**Luồng chính:**

**View order item detail** 1. Inspect order item details and render contextual action buttons 2. The Lab Leader selects an order item from the order list. 3. The system retrieves and displays the Order Item Detail View with the following standardized panels: Header Summary: Order ID,Submit date, status, priority. Prescription & Optical Parameters Grid: Displays independent Right eye (R) and Left eye (L) columns showing Sphere (SPH), Cylinder (CYL), Axis (AXIS), Addition (ADD), Pupillary Distance (PD), Base Curve, material and coating. [GBR-LL-05] Blank availability and technical feasibility. 4. The system checks the current status of the order item and renders the appropriate control panel: Case A: Order Item status is Fail1/Fail2: i. The system renders active administrative buttons in the footer toolbar: [Rework],[Reject],[Remake]. Case B: Order Item status is In Process: i. The system renders the view in Read-Only mode ii. Displays the active stage progress bar across the production stages iii. Displays current workstation, machine ID, active operating worker, and barcode scan timestamps.

**Luồng phụ:**

- **Step 2.1: Total power**** exceeds standard machine tooling limits** 1. At step 2, if exceeds standard CNC surfacing capability: 2. The Lab Leader must conduct an over-spec technical review before deciding whether to proceed with custom routing or reject the order. [GBR-LL-06]

**Ngoại lệ:**

- **Step 1.1: Order record locked by concurrent modification** 1. If another manager is modifying or approving the order simultaneously, the system displays an alert: "Record is currently being updated by another administrator. Reloading latest data..." and refreshes the view.

**Hậu điều kiện (trạng thái sau):** The system displayed the R/L prescription parameters, material specs, and real-time stage tracking

**Luật / thông báo được tham chiếu:**

- **GBR-LL-05**: R and L parameters are displayed in separate columns and never share values (GBR-CM-01). _(Áp dụng: Order inspection)_
- **GBR-LL-06**: An eye over the technical limit (GBR-CM-02) or with the over-spec service is highlighted for technical review. _(Áp dụng: Order approval)_


## UC-LL-08 Decide Defective Item Disposition

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Xem ghi chú Remake/Rework ở UC-LL-04.
> - **AR không bao giờ mạ lại**: tròng đã mạ AR thì chỉ được Remake (phôi mới) hoặc Cancelled (Reject), không được Rework [DN: A16; GBR-CM-26, MSG-WK-03].
> - Rework: chỉ quay về Surface (2) hoặc Hard Coat (3).
> - Khi chọn hủy tròng lỗi (`CANCELLED` / `REJECTED`, lý do ≥ 20 ký tự), hệ thống dừng JOB và toàn bộ `StageExecution` còn lại (`DEFECT_CANCELLED`); nếu đơn không còn JOB hoạt động thì chuyển đơn sang `CANCELLED` (**final, không khôi phục qua UC-LL-14**) và lưu `closeReason` để CS thông báo đại lý.
> - Không ghi 'customer agreement' [DN: A15]. Câu 'verified customer agreement from CS' trong UC-LL-07/08 là bản cũ.

**Actor chính:** Lab Leader

**Actor phụ:** Customer Service (CS), QC,Worker

**Mô tả:** Allows the Lab Leader to review a confirmed defect report and decide whether the affected lens should undergo Rework using its existing blank, Remake using a new blank, or permanent rejection of further production.

**Tiền điều kiện:** The Lab Leader is authenticated and authorized. The affected lens has a confirmed QC defect report. The defect is awaiting a final disposition decision. The required production and QC records are available.

**Luồng chính:**

**Update Order Item Status ** The Lab Leader opens a defective order item from the QC Report or Order Item Detail screen. The system displays the original prescription, LensWare JOB, blank code, completed stages, defect report, QC recommendation, and production history. The Lab Leader evaluates the defect, corrective feasibility, and expected production delay. Where required, CS/Lab coordinates with the dealer regarding the revised delivery schedule. The Lab Leader selects one of the following decisions: Rework — Correct Existing Lens The original lens and blank are retained. The Lab Leader selects an eligible corrective production stage. The system validates that the corrective route does not include prohibited operations. The system records the Rework decision and prepares the corrective stage execution. Remake — Reproduce Using New Blank The defective lens is discarded. The Lab Leader selects a replacement blank. The system records a new production attempt linked to the previous attempt. The new production attempt starts at Stage 1 (Tapping). The new or reused LensWare JOB reference is recorded according to the applicable JOB-numbering rule. Reject — Terminate Production The Lab Leader records a mandatory rejection reason. Further production of the affected lens is stopped. CS/Lab is informed for any required dealer communication and order-level processing. The system validates the decision and confirms the operation. The system records the decision, responsible Lab Leader, timestamp, and applicable production changes. The system updates the affected item's operational state and maintains the complete production history.

**Luồng phụ:**

- **Step 4.1 - Cancel Draft:** At step 4, the Lab Leader changes the status of the order item. The Lab Leader clicks ‘Cancel'. The item remains in pending approval state until the Lab leader confirms changed status.

**Ngoại lệ:**

- **Step 4.1 - Status change attempted on non-FAIL item:** System blocks action: 'Unauthorized: Lab Leader can only update status for items in FAIL state awaiting customer resolution.' 
  - **Step 5.1 - Rework transaction failure:** Displays error [MSG-LL-08]: 'Failed to initialize Rework production process. Please try again.'

**Hậu điều kiện (trạng thái sau):** Lab Leader updates the order item status successfully. The system transitioned the item status from FAIL to 'Remake', 'Rework', or 'Rejected'.

**Luật / thông báo được tham chiếu:**

- **MSG-LL-08** [Toast (error)] khi _Remake process transaction failure_: "Failed to initialize Remake process for {item}: {error}. Please try again."


## UC-LL-09 Evaluate Worker

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - **Backlog** – không làm ở v1 (A23).

**Actor chính:** Lab leader

**Actor phụ:** Director

**Mô tả:** Allows the Lab Leader to evaluate workers' performance by reviewing monthly/shift production statistics, calculating composite KPI scores, recording supervisor feedback, and exporting finalized KPI performance records to the factory's external Payroll/KPI application.

**Tiền điều kiện:** The Lab Leader is logged into the IPOMS management portal with valid administrative credentials. The evaluation period has active barcode production scan logs and QC defect reports registered in the system. [GBR-CM-03], [GBR-LL-24]

**Luồng chính:**

**Create Worker Evaluation ** The Lab Leader navigates to the Worker Performance Management section and opens View evaluate worker. The Lab Leader selects the evaluation period (Month/Year) and clicks the 'Create Worker Evaluation' button (or selects a specific worker from the performance roster). The system queries the production audit database and pre-fills the Worker Performance Assessment Form: Worker details: Worker ID, Name . Operational Metrics (from View worker statistic): Total lenses processed, target quota, stage completion rate. Quality Metrics: Total defect count, defect rate, breakdown by Defect Codes, Remake count, and Rework scrap count. The Lab Leader inputs a qualitative description. The Lab Leader clicks the 'Confirm' button. The system validates all scoring criteria, locks the evaluation record, and stores it in the immutable employee audit repository. The system packages the finalized KPI record (Worker ID, Month, Final Score, Grade, Defect Rate) and triggers a data export to the external factory KPI & Payroll Management Application. The system displays a success notification and updates the worker's evaluation status to 'Finalized'.

**Luồng phụ:**

- **Step 3.1 - Inspect detailed defect evidence (Drill-down to Defect Audit):** At step 3, the Lab Leader clicks on the defect count to drill down into the QC Defect Log (View QC report / View log stage Remake) to verify defect photos, machine error logs, and inspect whether defects were machine wear vs operator negligence before scoring. 
  - **Step 8.1 - Save evaluation as Draft:** At step 7, the Lab Leader clicks 'Save Draft' to preserve entered remarks and qualitative scores while awaiting end-of-month shift data. The evaluation remains in draft state.

**Ngoại lệ:**

- **Step 8.1 - Incomplete qualitative rating or missing comments:** At step 8, if qualitative fields are incomplete or justification remarks are missing, the system displays an inline validation warning[MSG-LL-11].

**Hậu điều kiện (trạng thái sau):** Lab Leader completes and finalizes the worker performance evaluation successfully. The system saved and locked the evaluation record with the composite KPI score.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-LL-24**: The Lab Leader can view the quality figures of the Overview and Product dashboards (defect rate, 8 defect groups, Pareto, alerts), the Blank Usage dashboard and the RX Order Technical Statistics dashboard; revenue and prices are hidden (GBR-DR-01). _(Áp dụng: Dashboards)_
- **MSG-LL-11** [In red, under the field] khi _Grade D evaluation justification missing or too short_: "Grade D evaluation requires explanation and retraining plan of >= 30 characters."


## UC-LL-10 View Order List

**Actor chính:** Lab Leader

**Actor phụ:** Customer Service (CS), Sales, Worker

**Mô tả:** Allows the Lab Leader to monitor, filter, search, and track the entire real-time lifecycle flow of RX lens production orders. Operating as the plant's centralized Production Dispatching Board, this screen presents active orders across all operational states, accompanied by visual SLA urgency flags to enable proactive bottleneck resolution and job prioritization.

**Tiền điều kiện:** The user has logged into the IPOMS system with Lab Leader credentials. Production orders entered by dealers and CS/Sales are synchronized into the IPOMS central database.

**Luồng chính:**

**View order list** The Lab Leader selects "Order Dispatching List" (View Order List).[GBR-LL-24], [MSG-CM-01], [MSG-CM-40] The system queries active orders within the lab facility scope. The system renders the Order Dispatching Table with key operational columns: priority, order code & dealer branch account, customer name & order placement timestamp, prescription summary , current order status, target delivery commitment. The Lab Leader utilizes the multi-criteria search and filter toolbar. The system executes the filtered query, updates the table rows, and refreshes the KPI Summary Badges at the top of the screen (Orders Pending Review, Jobs In WIP, Rush Orders, Remake Requests). The Lab Leader double-clicks an order row or clicks "View Detail" to navigate to the comprehensive order inspection screen (View order detail - [UC-LL-02]).

**Luồng phụ:**

- **Step 4.1: Quick Remake Queue Filter** At step 4, the Lab Leader clicks the "Pending Remake / Rework" KPI badge. The system instantly filters the list to show only orders halted due to QC FAIL inspections and provides a one-click redirect to View Rework Request [UC-LL-04]. 
  - **Step 5.1: No matching orders found** At step 5, if no orders match the active filter criteria, the system displays: "No orders found matching the search criteria" with a "Reset Filters" button.

**Ngoại lệ:**

- **Step 4.2: Invalid date range filter** At step 4, if the selected "From Date" is later than the "To Date": The system displays an inline validation message: "The starting date cannot be later than the ending date." The search request is halted until corrected. 
  - **Step 3.2: Real-time WebSocket connection loss** At step 3, if the real-time order update WebSocket connection is interrupted: The system displays a subtle warning banner: "Live feed disconnected. Displaying cached data from last synchronization." with a manual "Refresh" button.

**Hậu điều kiện (trạng thái sau):** The system displayed active orders with real-time stage progress and urgency indicators

**Luật / thông báo được tham chiếu:**

- **GBR-LL-24**: The Lab Leader can view the quality figures of the Overview and Product dashboards (defect rate, 8 defect groups, Pareto, alerts), the Blank Usage dashboard and the RX Order Technical Statistics dashboard; revenue and prices are hidden (GBR-DR-01). _(Áp dụng: Dashboards)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-LL-11 View Worker Statistics

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Spec còn văn phong cũ ('payroll', 'Target Output', chuyển sang UC-LL-09). Bỏ phần chấm điểm/lương (UC-LL-09 là Backlog).
> - Thống kê theo ngày / tháng / quý / năm [DN: A23]. Cờ kết thúc nhanh hơn ½ thời gian chuẩn: Lab Leader xem/thao tác thế nào **chưa có UC** (DB v3 có process.reviewed_by/reviewed_at).
> - Cột 'người gây lỗi' trên báo cáo chỉ Trưởng lab và Giám đốc xem [Nhóm đề xuất V8, chờ xác nhận demo].

**Actor chính:** Lab Leader

**Actor phụ:** Director

**Mô tả:** Allows the Lab Leader to monitor, analyze, and export comprehensive quantitative production statistics and quality defect rates for workers across the 5 core manufacturing stages. Synthesizing barcode scan logs and inspection checkpoint records (QC1/QC2), the system computes actual output versus targets, first-pass yield, scrap/Remake counts, cycle time versus standard benchmark minutes.

**Tiền điều kiện:** The user has logged into the IPOMS system with Lab Leader credentials. Stage barcode scan logs and QC inspection records for the evaluated timeframe are recorded in the central database.

**Luồng chính:**

**View worker statistic** The Lab Leader navigates to the "Workforce & Production Analytics" module and selects "Worker Production Statistics" (View Worker Statistic).[GBR-LL-24], [GBR-CM-03], [MSG-CM-01],[MSG-CM-40] The system loads aggregated production metrics within the default operational scope: Scope: All 5 active production stages across the optical plant. Default sorting: Defect Rate (NG %) descending (prioritizing technicians requiring supervisory support/guidance). The system renders the Executive Plant Performance Dashboard: Summary Metric Cards: Total Units Produced, Total Scrap Pieces, Average Unit Cycle Time. Stage Production Distribution Bar Chart: Output pieces and defect counts per stage (Stage 1 to Stage 5). The system renders the Worker Performance Breakdown Table with columns: Employee ID & Full Technician Name. Target Output . Actual Output Processed. Quality Approved Pieces . Attributed Defect Pieces. Actual Defect Rate %. Average Processing Cycle Time per Lens . Target Achievement Ratio. The Lab Leader clicks "Export to Excel" to download the structured analytical dataset for payroll and management reporting.

**Luồng phụ:**

- **Step 7.1: Seamless Transition to Create Evaluate Worker** At step 7, after reviewing a technician's monthly throughput and defect trends, the Lab Leader clicks "Evaluate This Worker". The system seamlessly redirects to Evaluate Worker [UC-LL-09], pre-populating output volumes, defect rates, and standard time compliance into the formal evaluation template. 
  - **Step 6.1: No production activity found** At step 6, if no manufacturing activities occurred during the selected timeframe (e.g., plant maintenance or holiday), the system displays: "No production records found for the selected period." with a prompt to adjust the date range.

**Ngoại lệ:**

- **Step 5.2: Query timeframe exceeds allowable limit** At step 5, if the Lab Leader selects a custom date range spanning greater than 12 consecutive months: The system displays a warning message: "Technician performance analysis is limited to a maximum timeframe of 12 months. Please narrow your query range." The search query is halted until the date range is adjusted. 
  - **Step 8.1: Report generation timeout / export error** At step 8, if an internal server error prevents immediate file generation: The system displays an alert notification: "Unable to generate export file. Please try again in a few moments." The error event is logged in the system application log.

**Hậu điều kiện (trạng thái sau):** The system displayed output metrics, defect rates, and cycle times across all stages

**Luật / thông báo được tham chiếu:**

- **GBR-LL-24**: The Lab Leader can view the quality figures of the Overview and Product dashboards (defect rate, 8 defect groups, Pareto, alerts), the Blank Usage dashboard and the RX Order Technical Statistics dashboard; revenue and prices are hidden (GBR-DR-01). _(Áp dụng: Dashboards)_
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-LL-12 Approve Warranty Request

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - **Chưa chốt** ai quyết Miễn phí / Tính phí / Từ chối: file Bảo hành §9 và Làm rõ vòng 3 E7b ghi Trưởng lab quyết; chat cô My 06/11 ghi QC quyết, Trưởng lab chỉ cho sản xuất. Prototype đang theo QC quyết.
> - Phần chắc chắn của Lab Leader: **Release for Production**. Trong 1 tháng kể từ ngày ghi JOB thì làm trên đơn gốc + JOB gốc (đơn → Warranty In Progress, giao xong về Success Delivery); quá 1 tháng tạo đơn '<mã gốc>-BH', JOB mới, giá 0 [DN: V1 chú Thế Anh 29/10; file Bảo hành §11; GBR-LL-32].
> - Mô hình bảo hành mới: Ticket (mỗi đơn 1 ticket, không trạng thái) + Request (RequestStatus / ProcessingStatus / Old lens status) – xem 00-quyet-dinh-moi-nhat.md. Spec ở đây còn mô hình cũ ('Fee Confirmed', 'Warranty' status, 2 tab).

**Actor chính:** Lab Leader

**Actor phụ:** Director

**Mô tả:** Allows the Lab Leader to review technical warranty verification reports from QC, examine original manufacturing records, and render a final decision among 2 warranty outcomes

**Tiền điều kiện:** Lab Leader is logged into IPOMS with Lab Leader credentials. Warranty ticket is allowed to CS created and the branch agreed.

**Luồng chính:**

**Approve warranty request** Lab Leader navigates to Warranty Management and selects 'Approve'. System displays list of warranty tickets ready for production release, grouped by type: Tab 1: Free Warranty Reworks (Factory Defects) Tab 2: Chargeable Warranty Reworks (Customer Accepted Fees) Lab Leader selects a ticket to inspect original prescription, QC verification report, and agreed terms. Lab Leader configures the Rework Production Plan: Lab Leader verifies the prescription parameters (including updated prescription if dealer requested diopter change). Lab Leader selects replacement blank (blank_id), Base Curve, and assigns standard process and LWcode. Lab Leader clicks 'Confirm'. System sets order/ticket status to 'Warranty', and dispatches the order to Stage 1 (Preparation & Blocking) queue.

**Luồng phụ:**

- **Step 3.1 - Lab Leader disputes QC conclusion:** If the Lab Leader questions QC's measurement or defect attribution, clicks 'Request QC Re-verification' with technical explanation. Ticket returns to QC station.

**Ngoại lệ:**

- **Step 6.2 - Ticket not confirmed by customer:** If a chargeable claim has not been marked as 'Fee Confirmed' by CS, the release button remains disabled.

**Hậu điều kiện (trạng thái sau):** The system displayed the approved request successfully. Priority production order released to shop floor; or routed to CS for fee collection; or closed as rejected.


---

## Phụ lục: toàn bộ GBR / MSG của actor này (Report 3, mục V)

### GBR-LL

- **GBR-LL-01**: Each eye is checked against the technical limits of the lens type × index (GBR-CM-02); an eye over the limit needs the Lab Leader's technical decision. _(Áp dụng: Order approval)_
- **GBR-LL-02**: When recording the JOB number, the Lab Leader selects the blank code from the blanks suggested by the conversion table (GBR-SA-01); blank stock is checked with the warehouse outside IPOMS. Selecting the blank confirms the production start. _(Áp dụng: Order approval)_
- **GBR-LL-03**: An order moves to Ready for Production only when every item has its LensWare JOB number(s), blank code and production route. _(Áp dụng: Order status)_
- **GBR-LL-04**: A LensWare JOB number is unique among active JOBs. One JOB per pair; pairs with identical parameters in one order share one JOB (A7, B10). _(Áp dụng: Approval form)_
- **GBR-LL-05**: R and L parameters are displayed in separate columns and never share values (GBR-CM-01). _(Áp dụng: Order inspection)_
- **GBR-LL-06**: An eye over the technical limit (GBR-CM-02) or with the over-spec service is highlighted for technical review. _(Áp dụng: Order approval)_
- **GBR-LL-07**: The Lab Leader can save the route, JOB numbers and blank as a draft without changing the order status. _(Áp dụng: Approval form)_
- **GBR-LL-08**: Blank suggestions come only from the conversion table (GBR-SA-01): BF lenses suggest FT/RT blanks with the ADD of the order; Dia 70 is suggested for FT, Ultrathin or missing frame data; the Base requested on the order is used when present. _(Áp dụng: Order approval, Rework)_
- **GBR-LL-09**: The Lab Leader chooses the Base from the order request, the SPH/CYL table, a special request, or a change when the blank Base is out of stock; a change of Base needs a reason so that CS/Lab can inform the Sales. _(Áp dụng: Order approval)_
- **GBR-LL-10**: Coat One is routed to Hard Coat only (stage 3); every other coating is routed to Hard Coat and AR (stages 3 and 4). The Lab Leader may change the route for a special case. _(Áp dụng: Routing)_
- **GBR-LL-11**: If the blank is not available, the Lab Leader records Waiting Blank with the expected date (UC-LL-13). CS/Lab informs the dealer outside IPOMS; if the dealer does not wait, CS/Lab returns the order to its entrant (UC-CS-12); otherwise the Lab Leader continues the order when the blank arrives. _(Áp dụng: Blank shortage)_
- **GBR-LL-12**: The system prevents multiple active corrective-action requests for the same defect and affected lens. _(Áp dụng: Rework)_
- **GBR-LL-13**: Remake requires a valid replacement blank selected from the applicable blank suggestions. Rework retains the existing blank. _(Áp dụng: Rework approval)_
- **GBR-LL-14**: Each stage execution of a JOB is recorded with the worker who starts it and the worker who completes it (GBR-WK-01). _(Áp dụng: Stage records)_
- **GBR-LL-15**: Rework, Remake, or item rejection can be decided only after the defect has been confirmed by QC. The Lab Leader evaluates the corrective action, and CS/Lab coordinates any required revised delivery date with the dealer. _(Áp dụng: Rework queue)_
- **GBR-LL-16**: Approving Remake preserves the previous production attempt and creates a new attempt using a replacement blank. IPOMS records the blank information but does not update warehouse stock. _(Áp dụng: Rework approval)_
- **GBR-LL-17**: Remake restarts the production route at Stage 1 (Tapping) using a new blank. Rework resumes corrective processing from an eligible earlier production stage using the original blank. _(Áp dụng: Rework routing)_
- **GBR-LL-18**: Every Remake production attempt must have a valid LensWare JOB reference. The system retains the relationship between the original and replacement production attempts and records any change of JOB number. _(Áp dụng: Rework approval)_
- **GBR-LL-19**: Only the Lab Leader may approve Rework, Remake, or rejection for an item with a confirmed QC defect. _(Áp dụng: Item status update)_
- **GBR-LL-20**: Cannot Produce reasons use a category from master data. _(Áp dụng: Rejection report)_
- **GBR-LL-21**: Rejection, warranty rejection and second-claim explanations need at least 20 characters. _(Áp dụng: Rejection, warranty)_
- **GBR-LL-22**: Recording Cannot Produce stops the technical review; the order becomes Returned only when CS/Lab returns it to its entrant (UC-CS-12). _(Áp dụng: Order lifecycle)_
- **GBR-LL-23**: The Lab Leader records Cannot Produce; CS/Lab contacts the dealer and is the only role that returns the order to its entrant. _(Áp dụng: Order return)_
- **GBR-LL-24**: The Lab Leader can view the quality figures of the Overview and Product dashboards (defect rate, 8 defect groups, Pareto, alerts), the Blank Usage dashboard and the RX Order Technical Statistics dashboard; revenue and prices are hidden (GBR-DR-01). _(Áp dụng: Dashboards)_
- **GBR-LL-25**: Rework uses the existing blank and an approved corrective production route. Repeating AR coating on the same lens is prohibited. Remake uses a new blank and starts from Stage 1. _(Áp dụng: Rework routing)_
- **GBR-LL-26**: A Remake production attempt uses the LensWare JOB number recorded by the Lab Leader. By default the previous JOB number is kept (A16); a new number is entered when LensWare requires it. Both numbers are kept in history, and IPOMS never generates a LensWare JOB number. _(Áp dụng: Rework approval)_
- **GBR-LL-27**: After Remake is initialized, the replacement production attempt is prepared for Stage 1. Its stage execution remains Not Started until a worker starts production. _(Áp dụng: Rework approval)_
- **GBR-LL-28**: QC records the warranty decision (Free of charge, Chargeable or Rejected by QC) after consulting the Lab Leader (UC-QC-05). The Lab Leader only approves production release for Free or dealer-agreed Chargeable remakes (UC-LL-12). _(Áp dụng: Warranty decision)_
- **GBR-LL-29**: A free warranty caused by the lab is counted in the defect rate and in the production statistics of the responsible worker; no KPI score is calculated in v1. _(Áp dụng: Warranty statistics)_
- **GBR-LL-30**: A ticket with a red flag (second claim of the same lens) can be approved only when the old lens is received at the lab (GBR-CS-02), and needs an explanation. _(Áp dụng: Warranty decision)_
- **GBR-LL-31**: A warranty rejection needs a technical explanation (GBR-LL-21); CS/Lab informs the dealer. _(Áp dụng: Warranty decision)_
- **GBR-LL-32**: For a free warranty Rework the system suggests the production mode from the order age and the Lab Leader can change it: within 1 month of the date the JOB number was recorded, the original order and JOB are reused and the order becomes Warranty In Progress; after 1 month a new order "<original order code>-BH" is created with a new JOB copied in LensWare, price 0, excluded from revenue and debt. _(Áp dụng: Warranty decision)_

### MSG-LL

- **MSG-LL-01** [Banner (warning)] khi _Technical limit exceeded (│SPH│ + │CYL│)_: "{eye}: │SPH│ + │CYL│ = {value} D exceeds machine limit mcomp D. Technical review required."
- **MSG-LL-02** [In red, under the field] khi _LensWare code is empty upon approval_: "Please enter a valid LensWare code (LW Code) for {item} before approving."
- **MSG-LL-03** [In red, under the field] khi _Duplicate or invalid LensWare code_: "LensWare code {lw_code} is invalid or already assigned to active job {job_id}."
- **MSG-LL-04** [In red, under the field] khi _Production routing not selected_: "Please select a production routing workflow before approving order {order_code}."
- **MSG-LL-05** [In red, under the field] khi _Rejection reason category empty_: "Please select a standardized rejection reason category."
- **MSG-LL-06** [In red, under the field] khi _Rejection explanation under 20 characters_: "Technical explanation must be at least 20 characters (currently {length})."
- **MSG-LL-07** [Modal (alert)] khi _Customer cancelled Remake in queue_: "Customer has cancelled order {order_code}. Remake approval for {item} aborted."
- **MSG-LL-08** [Toast (error)] khi _Remake process transaction failure_: "Failed to initialize Remake process for {item}: {error}. Please try again."
- **MSG-LL-09** [Toast (warning)] khi _Status change attempted on non-FAIL item_: "Item {item} is in status {status}. Only FAIL 1 / FAIL 2 items can be transitioned."
- **MSG-LL-10** [Toast (success)] khi _Order setup saved as draft_: "Production routing and LensWare codes saved as draft for order {order_code}."
- **MSG-LL-11** [In red, under the field] khi _Grade D evaluation justification missing or too short_: "Grade D evaluation requires explanation and retraining plan of >= 30 characters."
- **MSG-LL-13** [In red, under the field] khi _Free warranty without blank or responsible worker_: "Select the blank code and the responsible worker before approving a free warranty."
- **MSG-LL-14** [Confirmation dialog] khi _Rework already in progress_: "This lens already has a Rework request in progress. Do you want to create another one?"
