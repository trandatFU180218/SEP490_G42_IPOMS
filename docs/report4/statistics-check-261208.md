# Thống kê sản xuất cho Lab Leader và Kế toán: kiểm và sửa (08/12/2026)

Phạm vi gồm SC-36, UC-LL-11, UC-AC-12, UC-AC-13 và UC-WK-02 bước 12.1. Việc sửa giữ nguyên quyết định 08/12: **hai màn riêng** dùng chung URL `/reports/production`. Lab Leader mặc định xem Tháng này, Kế toán mặc định xem Tháng trước. Chỉ thống nhất định nghĩa của các số dùng chung. Hai ý trong [handoff Kế toán](accountant-review-261208-handoff.md) là "SC-36 mục tiêu là một màn" và "chốt kỳ mặc định chung". Hai ý này sai so với quyết định trên và đã được sửa trong handoff. Báo cáo này không sửa Report 3.

Bằng chứng "trước khi sửa" lấy ở commit `fc5dd27` (HEAD của nhánh `fix/accountant-uc-recheck`). Bằng chứng "sau khi sửa" lấy ở working tree.

## Việc 1: Hiện trạng trước khi sửa

### Công thức của từng API

| Số | `/reports/worker-statistics` (Lab Leader) | `/reports/production-statistics` (Kế toán) | Khác nhau |
|---|---|---|---|
| Nguồn | JPA `stage_execution` có `completed_at` trong `[from 00:00, to+1 00:00)`. Controller tự tính và **không có `@PreAuthorize`** (`ReportController.java:38-51` @fc5dd27) | SQL `AnalyticsRepository.productionRows`, cùng khoảng ngày (`AnalyticsRepository.java:324-344` @fc5dd27) | Cùng bảng nhưng hai đoạn mã tính riêng |
| Sản lượng | Đếm **số lần thực hiện** OK (`ng_qty=0`, gồm mọi trạng thái) cộng tổng `ng_qty`, không theo số tròng (`ReportController.java:73-74,116`) | Tổng `oi.quantity` (PAIR ×2) của các lần **FINISHED**. Bỏ công đoạn mẻ, bỏ Remake/Rework (`ProductionStatisticsServiceImpl.java:211`) | Khác đơn vị (lần thực hiện so với tròng). Khác phạm vi (có/không công đoạn mẻ, có/không lần STOPPED) |
| Gốc / Rework / Remake | Không có | `remakes` = `attempt_type='REMAKE'` **hoặc** `is_rework`, tức gộp Rework vào Remake. `WARRANTY_REMAKE` bị tính vào sản lượng gốc (`:211`, `:227`, `:229`) | Chưa tách ở cả hai API |
| NG | Tổng `ng_qty` | Tổng `ng_qty` mọi lần (gồm STOPPED) | Giống công thức. `ng_qty` chỉ được ghi khi báo lỗi làm dừng công đoạn (`DefectReportServiceImpl.java:283`). Hoàn thành công đoạn luôn ghi 0 (`WorkerStationServiceImpl.java:192`). Cả hai **không đếm QC FAIL** |
| Lỗi quy cho thợ | `findByResponsibleWorkerId(empId).size()` **không lọc theo kỳ**, tức đếm mọi thời gian (`ReportController.java:119`) | Không có | Lab Leader sai kỳ, Kế toán thiếu số này |
| Làm nhanh bất thường | `is_flagged` **hoặc** tính lại `isFastFinish` theo ngưỡng 15/30/20/45/15 (`ReportController.java:78`) | Chỉ `is_flagged` trên lần FINISHED (`ProductionStatisticsServiceImpl.java:211`) | Khác: tính lại theo thời gian đếm nhầm công đoạn 2 do QC1 tự hoàn thành (`QcInspectionServiceImpl.java:181-184`, thời gian ≈ 0 phút) |
| Phạm vi nhân viên | Chỉ thợ sản xuất (`isProductionWorker`) | Mọi `worker_id` | Có thể làm tổng khác nhau |

**Nguồn của "Lỗi quy cho thợ":** `defect_report.responsible_worker_id`. Người báo chọn thợ này lúc tạo báo cáo. QC xác nhận hoặc đổi gợi ý từ log (`DefectReportServiceImpl.java:107-120`). Thợ tự báo thì giữ thợ do hệ thống gợi ý (`QcInspectionServiceImpl.java:314`, GBR-QC-07). Quyết định của Lab Leader (`lab_disposition`) không đổi người chịu trách nhiệm.

