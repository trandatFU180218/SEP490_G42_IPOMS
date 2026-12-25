# IPOMS – Quyết định nghiệp vụ mới nhất (đọc file này TRƯỚC các file 01–08)

Cập nhật 08/11/2026. Tổng hợp từ: Context Brief 07/11, file chốt `Chot_sua_Report3_theo_DN_2026-11-07`, "Làm rõ vòng 3" (27/10), file "Câu hỏi về Bảo hành" (26/10), câu trả lời của Claude nhóm ngày 07/11 (Lab Lead, bàn giao).

**Thứ tự ưu tiên khi mâu thuẫn:** file này > ghi chú ⚠ đầu mỗi UC trong file 01–07 > nội dung spec Report 3 trích trong file 01–08.

**Ký hiệu:** [DN] = doanh nghiệp (cô My / cô Thu / chú Thế Anh) đã chốt · [Nhóm] = nhóm đề xuất, chưa có xác nhận · **CHƯA BIẾT** = chưa có quyết định, không tự viết logic, để TODO / cờ cấu hình.

Các file:

| File | Nội dung |
|---|---|
| 01-lab-leader.md | UC-LL-01..12 + UC-LL-13/14 (tổng hợp từ DN vì Report 3 chưa có spec) |
| 02-qc.md | UC-QC-01..05 |
| 03-worker.md | UC-WK-01..05 |
| 04-accountant.md | UC-AC-01..14, 16 + công thức công nợ |
| 05-director.md | UC-DR-01..09 |
| 06-cs.md | UC-CS-01..14 |
| 07-dealer-branch.md | UC-DE-01..07, 09..11, 13 |
| 08-luong-trang-thai-luat-chung.md | Luồng chính BF, bảng trạng thái, DR-xx, GBR-CM, MSG-CM, bảng UC |

Mỗi UC trong file 01–07 có: actor, mô tả, tiền điều kiện, luồng chính, luồng phụ, ngoại lệ, hậu điều kiện (trạng thái sau), và **nội dung đầy đủ của mọi GBR / MSG / DR được UC đó tham chiếu**. Cuối mỗi file là toàn bộ GBR/MSG của actor đó.

---

## 1. Lỗi đã biết trong Report 3 (đừng code theo nguyên văn)

1. **Remake / Rework bị đảo nghĩa** ở UC-QC-02, GBR-QC-10, GBR-LL-32 và tên UC-LL-04/05/06. Nghĩa đúng [DN: A16, BD-P0-14; mục I.2.11 của Report 3 ghi đúng]:
   - **Remake** = phôi mới, chạy lại từ công đoạn 1, số JOB mặc định giữ số cũ (được sửa, lưu cả hai).
   - **Rework** = sửa trên chính tròng đó, quay về công đoạn 2 (Surface) hoặc 3 (Hard Coat).
   - Nhóm có thể giữ nhãn đảo trong spec một thời gian. Trong code: dùng mã theo ý nghĩa `NEW_BLANK` / `SAME_LENS` / `REJECT_ITEM`, ánh xạ nhãn hiển thị ở **một** chỗ (cờ `SPEC_SWAPPED_TERMS`), nhãn luôn kèm mô tả.
2. **Tên công đoạn cũ** (Tapping, Tinting, Stamping) và **QC2 "sau AR"** trong I.2.8, I.2.10, UC-QC-01. Đúng: xem mục 3.
3. **"Recall"** ở UC-DE-03, UC-CS-02: **giữ Recall** theo Report 3 (nhóm chốt 25/11); bỏ phương án Request Order Change (mục 2).
4. UC-LL-01 ghi Lab Leader đặt **Rejected** và đơn sang **In Process** → sai (mục 2).
5. Chữ "iPad", "WebSocket", "payroll", "đẩy sang lương" trong spec LL/QC → bỏ.
6. MSG-QC-01 nói "cache offline, tự đồng bộ" → mâu thuẫn GBR-QC-04 (**không có offline**). Theo GBR-QC-04.
7. UC-LL-13 (Waiting Blank) và UC-LL-14 (Cancel/Restore) được gọi tới nhưng **không có spec** → đã tổng hợp trong 01-lab-leader.md.
8. UC-DE-11 có spec đầy đủ nhưng đã chuyển **Backlog**. UC-LL-09 **Backlog**.

## 2. Đơn hàng

