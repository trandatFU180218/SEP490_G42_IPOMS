# IPOMS – Nghiệp vụ role Director

Nguồn: Report 3 (SRS, bản Project), trích theo từng UC; luật GBR/MSG/DR được tra nội dung đầy đủ. **Đọc `00-quyet-dinh-moi-nhat.md` trước**: chỗ nào trong file này mâu thuẫn với file đó thì theo file 00. Mục ⚠ ở đầu mỗi UC là các điểm đã biết là spec cũ/sai.

## UC-DR-01 View Overview Dashboard

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Theo Làm rõ vòng 3 (G1–G6): 4 màn Tổng quan / Thành phẩm / Phôi / Kỹ thuật đơn RX; doanh thu theo giá trên đơn (đã trừ CK, gồm VAT), đơn bảo hành giá 0 không tính; kỳ theo ngày/tháng/quý/6 tháng/năm + so sánh kỳ; cảnh báo tỷ lệ hỏng ≥ 10% và nhóm ≥ 15 tròng/quý (cấu hình được); mục tiêu sai hỏng mặc định 5% (tham số); mỗi bảng có xuất Excel. Quyền xem theo file 00 §7 (GBR-DR-01 bản 15): Kế toán chỉ xem khi được cấp; Trưởng lab được cấp thì xem phần chất lượng (ẩn doanh thu, giá TB, doanh thu theo design), đủ Phôi và Kỹ thuật đơn RX; cơ chế cấp quyền // PENDING(System Admin).
> - Bản 15: revenue = tổng đơn (cố định lúc gửi, sau CK, gồm VAT) của đơn Delivered trong kỳ, trừ đơn "-BH", Rejected, Cancelled; lenses produced = tròng đã qua QC2; defect rate = tròng có Rework / Remake ÷ lenses produced. So sánh = 0 hiện "New", cả hai = 0 hiện "–"; tỷ lệ hiện chênh theo điểm %.

**Actor chính:** Director

**Actor phụ:** None

**Mô tả:** Allows the Director to view the overview dashboard for a selected period compared with another period: lenses produced, revenue, average price per pair, warranty cases and defect rate with their change, the defect rate trend against the target, output by lens group, the main defect groups, revenue by design and the design × index groups whose defect rate reaches the alert threshold. The Director can drill down from a figure to its source orders and JOBs, open the other dashboard screens and export the data.

**Tiền điều kiện:** User has logged in with the Director role, or has been granted the Dashboard permission (GBR-DR-01).

**Luồng chính:**

**View Overview Dashboard** User selects "Dashboard" from the main menu. System displays the Overview screen with the default filters: period = current month, comparison = previous period, lens type = all (GBR-DR-02). System calculates the figures from the recorded orders, QC results, Rework and Remake orders and warranty requests (GBR-DR-03, GBR-DR-04) and displays (GBR-CM-22): Figure tiles: lenses produced, revenue, average price per pair, warranty cases and defect rate, each with the comparison value, the difference and the % change with an up or down arrow (GBR-DR-02) Line chart: defect rate by month with the target line Stacked column chart: output by lens group (FF PRO, SV, BF) by month Pareto chart: defective lenses by defect group Bar chart: revenue by design, highest first Alert table: design × index groups whose defect rate reaches the alert threshold (GBR-DR-04) User changes the period (day, week, month, quarter, 6 months, year or custom range), the comparison (previous period, same period last year or custom period) or the lens type, and clicks "Apply". System validates the filters and reloads every tile and chart on the screen (GBR-DR-02). User reviews the figures. The use case ends.

**Luồng phụ:**

- **Step 3.1_Comparison value is 0** System shows "New" instead of the % change for that figure (GBR-DR-02). Continue at step 3. 
  - **Step 3.2_Small groups** A group has fewer lenses than the minimum sample size. System hides its defect rate and shows the lens count only (GBR-DR-04). Continue at step 3. 
  - **Step 3.3_No data for the period** The tiles show 0 and each chart shows MSG-CM-01. Return to step 4. 
  - **Step 5.1_No data for the same period last year** The comparison period has no recorded data. System shows MSG-DR-01 instead of the comparison value and the % change. Return to step 6. 
  - **Step 6.1_View source records** User clicks a tile, a chart point or a row of the alert table. System shows the orders or JOBs the figure is calculated from (order code, JOB number, dealer, product, eye, date, defect group, Rework or Remake), filtered by the same period. Return to step 6. 
  - **Step 6.2_Open another dashboard screen** User selects the tab "Products", "Blanks" or "RX Technical". System starts UC-DR-02, UC-DR-03 or UC-DR-04 with the same filters. The use case ends. 
  - **Step 6.3_Export** User clicks "Export Excel" on a tile group, chart or table. System starts UC-DR-05. The use case ends.

**Ngoại lệ:**

- **Step 1.1_Action not permitted** The account has no Dashboard permission. The server rejects the request with MSG-CM-23 (GBR-CM-03). The use case ends. 
  - **Step 3.4_Data cannot be loaded** System shows MSG-CM-40 in the affected tile or chart. User reloads the page. Return to step 2. 
  - **Step 5.2_Invalid period** The start date of a custom range is later than the end date. System shows MSG-CM-39. User corrects the period. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The overview figures of the selected period and comparison period are displayed (GBR-DR-02, GBR-DR-03). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DR-01**: The Director sees all data, including dealer commercial data, prices, discounts and debt, but does not create, edit or submit RX orders. The System Admin grants dashboard access per account: users designated by the Board of Directors see all dashboard screens; the Lab Leader sees Blank Usage, RX Order Technical Statistics and the quality figures of the Overview and Product screens, with revenue and prices hidden (GBR-LL-24). The Accountant sees a dashboard screen only when it is granted. _(Áp dụng: Dashboard, approval requests, dealer and credit screens)_
