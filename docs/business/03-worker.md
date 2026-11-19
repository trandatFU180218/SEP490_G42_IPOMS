# IPOMS – Nghiệp vụ role Production Worker

Nguồn: Report 3 (SRS, bản Project), trích theo từng UC; luật GBR/MSG/DR được tra nội dung đầy đủ. **Đọc `00-quyet-dinh-moi-nhat.md` trước**: chỗ nào trong file này mâu thuẫn với file đó thì theo file 00. Mục ⚠ ở đầu mỗi UC là các điểm đã biết là spec cũ/sai.

## UC-WK-01 View JOB List

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Đã theo quyết định mới: nhập mã NV + PIN trước, quét từng JOB khi bắt đầu làm JOB đó [DN: file chốt 07/11 C.4].

**Actor chính:** Production Worker

**Actor phụ:** None

**Mô tả:** Allows the Production Worker at a shared station to enter the employee code and PIN, scan each JOB ticket when starting work on it, and view the JOBs of the session with their LensWare code, eyes, current stage, stage status and start time, so that the available Start, Complete, Report or Remove action can be taken on each JOB.

**Tiền điều kiện:** 1. The JOBs to be scanned have a JOB number and a production route set by the Lab Leader (UC-LL-01).

**Luồng chính:**

**View JOB list** Worker enters the employee code and PIN at the station. System verifies the employee code and PIN (UC-AU-01) and opens the station session of the worker (GBR-WK-02). Worker scans the barcode of the JOB ticket he is starting to work on. System adds the JOB to the JOB list of the session. System displays the JOB list. Each row shows: JOB number (LensWare code) and eye(s) R/L Current stage and start time Available action: "Start" when the stage is not started, "Complete" when the stage was started by this worker, "Report Defective Lens" to report an issue found during processing, "Remove" to remove a mistakenly scanned JOB

**Luồng phụ:**

- **Step 3.1_Barcode cannot be read** The barcode on a ticket is damaged or cannot be scanned. Worker types the JOB number in the scan field. Continue at step 4. 
  - **Step 5.1_Scan the next JOB** Worker starts work on another JOB and scans its ticket. Return to step 3. 
  - **Step 5.2_Select an action** Worker selects an action on a JOB in the list. System starts the related use case: "Start" or "Complete": UC-WK-02 Record Process Status. "Report Defective Lens": UC-WK-03 Report Defective Lens. "Remove": UC-WK-04 Remove JOB from Scan List.

**Ngoại lệ:**

- **Step 2.1_Wrong PIN** The employee code or PIN is not correct. System shows MSG-CM-32 and opens no session. Return to step 1. 
  - **Step 4.1_JOB not found** The scanned barcode or the typed number matches no JOB. System shows MSG-CM-24 and does not add it to the list. Return to step 3. 
  - **Step 4.2_JOB already scanned** The JOB is already in the JOB list of the session. System does not add it again and highlights the existing row. Return to step 3. 
  - **Step 4.3_JOB cannot be processed** The JOB has no route yet, or the item is stopped for QC confirmation, locked at QC (FAIL 1 / FAIL 2), Rejected or finished. System shows MSG-CM-24 with the current status and does not add the JOB to the list. Return to step 3. 
  - **Step 4.4_JOB in progress by another worker** The current stage of the scanned JOB is In Progress, started by another worker (GBR-WK-01). System shows MSG-WK-02 with the worker and the start time, and does not add the JOB to the list. Return to step 3. 
  - **Step 5.3_Data cannot be loaded** System shows MSG-CM-40. Worker can scan the JOB again. Return to step 3. 
  - **Step 5.4_Session expired** There has been no activity at the station for the idle time set for station sessions (GBR-WK-02). System ends the station session, clears the JOB list, shows MSG-CM-12 and returns to the PIN screen.

**Hậu điều kiện (trạng thái sau):** Success: the JOBs scanned in the session of the worker who entered the PIN are displayed with their current stage, stage status and available action. Failure: no session is opened or the JOB is not added, and an error message is shown. In both cases, no stage is started or completed by entering the PIN or scanning.

**Luật / thông báo được tham chiếu:**