**Trạng thái** [DN: E9 cô My "ĐÚNG"; Table 2.7]:
```
Draft → Pending → Returned for Clarification / Received
Received → Waiting Blank / (Cannot produce → CS Return → Returned for Clarification)
Received (hoặc Waiting Blank) → Ready for Production → In Process → Ready to Delivery → On Delivering → Success / Fail Delivery
Warranty In Progress: bảo hành miễn phí trong 1 tháng, làm trên đơn gốc; giao xong về Success Delivery
Cancelled: **kết thúc, không khôi phục** (Report 3, Table 2.7, GBR-CM-10; nhóm chốt 24/12). Đường vào: UC-LL-08 (hủy do lỗi sản xuất, bàn giao CS qua closeReason), UC-DE-13 (rút đơn Returned), CS rút đơn -BH bị trả về. Hủy cả đơn vì bất khả kháng (UC-LL-14) là backlog: ẩn nút, API còn
```
- **On Hold – Credit / On Hold – Discount là CỜ trên đơn Pending**, không phải trạng thái. Đơn còn cờ thì CS không thấy, không nhận. Kế toán gỡ cờ Credit; Giám đốc gỡ cờ Discount; hai cờ độc lập, ai duyệt trước cũng được [DN: cô Thu 02/11]. (Report 4 ERD vẫn để On Hold là trạng thái – cần đồng bộ.)
- Không có trạng thái Storage, Packing, Done.
- **Mỗi đơn RX chỉ 1 cặp tròng** (1 dòng `order_item`, cả cặp hoặc một mắt) [nhóm chốt 16/11, thay quyết định 15/11 "tối đa 3 dòng"]. Form đặt đơn không có "Thêm cặp tròng"; cặp khác thì tạo đơn mới (MSG-CM-41). FE: `MAX_ORDER_ITEMS = 1`; BE cần `@Size(max = 1)` cho `items`.
- **CS** nhận đơn (Received). **Lab Leader** kiểm tra kỹ thuật → Ready for Production (nhập số JOB, phôi; chọn công đoạn của đơn: 1, 2, 3, 5 bắt buộc, 4 AR Coat tuỳ chọn – DB V11 15/11) hoặc Waiting Blank (kèm ngày dự kiến) hoặc ghi **Cannot produce** (đơn không đổi trạng thái). **Chỉ CS được trả đơn về người đặt (`Returned`, UC-CS-12)** [chốt 19/11, gộp `Rejected` vào `Returned`].
- **In Process** do hệ thống đặt khi có lần quét Start đầu tiên.
- **Ready to Delivery**: thợ công đoạn 5 ghi (UC-WK-05) khi mọi cặp đã QC2 Pass và đóng gói (GBR-QC-03).
- **Giao hàng**: CS ghi On Delivering (phương thức, shipper/mã vận đơn hoặc Sales tự giao). Kết quả: thành công bắt buộc ≥ 1 ảnh + ngày giao; thất bại ghi lý do. Giao nhiều lần được nhưng mỗi lần **nguyên cặp**.
- **Hủy**: Trước sản xuất không dùng `Cancel` của Lab để thay CS — Lab báo Cannot Produce / Waiting Blank và CS trả đơn (`Returned`, UC-CS-12). Trong sản xuất: (1) **UC-LL-08** khi tròng lỗi không làm lại được → JOB/tròng `CANCELLED`, nếu không còn active JOB thì đơn `CANCELLED` (**final, không khôi phục**) và bàn giao CS kèm `closeReason` thông báo đại lý; (2) **UC-LL-14** khi bất khả kháng (quá công suất, hỏng máy, hết phôi, không có recall PENDING) → `CANCELLED`: **backlog** theo Report 3 (GBR-CM-10, SC-28), màn hình không hiện nút Hủy đơn, API `POST /rx-orders/{id}/cancel` giữ lại. Mọi đơn `CANCELLED` đều **final, không khôi phục** (24/12: bỏ `POST /rx-orders/{id}/restore`).

**Recall** (UC-DE-03, UC-CS-02) [nhóm chốt 25/11, theo Report 3 bản 23/11; thay phương án Request Order Change của file chốt 07/11 C.8]:
- Dealer / Branch / Sales gửi yêu cầu thu hồi với lý do (bắt buộc, ≤ 255) và mô tả (tuỳ chọn); đơn **không đổi** dữ liệu và trạng thái (GBR-DE-03). Chỉ khi đơn đã gửi và chưa bắt đầu sản xuất (GBR-DE-01); mỗi đơn chỉ một yêu cầu đang chờ (GBR-DE-02).
- CS quyết (UC-CS-02): chấp nhận → đơn **Returned**, người đặt sửa và gửi lại (UC-DE-13); từ chối → bắt buộc lý do, đơn giữ trạng thái. Báo người gửi.
- **Còn yêu cầu đang chờ thì không được Start sản xuất**; CS phải xử lý thu hồi trước khi nhận đơn (MSG-CS-05).
- Edit Returned Order (UC-DE-13) dùng chung cho đơn CS trả (UC-CS-01) và đơn thu hồi được chấp nhận.