- **GBR-DR-02**: Every dashboard figure is calculated for a period (day, week, month, quarter, 6 months, year or custom range) and compared with another period (previous period of the same length, same period last year or a custom period). Each figure shows the period value, comparison value, difference and % change = (period − comparison) / │comparison│ × 100, with an up or down arrow. Rates show the difference in percentage points. A comparison value of 0 is shown as "New"; when both values are 0 the change is "–". The filters at the top of a screen apply to every chart on it and are kept when switching dashboard tabs. _(Áp dụng: All dashboard screens and exports)_
- **GBR-DR-03**: Lenses produced = lenses that passed QC2 in the period. Revenue = order total as frozen on the order (retail price plus services, after discount, VAT included) of orders Delivered in the period; warranty orders "-BH" (price 0), rejected and cancelled orders are excluded. Average price per pair = revenue / pairs delivered in the period. Warranty cases = warranty requests created in the period, shown by result. Defect rate = lenses with a Rework or Remake in the period / lenses produced in the period; warranty cases caused by a lab error are counted, others are not. _(Áp dụng: Overview and product dashboards)_
- **GBR-DR-04**: The defect target (default 5%), the alert threshold (default 10%), the minimum lenses per quarter for an alert (default 15) and the minimum sample size for showing a rate (default 10 lenses) are system parameters changed by the System Admin without code changes. A design × index group appears in the alert table when its defect rate reaches the alert threshold and it has at least the minimum lenses. Groups below the minimum sample size show the lens count without a rate. _(Áp dụng: Overview and product dashboards)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-DR-01** [Banner (info)] khi _No data in the comparison period_: "There is no recorded data for the comparison period {period}. The % change is not shown."
- **DR-02**: Separate roles on an order – Dealer, order creator (account + store staff name) and sales in charge are stored as three separate fields on every order.
- **DR-03**: Tax code before ordering – An RX order cannot be saved for a dealer whose tax code is empty.
- **DR-04**: R/L structure – An order item holds at most one R and one L eye; a single-eye item holds only the chosen eye. OD/OS never appear.
- **DR-05**: AXIS only with CYL – AXIS is stored per eye, required when CYL ≠ 0 and must be empty when CYL = 0.
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."


## UC-DR-02 View Product Analytics

**Actor chính:** Director

**Actor phụ:** None

**Mô tả:** Allows the Director to view, for each value of a selected finished-lens attribute (lens type, design, index, material, colour, feature or coating), the lenses sold, revenue, average price per pair, defect rate against the target and warranty cases of a period compared with another period, and a heat map of the defect rate for two attributes. The Director can drill down to the defective lenses with their JOB, blank and defect group.

**Tiền điều kiện:** User has logged in with the Director role, or has been granted the Dashboard permission (GBR-DR-01).

**Luồng chính:**

**View Product Analytics** User selects the tab "Products" on the Dashboard. System applies the period, comparison and lens type of the Overview screen and the default attribute "Design" (GBR-DR-02). System displays one row per value of the selected attribute (GBR-CM-22, GBR-DR-05): Lenses sold, as a bar Revenue and average price per pair Defect rate, as a dot compared with the target line Warranty cases % change of lenses sold compared with the comparison period User selects another attribute in "View by" (lens type, design, index, material, colour, feature, coating) and/or changes the filters. System reloads the table. User selects two attributes for the heat map (for example index × coating). System displays the heat map of the defect rate for each combination, with the lens count in each cell (GBR-DR-04, GBR-DR-05). User reviews the figures. The use case ends.

**Luồng phụ:**

- **Step 3.1_Small groups** Rows or cells with fewer lenses than the minimum sample size show the lens count only, without a defect rate (GBR-DR-04). Continue at step 3. 
  - **Step 3.2_No data for the period** System shows MSG-CM-01. Return to step 4. 
  - **Step 8.1_View defective JOBs** User clicks a row or a heat map cell. System shows the defective lenses of that group: date, JOB number, order code, dealer code, finished product, blank code, eye, SPH/CYL/ADD, quantity, defect group, detection stage, Rework or Remake (GBR-DR-05). Return to step 8. 
  - **Step 8.2_Export** User clicks "Export Excel". System starts UC-DR-05. The use case ends.

**Ngoại lệ:**

- **Step 3.3_Data cannot be loaded** System shows MSG-CM-40. User reloads the page. Return to step 2. 
  - **Step 5.1_Invalid period** The start date of a custom range is later than the end date. System shows MSG-CM-39. User corrects the period. Return to step 4.

**Hậu điều kiện (trạng thái sau):** Product figures for the selected attribute and period are displayed (GBR-DR-05). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DR-01**: The Director sees all data, including dealer commercial data, prices, discounts and debt, but does not create, edit or submit RX orders. The System Admin grants dashboard access per account: users designated by the Board of Directors see all dashboard screens; the Lab Leader sees Blank Usage, RX Order Technical Statistics and the quality figures of the Overview and Product screens, with revenue and prices hidden (GBR-LL-24). The Accountant sees a dashboard screen only when it is granted. _(Áp dụng: Dashboard, approval requests, dealer and credit screens)_
- **GBR-DR-02**: Every dashboard figure is calculated for a period (day, week, month, quarter, 6 months, year or custom range) and compared with another period (previous period of the same length, same period last year or a custom period). Each figure shows the period value, comparison value, difference and % change = (period − comparison) / │comparison│ × 100, with an up or down arrow. Rates show the difference in percentage points. A comparison value of 0 is shown as "New"; when both values are 0 the change is "–". The filters at the top of a screen apply to every chart on it and are kept when switching dashboard tabs. _(Áp dụng: All dashboard screens and exports)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-DR-05**: Product analytics are grouped by the attributes of the finished lens on the order line: lens type, design, index, material, colour, feature and coating. Only order lines with a finished-lens code from the catalog are counted. Defective lenses are linked to their JOB, blank code, eye, defect group (8 groups) and detection stage; the name of the worker who caused the defect is not shown on this screen. _(Áp dụng: Product dashboard)_
- **GBR-DR-04**: The defect target (default 5%), the alert threshold (default 10%), the minimum lenses per quarter for an alert (default 15) and the minimum sample size for showing a rate (default 10 lenses) are system parameters changed by the System Admin without code changes. A design × index group appears in the alert table when its defect rate reaches the alert threshold and it has at least the minimum lenses. Groups below the minimum sample size show the lens count without a rate. _(Áp dụng: Overview and product dashboards)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **DR-05**: AXIS only with CYL – AXIS is stored per eye, required when CYL ≠ 0 and must be empty when CYL = 0.
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."


## UC-DR-03 View Blank Usage Analytics

> ⚠ **Cập nhật theo bản 15 (ưu tiên hơn spec bên dưới):**
> - Đếm phôi theo blank code ghi trên JOB. **Phôi hao tính theo Remake** (làm lại bằng phôi mới); Rework sửa trên tròng cũ, không tốn phôi [DN: A16; Report 3 bản 15 GBR-DR-06].

**Actor chính:** Director Lab Leader

**Actor phụ:** None

**Mô tả:** Allows the Director and the Lab Leader to view the blanks used in a period by index × base, diameter, ADD and brand, and the blanks used for Reworks with the loss rate by blank family, compared with another period. The figures are counted from the blank codes recorded on JOBs and can be drilled down to the source JOBs.

**Tiền điều kiện:** User has logged in with the Director role, or has been granted access to this dashboard screen (GBR-DR-01). Blank codes are recorded on JOBs by the Lab Leader (GBR-DR-06).