- **GBR-WK-02**: The worker enters their own employee code and PIN before scanning. Each JOB ticket is scanned when the worker starts working on it; JOBs are not scanned in advance as a group. The station session ends after the idle time (system parameter). _(Áp dụng: Station scan)_
- **MSG-CM-32** [In line (station login)] khi _Wrong employee code / PIN_: "Employee code or PIN is incorrect."
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **GBR-WK-01**: At every stage the worker who starts a JOB must complete it, and the output is credited to that worker only. Several workers may work at the same stage at the same time, each on their own JOBs. At stages 3 and 4 the JOBs scanned into one coating batch are started and completed together by the same worker. _(Áp dụng: Station scan, output statistics)_
- **MSG-WK-02** [Toast (error)] khi _JOB in progress by another worker_: "JOB {number} is in progress at {stage}, started by {worker} at {time}."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-12** [In line (login)] khi _Session expired or revoked_: "Your session has expired. Please sign in again."


## UC-WK-02 Record Process Status

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Ai bắt đầu thì người đó kết thúc, mọi công đoạn [DN: A9 06/11]. Hoàn thành 1-Click (quyết định mới từ DN: không bắt buộc nhập OK/NG hay máy khi Complete; mặc định toàn bộ tròng đạt ng_qty = 0; ng_qty > 0 chỉ ghi nhận khi thợ chủ động bấm "Báo lỗi tròng" UC-WK-03).
> - Công đoạn 3/4 chạy theo mẻ: cách quét từng JOB vào mẻ **chờ chú Thế Anh xác nhận**. JOB treo khi thợ nghỉ giữa chừng: **chưa có quyết định**.
> - Công đoạn 5 có QC2 ở giữa (in tròng → QC2 → đóng gói): cách ghi Start/Complete quanh QC2 **chưa chốt** (prototype v15 đề xuất quét 2 lần).
> - Cờ kết thúc nhanh hơn ½ thời gian chuẩn → để Trưởng lab xem (A11).

**Actor chính:** Production Worker

**Actor phụ:** None

**Mô tả:** Allows the Production Worker to record the Start and Complete of the current stage of his scanned JOBs, one JOB at a time or as a coating batch at stages 3 and 4, with the OK and NG quantities and the optional machine. The worker who starts a stage must complete it and is credited with the output, so that each stage execution, its worker and its output are traceable and the JOB moves to the next stage of its route.

**Tiền điều kiện:** Worker has opened a station session with the employee code and PIN and has scanned the JOB (UC-WK-01). The JOB has a JOB number and a production route set by the Lab Leader (UC-LL-01). The item is not locked at QC (FAIL 1 / FAIL 2), stopped for QC confirmation (UC-WK-03), Rejected or finished.

**Luồng chính:**

**Record process status** **Start a stage** Worker selects a JOB in the JOB list of the scanned JOBs (UC-WK-01). System displays the current stage of the JOB and the available action "Start". Worker selects "Start" on a JOB whose current stage is not started. System checks that the current stage is not started and, at stage 4, that the lens has not been AR-coated. System creates the stage record (JOB, stage, worker, machine if selected, start time) and sets the stage status to In Progress (DR-11). If it is the first stage started in the order, System also changes the order status to In process. System shows MSG-CM-17 and refreshes the JOB list. Complete a stage When the stage is finished, Worker scans the JOB ticket again in his session (UC-WK-01) and selects "Complete" on the JOB he started. System displays the Complete form: OK quantity (required) NG quantity (required) Machine (optional, from the machines of the stage) Note (optional, max 255 characters) Worker enters the quantities and selects "Confirm". System validates that both quantities are entered, each is a whole number of 0 or more, and OK + NG equals the number of lenses of the JOB (GBR-WK-03). System checks that the stage has an active Start by this worker (GBR-WK-01). System saves the end time, the OK/NG quantities and the machine on the stage record and sets the stage status to Finished (DR-11). System moves the JOB to the next stage of its route; if the next step is QC1 or QC2, the item status becomes Waiting QC (UC-QC-01). System shows MSG-CM-17 and refreshes the JOB list.

**Luồng phụ:**