**Mã đơn [DN – cô My 10/11]:** `{DealerCode}-{BranchCode}-{SourceCode}-{YYMM}-{Seq}`, phân cách bằng "-".
- Tài khoản trụ sở (không chi nhánh) → bỏ hẳn phần BranchCode. SourceCode = mã Sales khi Sales đặt hộ; đại lý / chi nhánh tự đặt → bỏ hẳn phần này.
- Seq 3 số, đếm **chung toàn nhà máy trong tháng** (không theo đại lý), về 001 ngày 1 hằng tháng; thợ đọc 3 số cuối để đối chiếu.
- Ví dụ: `41001-179-KD001-2611-001` · `41001-179-2611-002` · `41001-2611-003`. Bỏ hậu tố GAP và MAI. Bảo hành làm lại sau 1 tháng: mã gốc + "-BH" (giữ).
- Thời điểm cấp mã (Submit theo Report 3 hay "đơn lab đã nhận" theo cô My): **CHƯA BIẾT**. Code BE b3bd6b3 đang nối chi nhánh bằng "_" → đổi sang "-".

**Đơn gấp [DN – cô My 10/11]:** không dùng hậu tố; ở các màn Lab nhìn thấy (danh sách / chi tiết đơn của Lab Leader, trạm Worker, trạm QC) mã đơn
in đậm kèm nhãn "Sắp đến ngày giao" (chữ + icon, không chỉ màu đỏ). Tiêu chí gấp (priority Urgent hay còn N ngày tới hạn): **CHƯA BIẾT**
(FE: `isDueSoon` + `DUE_SOON_DAYS` trong `constants/productionRules.ts`). Đơn "-BH" cần nhãn để Lab hiểu là đơn bảo hành: cô My đang hỏi lại
(ĐX: "Warranty Rework" + mã đơn gốc + mắt làm lại + Free/Chargeable).

**Giá:** Giá trên đơn = (giá lẻ + dịch vụ) × (1 − %CK), CK áp lên cả dịch vụ, đã gồm VAT [DN]. CK > 65% phải có lý do và Giám đốc duyệt [quyết định 29/10]. Có CYL thì bắt buộc AXIS 1–180. Cảnh báo đơn trùng trong 7 ngày.

**Phân quyền dữ liệu:** Lab Leader, QC, Worker **không thấy** giá, chiết khấu, công nợ, mã số thuế, tên đại lý (Report 4: response DTO cho role nhà máy không có các trường này).

## 3. Sản xuất [DN: A9 chú Thế Anh 06/11; E1; E6]

- **5 công đoạn & vị trí QC (Chốt hạ 19/11):**
  - (1) Preparation (Chuẩn bị phôi, dán băng keo, blocking, chờ sau blocking).
  - (2) Surface (Tạo mặt, đánh bóng, khắc laser, deblocking, làm sạch, nhuộm màu; **cuối có QC1**).
  - (3) Hard Coat (Phủ cứng, sấy).
  - (4) AR Coat: gồm **AR coating** (bước 1) và **QC2** (bước 2, kiểm tra sau mạ AR).
  - (5) Printing & Packing: gồm **Stamping** (bước 1) và **Packing** (bước 2). Sau khi đạt QC2 (`PASS_2`) mới mở Stage 5; hoàn thành Stage 5 và đóng gói thì đơn chuyển `READY_TO_DELIVERY`.
- **Coat One chỉ mạ HC** → bỏ công đoạn 4. Mọi lớp phủ khác HC + AR. Không có tròng trắng không mạ ở v1. Tuyến do hệ thống gợi ý theo lớp phủ, Lab Leader chỉnh được khi đặc biệt.
- **Vị trí QC2 theo tuyến [nhóm chốt 27/11]:** QC2 luôn nằm **ngay trước công đoạn 5** (Printing & Packing), tính theo tuyến của từng JOB: có AR Coat thì sau công đoạn 4, tuyến không AR (Coat One) thì sau công đoạn 3 Hard Coat. Công đoạn 5 chỉ mở khi mọi tròng đã PASS_2. Số công đoạn hiển thị là số cố định 1–5 (tuyến bỏ AR nhảy 3 → 5). Code: `QcGatePolicy` (BE), `qcGateAfterStage` (FE).
- 1 cặp tròng = 1 JOB. Số JOB chỉ duy nhất trong các JOB đang mở.
- **Phôi:** chỉ chọn trong danh sách gợi ý theo danh mục thành phẩm – phôi của cô My (không chọn tự do); phôi chưa có mã không gợi ý [DN: F2, V2; F7 Nhóm]. **Base**: theo yêu cầu KD / bảng SPH-CYL / đổi khi hết phôi (đổi phải ghi lý do để báo KD) [DN: F3]. **Dia**: 60/65/70, gợi ý 70 cho FT, Ultrathin, không có thông số gọng; không cài cứng max 70 [DN: F4; P0-05].
- **Trạm thợ:** nhập mã NV + PIN **trước**, rồi quét **từng** JOB khi bắt đầu làm JOB đó (không quét gộp). **Ai Start thì người đó Complete**, mọi công đoạn; sản lượng tính cho người đó; nhiều người làm cùng công đoạn, mỗi người JOB riêng. **Hoàn thành 1-Click** (quyết định mới từ DN: không bắt xác nhận nhập OK/NG hay chọn máy khi Complete; mặc định toàn bộ tròng đạt `ng_qty = 0`). Chỉ ghi nhận `ng_qty > 0` khi thợ chủ động bấm "Báo lỗi tròng" (UC-WK-03). Hết thời gian chờ (tham số) thì tự đăng xuất.
- Kết thúc nhanh hơn **½ thời gian chuẩn** → gắn cờ cho Trưởng lab xem [DN: A11]. Thời gian chuẩn theo bảng của Trưởng lab [DN: A10].
- **Thợ báo lỗi (Cập nhật 21/11):** Luồng báo lỗi của thợ giống với QC báo lỗi — chọn mã lỗi (8 nhóm), mắt lỗi, công đoạn gây lỗi, người chịu trách nhiệm (gợi ý từ log), mô tả, đề xuất xử lý (`REWORK` / `REMAKE`), ảnh đính kèm — **gửi thẳng lên Lab Leader duyệt (`AWAITING_LAB_DECISION`), KHÔNG qua bước QC xác nhận/bác bỏ**. Tròng bị lỗi chuyển `FAIL_1` / `FAIL_2`, JOB dừng khóa chờ Lab Leader quyết định.
- **AR không bao giờ mạ lại**: tròng đã mạ AR chỉ Remake hoặc Reject [DN: A16; GBR-CM-26; MSG-WK-03].
- Rework/Remake làm trên đơn cũ; không cần ghi "khách đồng ý" (kịp hạn thì CS không làm gì, chỉ báo Sales khi đổi ngày giao) [DN: A15].
- **CHƯA BIẾT:** cách quét JOB vào mẻ ở công đoạn 3/4 (A12: mẻ do 1 người Start và Complete); JOB treo khi thợ nghỉ giữa chừng; Pass/Fail QC theo cặp hay theo từng mắt; giới hạn số lần Rework.