**Luồng chính:**

**View Blank Usage Analytics** User selects the tab "Blanks" on the Dashboard. System applies the period, comparison and lens type of the Overview screen (GBR-DR-02). System counts the blanks from the blank codes recorded on JOBs in the period, including Reworks (GBR-DR-06), and displays (GBR-CM-22): Heat map: blanks used by index × base Bar charts: blanks used by diameter, by ADD and by brand Figure tiles: blanks used, blanks used for Reworks and the blank loss rate, each with the comparison value and % change Table: blank loss rate by blank family User changes the filters and clicks "Apply". System reloads the screen. User reviews the figures. The use case ends.

**Luồng phụ:**

- **Step 3.1_Period before blank codes were recorded** Part of the period is earlier than the first JOB with a blank code. System shows MSG-DR-02 above the charts. Continue at step 3. 
  - **Step 3.2_No data for the period** System shows MSG-CM-01. Return to step 4. 
  - **Step 5.1_View source JOBs** User clicks a cell, a bar or a row. System shows the JOBs of that group: JOB number, order code, blank code, index, base, diameter, ADD, brand, date and whether it is a Rework. Return to step 5. 
  - **Step 5.2_Export** User clicks "Export Excel". System starts UC-DR-05. The use case ends.

**Ngoại lệ:**

- **Step 3.3_Data cannot be loaded** System shows MSG-CM-40. User reloads the page. Return to step 2. 
  - **Step 4.1_Invalid period** The start date of a custom range is later than the end date. System shows MSG-CM-39. User corrects the period. Return to step 4.

**Hậu điều kiện (trạng thái sau):** Blank usage and blank loss of the selected period are displayed (GBR-DR-06). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DR-01**: The Director sees all data, including dealer commercial data, prices, discounts and debt, but does not create, edit or submit RX orders. The System Admin grants dashboard access per account: users designated by the Board of Directors see all dashboard screens; the Lab Leader sees Blank Usage, RX Order Technical Statistics and the quality figures of the Overview and Product screens, with revenue and prices hidden (GBR-LL-24). The Accountant sees a dashboard screen only when it is granted. _(Áp dụng: Dashboard, approval requests, dealer and credit screens)_
- **GBR-DR-06**: Blank usage is counted from the blank codes the Lab Leader records on JOBs, including the new blank of each Rework. Blank loss rate = blanks used for Reworks / blanks used, by blank family. Periods before the first recorded blank code have no blank data. _(Áp dụng: Blank dashboard)_
- **GBR-DR-02**: Every dashboard figure is calculated for a period (day, week, month, quarter, 6 months, year or custom range) and compared with another period (previous period of the same length, same period last year or a custom period). Each figure shows the period value, comparison value, difference and % change = (period − comparison) / │comparison│ × 100, with an up or down arrow. Rates show the difference in percentage points. A comparison value of 0 is shown as "New"; when both values are 0 the change is "–". The filters at the top of a screen apply to every chart on it and are kept when switching dashboard tabs. _(Áp dụng: All dashboard screens and exports)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-DR-02** [Banner (info)] khi _Blank data starts later than the period_: "Blank codes are recorded from {date}. Figures before this date are not available."
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **DR-05**: AXIS only with CYL – AXIS is stored per eye, required when CYL ≠ 0 and must be empty when CYL = 0.
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."


## UC-DR-04 View RX Order Technical Statistics

**Actor chính:** Director Lab Leader

**Actor phụ:** None

**Mô tả:** Allows the Director and the Lab Leader to view how the submitted RX orders of a period are spread by power range and index, the share of high-cylinder eyes, over-spec orders and their surcharge rate, Smart Thin orders and those over the Smart Thin limit, prism orders by power and base direction, tint orders by type and density, and special coating orders, compared with another period, with drill-down to the source orders.

**Tiền điều kiện:** User has logged in with the Director role, or has been granted access to this dashboard screen (GBR-DR-01).

**Luồng chính:**

**View RX Order Technical Statistics** User selects the tab "RX Technical" on the Dashboard. System applies the period, comparison and lens type of the Overview screen (GBR-DR-02). System counts the submitted RX orders and eyes in the period, excluding drafts, rejected and cancelled orders (GBR-DR-07), and displays (GBR-CM-22): Power ranges by index: myopia light, moderate, high and very high; hyperopia and high hyperopia, as eye counts and % High cylinder: % of eyes with CYL beyond −2.00, −3.00 and −4.00 for each index Over-spec orders: number of orders with an eye over the technical limit and the over-spec surcharge rate Smart Thin: orders with Smart Thin and orders over the Smart Thin limit Prism: orders with prism, by prism power and by base direction (In, Out, Up, Down) Tint: orders by tint type (solid, gradient) and density (35%, 50%, 75%, 80%) Special coatings: mirror, Blue Relax on photochromic, polarised Each figure shows the comparison value and % change (GBR-DR-02). User changes the filters and clicks "Apply". System reloads the screen. User reviews the figures. The use case ends.

**Luồng phụ:**

- **Step 3.1_No data for the period** System shows MSG-CM-01. Return to step 4. 
  - **Step 5.1_View source orders** User clicks a figure. System shows the orders of that group: order code, dealer code, order date, product, R and L parameters (SPH, CYL, AXIS, ADD, prism) and services (GBR-CM-01). Return to step 5. 
  - **Step 5.2_Export** User clicks "Export Excel". System starts UC-DR-05. The use case ends.

**Ngoại lệ:**

- **Step 3.2_Data cannot be loaded** System shows MSG-CM-40. User reloads the page. Return to step 2. 
  - **Step 4.1_Invalid period** The start date of a custom range is later than the end date. System shows MSG-CM-39. User corrects the period. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The technical statistics of the RX orders in the selected period are displayed (GBR-DR-07). No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DR-01**: The Director sees all data, including dealer commercial data, prices, discounts and debt, but does not create, edit or submit RX orders. The System Admin grants dashboard access per account: users designated by the Board of Directors see all dashboard screens; the Lab Leader sees Blank Usage, RX Order Technical Statistics and the quality figures of the Overview and Product screens, with revenue and prices hidden (GBR-LL-24). The Accountant sees a dashboard screen only when it is granted. _(Áp dụng: Dashboard, approval requests, dealer and credit screens)_