**Thời gian chuẩn của "Làm nhanh":** cờ `is_flagged` được ghi lúc thợ bấm Hoàn thành. Điều kiện là `phút thực tế < chuẩn/2` (chia nguyên), với chuẩn **cố định theo số công đoạn**: 15/30/20/45/15 (`StageExecutionPolicy.java:18-41`). Hoàn thành mẻ cũng đi qua đường này (`CoatingBatchServiceImpl.java:101`). Đây không phải tổng phút các bước đang bật ở SC-18. Riêng Kế toán dùng tổng SC-18 (`production_step.std_minutes`) cho số "Thời gian / định mức". Trên dữ liệu demo, công đoạn 2 và 4 không có bước nào đang bật nên tổng này bằng 0. **PENDING:** chốt có đổi ngưỡng sang SC-18 hay không.

### Đã sửa hay chưa (trước lượt này)

| # | Mục | Trước lượt này | Bằng chứng @fc5dd27 |
|---|---|---|---|
| 1 | Tách Gốc / Rework / Remake theo thợ và công đoạn ở 2 API, 2 màn, 2 file xuất | **Chưa** | Lab Leader không có nhóm. Kế toán gộp `is_rework` vào Remake (`ProductionStatisticsServiceImpl.java:211`). `ProductionStatisticsReworkTest` đang `@Disabled` |
| 2 | `WARRANTY_REMAKE` xếp vào Remake | **Chưa** | Kế toán chỉ so `"REMAKE"` (`:211`) |
| 3 | NG cùng định nghĩa | **Đạt một phần** | Công thức giống nhau. Khác phạm vi nhân viên và cách cộng vào sản lượng (`ReportController.java:116`) |
| 4 | Làm nhanh cùng định nghĩa, cùng ngưỡng | **Chưa** | `ReportController.java:78` dùng cờ hoặc tính lại. Kế toán chỉ dùng cờ |
| 5 | Tên hiển thị ĐX-24 | **Chưa** | vi: "Tròng", "Tổng tròng hoàn thành", "Quét quá nhanh", "Lỗi QC xác nhận" (`locales/vi/reports.json`). File Excel ghi "Output", "NG quantity", "Fast scans" |
| 6 | Biên ngày giống nhau (Tùy chọn / Khoảng ngày) | **Đạt** | FE gửi `yyyy-MM-dd` theo giờ nhà máy (`domains/report/utils/period.ts:8`, `constants/dateRules.ts:27`). Cả hai BE dùng `[from 00:00, to+1 00:00)` (`ReportController.java:45-46`, `AnalyticsRepository.java:592-594`). DB và JVM chạy giờ Asia/Ho_Chi_Minh (`application-dev.yml:6,19`, `Dockerfile:29`) |

## Việc 2: Thay đổi

**BE**
- [WorkerOutputRules.java](../../backend/src/main/java/vn/ipoms/service/report/WorkerOutputRules.java) là **định nghĩa duy nhất** của 4 số dùng chung, gồm `group()` và `Shared.of()`:
  - Sản lượng (tròng): mỗi lần FINISHED tính số `job_lens` của JOB, ở mọi công đoạn kể cả công đoạn mẻ. Mỗi lần thuộc đúng một nhóm: có `is_rework` thì là **Rework**; nếu không, JOB `REMAKE`/`WARRANTY_REMAKE` là **Remake**; còn lại là **Gốc**. Rework trên JOB Remake được tính là Rework.
  - NG: tổng `ng_qty` của mọi lần thực hiện, gồm lần bị dừng (STOPPED).
  - Lỗi quy cho thợ: `defect_report` có `responsible_worker_id`, `reported_at` trong kỳ.
  - Làm nhanh bất thường: lần FINISHED có `is_flagged`.