## 4. QC

- QC1 cuối Surface: Pass → Hard Coat. QC2 sau AR Coat: Pass → Stamping & Packing. Fail → FAIL 1 / FAIL 2, JOB bị khóa, chờ Lab Leader quyết.
- Báo lỗi: mã lỗi từ danh mục (GBR-QC-06); **8 nhóm lỗi** theo file "Danh sách hàng hỏng" (GBR-QC-11, E8) – tên nhóm lấy từ master data, không cài cứng; công đoạn + thợ chịu trách nhiệm **bắt buộc**, gợi ý từ log (GBR-QC-07); ảnh **không bắt buộc** (GBR-QC-08); QC đề xuất, **Lab Leader quyết cuối** (GBR-QC-09).
- Mục tiêu tỷ lệ sai hỏng: tham số, mặc định 5% [DN: E8].
- **CHƯA BIẾT:** bảng dung sai lensmeter (GBR-QC-02); báo lỗi đã lưu có sửa được không; có báo CS khi FAIL không.

## 5. Bảo hành

> **Cập nhật 03/12/2026 [Nhóm] – luồng bảo hành thống nhất** (plan `docs/review/09_WARRANTY_FLOW_REFACTOR_PLAN.md` v3, danh sách chốt `docs/review/warranty-flow-can-chot.md`). Các ý dưới đây **thay** các ý tương ứng ở phần cũ của §5; phần cũ giữ để đối chiếu.
> - Mọi request FREE / CHARGEABLE đều làm trên **đơn mới** `<mã gốc>-BH`, `-BH2`, `-BH3`…; đơn gốc giữ Success Delivery, không vào Warranty In Progress (id 13 giữ trong seed cho dữ liệu cũ, không còn đường chuyển vào). Bỏ mốc 1 tháng: **chờ DN xác nhận** (A3), chưa xóa code `REUSE_ORIGINAL` (`// PENDING(A3)`).
> - FREE: QC duyệt → hệ thống tự tạo đơn `-BH` 0đ ở Received (cùng transaction). Lab Leader Setup: hết phôi → Waiting Blank; đủ phôi → Release. **Số JOB:** trong 30 ngày kể từ ngày ghi JOB ban đầu của cặp tròng thì giữ số JOB cũ (điền sẵn); quá 30 ngày thì Lab Leader nhập số JOB LensWare mới, thông số (phôi, base, dia, công đoạn) vẫn lấy nguyên từ JOB ban đầu (cập nhật 03/12/2026). Không sản xuất được → **Lab Leader tự huỷ** đơn `-BH`, request về APPROVED_FREE; CS không trả đơn, đại lý không thu hồi đơn `-BH` FREE.
> - CHARGEABLE: khách đồng ý → CS tạo đơn `-BH` như đơn thường, giá theo bảng giá hiện tại, chiết khấu có thể lớn hơn đơn gốc, vượt ngưỡng → Director duyệt như đơn thường; khách từ chối → CLOSED.
> - Huỷ đơn `-BH` (cả FREE và CHARGEABLE) chỉ trước khi vào sản xuất (In Process).
> - Claim lặp: đếm mọi request trước đó cùng dòng + trùng mắt, trừ CANCELLED (kể cả REJECTED); chặn FREE khi tròng cũ chưa Received at lab (MSG-CS-01).
> - REJECTED là trạng thái kết thúc, không chuyển sang CLOSED, không chặn request mới cùng mắt.
> - Đơn `-BH` giao xong → request tự CLOSED (cờ `CLOSE_ON_REWORK_DELIVERED` = true), không tạo ticket mới; bảo hành tròng làm lại vẫn tính từ ngày giao đơn gốc.
> - Doanh thu: đơn `-BH` CHARGEABLE tính, đơn `-BH` FREE (0đ) không tính, không vào công nợ.