- **GBR-DR-02**: Every dashboard figure is calculated for a period (day, week, month, quarter, 6 months, year or custom range) and compared with another period (previous period of the same length, same period last year or a custom period). Each figure shows the period value, comparison value, difference and % change = (period − comparison) / │comparison│ × 100, with an up or down arrow. Rates show the difference in percentage points. A comparison value of 0 is shown as "New"; when both values are 0 the change is "–". The filters at the top of a screen apply to every chart on it and are kept when switching dashboard tabs. _(Áp dụng: All dashboard screens and exports)_
- **GBR-DR-07**: Technical statistics count submitted RX orders (not Draft, Rejected or Cancelled) by eye. Power ranges: myopia light 0.00 to −2.00, moderate −2.25 to −6.00, high −6.25 to −10.00, very high beyond −10.00; hyperopia +0.25 to +3.00, high hyperopia beyond +3.00. High cylinder: CYL beyond −2.00, −3.00, −4.00. Over-spec and Smart Thin over the limit use the technical limit table (Mcomp). Prism is grouped by power and base direction; tint by type and density. The ranges are system parameters. _(Áp dụng: RX technical dashboard)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **GBR-CM-01**: Eyes are always labelled R (right) and L (left); OD/OS are never used. _(Áp dụng: All screens, prints, exports)_
- **DR-05**: AXIS only with CYL – AXIS is stored per eye, required when CYL ≠ 0 and must be empty when CYL = 0.
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."


## UC-DR-05 Export Dashboard Data

**Actor chính:** Director

**Actor phụ:** None

**Mô tả:** Allows the Director to export the data of a dashboard tile group, chart or table to an Excel file with the current filters, the period and comparison values, the difference, the % change and, when available, the source orders or JOBs. The export is recorded in the audit log.

**Tiền điều kiện:** User has logged in with the Director role, or has been granted the Dashboard permission (GBR-DR-01). User is on a Dashboard screen with data displayed (UC-DR-01, UC-DR-02, UC-DR-03 or UC-DR-04).

**Luồng chính:**

**Export Dashboard Data** User clicks "Export Excel" on a tile group, chart or table. System checks that there is data for the current filters and that the number of rows is within the export limit (GBR-DR-08). System creates the .xlsx file (GBR-DR-08): Header: screen name, exported by, exported at, period, comparison period and filters Sheet "Data": one row per item of the chart or table, with the period value, comparison value, difference and % change Sheet "Details" (when the item has source records): the source orders or JOBs System records the export in the Audit Log (GBR-DR-11). The browser downloads the file.

**Luồng phụ:**

None

**Ngoại lệ:**

- **Step 2.1_No data to export** System shows MSG-AC-30. No file is created. The use case ends. 
  - **Step 2.2_Too many rows** The number of rows exceeds the export limit (GBR-DR-08). System shows MSG-AC-31. No file is created. User selects a shorter period. The use case ends. 
  - **Step 3.1_File cannot be created** System shows MSG-AC-32. No file is downloaded. User can retry. Return to step 1.

**Hậu điều kiện (trạng thái sau):** An Excel file with the selected data, comparison columns and source records is downloaded; numbers are exported as numbers and dates as DD/MM/YYYY (GBR-CM-22, GBR-DR-08). No data is changed. The Audit Log has recorded the export (GBR-DR-11).

**Luật / thông báo được tham chiếu:**

- **GBR-DR-01**: The Director sees all data, including dealer commercial data, prices, discounts and debt, but does not create, edit or submit RX orders. The System Admin grants dashboard access per account: users designated by the Board of Directors see all dashboard screens; the Lab Leader sees Blank Usage, RX Order Technical Statistics and the quality figures of the Overview and Product screens, with revenue and prices hidden (GBR-LL-24). The Accountant sees a dashboard screen only when it is granted. _(Áp dụng: Dashboard, approval requests, dealer and credit screens)_
- **DR-01**: Unique business codes – Dealer code, branch code (within dealer), username, e-mail, employee code, Daisy code, service code, order code, JOB no. and shipment no. are unique.
- **DR-02**: Separate roles on an order – Dealer, order creator (account + store staff name) and sales in charge are stored as three separate fields on every order.
- **DR-03**: Tax code before ordering – An RX order cannot be saved for a dealer whose tax code is empty.
- **DR-04**: R/L structure – An order item holds at most one R and one L eye; a single-eye item holds only the chosen eye. OD/OS never appear.
- **GBR-DR-08**: A dashboard export contains the data of the selected chart or table for the current filters (not only the visible part), with the period value, comparison value, difference and % change, and the source records when the item has them, up to 50,000 rows. File name: IPOMS_Dashboard_{Screen}_YYYYMMDD_HHmm.xlsx. Numbers are exported as numbers and dates as DD/MM/YYYY. _(Áp dụng: Dashboard export)_
- **GBR-DR-11**: Approval decisions and dashboard exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Director actions)_
- **MSG-AC-30** [Toast (error)] khi _Nothing to export_: "There is no data to export for the selected filters."
- **MSG-AC-31** [Toast (error)] khi _Export over the row limit_: "The export is limited to {max} rows. Please narrow the filters."
- **MSG-AC-32** [Toast (error)] khi _Export file cannot be created_: "The file could not be created. Please try again."
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_


## UC-DR-06 View Approval Request List

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Chiết khấu vượt **65%** (tham số chung, quyết định 29/10) phải có lý do và Giám đốc duyệt. Không còn ngưỡng theo cấp, không còn hạn mức trong điều khoản đại lý mới.
> - **4 loại** [DN: Report 3 bản 15 (12/11) sửa theo review 12/11; cô Thu 02/11, 10/11; chốt vòng 3–4 29/10]: (a) New dealer terms – chiết khấu mặc định > mức cho phép; (b) Dealer discount – Sales đề xuất tăng CK đại lý đang hoạt động (UC-SL-14); (c) Order discount – đơn On Hold – Discount; (d) Warranty remake price – giá ưu đãi cho remake bảo hành có phí (Requested / Standard theo mắt; hiện ticket, request, đơn gốc, mắt, kết quả QC).
> - Mặc định Pending, cũ nhất trước, có thời gian chờ và đếm theo loại. Resource đổi tên `/discount-requests` → `/approval-requests`.

**Actor chính:** Director

**Actor phụ:** None

**Mô tả:** Allows the Director to view in one list the approval requests created when a new dealer's discount or credit limit, or an order's discount, exceeds the company standard, by default the pending requests oldest first with their waiting time, and to search and filter them by type, status, Sales and request date.

**Tiền điều kiện:** User has logged in with the Director role.

**Luồng chính:**