- **Step 3.1_Select a machine** Before selecting "Start", Worker selects the machine used for the stage from the machines of that stage. The machine is optional; when selected, reports can be filtered by machine. Continue at step 4. 
  - **Step 3.2_Start a coating batch (stage 3 or 4)** Worker ticks several JOBs that are not started and are at the same coating stage, and selects "Start selected". System records Start for each selected JOB with the same start time. Continue at step 6. 
  - **Step 5.1_Stage of a reworked item** The Lab Leader has sent the item back to an earlier stage to correct the same lens (Rework, UC-LL-08). System records Start as in step 5 and links the new stage record to the rework attempt. Continue at step 6. A remade item (new blank) runs its route again from stage 1. 
  - **Step 6.1_Process another JOB** Other JOBs remain in the JOB list. Worker selects "Start" or "Complete" on the next JOB. Return to step 1 or step 7 
  - **Step 7.1_Complete a coating batch (stage 3 or 4)** Worker ticks the JOBs of the batch that he started and selects "Complete selected". System displays the Complete form with one row per JOB (OK, NG) and one machine and note for the batch. Continue at step 9. 
  - **Step 9.1_Cancel the Complete form** Worker cancels the Complete form. System returns to the JOB list without recording; the stage stays In Progress. 
  - **Step 12.1_Completed too fast** The time from Start to Complete is less than half of the standard time of the stage (A11). System saves the record as in step 12 and flags it for the Lab Leader to review. Continue at step 13. 
  - **Step 13.1_NG quantity recorded** The NG quantity is greater than 0. Together with MSG-CM-17, System offers "Report Defective Lens" (UC-WK-03). Recording NG alone does not change the item status or approve a remake.

**Ngoại lệ:**

- **Step 4.1_Stage already started or finished** The stage status is already In Progress or Finished. System saves nothing, shows the current stage status and refreshes the JOB list. The use case ends. 
  - **Step 4.2_AR coating repeated** The current stage is stage 4 (AR coating) and the lens has already been AR-coated (GBR-CM-26). System shows MSG-WK-03 and saves nothing. 
  - **Step 4.3_Selected JOBs cannot start together** A selected JOB is already started or not at the same coating stage. System shows MSG-WK-01 and starts nothing. Return to step 1. 
  - **Step 5.2_Data cannot be saved** At step 5 or step 12 the data cannot be saved. System shows an error message and records nothing. Worker can try again. Return to step 3 or step 9. 
  - **Step 10.1_Quantity missing** The OK or NG quantity is empty. System shows MSG-CM-02 and keeps the form open. Return to step 9. 
  - **Step 10.2_Invalid quantity** A quantity is not a whole number of 0 or more, or OK + NG is not equal to the number of lenses of the JOB. System shows MSG-CM-03 and keeps the form open. Return to step 9. 
  - **Step 11.1_No active Start** The stage has no active Start, or the item has been locked by QC or the Lab Leader. System saves nothing, shows the current stage status and refreshes the JOB list. 
  - **Step 11.2_Not the worker who started** The worker who completes is not the worker who started the stage or the coating batch (GBR-WK-01). System shows MSG-CM-23 and saves nothing.

**Hậu điều kiện (trạng thái sau):** Success: one event is recorded. Start sets the stage In Progress; Complete sets it Finished and moves the JOB to the next stage. The worker, machine (if selected), start/end time and OK/NG quantities are traceable to the JOB (DR-11, DR-12); the output is credited to the worker who started and completed the stage (GBR-WK-01). Scanning alone changes no status. Failure: no stage record is created or changed.

**Luật / thông báo được tham chiếu:**

- **DR-11**: One record per event – Each stage execution, QC inspection and lab/credit decision is a new record; previous records are never overwritten.
- **MSG-CM-17** [Toast] khi _Record saved_: "Saved successfully."
- **GBR-WK-03**: When a stage is completed, the OK and NG quantities are whole numbers of 0 or more and OK + NG equals the number of lenses of the JOB. _(Áp dụng: Stage completion)_
- **GBR-WK-01**: At every stage the worker who starts a JOB must complete it, and the output is credited to that worker only. Several workers may work at the same stage at the same time, each on their own JOBs. At stages 3 and 4 the JOBs scanned into one coating batch are started and completed together by the same worker. _(Áp dụng: Station scan, output statistics)_
- **GBR-CM-26**: AR coating (stage 4) cannot be repeated on the same lens. A Remake route never includes stage 4 again; an AR-coated lens that is defective can only be remade with a new blank or rejected. _(Áp dụng: Production routing, shop-floor stations, defect handling)_
- **MSG-WK-03** [Banner (error)] khi _Rework an AR-coated lens_: "This lens has already been AR-coated and cannot be coated again."
- **MSG-WK-01** [Toast (error)] khi _Batch cannot start_: "The selected JOBs must be not started and at the same coating stage."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **DR-12**: Corrective Production and Output Counting – Rework and Remake operations must be tracked separately from the original production attempt. Rework corrects the existing lens without consuming a replacement blank. Remake reproduces the lens using a new blank and creates a separate production attempt. Neither Rework nor Remake creates an additional sales order or additional commercial revenue by itself. Production output, corrective-action counts, blank usage, defect rates, and worker performance statistics must be calculated from the relevant production attempts and QC records without double-counting the same delivered lens.