- 12 tháng kể từ **ngày giao gốc**; làm lại không gia hạn [DN: file Bảo hành; E7c].
- **Ticket** = phiếu gốc, mỗi đơn 1 ticket, không có trạng thái (chỉ xóa/chưa xóa). **Request** = mỗi lần báo lỗi (Sales / Dealer / Branch gửi; bắt buộc ảnh/video), có 3 trường:
  - RequestStatus: SUBMITTED, CANCELLED, REJECTED_BY_CS, ACCEPTED.
  - ProcessingStatus: (trống trước khi CS nhận) AWAITING_QC, APPROVED_FREE, CHARGEABLE, REJECTED (kết thúc), IN_PRODUCTION, CLOSED. Bỏ AWAITING_LAB_DECISION.
  - Old lens: Not required, Waiting return, Sent back, Received at lab.
- Hết hạn vẫn gửi được request; CS thấy cảnh báo, thường thành tính phí.
- Claim lặp (từ lần 2 cùng tròng): cờ đỏ, **bắt buộc thu hồi tròng cũ** về Lab trước khi duyệt miễn phí [DN: §13].
- **Luồng – QC chốt Free / Chargeable / Reject [nhóm chốt 10/11; ngược với trả lời cô My 10/11, chờ DN xác nhận lại]:** SUBMITTED → CS Accept (ACCEPTED + AWAITING_QC) hoặc Reject (REJECTED_BY_CS, lý do) → QC kiểm và **chốt kết quả cuối** ở UC-QC-05 kèm mắt làm lại: APPROVED_FREE / CHARGEABLE / REJECTED (bắt buộc lý do, trạng thái kết thúc; chặn Free khi claim lặp mà tròng cũ chưa Received at lab) → CHARGEABLE: CS ghi giá theo mắt, báo đại lý ngoài hệ thống, ghi kết quả (Declined → CLOSED; Agreed giữ CHARGEABLE) → Lab Leader **chỉ duyệt sản xuất** (từ APPROVED_FREE, hoặc CHARGEABLE + Agreed + giá chốt) → IN_PRODUCTION (đơn gốc ≤ 1 tháng hoặc đơn -BH, phôi, số JOB; sau đó khoá giá, không huỷ) → CLOSED khi giao xong hàng làm lại (**CHƯA BIẾT**, cờ `CLOSE_ON_REWORK_DELIVERED`). Lab Leader không quyết Free/Chargeable, không yêu cầu QC kiểm lại; không có nhánh từ chối ở bước duyệt sản xuất (**CHƯA BIẾT** – hết phôi thì xử lý thế nào).
- Miễn phí: trong **1 tháng kể từ ngày ghi JOB** → làm trên đơn gốc + JOB gốc, đơn → Warranty In Progress, giao xong về Success Delivery; quá 1 tháng → đơn mới "<mã gốc>-BH", JOB mới, giá 0 [DN: V1 chú Thế Anh 29/10; §11]. Được làm lại 1 mắt.
- Có phí: tính **theo mắt**, chỉ mắt được làm lại; giá tiêu chuẩn = giá mắt đó trên đơn gốc (CS ghi); giá ưu đãi **Sales đề xuất**, Director duyệt (approval type "Warranty Rework price") [ĐX] – **CS không tự đặt giá ưu đãi**; chỉ ghi đại lý Agreed khi giá đã chốt; đại lý đồng ý → Lab Leader cho sản xuất; từ chối → CLOSED "Dealer declined Rework price". Đơn có phí mang mã như đơn thường, tạo lúc Release [ĐX]. Dùng chữ "Rework" (không "Remake").
- Ticket tự tạo khi đơn gốc chuyển Success Delivery (phía server, cùng lần lưu) [ĐX 09/11]; không tạo cho đơn "-BH" hoặc đơn đã có ticket chưa xoá. Tạo tay (UC-CS-04) chỉ cho đơn Success Delivery chưa có ticket. Xoá mềm có lý do, chỉ khi ticket chưa có request nào. REJECTED → CLOSED ai đóng: **CHƯA BIẾT**.
- Request chỉ do Sales / Dealer / Branch gửi; CS không nhập thay. Đổi old lens không đổi RequestStatus / ProcessingStatus.
- Sửa request [SRS 08/12, BE develop 3447217; thay bản cũ "CS sửa đủ field"]:
  - Người gửi (Sales / Dealer / Branch, UC-SL-18, trong phạm vi dữ liệu): SUBMITTED sửa item (cùng đơn) / mắt / nhóm lỗi / mô tả / ảnh; ACCEPTED + AWAITING_QC, QC chưa kết luận: chỉ bổ sung ghi chú + ảnh, không xoá; QC có kết quả: chỉ xem.
  - CS (UC-CS-06): chỉ thêm ghi chú CS/Lab (≤ 255) khi SUBMITTED hoặc AWAITING_QC, không thêm ảnh, request phải có ticket; nội dung đại lý gửi chỉ đọc. BE nối ghi chú vào cuối mô tả.