**View Approval Request List** User selects "Approval Requests" from the main menu. System loads the approval requests (GBR-DR-09). Default view (GBR-CM-21): Status = Pending Sorted by requested time, oldest first 20 rows per page System displays the list (GBR-CM-22). Each row shows: request code, type (New dealer terms / Order discount), dealer code and name, order code (order discount only), requested discount %, permitted maximum %, requested credit limit (new dealer only), requested by (Sales), requested at, waiting time and status. Above the list, the system shows the number of pending requests by type. User enters a search keyword (request code, order code, dealer code or name) and/or selects filters: Type Status (Pending, Approved, Rejected, Closed) Sales Requested date from – to User clicks "Search". System validates the filters and reloads the list from page 1. User may sort by a column or move between pages (GBR-CM-21). User selects a request. System opens the Approval Request Detail screen (UC-DR-07).

**Luồng phụ:**

- **Step 3.1_No request found** System shows MSG-CM-01 in the list area. The summary shows 0. User changes the keyword or filters. Return to step 4. 
  - **Step 4.1_Clear filters** User clicks "Clear filters". System resets the keyword and filters to the default view. Return to step 2.

**Ngoại lệ:**

- **Step 2.1_Data cannot be loaded** System shows MSG-CM-40 and an empty list. User reloads the page. Return to step 2. 
  - **Step 2.2_Action not permitted** The account no longer has the Director role. The server rejects the request with MSG-CM-23 (GBR-CM-03). The use case ends. 
  - **Step 5.1_Invalid filter** System shows an error under the invalid field: The "from" date is later than the "to" date: MSG-CM-39 The keyword exceeds 100 characters: MSG-CM-08 User corrects the filter. Return to step 4.

**Hậu điều kiện (trạng thái sau):** The list shows the approval requests matching the criteria. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-DR-09**: An approval request is created automatically: (a) New dealer terms – when a Sales creates a dealer with a default discount above the permitted maximum or a credit limit above the default credit limit; the dealer stays "Pending Approval". (b) Order discount – when an order is submitted with a discount above the permitted maximum; the order goes "On Hold – Discount". The permitted maximum (default 65%) and the default credit limit (default 5,000,000 VND) are system parameters. A dealer or an order has at most one pending approval request. The request stores the requested values and the standard values at request time. _(Áp dụng: Dealer creation, order submission)_
- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **DR-07**: No edit after submit – Once submitted an order cannot be edited by the Dealer, Branch or Sales except in status Returned for Clarification; factory roles never edit RX data.
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **MSG-CM-39** [In red, under the field] khi _From date later than "to" date_: "The start date cannot be later than the end date."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."


## UC-DR-07 View Approval Request Detail

**Actor chính:** Director

**Actor phụ:** None

**Mô tả:** Allows the Director to view an approval request with the requested terms beside the company standard, the Sales reason, the new dealer's data or the held order, and the dealer's last requests, before deciding it.

**Tiền điều kiện:** User has logged in with the Director role. The approval request exists.

**Luồng chính:**

**View Approval Request Detail** User selects a request on the Approval Request List screen (UC-DR-06). System displays the Approval Request Detail screen (GBR-CM-22): Request: request code, type, status, requested by, requested at and the Sales reason Terms in two columns, "Requested" and "Company standard": discount % and permitted maximum %; for a new dealer also credit limit and default credit limit (GBR-DR-09) New dealer type: dealer code and code status, dealer name, tax code, head office address, contact person, phone, email, branches and the business registration image Order discount type: order code, branch, order date, products, retail total, discount %, wholesale total, and whether the order is also on hold for credit The last 5 approval requests of this dealer with their decisions User reviews the information. The use case ends.

**Luồng phụ:**

- **Step 2.1_Request already decided** The request is "Approved", "Rejected" or "Closed". System displays the screen in read-only mode with the decision, decider, decision time and reason. "Approve" and "Reject" are hidden. Return to step 3. 
  - **Step 2.2_Open the order** User clicks the order code. System opens the order detail screen in read-only mode. Return to step 3. 
  - **Step 3.1_Decide the request** The request is "Pending". User clicks "Approve" or "Reject". System starts UC-DR-08. The use case ends.

**Ngoại lệ:**

- **Step 2.3_Request not found** System shows MSG-CM-24 and returns to the Approval Request List. The use case ends. 
  - **Step 2.4_Data cannot be loaded** System shows MSG-CM-40. User reloads the page. Return to step 2.

**Hậu điều kiện (trạng thái sau):** The approval request is displayed with the requested terms and the company standard. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **DR-06**: Price snapshot – Unit prices, service prices, discount and net amount are copied into the order at submission and never recalculated by later catalog changes.
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-DR-09**: An approval request is created automatically: (a) New dealer terms – when a Sales creates a dealer with a default discount above the permitted maximum or a credit limit above the default credit limit; the dealer stays "Pending Approval". (b) Order discount – when an order is submitted with a discount above the permitted maximum; the order goes "On Hold – Discount". The permitted maximum (default 65%) and the default credit limit (default 5,000,000 VND) are system parameters. A dealer or an order has at most one pending approval request. The request stores the requested values and the standard values at request time. _(Áp dụng: Dealer creation, order submission)_
- **DR-08**: Soft delete – Orders, JOBs, stage logs, QC records, shipments and master data are never physically deleted; cancel/deactivate keeps history and the actor/reason.
- **MSG-CM-24** [Page message] khi _Record missing or outside scope_: "The record does not exist or you do not have access to it."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."


## UC-DR-08 Review Approval Request

> ⚠ **Cập nhật theo quyết định mới (ưu tiên hơn spec bên dưới):**
> - Giám đốc gỡ cờ **On Hold – Discount**. **Bỏ** nhánh "đơn bị chặn do nợ quá 3 tháng". Credit request do Kế toán hoặc Giám đốc duyệt (Review Credit Request).
> - Approve: (a) đại lý → Active, mở khoá tài khoản; (b) đại lý nhận CK mới; (c) bỏ cờ Discount, còn cờ Credit thì báo "vẫn chờ duyệt công nợ"; (d) giá ưu đãi thành giá remake.
> - Reject (lý do bắt buộc ≤ 500): (a) đại lý → Rejected, giữ khoá; (b) giữ CK cũ; (c) đơn → Returned for Clarification và đóng credit request đang chờ của đơn; (d) giữ giá tiêu chuẩn // PENDING (có thể trả Sales đề xuất lại).
> - Kết quả gửi Sales và Kế toán. Quyết định lần đầu là cuối cùng (409). Đại lý ngừng hoạt động / đơn bị huỷ hoặc thu hồi / warranty request đã đóng → request Closed.

**Actor chính:** Director

**Actor phụ:** None

**Mô tả:** Allows the Director to approve or reject a pending approval request, with a mandatory reason when rejecting. Approving activates the new dealer and unlocks its accounts, or removes the discount hold of the order; rejecting keeps the dealer locked or returns the order to the Sales for correction. The first decision is final, is sent to the Sales and the Accountant and is recorded in the audit log.