## UC-WK-03 Report Defective Lens

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Câu 'Remakeed, remade or rejected' trong mô tả là lỗi đánh máy do thay chữ; nghĩa: Lab Leader quyết Rework / Remake / Reject.

**Actor chính:** Production Worker

**Actor phụ:** None

**Mô tả:** Allows the Production Worker to stop a JOB and report a lens found defective during the current stage before QC, recording the affected eye, defect code, description and optional photos, so that QC can confirm the defect and the Lab Leader can decide whether the lens is Remakeed, remade or rejected.

**Tiền điều kiện:** Worker is on the JOB list with the scanned JOBs and has entered the PIN (UC-WK-01). Worker has found a defective lens while self-checking during the current stage, before QC1/QC2, for example after recording an NG quantity (UC-WK-02).

**Luồng chính:**

**Report defective lens** Worker selects "Report Defective Lens" on the JOB in the JOB list. System displays the defect report form linked to the JOB and the order item: Affected eye, R and/or L (required) (GBR-CM-01) Stage where the defect was found (filled with the current stage) Defect code from the defect catalog (required) (GBR-QC-06) Description (required, max 255 characters) Defect photo(s) (optional) Worker enters the information and selects "Send". System validates the input and checks that the item has no other open defect report. System saves the defect report (status Waiting QC confirmation, marked "self-check") linked to the order, JOB and order item, with the worker and submission time (DR-16). System stops the JOB: Start and Complete are not available until QC has confirmed. System sends the report to QC for confirmation. System shows MSG-CM-17 and displays the saved report.

**Luồng phụ:**

- **Step 1.1_Opened after recording NG** Worker selects "Report Defective Lens" offered after Complete with NG > 0 (UC-WK-02, Step 11.1). System opens the form for that JOB. Continue at step 2. 
  - **Step 3.1_Cancel** Worker selects "Cancel". System closes the form without creating a report.

**Ngoại lệ:**

- **Step 4.1_Missing or invalid input** A required field is empty: System shows MSG-CM-02. The description is too long: System shows MSG-CM-08. A photo is not an accepted image format: System shows MSG-CM-03. - System keeps the form open. Return to step 3. 
  - **Step 4.2_Report already open** The item already has a defect report waiting for QC. System shows MSG-CM-16 and does not create a new one.** ** 
  - **Step 5.1_Data cannot be saved** System shows an error message, saves nothing and keeps the entered information. Worker can try again.

**Hậu điều kiện (trạng thái sau):** Success: a defect report waiting for QC confirmation is linked to the order, JOB and item, with the worker and time; the JOB is stopped. QC confirms the defect (eye, defect code, stage and worker who caused it) and records FAIL 1 or FAIL 2 (UC-QC-02). The Lab Leader then decides the handling (UC-LL-08): Rework (new blank, route again from stage 1), Remake (correct the same lens at Grinding, Polishing or HC coating) or Rejected. An AR-coated lens cannot be Remaked (GBR-63). This use case does not create a Rework, a new JOB, route or LensWare code. Failure: no report is created and the JOB is not stopped.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-01**: Eyes are always labelled R (right) and L (left); OD/OS are never used. _(Áp dụng: All screens, prints, exports)_
- **GBR-QC-06**: Defect reports use defect codes from the master list (UC-SA-37). _(Áp dụng: QC defect report)_
- **DR-16**: Audit trail – Changes to RX parameters, order status, prices/discount, lab decisions, QC results, delivery data and permissions are written to the audit log with before/after values.
- **MSG-CM-17** [Toast] khi _Record saved_: "Saved successfully."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-CM-03** [In red, under the field] khi _Invalid format_: "{field} is not in a valid format."
- **MSG-CM-16** [In red, under the field] khi _Duplicate unique value_: "{field} “{value}” already exists."


## UC-WK-04 Remove JOB from Scan List

**Actor chính:** Production Worker

**Actor phụ:** None

**Mô tả:** Allows the Production Worker to remove a JOB scanned by mistake from the station's scanned JOB list without changing its stage status or recorded times.

**Tiền điều kiện:** Worker is at the station scan screen. The scanned JOB list has at least one JOB.