- CS thấy tên đại lý / chi nhánh / SĐT để liên hệ: [ĐX], mâu thuẫn GBR-CM-05 – chờ chốt. Phía nhà máy chỉ thấy giá trong báo giá bảo hành (CS, UC-CS-14).

## 6. Công nợ, thanh toán [DN: Report 3 bản 15 (12/11) sửa theo review 12/11; cô Thu 02/11, 10/11; chốt vòng 3–4 29/10]

Thay toàn bộ bản cũ (cấp A/B/C, import công nợ hằng tháng, ngày chốt, nợ quá 3 tháng, nợ xấu – **đã bỏ**; chữ còn sót trong Report thì bỏ qua).

- **Hạn mức riêng từng đại lý** (số nguyên VND), Kế toán đặt và sửa (Update Dealer Credit Terms). Sales không nhập hạn mức. Cấp (tier) chỉ còn để hiển thị // PENDING: UC-SL-12 vẫn ghi đề xuất nâng cấp, chờ nhóm chốt bỏ tier.
- **Payment term** riêng từng đại lý (1–365 ngày, trống = mặc định 30 ngày – tham số).
- **Nợ tính theo từng đơn.** Đơn thành nợ từ **ngày giao** = thời điểm đầu tiên đơn được ghi On Delivering, với toàn bộ tổng đơn. Due date = ngày giao + payment term của đại lý tại lúc giao (kỳ hạn **lưu vào đơn** lúc giao, luôn là số; trống = mặc định). Ngày giao, due date, số ngày quá hạn tính theo ngày lịch Asia/Ho_Chi_Minh.
- **Tổng đơn** = tổng giá lẻ (đã gồm VAT) − chiết khấu (tính trên tổng giá lẻ, GBR-CM-15, A3), **lưu cố định lúc gửi đơn**. Đổi chiết khấu đại lý sau đó không đổi nợ cũ.
- Công thức (hàm thuần, BE đối chiếu):
  ```
  Còn nợ của đơn  = tổng đơn − tiền đã phân bổ vào đơn
  Current debt    = Σ còn nợ các đơn đã giao
  Open orders     = Σ tổng các đơn đã gửi chưa giao (trừ Draft, On Hold – Credit, Returned, Cancelled)
  Credit used     = max(0, Current debt + Open orders − trả trước chưa phân bổ)
  Available       = Credit limit − Credit used (được âm)
  ```
- **Đơn quá hạn**: đã qua due date và còn nợ > 0; hiện mã đơn, số ngày quá hạn, số còn nợ; tự hết khi trả đủ. Đơn quá hạn **không** giữ đơn mới.
- **Credit status** (tính, không lưu): Over limit (credit used ≥ limit) → Near limit (credit used ≥ mức cảnh báo, tham số mặc định 80%) → Normal. Cờ quá hạn hiển thị riêng khi có đơn quá hạn. Hạn mức còn lại âm được hiển thị là 0 kèm số tiền vượt hạn mức.
- Đại lý ở credit status nào cũng gửi đơn được. Đơn chỉ bị cờ **On Hold – Credit** khi credit used tính cả đơn này ≥ hạn mức; hệ thống tự tạo credit request "Release held order" (snapshot gồm số đơn và tiền quá hạn lúc tạo). Không bị giữ nhưng ≥ mức cảnh báo (80%) → chỉ cảnh báo CREDIT_WARNING (MSG-CM-33). Cờ Credit và cờ Discount độc lập.
- Hạn mức tối thiểu và hạn mức mặc định của đại lý mới: 5.000.000 (tham số, GBR-AC-04, GBR-SL-11) // PENDING số chính thức.
- **Đơn Returned for Clarification không tính vào credit cho tới khi gửi lại; gửi lại chạy lại kiểm chiết khấu và hạn mức; CS thấy các trường đã sửa (nhóm chốt 13/11, UC-DE-13).** Người gửi lại: Dealer Head Office, Branch (đơn của chi nhánh mình) hoặc Sales được giao. Gửi lại chạy lại dữ liệu RX, giá, chiết khấu (GBR-CM-19), hạn mức (GBR-CM-17, MSG-CM-34 nếu sẽ bị giữ); giữ mã đơn.
- **Ghi chú cho BE:** lưu **bảng phân bổ thanh toán** lúc xác nhận; mock FE tính lại FIFO khi đọc, chỉ để thử màn hình.
- **Ghi chú cho BE (UC-DE-13):** open orders loại RETURN; chuyển sang RETURN (CS trả đơn, Giám đốc từ chối chiết khấu, Recall nếu còn) **đóng request đang chờ của đơn trong cùng transaction**; khi gửi lại lưu `changedFields` (so với bản chụp lúc trả về) và giữ lý do trả về.
- **100% chuyển khoản, không tiền mặt.** Sales tạo payment request và nộp chứng từ; Kế toán đối chiếu ngân hàng rồi xác nhận. Người nộp chứng từ không tự xác nhận / từ chối.
- **Thanh toán được phân bổ FIFO vào các đơn đã giao còn nợ (mốc giao sớm nhất trước, trùng mốc thì mã đơn nhỏ nhất trước); phần dư thành trả trước** và tự phân bổ cho đơn giao sau. Thanh toán chờ xác nhận hiển thị riêng và chưa trừ vào nợ. Đại lý không gửi chứng từ (UC-DE-11 Backlog).
- Kế toán sửa mã đại lý tạm ("TMP" + 5 số, do Sales tạo) thành mã chính thức trên phần mềm bán hàng (Verify Dealer Code); đơn cũ giữ mã đơn.
- Tên "Payment Request" hay "Payment Transaction": nhóm chưa chốt // PENDING, logic giữ nguyên.