- [AnalyticsRepository.java:334](../../backend/src/main/java/vn/ipoms/repository/report/AnalyticsRepository.java#L334): `quantity` lấy số tròng thật của JOB, nên JOB Remake một mắt tính 1, không phải 2. Thêm `attributedDefectRows` ([:353](../../backend/src/main/java/vn/ipoms/repository/report/AnalyticsRepository.java#L353)).
- [WorkerStatisticsServiceImpl.java](../../backend/src/main/java/vn/ipoms/service/report/impl/WorkerStatisticsServiceImpl.java) (mới): Thống kê thợ đọc cùng nguồn và cùng hàm. Thêm `originalQty/reworkQty/remakeQty`, bỏ `okQty` vì nay bằng sản lượng. Lỗi quy cho thợ lọc theo kỳ. Bỏ lọc `isProductionWorker` để tổng khớp với Kế toán.
- [ReportController.java:26](../../backend/src/main/java/vn/ipoms/controller/report/ReportController.java#L26): thêm `@PreAuthorize` cho LAB_LEADER hoặc DIRECTOR, kèm quyền `PRODUCTION_REPORT_VIEW`. Trước đây ai đăng nhập cũng gọi được.
- [ProductionStatisticsServiceImpl.java:228](../../backend/src/main/java/vn/ipoms/service/report/impl/ProductionStatisticsServiceImpl.java#L228): `Figures` dùng `WorkerOutputRules`. Thêm `original`, `rework`, `attributedDefects`. `lenses` nay gồm cả công đoạn mẻ và cả 3 nhóm. `finishedLenses` (mẫu số tỷ lệ lỗi) bằng Gốc cộng Rework. Bản ghi nguồn có thêm `outputGroup` và các metric `original` / `rework`. File Excel có sheet Summary 11 chỉ số ([:86](../../backend/src/main/java/vn/ipoms/service/report/impl/ProductionStatisticsServiceImpl.java#L86)) và sheet Details có cột "Output group".
- [LabDispositionServiceImpl.java:127](../../backend/src/main/java/vn/ipoms/service/quality/impl/LabDispositionServiceImpl.java#L127): khi có quyết định Rework, các công đoạn **sau** công đoạn quay về mà đã từng làm cũng được đánh dấu `is_rework`. Lần làm lại các công đoạn này được tính là Rework, không tính là Gốc.

**FE**
- Lab Leader ([WorkerStatisticsPage.tsx](../../frontend/src/roles/lab-lead/pages/WorkerStatisticsPage.tsx)): bỏ cột OK. Thêm Gốc / Rework / Remake vào bảng và CSV. Giữ Làm nhanh bất thường, phút / tròng và tỷ lệ lỗi.
- Kế toán ([ProductionStatisticsPage.tsx:36](../../frontend/src/domains/report/pages/ProductionStatisticsPage.tsx#L36)): cột Sản lượng (tròng), Gốc, Rework, Remake, NG, Lỗi quy cho thợ, Tỷ lệ lỗi, Đạt QC lần đầu, Thời gian / định mức và Làm nhanh bất thường. Dòng công đoạn mẻ hiện số tròng và số mẻ bên dưới. Cửa sổ nguồn hiện nhãn Rework hoặc Remake theo `outputGroup`. Lỗi quy cho thợ không mở được nguồn vì nguồn là báo cáo lỗi, không phải lần thực hiện công đoạn.
- Tên ĐX-24 (vi/en) dùng trên cả hai màn, CSV, Excel và Nhật ký công đoạn: Sản lượng (tròng) / Output (lenses); NG; Lỗi quy cho thợ / Attributed defects; Làm nhanh bất thường / Abnormally fast. File Excel của BE trước giờ đều bằng tiếng Anh nên dùng tên en.
- Type, mapper và `api-catalog.md` đã cập nhật.

**Kèm theo**
- ĐX-22: bỏ "Ngày chuyển khoản" và "Số tham chiếu ngân hàng" khỏi [EvidenceBlock](../../frontend/src/domains/finance/components/EvidenceBlock.tsx). Component này dùng ở màn Kế toán và Sales. Đại lý không dùng EvidenceBlock: màn Đại lý chỉ hiện ngày nhận ở phiếu đã xác nhận. Phiếu đã xác nhận ở màn Kế toán hiện **ngày nhận và mã tham chiếu** trong khối kết quả (`PaymentReviewDetailPage.tsx:86-87`), không còn lấy dự phòng từ chứng từ. Ô mã tham chiếu trong dialog xác nhận để trống cho Kế toán nhập, không điền sẵn từ chứng từ.
- Điều khoản tín dụng: lời nhắc mới ([vi/dealer.json:371](../../frontend/src/locales/vi/dealer.json#L371)). Hạn mức mới áp cho đơn gửi sau, kỳ hạn mới áp cho đơn giao sau, đơn đã gửi không đổi. Riêng khi tăng hạn mức, hệ thống kiểm lại đơn đang bị giữ vì vượt hạn mức và tự gỡ giữ nếu đủ điều kiện. Khớp BE `DealerServiceImpl.java:553-561` (GBR-AC-16).

**Kiểm tra:** BE `./mvnw test` 250/250. FE typecheck, lint, test 96/96 và build đều đạt.

## Việc 3: Kết quả Case 13

API của môi trường review không truy cập được từ máy này, và DB `ipoms` ở máy không có dữ liệu. Vì vậy số dưới đây chạy **mã mới của cả hai service** trên bản sao dữ liệu demo `docs/db/ipoms-data-demo.sql`, nạp vào schema nháp `ipoms_statcheck` ở MySQL máy này. Môi trường review có thêm thao tác sau khi seed, nên số trên web sẽ khác. Người review cần đối chiếu lại trên web theo cột "Cần kiểm trên web".

### 13A: tháng 11 (01–30/11/2026), dữ liệu demo

| Thợ | Lab Leader: SL = Gốc / Rework / Remake, NG, Lỗi, Nhanh | Kế toán: SL = Gốc / Rework / Remake, NG, Lỗi, Nhanh | Khớp? | Trước khi sửa (cùng dữ liệu) |
|---|---|---|---|---|
| Demo WORKER | 100 = 94 / 2 / 4; 0; 1; 1 | 100 = 94 / 2 / 4; 0; 1; 1 | ✅ | Lab Leader: 50 lần, lỗi 2. Kế toán: SL 60, Remake 2, nhanh 1 |
| W02 | 22 = 22 / 0 / 0; 0; 0; 1 | như cột trái | ✅ | Lab Leader: 11, lỗi 1. Kế toán: 16 |
| W03 | 24 = 24 / 0 / 0; 0; 0; 0 | như cột trái | ✅ | Lab Leader: 12, lỗi 1. Kế toán: 20 |
| W04 | 14 = 14 / 0 / 0; 0; 0; 0 | như cột trái | ✅ | Lab Leader: 7, lỗi 1. Kế toán: 10 |
| W05 | 20 = 18 / 2 / 0; 0; 1; 0 | như cột trái | ✅ | Lab Leader: 10, lỗi 3. Kế toán: 8, Remake 2 |
| Tổng | SL 180, NG 0, Lỗi 2 | SL 180, NG 0, Lỗi 2 | ✅ | |

Demo WORKER đổi từ 60 lên 100 vì ba lý do:
- (a) Sản lượng nay gồm công đoạn mẻ (Hard Coat, AR Coat), thêm 38 tròng.
- (b) 2 lần `WARRANTY_REMAKE` (4 tròng) chuyển từ Gốc sang Remake.
- (c) Lần `is_rework` (2 tròng) tách thành Rework, không còn bị gọi là Remake.

Lỗi quy cho thợ giảm từ 2 xuống 1 vì báo cáo #3 (10/09) nằm ngoài kỳ. Chỉ còn #8 (23/11).

**Số tham chiếu của người review:** Kế toán tháng 11 ghi Demo WORKER SL 68, Remake 2, Quét quá nhanh 7. Số này lấy từ DB review và không tái lập được bằng seed: seed cho ra SL 60, nhanh 1. Sau khi triển khai, người review cần mở **cả hai màn** với 01–30/11. Sản lượng (tròng) của Demo WORKER phải tăng thêm số tròng công đoạn mẻ. Remake cũ (2) sẽ tách thành Rework và Remake. Làm nhanh bất thường của hai màn phải bằng nhau.

### 13B: 01–08/12/2026

Seed không có dữ liệu tháng 12 (lần hoàn thành cuối là 28/11). Hai service đều trả 0, nên khớp. **Cần kiểm trên web:** Lab Leader chọn Tháng này, Kế toán chọn Khoảng ngày 01–08/12. Số tham chiếu cũ của Lab Leader cho Demo WORKER là Tròng 8, OK 8, NG 0, Lỗi 2, Làm nhanh 8.

| Số | Dự kiến sau khi sửa |
|---|---|
| Sản lượng | Đổi đơn vị từ lần thực hiện sang tròng, nên khoảng 8 × số tròng mỗi JOB. Cộng thêm lần hoàn thành công đoạn 5 của JOB-R11-007 lúc 13:42 ngày 08/12 |
| Lỗi quy cho thợ | 0, trừ khi có báo cáo lỗi trong 01–08/12. Số 2 cũ là đếm mọi thời gian |
| Làm nhanh | Bằng số lần có cờ. Có thể nhỏ hơn 8 nếu trong đó có lần không mang cờ, ví dụ công đoạn 2 do QC1 tự hoàn thành |

Hai màn phải ra cùng số.

### 13C: một JOB Rework và một JOB Remake / WARRANTY_REMAKE

| Kiểm | Kết quả |
|---|---|
| Unit test `SharedProductionFiguresTest.eachRecordFallsInExactlyOneGroup` | ✅. ORIGINAL thành Gốc. Có `is_rework` thành Rework, kể cả trên JOB REMAKE hoặc WARRANTY_REMAKE. REMAKE và WARRANTY_REMAKE thành Remake |
| `bothScreensGiveTheSameSharedFigures` (6 lần thực hiện: Gốc, Rework, Remake, Warranty, STOPPED, thợ khác) | ✅. Hai service ra cùng SL 7 = 2 / 2 / 3, NG 1, Lỗi 2, Nhanh 1. Lần STOPPED chỉ tính NG. Cờ nhanh trên lần STOPPED không được tính |
| Dữ liệu demo | ✅. Demo WORKER: 1 lần Rework (2 tròng) và 2 lần WARRANTY_REMAKE (4 tròng), mỗi lần đếm đúng một lần trong một nhóm |

### 13D: biên ngày

| Kiểm | Kết quả |
|---|---|
| `periodIncludesTheWholeFirstAndLastDay` (H2, chạy SQL thật của `productionRows` và `attributedDefectRows`) | ✅. Lần hoàn thành 01/11 00:00 và 30/11 23:59 được tính. 31/10 23:59 và 01/12 00:00 không được tính. Báo cáo lỗi theo cùng biên |
| Hai màn | Cùng mã SQL. FE gửi ngày theo giờ nhà máy (Asia/Ho_Chi_Minh) |
| Cần kiểm trên web | Chưa có bản ghi đúng 00:00 hoặc 23:59 trong dữ liệu review. Nếu cần, tạo một lần hoàn thành gần nửa đêm rồi xem hai kỳ liền nhau |

## Còn mở sau lượt 08/12 → nhóm đã chốt 10/12

| # | Điểm | Chốt 10/12 | Trạng thái |
|---|---|---|---|
| 1 | Rework ghi đè lần làm gốc | Tạo dòng mới khi Rework, phần lõi do Đạt làm | **Hoãn:** lõi chưa có trên `origin/develop` (Bước 1) |
| 2 | Ngưỡng làm nhanh | Chuẩn = tổng `std_minutes` các bước đang bật trong khoảng Start–Complete (SC-18). Tổng 0 thì không gắn cờ. Cờ khi thực tế < chuẩn/2, so bằng giây. Lưu `is_flagged` và `std_minutes_applied` lúc Hoàn thành | **Đã làm** |
| 3 | Phạm vi nhân viên | Sửa QC1 trước. Sau đó cả 2 màn chỉ tính vai trò gốc WORKER, không suy từ phòng ban hay chức danh | **Đã làm.** Nhân viên không có tài khoản được tính là thợ (chốt thêm 10/12, xem lượt 10/12) |
| 4 | Lỗi quy cho thợ trên màn Kế toán | Kế toán chỉ xem số tổng hợp, không mở chi tiết báo cáo lỗi | **Đạt sẵn,** không cần sửa |
| 5 | NG khi Hoàn thành | Hoàn thành ghi NG = 0 cho lần thực hiện. Tròng lỗi báo qua UC-WK-03 | Mã đã đúng. Cần sửa Report 3 (UC-WK-02) |
| 6 | Phút / tròng | ĐX-30: đổi nhãn thành "Phút TB / lần thực hiện" | **Đã làm** |

## Lượt 10/12: 4 điểm nhóm đã chốt

Nhánh `fix/accountant-uc-recheck`. Không tạo nhánh mới, không push. Bằng chứng phần của Đạt lấy trên **`origin/develop` @`34978d8`** (fetch 10/12). Không tìm thấy tài liệu "Gửi Đạt – lỗi Rework và Remake" trong repo hay trên máy này. Bước 1 đối chiếu theo các yêu cầu nêu lại trong đề bài.

### Bước 0: Git

| Việc | Kết quả |
|---|---|
| Commit trước khi merge | `7e7ff6c` thống kê dùng chung, `d96a580` ĐX-22, `0f8275e` lời nhắc điều khoản tín dụng, `1bd7853` hai file docs (file này và handoff Kế toán) |
| Không stage | File Excel, bản text Report 3, `lab-leader-review-261208-handoff.md`. `be-missing-for-review.md` và `viec-can-lam-minhpd.md` cũng không stage vì chứa các mục ngoài phạm vi (đơn 67, Case 8–12, UC-DE-13) |
| Merge `origin/develop` @`34978d8` | `3b2463d`, merge thường, không rebase. Có 3 conflict, đều ở FE: `DealerActionDialogs.tsx`, `ReconcilePaymentDialogs.tsx`, `DealerCodeVerificationPage.tsx`. Không chạm file lõi hay bảng DB nên đã tự giải: giữ cách xử lý lỗi của nhánh và bỏ `OPTIMISTIC_LOCK` theo develop, vì BE chỉ còn `STALE_DATA` |
| Test sau merge | BE 250/250. FE typecheck, lint, test 100/100 và build đều đạt |

### Bước 1: phần của Đạt trên `origin/develop` @`34978d8`

| Mục | Trạng thái | Bằng chứng @`34978d8` |
|---|---|---|
| Lỗi 1: Rework không sửa dòng cũ, tạo dòng Not started mới | **Chưa** | Dòng cũ của công đoạn quay về bị đặt lại: xóa thợ, `started_at`, `completed_at`, `ng_qty` (`LabDispositionServiceImpl.java:113-130`). Các dòng trùng `seq` bị xóa (`:99-110`) |
| Lỗi 1: dòng mới liên kết `lab_disposition` | **Chưa** | `StageExecution.java` không có `lab_disposition_id` |
| Lỗi 1: chỉ mắt lỗi chuyển REWORK | **Chưa** | Mọi `JobLens` của JOB chuyển REWORK (`LabDispositionServiceImpl.java:84-88`) |
| Lỗi 2: Remake chỉ tạo JobLens cho mắt lỗi | **Một phần** | Chỉ mắt lỗi của JOB cũ chuyển REMADE, mắt tốt giữ trạng thái (`LabDispositionServiceImpl.java:177-186`). Nhưng JOB mới vẫn tạo JobLens cho **mọi** mắt của dòng đơn (`ProductionJobServiceImpl.java:234-243`) |
| DB: `stage_execution` có phạm vi mắt và `lab_disposition_id` | **Chưa** | `StageExecution.java:34-91`, `docker/init-db/01-init.sql:850-872`. Chưa có migration nào thêm hai cột này (init-db cuối là `16-warranty-unified-bh.sql`) |
| DB: `lab_disposition` có phạm vi mắt | **Chưa** | `LabDisposition.java:39-82` |
| DB: `responsible_worker_id` bắt buộc khi source = QC (MSG-QC-04) | **Chưa** | Cột cho phép NULL (`DefectReport.java:76-78`). Service đọc tùy chọn, không kiểm (`DefectReportServiceImpl.java:107-120`). `messages.properties` chưa có MSG-QC-04 |

**Điều kiện dừng áp dụng:** không sửa lõi, không đổi thống kê sang schema mới, không cập nhật seed. `origin/dattt` đã gộp hết vào develop, không còn thay đổi đang treo của Đạt. Các việc độc lập dưới đây chỉ sửa ít dòng trong `QcInspectionServiceImpl` (Bước 2) và `WorkerStationServiceImpl.scanFinishStage` (tính cờ), là chỗ hai việc đó bắt buộc phải sửa.

### Việc đã làm

| Việc | Commit | Thay đổi |
|---|---|---|
| QC1, phương án a (Bước 2) | `8c6e73a` | `QcGatePolicy.surfaceFinished`: QC1 chỉ nhận khi lần Surface mới nhất của JOB đã FINISHED. Hiện mọi dòng `stage_execution` đều phủ cả 2 mắt, nên lần đó áp dụng cho mắt đang kiểm. Khi chưa đạt, trả 409 `SURFACE_NOT_FINISHED`: "Công đoạn 2 của mắt này chưa hoàn thành" (vi/en). Bỏ `advanceAfterQc1`, chỗ QC1 tự hoàn thành CĐ2 và ghi QC làm người thực hiện. Đã rà mọi đường vào: `POST /qc-inspections` (PASS và FAIL một tròng), `POST /jobs/{id}/qc-pass` (Đạt cả cặp, quét barcode), `POST /jobs/{id}/defect-reports` khi QC ghi kết quả QC1 |
| Ngưỡng và cờ làm nhanh (điểm 2) | `ddddcd8` | Cột mới `stage_execution.std_minutes_applied`. Lúc Hoàn thành, kể cả hoàn thành mẻ, hệ thống lưu chuẩn bằng tổng phút các bước `is_active=1` và `is_qc_step=0` của công đoạn. Gắn cờ khi `giây thực tế × 2 < chuẩn × 60`. Chuẩn 0 thì không gắn cờ. Log công đoạn và "Thời gian / định mức" chỉ đọc giá trị đã lưu. Bảng cố định 15/30/20/45/15 đã bỏ |
| Phạm vi nhân viên (điểm 3) | `b8da41f` | Một điều kiện SQL dùng chung cho `productionRows` và `attributedDefectRows`, nên áp cho cả 2 màn và 2 file xuất. Được tính: tài khoản có vai trò gốc WORKER (role WORKER, hoặc role tự tạo có `base_role` WORKER) **hoặc** nhân viên không có tài khoản. Report 3 (Employee) cho thợ đăng nhập trạm bằng mã + PIN mà không cần tài khoản. Theo dữ liệu demo, nếu áp nguyên văn thì W02–W05 sẽ mất khỏi cả 2 màn. Phương án này được chốt 10/12 |
| Điểm 4 | không sửa | Kế toán bị 403 ở `/defect-reports` (`DefectReportOperationController` chỉ cho LAB_LEADER, QC, WORKER, ADMIN). API nguồn không có metric cho "Lỗi quy cho thợ". Màn Kế toán chỉ hiện số tổng hợp |
| ĐX-30 | `2878588` | "Phút / tròng" đổi thành "Phút TB / lần thực hiện" ở thẻ, cột và CSV (vi). Bản en là "Avg min / run". Tên field API `avgMinutesPerLens` giữ nguyên vì là hợp đồng BE |

**Migration (tách khỏi seed):** `docker/init-db/17-stage-execution-std-minutes-applied.sql`, có bản giống hệt ở `docs/db/workbench/17-…`. `ipoms-schema-full.sql` và `docs/db/README.md` đã cập nhật. Script không xóa dữ liệu và chạy lại được. Lần đã hoàn thành chưa có giá trị được điền chuẩn đang cấu hình lúc chạy script. `is_flagged` cũ giữ nguyên. Đã kiểm trên MySQL 8 của máy, dùng schema nháp, không đụng `ipoms`:

| DB | Kết quả |
|---|---|
| Có dữ liệu cũ: schema-full bản trước cộng `ipoms-data-demo.sql` | Trước: 278 dòng, 251 lần hoàn thành, 10 cờ. Sau 2 lần chạy: vẫn 278 dòng và 10 cờ. 251 lần được điền theo công đoạn: CĐ1 = 60, CĐ2 = 0, CĐ3 = 210, CĐ4 = 0, CĐ5 = 2. Không còn lần hoàn thành nào thiếu giá trị |
| Dựng mới: schema-full mới cộng script 17 | Đã có cột `smallint NULL`. Script không làm gì thêm |
| Bộ lọc thợ trên dữ liệu cũ | Không loại lần nào: 5 thợ, 251 lần, 8/8 báo cáo lỗi. Số Case 13A (100/22/24/14/20) không đổi |

Nếu DB demo dựng bằng schema-full mới rồi mới nạp file dữ liệu, cần chạy lại script 17 sau khi nạp để điền chuẩn cho các lần cũ.

### Việc hoãn

| Việc | Lý do |
|---|---|
| Bước 3: dòng hiện hành theo JOB × công đoạn × mắt, lượt mới cho STOPPED, sản lượng theo phạm vi mắt, Rework cũ đọc theo `is_rework`, Remake 1 mắt với 2 JOB, -BH không chép lịch sử Rework (`WarrantyRequestServiceImpl` ~:950) | Lõi của Đạt (phạm vi mắt, `lab_disposition_id`, dòng mới khi Rework) chưa có trên develop |
| MSG-QC-04 (T8) | Thuộc phần DB của Đạt (Bước 1) |
| Seed demo: JOB Rework tháng 11, JOB Remake 1 mắt, 1 lần làm nhanh, phút chuẩn CĐ2 và CĐ4 | Điều kiện dừng: không cập nhật seed khi lõi chưa có. Hệ quả cần biết: trên dữ liệu demo, CĐ2 và CĐ4 có chuẩn 0 nên không bao giờ bị gắn cờ cho tới khi Lab Leader nhập phút ở SC-18 |

### Test

| Ca | Kết quả | Bằng chứng |
|---|---|---|
| T1 Rework giữ dòng cũ | Hoãn | Lõi chưa có |
| T2 QC2 FAIL quay về CĐ2 | Hoãn | Lõi chưa có |
| T3 Kỳ đã đóng không đổi | Hoãn (phần Rework) | Phần định mức và cờ đã đạt qua T6: số đã lưu không đổi khi đổi SC-18 |
| T4 Remake 1 mắt | Hoãn | JOB Remake còn tạo JobLens cho mọi mắt (Bước 1) |
| T5 QC1 khi CĐ2 chưa xong | ✅ | `QcInspectionServiceTest`: PASS bị chặn, FAIL bị chặn, Đạt cả cặp bị chặn. Không lưu kết quả nào và không lưu `stage_execution`. CĐ2 giữ trạng thái và thợ. Sau khi CĐ2 xong, QC1 PASS giữ nguyên thợ, Start và Complete của CĐ2. Lần Surface mới nhất là lần quyết định. Không có sản lượng nào ghi cho QC: QC1 không còn ghi QC làm người thực hiện, và bộ lọc loại tài khoản QC (`SharedProductionFiguresTest`, lần 5). Đường báo lỗi QC dùng cùng hàm kiểm nhưng chưa có test riêng |
| T6 Ngưỡng | ✅ | `WorkerStationServiceTest`: chuẩn 15, 7:30 không gắn cờ, 7:29 gắn cờ. Chuẩn 0 không gắn cờ. Chuẩn được lưu vào lần thực hiện. `ProcessLogPhase4Test`: Log đọc cờ và chuẩn đã lưu. `SharedProductionFiguresTest`: báo cáo đọc chuẩn đã lưu (15 hoặc 0), không đọc phút hiện tại (99) |
| T7 Hai màn cùng số | ✅ unit | `bothScreensGiveTheSameSharedFigures` (6 lần thực hiện, cùng SL, Gốc, Rework, Remake, NG, Lỗi, Nhanh). Bộ lọc thợ nằm trong SQL dùng chung. Chưa so trên web vì không có môi trường chạy |
| T8 MSG-QC-04 | Hoãn | Bước 1 |
| T9–T11 | Hoãn | Lõi chưa có |
| Hồi quy | Tự động đạt, chưa kiểm trên web | BE 259/259 (thêm 9 ca). FE typecheck, lint, test 100/100 và build đạt. Chưa thử tay UC-LL-01, danh sách đơn, phiếu in, dashboard Giám đốc, hủy/dừng JOB |

### Đoạn Report 3 cần sửa (nhóm duyệt, chưa sửa)

| Đoạn | Nội dung cần sửa |
|---|---|
| Entity Stage Execution | Thêm phạm vi mắt (R/L/BOTH), `lab_disposition_id` (nullable), `std_minutes_applied`. Rework tạo dòng mới, không sửa dòng cũ |
| Entity Lab Disposition | Thêm phạm vi mắt |
| DR-11 | Mỗi lần thực hiện là một dòng. Dòng hiện hành = dòng mới nhất theo JOB × công đoạn × mắt |
| UC-LL-04/05/06/08 | Rework chỉ mắt lỗi, từ công đoạn quay về đến công đoạn cuối đã Finished. Remake chỉ tạo tròng cho mắt lỗi. Dòng mới gắn quyết định |
| UC-QC-01 | QC1 chỉ khi CĐ2 của mắt đang kiểm đã Finished. QC1 chỉ ghi kết quả |
| UC-QC-02 | Người chịu trách nhiệm bắt buộc khi QC báo lỗi (MSG-QC-04) |
| UC-WK-02 | Bỏ form OK/NG: "Hoàn thành ghi NG = 0 cho lần thực hiện; tròng lỗi báo qua UC-WK-03". Bước 12.1: chuẩn = tổng phút các bước đang bật, so bằng giây, chuẩn 0 thì không gắn cờ, lưu cờ và chuẩn |
| UC-AC-13 | Sản lượng chia Gốc / Rework / Remake. Kế toán xem "Lỗi quy cho thợ" ở mức số tổng hợp. "Thời gian / định mức" dùng chuẩn đã lưu |
| SC-36a / SC-36b | Như mục đề xuất bên dưới, thêm nhãn "Phút TB / lần thực hiện" (ĐX-30). Chỉ tính thợ: vai trò gốc WORKER hoặc không có tài khoản |
| GBR chung 4 số | Như mục đề xuất bên dưới, thêm phạm vi nhân viên và cờ làm nhanh đọc giá trị đã lưu |
| GBR-DR-06 | Đối chiếu lại theo luật dòng mới khi Rework (mã GBR do nhóm nêu, chưa tra trong lượt này) |

### Câu hỏi còn mở

1. Số migration `17` có thể trùng với migration Đạt sắp thêm cho phạm vi mắt. Cần đặt lại số khi gộp.
2. Đường báo lỗi QC (`/jobs/{id}/defect-reports`) bây giờ chặn QC ghi QC1 khi CĐ2 chưa xong. Nếu nhóm muốn QC vẫn báo lỗi được trong lúc CĐ2 đang làm, ca này cần đi theo UC-WK-03, không phải QC1.
3. Bản ghi cũ đã ghi nhân viên QC **không có tài khoản** làm người thực hiện CĐ2 (do QC1 tự hoàn thành trước đây) vẫn được tính là thợ theo phương án đã chốt. Dữ liệu demo hiện không có ca này.

## Đề xuất sửa Report 3 (nhóm duyệt, chưa sửa)

- **SC-36** tách thành hai màn:
  - **SC-36a Worker Statistics:** Lab Leader, Director là actor phụ, UC-LL-11. Kỳ đang chạy gồm Hôm nay, Tháng này, Quý này, Năm nay và Tùy chọn (≤ 12 tháng). Mặc định Tháng này. Có số chung, phút / tròng, tỷ lệ lỗi quy cho thợ và Làm nhanh bất thường. Xuất Excel.
  - **SC-36b Production Statistics:** Kế toán và Director, UC-AC-12/13. Kỳ đã đóng gồm Hôm qua, Tuần trước, Tháng trước, Quý trước, Năm trước và Khoảng ngày. Mặc định Tháng trước. So sánh kỳ. Có số chung, Tròng sản xuất (đạt QC2), Đạt QC lần đầu, Thời gian / định mức và Năng suất QC. Xuất Excel (UC-AC-12).
- **GBR mới, dùng chung cho UC-LL-11, UC-AC-12 và UC-AC-13 (đề xuất mã GBR-CM-xx):** "Với cùng thợ, cùng khoảng ngày và cùng bộ lọc, hai màn và hai file xuất cho cùng giá trị các số sau. Kỳ tính từ 00:00 ngày đầu đến hết 23:59 ngày cuối, giờ nhà máy.
  - (1) **Sản lượng (tròng):** mỗi lần thợ hoàn thành một công đoạn tính số tròng của JOB, ở mọi công đoạn kể cả công đoạn mẻ. Mỗi lần thuộc đúng một nhóm: làm lại công đoạn trên chính tròng sau quyết định Rework là Rework; nếu không, JOB trên phôi mới (Remake, Warranty Remake) là Remake; còn lại là Gốc. Sản lượng bằng Gốc + Rework + Remake.
  - (2) **NG:** số mắt bị báo lỗi làm dừng công đoạn (BOTH = 2).
  - (3) **Lỗi quy cho thợ:** số báo cáo lỗi có người chịu trách nhiệm là thợ đó, báo trong kỳ (GBR-QC-07).
  - (4) **Làm nhanh bất thường:** số lần hoàn thành được gắn cờ ở UC-WK-02 bước 12.1."
- **UC-AC-13:** câu "Remake quantity, counted separately and not as output" mâu thuẫn với định nghĩa (1). Đề xuất sửa thành "Output split into Original / Rework / Remake (GBR mới)".