**Tiền điều kiện:** User has logged in with the Director role. The approval request has status "Pending". User is on the Approval Request Detail screen (UC-DR-07).

**Luồng chính:**

**Review Approval Request** User clicks "Approve". System displays the Approve dialog with the requested terms (read-only) and an optional decision note (GBR-DR-10). User clicks "Confirm". System asks for confirmation (MSG-DR-03), and the user confirms. System re-validates on the server: permission, request still "Pending", dealer still "Pending Approval" or order still "On Hold – Discount" (GBR-CM-03, GBR-DR-10). System saves in one transaction (GBR-DR-10): New dealer terms: the dealer becomes "Active" and its head office and branch accounts are unlocked (GBR-SL-08) Order discount: the "On Hold – Discount" flag is removed; the order stays "Pending" and reaches the CS/Lab queue unless it is still on hold for credit (GBR-CM-20) The request: status "Approved", decided by, decided at and the note System sends the result to the requesting Sales and to the Accountant; for a new dealer, it also sends the login information to the dealer (GBR-SL-07). System records the decision in the Audit Log (GBR-DR-11). System shows MSG-DR-05 and returns to the Approval Request List with the default view.

**Luồng phụ:**

- **Step 1.1_Reject the request** User clicks "Reject". System displays the Reject dialog with a mandatory reason (GBR-DR-10). If the order also has a pending credit request, that request becomes "Closed" (GBR-CM-20). User enters the reason and clicks "Confirm". System asks for confirmation (MSG-DR-04), and the user confirms. System re-validates as in step 4 and saves in one transaction: New dealer terms: the dealer becomes "Rejected" and its accounts stay locked (GBR-SL-08) Order discount: the order becomes "Returned for Clarification" with the reason, so the Sales can correct the discount and submit it again (GBR-CM-09) The request: status "Rejected", decided by, decided at and the reason System sends the result and the reason to the Sales and the Accountant. The flow continues at step 7. 
  - **Step 3.1_User does not confirm** User closes the MSG-DR-03 or MSG-DR-04 dialog. System returns to the dialog and saves nothing. Return to step 2. 
  - **Step 5.1_Order also on hold for credit** The order is also "On Hold – Credit" (GBR-CM-17). The request is approved, but the order stays on hold until the credit request is decided (UC-AC-08). System shows MSG-DR-06 instead of MSG-DR-05. Return to step 7. 
  - **Step 6.1_Login email cannot be sent** The dealer is approved but the login email cannot be sent. System shows MSG-SL-08. The login information can be resent from the Dealer Detail screen. Continue at step 7.

**Ngoại lệ:**

- **Step 2.1_Invalid input** System shows an error under the invalid field: The reject reason is empty: MSG-CM-02 The note or reason exceeds its maximum length: MSG-CM-08 User corrects the value. Return to step 2. 
  - **Step 4.1_Request already decided** Since the screen was opened, the request was decided. System shows MSG-AC-22. Nothing is saved. System reloads the request in read-only mode. The use case ends. 
  - **Step 4.2_Dealer or order no longer waiting** Since the request was created, the dealer was deactivated, or the order was cancelled or recalled. System sets the request to "Closed" and shows MSG-DR-07. The use case ends. 
  - **Step 5.2_System error** The decision cannot be saved. System rolls back the transaction, shows MSG-AC-10 and saves nothing. User can retry. Return to step 3.

**Hậu điều kiện (trạng thái sau):** The request is "Approved" or "Rejected" with the decider, time and note or reason; it can no longer be changed (GBR-DR-10). New dealer approved: the dealer is "Active" and can sign in and order with the approved terms. Rejected: the dealer is "Rejected" and its accounts stay locked. Order approved: the order is Pending in the CS/Lab queue unless it is still on hold for credit. Rejected: the order is Returned for Clarification with the reason. The Sales and the Accountant have received the result. The Audit Log has recorded the decision (GBR-DR-11).

**Luật / thông báo được tham chiếu:**

- **DR-07**: No edit after submit – Once submitted an order cannot be edited by the Dealer, Branch or Sales except in status Returned for Clarification; factory roles never edit RX data.
- **GBR-DR-10**: Only the Director decides approval requests; the first decision is final. Rejecting needs a reason (≤ 500 characters); the approve note is optional (≤ 500 characters). Approving a new dealer sets it "Active", unlocks its accounts and sends the login information. Rejecting sets it "Rejected" with locked accounts. Approving an order discount removes the "On Hold – Discount" flag and the order stays Pending for CS/Lab unless another hold remains (GBR-CM-20). Rejecting sets the order to "Returned for Clarification" with the reason so that the Sales corrects the discount. A request whose dealer is deactivated or whose order is cancelled or recalled becomes "Closed". The result is sent to the requesting Sales and the Accountant. Dealer approval does not wait for the dealer code verification. _(Áp dụng: Approval requests)_
- **MSG-DR-03** [Confirmation dialog] khi _Before approving a request_: "Approve request {code}? {Dealer {dealer} will be activated with a {x}% discount and a credit limit of {amount} VND. / Order {order code} will continue with a {x}% discount.}"
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_
- **GBR-SL-08**: A dealer in "Pending Approval" cannot sign in or place orders. When the Director approves, the dealer becomes "Active", its head office and branch accounts are unlocked and login information is sent. When the Director rejects, the dealer becomes "Rejected" and its accounts stay locked. _(Áp dụng: Dealer account approval)_
- **GBR-CM-20**: The hold flags are set at submission (GBR-CM-17, GBR-CM-19) and are removed by different deciders. "On Hold – Discount" is removed by the Director (UC-DR-08). "On Hold – Credit" is removed by the Accountant or the Director (UC-AC-08). The two decisions are independent: neither waits for the other, and they can be given in either order. The order enters the CS/Lab queue only when no hold flag remains. CS/Lab and the Lab Leader never decide holds. When one request is rejected, the other pending request of the same order becomes "Closed". A rejected credit request sets the order to "Rejected". A rejected discount request sets the order to "Returned for Clarification". When the Sales resubmits, GBR-CM-19 and GBR-CM-17 run again on the new total, and new requests are created if needed. _(Áp dụng: Order lifecycle)_
- **GBR-SL-07**: The profile and its login account are created in one transaction with a temporary password; if any part fails, everything is rolled back. Login information is emailed only when the account is enabled. If the dealer is "Pending Approval", the head office and branch login accounts are created but locked. _(Áp dụng: Dealer and branch account creation)_
- **GBR-DR-11**: Approval decisions and dashboard exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Director actions)_
- **MSG-DR-05** [Toast] khi _Request decided_: "Request {code} has been {approved / rejected}. {Sales} and Accounting have been notified."
- **MSG-DR-04** [Confirmation dialog] khi _Before rejecting a request_: "Reject request {code}? {Dealer {dealer} will stay locked. / Order {order code} will be returned to {Sales}.} This cannot be undone."
- **GBR-CM-09**: A submitted order is never edited in place by the Dealer, Sales or the factory; corrections go through Return (entrant corrects) or cancel-and-reorder. _(Áp dụng: Order lifecycle)_
- **GBR-CM-17** (bản 15, nội dung theo file 00 §6 – thay bản cũ có import / nợ xấu / quá hạn 3 tháng): At submission and resubmission the server runs the checks in this order: (1) prices and discount (GBR-CM-15, GBR-CM-19), which give the order total after discount, frozen on the order; (2) the credit check on that total. The order is held when the dealer's credit used (current debt + open orders) including this order reaches or exceeds the credit limit; overdue orders do not hold new orders. The order is still submitted: it is saved as "Pending" with the flag "On Hold – Credit", and one "Release held order" credit request is created for the Accountant or the Director, with a snapshot of the order total, credit limit, current debt, open orders, credit used, available credit, overdue count and overdue amount. If the order is not held but the credit used including it reaches the warning level (system parameter, default 80% of the limit), the system only returns the warning CREDIT_WARNING (MSG-CM-33). The credit check never blocks submission. _(Áp dụng: Order submission)_
- **MSG-DR-06** [Toast] khi _Discount approved but order still on hold for credit_: "Request {code} has been approved. Order {order code} is still waiting for a credit decision."
- **MSG-SL-08** [Banner (warning)] khi _Login email cannot be sent_: "The account has been created, but the login information could not be sent to {email}. You can resend it from the Dealer Detail screen."
- **MSG-CM-02** [In red, under the field] khi _Required field is empty_: "The {field} field is required."
- **MSG-CM-08** [In red, under the field] khi _Input longer than allowed_: "Exceeds the maximum length of {max} characters."
- **MSG-AC-22** [Banner (error)] khi _Request or payment already decided_: "This {object} has already been {status} by {user} at {time}."
- **MSG-DR-07** [Banner (error)] khi _Dealer or order no longer waiting_: "{Dealer {dealer} / Order {order code}} is no longer waiting for approval ({status}). The request has been closed."
- **MSG-AC-10** [Banner (error)] khi _Save failed_: "The data could not be saved. Please try again."