## 7. Dashboard Giám đốc [DN: Làm rõ vòng 3, G1–G6]

- 4 màn: Tổng quan, Thành phẩm, Phôi, Kỹ thuật đơn RX; màn Tra cứu tròng – phôi dùng chung cho nội bộ.
- Doanh thu theo giá trên đơn (đã trừ CK, gồm VAT); đơn bảo hành giá 0 không tính. Kỳ: khoảng ngày, tháng, quý, 6 tháng, năm, so với kỳ trước.
- Cảnh báo: tỷ lệ hỏng ≥ 10% và nhóm ≥ 15 tròng/quý (cấu hình được). Ô dưới 10 tròng ẩn tỷ lệ. Không dùng biểu đồ tròn/3D, không 2 trục tung.
- Quyền xem [DN: Report 3 bản 15 GBR-DR-01; Làm rõ vòng 3 G5]: Giám đốc xem tất cả. **Trưởng lab chỉ xem khi được cấp**: phần chất lượng của Tổng quan / Thành phẩm (ẩn doanh thu, giá TB, doanh thu theo design), đủ Phôi và Kỹ thuật đơn RX. **Kế toán chỉ xem khi được cấp.** Cơ chế cấp quyền theo tài khoản thuộc System Admin, chưa có // PENDING – FE tạm chỉ cho Director. Mỗi bảng / biểu đồ có xuất Excel.
- Số liệu dashboard trên mock là **bộ dữ liệu demo riêng** (`mockAnalytics`), không khớp các màn danh sách đơn / JOB; drill-down chỉ mở chi tiết trong bộ dữ liệu đó.

## 8. Audit

[Chốt 07/12/2026, GBR-AC-13 Report 3 v1.7] Audit log gồm hai phần, không thêm bảng mới:

- **Lịch sử thay đổi dữ liệu: Hibernate Envers** (`*_aud` + `audit_revision` lưu người, giờ, IP, lý do). Đây là nguồn
  duy nhất cho audit và lịch sử thay đổi của bản ghi (giá trị cũ / mới); không có bảng lịch sử trạng thái riêng.
- **Sự kiện không đổi dữ liệu: `auth_event`**: đăng nhập (thành công / thất bại), khoá tài khoản, đổi / đặt lại mật khẩu,
  đặt lại PIN và **xuất file (EXPORT)**: người, giờ, IP, mô tả (bộ lọc, số dòng).

Vì sao export dùng `auth_event`:
- Export chỉ đọc, không đổi bản ghi nào, nên Envers không có revision để ghi.
- Tạo một entity giả chỉ để sinh revision sẽ làm bẩn lịch sử của các bản ghi thật.
- `auth_event` đã là nhật ký append-only theo người và thời điểm, có sẵn loại `EXPORT`.
- Cả hai export hiện có (UC-AC-11 thanh toán, UC-AC-12 thống kê sản xuất) đã ghi vào đây.

Màn History / Audit đọc Envers cho thay đổi dữ liệu; xem lịch sử export thì đọc `auth_event` theo `event_type = EXPORT`.

## 9. Report 4 (SDS) – dùng được gì