**Luồng chính:**

**Remove JOB from scan list ** Worker selects "Remove" on a JOB in the scanned JOB list. System removes the JOB from the scanned JOB list. System refreshes the scanned JOB list. The use case ends.

**Luồng phụ:**

- **Step 1.1_Remove all JOBs** Worker selects "Clear list". System removes every JOB from the scanned JOB list. System shows the empty scan screen ready for a new scan.

**Ngoại lệ:**

- **Step 2.1_Stage already started** The JOB has a stage In Progress started in this batch. System still removes the JOB from the scanned list; the stage stays In Progress and can be completed later by scanning the JOB again. Return to step 3.

**Hậu điều kiện (trạng thái sau):** Success: the JOB is no longer in the scanned JOB list. No JOB data, stage record or status is changed or deleted. Failure: the scanned JOB list is not changed.


## UC-WK-05 Record Ready to Delivery

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Order chỉ Ready to Delivery khi mọi cặp đã QC2 Pass và đóng gói (GBR-QC-03).

**Actor chính:** Production Worker (stage 5)

**Actor phụ:** None

**Mô tả:** Allows the Production Worker in charge of stage 5 to find an In process order whose pairs have all passed QC2, by order code or by scanning a JOB ticket, and record that it has been packed, so that the order becomes Ready to delivery for CS/Lab to dispatch.

**Tiền điều kiện:** Worker has signed in with an account that has the stage 5 permission (UC-AU-01). A storekeeper who also packs is given this permission. The order is In Process and all its pairs have passed QC2 (GBR-QC-03). The items of the order have been packed (outside IPOMS).

**Luồng chính:**

**Record ready to delivery** Worker selects "Order List" from the main menu. System displays the orders that are In Process with all pairs passed QC2. Worker selects an order. System displays the Order Detail screen with the action "Ready to delivery". Worker selects "Ready to delivery". System changes the order status to Ready to delivery and records the change with the worker and time in audit log (DR-11). System shows MSG-CM-17 and refreshes the Order Detail screen with the status Ready to delivery.

**Luồng phụ:**

- **Step 3.1_Search for the order** Worker enters the order code or scans a JOB ticket of the order. System shows the matching order. Continue at step 3.

**Ngoại lệ:**

- **Step 6.1_No permission** The account does not have the stage 5 permission (GBR-CM-03). System shows MSG-CM-23 and saves nothing. The use case ends. 
  - **Step 6.2_Data cannot be saved** System shows an error message and saves nothing. Worker can select "Ready to delivery" again.

**Hậu điều kiện (trạng thái sau):** Success: the order is Ready to delivery; the worker and time are kept in audit log. Failure: the order stays In Process.

**Luật / thông báo được tham chiếu:**

- **GBR-QC-03**: The order becomes Ready to Delivery only after QC2 PASS of all its pairs and packing (UC-WK-05). _(Áp dụng: QC2)_
- **DR-11**: One record per event – Each stage execution, QC inspection and lab/credit decision is a new record; previous records are never overwritten.
- **MSG-CM-17** [Toast] khi _Record saved_: "Saved successfully."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."


---

## Phụ lục: toàn bộ GBR / MSG của actor này (Report 3, mục V)

### GBR-WK

- **GBR-WK-01**: At every stage the worker who starts a JOB must complete it, and the output is credited to that worker only. Several workers may work at the same stage at the same time, each on their own JOBs. At stages 3 and 4 the JOBs scanned into one coating batch are started and completed together by the same worker. _(Áp dụng: Station scan, output statistics)_
- **GBR-WK-02**: The worker enters their own employee code and PIN before scanning. Each JOB ticket is scanned when the worker starts working on it; JOBs are not scanned in advance as a group. The station session ends after the idle time (system parameter). _(Áp dụng: Station scan)_
- **GBR-WK-03**: When a stage is completed, the OK and NG quantities are whole numbers of 0 or more and OK + NG equals the number of lenses of the JOB. _(Áp dụng: Stage completion)_

### MSG-WK

- **MSG-WK-01** [Toast (error)] khi _Batch cannot start_: "The selected JOBs must be not started and at the same coating stage."
- **MSG-WK-02** [Toast (error)] khi _JOB in progress by another worker_: "JOB {number} is in progress at {stage}, started by {worker} at {time}."
- **MSG-WK-03** [Banner (error)] khi _Rework an AR-coated lens_: "This lens has already been AR-coated and cannot be coated again."