## UC-DR-09 Look Up Finished Lenses and Blanks

**Actor chính:** Director Accountant CS Lab Leader

**Actor phụ:** None

**Mô tả:** Allows the Director, the Accountant, CS/Lab and the Lab Leader to filter finished lenses and blanks on one screen, with the shared attributes (index, material, colour, feature) applied to both lists, and to see the blanks mapped to a finished lens and whether the lens is not for sale or has no price.

**Tiền điều kiện:** User has logged in with the Director, Accountant, CS or Lab Leader role. The finished-lens catalog and the finished lens ↔ blank mapping have been imported.

**Luồng chính:**

**Look Up Finished Lenses and Blanks ** User selects "Lens & Blank Lookup" from the main menu. System displays two lists and the filter panel (GBR-CM-21, GBR-CM-22, GBR-DR-12): Finished lenses: finished-lens code, lens type, design, index, material, colour, feature, coating, retail price Blanks: blank code, index, material, colour, feature, diameter, base, ADD, brand, blank design User selects filter values: finished-lens filters: lens type, design, coating Shared filters: index, material, colour, feature Blank filters: diameter, base, ADD, brand, blank design System applies the shared filters to both lists, the finished-lens filters to the finished-lens list and the blank filters to the blank list (GBR-DR-12). User selects a finished lens. System shows the blanks mapped to it in the current version of the mapping (GBR-DR-12). User reviews the information. The use case ends.

**Luồng phụ:**

- **Step 4.1_No record found** System shows MSG-CM-01 in the list with no result. Return to step 3. 
  - **Step 4.2_Clear filters** User clicks "Clear filters". System resets all filters. Return to step 2. 
  - **Step 6.1_Finished lens without a blank** The finished lens has a price but no blank in the mapping. System shows the tag "Not for sale" (GBR-DR-12). Return to step 7. 
  - **Step 6.2_Finished lens without a price** The finished lens has the price "x" or no price. System shows the tag "No price"; it cannot be ordered (B16). Return to step 7.

**Ngoại lệ:**

- **Step 2.1_Data cannot be loaded** System shows MSG-CM-40. User reloads the page. Return to step 2. 
  - **Step 2.2_Action not permitted** A dealer account calls the lookup. The server rejects the request with MSG-CM-23 (GBR-CM-03, GBR-DR-12). The use case ends.

**Hậu điều kiện (trạng thái sau):** The finished lenses and blanks matching the filters are displayed. No data is created or changed.

**Luật / thông báo được tham chiếu:**

- **GBR-CM-21**: Lists are paginated at 20 rows per page (options 20 / 50 / 100). Changing the search criteria or filters returns to page 1. _(Áp dụng: All lists)_
- **GBR-CM-22**: Amounts are displayed in VND with thousand separators and no decimals. Dates are displayed as DD/MM/YYYY. _(Áp dụng: All screens, prints, exports)_
- **GBR-DR-12**: The lookup screen is for internal roles only; dealers filter finished lenses only inside the order form. Shared attributes (index, material, colour, feature) filter both lists; finished-lens attributes filter only finished lenses; blank attributes filter only blanks. The blanks of a finished lens come from the current version of the mapping imported from the business file. A finished lens with a price but no blank is "Not for sale"; a finished lens with the price "x" is "No price". Blanks without a code are not shown. _(Áp dụng: Lookup)_
- **MSG-CM-01** [In line] khi _Search returns no record_: "No matching records found."
- **MSG-CM-40** [Banner (error)] khi _List or page data cannot be loaded_: "Unable to load data. Please try again."
- **MSG-CM-23** [Toast (error)] khi _Action not permitted (HTTP 403)_: "You do not have permission to perform this action."
- **GBR-CM-03**: Permissions and data scope are enforced on the server for every request. _(Áp dụng: All APIs)_


---

## Phụ lục: toàn bộ GBR / MSG của actor này (Report 3, mục V)

### GBR-DR