- Report 4 bản Project (v1.0, 10/2026) **chỉ có**: kiến trúc (React SPA – Spring Boot – MySQL, JWT, audit AOP, DTO ẩn trường thương mại với role nhà máy), package backend (`/api/v1/{plural-kebab-case}`, `{Entity}Controller`, `{Action}{Entity}Request`, `{Entity}Response`), package frontend, và 43 bảng DB kiểu cũ. Phần II (sequence/class) và III (NFR) còn là mẫu template.
- Bảng DB liên quan sản xuất/QC trong Report 4: `process` (start/end, qty_received/pass/not_pass, machine, flag_cheating), `quality_control` (code_error, image, qc_status, defected_by, responsible_by), `rework_request_for_order_item`, `order_item.lw_code`. **Đã lạc hậu**: thiếu `blank`/phôi trên JOB, tuyến công đoạn, cờ hold, warranty_request, order_change_request, tier A/B/C đúng nghĩa; On Hold vẫn là trạng thái. Đừng thiết kế type FE theo các bảng này – theo DTO thật của backend / `docs/api-catalog.md`.

## 10. System Admin – chốt 23/11/2026

**Nguồn:** Report 3 (bản 11), đã thống nhất sửa SRS các UC-SA-02, 05, 13.

1. **UC-SA-02, bước 4 – Tìm tài khoản.** Một ô từ khóa tìm theo username, e-mail, số điện thoại, mã nhân viên hoặc họ tên nhân viên. Admin lọc theo role và trạng thái. Không có bộ lọc chọn nhân viên theo ID.
2. **UC-SA-02, bước 3 – Danh sách tài khoản.** Danh sách hiển thị mã, họ tên và phòng ban của nhân viên liên kết. Không hiển thị lần đăng nhập gần nhất.
3. **UC-SA-02, bước 6.1/6.2 – Tạo và sửa tài khoản.** Tài khoản không có trường tên riêng. Họ tên lấy từ nhân viên liên kết. Khi tạo tài khoản, Admin tìm nhân viên theo mã hoặc họ tên để chọn. Khi sửa tài khoản, Admin chỉ đổi e-mail và số điện thoại.
4. **UC-SA-05 – Reset Password or PIN.** Dùng thống nhất tên UC “Reset Password or PIN”. Đặt lại mật khẩu và đặt lại PIN dùng chung quyền `ACCOUNT_MANAGE`.
5. **UC-SA-13 – Nhãn tham số.** Bỏ dòng trùng “Due-soon payment period”. Trong nhóm Order, đổi tên tham số thành “order due-soon period”.
6. **Lý do khi sửa dữ liệu System Admin.** Chỉ UC-SA-13 (tham số hệ thống) bắt buộc Admin nhập lý do. UC-SA-01 đến UC-SA-12 và UC-SA-14 đến UC-SA-16 không có bước nhập lý do. Không áp lại `@NotBlank` cho trường `reason` của các UC này. Audit vẫn ghi người sửa, thời điểm và giá trị trước/sau.
7. **UC-SA-01 – Phạm vi dữ liệu của role.** Hiển thị phạm vi dữ liệu ở chế độ chỉ đọc, suy từ role gốc (base role). DB không có cột `data_scope`.
9. **Quên mật khẩu (khôi phục 26/11, đảo quyết định bỏ ngày 25/11).** Màn "Quên mật khẩu?" cạnh màn đăng nhập, **chỉ cho tài khoản đại lý (trụ sở) và chi nhánh**: nhập email → hệ thống gửi link đặt lại (dùng một lần, hết hạn sau 15 phút // PENDING thời hạn) → người dùng tự đặt mật khẩu mới (8–64 ký tự, có chữ và số, khác mật khẩu cũ). Luôn trả cùng một thông báo dù email có tồn tại hay không. Nhân viên nội bộ quên mật khẩu thì nhờ Admin (UC-SA-05); Admin không đặt lại mật khẩu tài khoản đại lý. Report 3 mới để "Reset Password (e-mail link)" ở backlog: **nhóm cần viết UC** (đề xuất UC-AU-06) và chốt cách giao mật khẩu tạm (email hay hiện một lần) cho đồng bộ.
10. **Nguyên tắc giao mật khẩu (nhóm chốt 26/11).** (a) Người thao tác cấp mật khẩu cho người khác → **hiện một lần** trên màn người thao tác, giao tận tay, cấp lại được: Admin tạo / đặt lại mật khẩu và PIN 4 số (UC-SA-02/05); Sales tạo đại lý / chi nhánh và nút "Cấp mật khẩu tạm" (UC-SL-03/04). (b) Người dùng tự làm → **link qua email**: quên mật khẩu, chỉ đại lý / chi nhánh (mục 9, UC-AU-06). (c) Email **không bao giờ chứa mật khẩu**. Đi kèm: Sales cấp lại mật khẩu tạm được bất kỳ lúc nào (dự phòng khi email sai) và Sales sửa được email liên hệ đại lý / chi nhánh (sửa cả `dealer`/`branch` và `user_account`) // PENDING BE. Chi tiết: `docs/van-de-email-mat-khau.md`.
8. **UC-SA-13, bước 2 và UC-SA-11.** Màn tham số hệ thống hiển thị người sửa cuối. Khi chọn thuộc tính cho sản phẩm, Admin chọn được mọi giá trị danh mục, kể cả thương hiệu, chất liệu hoặc giá trị khác chưa gắn với sản phẩm nào.