- **GBR-DR-01**: The Director sees all data, including dealer commercial data, prices, discounts and debt, but does not create, edit or submit RX orders. The System Admin grants dashboard access per account: users designated by the Board of Directors see all dashboard screens; the Lab Leader sees Blank Usage, RX Order Technical Statistics and the quality figures of the Overview and Product screens, with revenue and prices hidden (GBR-LL-24). The Accountant sees a dashboard screen only when it is granted. _(Áp dụng: Dashboard, approval requests, dealer and credit screens)_
- **GBR-DR-02**: Every dashboard figure is calculated for a period (day, week, month, quarter, 6 months, year or custom range) and compared with another period (previous period of the same length, same period last year or a custom period). Each figure shows the period value, comparison value, difference and % change = (period − comparison) / │comparison│ × 100, with an up or down arrow. Rates show the difference in percentage points. A comparison value of 0 is shown as "New"; when both values are 0 the change is "–". The filters at the top of a screen apply to every chart on it and are kept when switching dashboard tabs. _(Áp dụng: All dashboard screens and exports)_
- **GBR-DR-03**: Lenses produced = lenses that passed QC2 in the period. Revenue = order total as frozen on the order (retail price plus services, after discount, VAT included) of orders Delivered in the period; warranty orders "-BH" (price 0), rejected and cancelled orders are excluded. Average price per pair = revenue / pairs delivered in the period. Warranty cases = warranty requests created in the period, shown by result. Defect rate = lenses with a Rework or Remake in the period / lenses produced in the period; warranty cases caused by a lab error are counted, others are not. _(Áp dụng: Overview and product dashboards)_
- **GBR-DR-04**: The defect target (default 5%), the alert threshold (default 10%), the minimum lenses per quarter for an alert (default 15) and the minimum sample size for showing a rate (default 10 lenses) are system parameters changed by the System Admin without code changes. A design × index group appears in the alert table when its defect rate reaches the alert threshold and it has at least the minimum lenses. Groups below the minimum sample size show the lens count without a rate. _(Áp dụng: Overview and product dashboards)_
- **GBR-DR-05**: Product analytics are grouped by the attributes of the finished lens on the order line: lens type, design, index, material, colour, feature and coating. Only order lines with a finished-lens code from the catalog are counted. Defective lenses are linked to their JOB, blank code, eye, defect group (8 groups) and detection stage; the name of the worker who caused the defect is not shown on this screen. _(Áp dụng: Product dashboard)_
- **GBR-DR-06**: Blank usage is counted from the blank codes the Lab Leader records on JOBs, including the new blank of each Rework. Blank loss rate = blanks used for Reworks / blanks used, by blank family. Periods before the first recorded blank code have no blank data. _(Áp dụng: Blank dashboard)_
- **GBR-DR-07**: Technical statistics count submitted RX orders (not Draft, Rejected or Cancelled) by eye. Power ranges: myopia light 0.00 to −2.00, moderate −2.25 to −6.00, high −6.25 to −10.00, very high beyond −10.00; hyperopia +0.25 to +3.00, high hyperopia beyond +3.00. High cylinder: CYL beyond −2.00, −3.00, −4.00. Over-spec and Smart Thin over the limit use the technical limit table (Mcomp). Prism is grouped by power and base direction; tint by type and density. The ranges are system parameters. _(Áp dụng: RX technical dashboard)_
- **GBR-DR-08**: A dashboard export contains the data of the selected chart or table for the current filters (not only the visible part), with the period value, comparison value, difference and % change, and the source records when the item has them, up to 50,000 rows. File name: IPOMS_Dashboard_{Screen}_YYYYMMDD_HHmm.xlsx. Numbers are exported as numbers and dates as DD/MM/YYYY. _(Áp dụng: Dashboard export)_
- **GBR-DR-09**: An approval request is created automatically: (a) New dealer terms – when a Sales creates a dealer with a default discount above the permitted maximum or a credit limit above the default credit limit; the dealer stays "Pending Approval". (b) Order discount – when an order is submitted with a discount above the permitted maximum; the order goes "On Hold – Discount". The permitted maximum (default 65%) and the default credit limit (default 5,000,000 VND) are system parameters. A dealer or an order has at most one pending approval request. The request stores the requested values and the standard values at request time. _(Áp dụng: Dealer creation, order submission)_
- **GBR-DR-10**: Only the Director decides approval requests; the first decision is final. Rejecting needs a reason (≤ 500 characters); the approve note is optional (≤ 500 characters). Approving a new dealer sets it "Active", unlocks its accounts and sends the login information. Rejecting sets it "Rejected" with locked accounts. Approving an order discount removes the "On Hold – Discount" flag and the order stays Pending for CS/Lab unless another hold remains (GBR-CM-20). Rejecting sets the order to "Returned for Clarification" with the reason so that the Sales corrects the discount. A request whose dealer is deactivated or whose order is cancelled or recalled becomes "Closed". The result is sent to the requesting Sales and the Accountant. Dealer approval does not wait for the dealer code verification. _(Áp dụng: Approval requests)_
- **GBR-DR-11**: Approval decisions and dashboard exports are written to the audit log with the user, time, object, old and new values and reason. _(Áp dụng: All Director actions)_
- **GBR-DR-12**: The lookup screen is for internal roles only; dealers filter finished lenses only inside the order form. Shared attributes (index, material, colour, feature) filter both lists; finished-lens attributes filter only finished lenses; blank attributes filter only blanks. The blanks of a finished lens come from the current version of the mapping imported from the business file. A finished lens with a price but no blank is "Not for sale"; a finished lens with the price "x" is "No price". Blanks without a code are not shown. _(Áp dụng: Lookup)_

### MSG-DR

- **MSG-DR-01** [Banner (info)] khi _No data in the comparison period_: "There is no recorded data for the comparison period {period}. The % change is not shown."
- **MSG-DR-02** [Banner (info)] khi _Blank data starts later than the period_: "Blank codes are recorded from {date}. Figures before this date are not available."
- **MSG-DR-03** [Confirmation dialog] khi _Before approving a request_: "Approve request {code}? {Dealer {dealer} will be activated with a {x}% discount and a credit limit of {amount} VND. / Order {order code} will continue with a {x}% discount.}"
- **MSG-DR-04** [Confirmation dialog] khi _Before rejecting a request_: "Reject request {code}? {Dealer {dealer} will stay locked. / Order {order code} will be returned to {Sales}.} This cannot be undone."
- **MSG-DR-05** [Toast] khi _Request decided_: "Request {code} has been {approved / rejected}. {Sales} and Accounting have been notified."
- **MSG-DR-06** [Toast] khi _Discount approved but order still on hold for credit_: "Request {code} has been approved. Order {order code} is still waiting for a credit decision."
- **MSG-DR-07** [Banner (error)] khi _Dealer or order no longer waiting_: "{Dealer {dealer} / Order {order code}} is no longer waiting for approval ({status}). The request has been closed."
