# Production Worker (`WORKER`)

Đọc [README frontend](../../../README.md) trước khi sửa. Màn hình khai báo trong [routes.ts](routes.ts); bảng đầy đủ ở [roles/README.md](../README.md).
Nghiệp vụ JOB, API, luật chưa chốt và dữ liệu mẫu nằm ở [domains/production](../../domains/production/README.md);
form báo tròng lỗi ở [domains/quality](../../domains/quality/README.md).

Đã làm: UC-WK-01…05. Đăng nhập dùng màn Login PIN có sẵn (`/auth/pin-login`).

## Màn hình

| Path | Page | Ghi chú |
| --- | --- | --- |
| `/station/production` (layout Station, trang chủ) | `pages/ProductionStationPage` | UC-WK-01…04: quét JOB, Start/Complete, báo lỗi, gỡ JOB |
| `/production/packing` (menu "Đóng gói / Sẵn sàng giao") | `pages/PackingPage` | UC-WK-05 |

Component riêng của Worker: `components/StationJobTable` (bảng "JOB của tôi"). Tự đăng xuất: `StationIdleGuard` (domain production) chạy trong `AppShell` (layout trạm) cho mọi màn trạm, kể cả đóng gói; màn sản xuất đăng ký xoá danh sách đã quét bằng `useStationTimeout(scanList.clear)`.
Không màn hình nào của Worker hiển thị giá, chiết khấu, công nợ, mã số thuế, đại lý hay khách hàng.

## Luồng thao tác

- **UC-WK-01 – Quét JOB:** máy quét gõ số JOB + Enter. FE tra `GET /jobs?code=`, rồi kiểm tra luật trong `jobRules.scanBlock`:
  - nhận JOB `NOT_STARTED`, `IN_PROGRESS` của chính mình, hoặc JOB đang chờ QC (hiện nhãn "Chờ QC1" / "Chờ QC2" thay nút Bắt đầu);
  - báo lý do khi: không tìm thấy, đã có trong danh sách, đơn bị hủy, JOB chờ QC / dừng / không đạt / đã xong / thay thế / loại;
  - JOB đang do người khác làm: báo tên người đó và giờ bắt đầu.
  - Danh sách quét lưu trên máy theo nhân viên (localStorage `ipoms.station.scanList.<employeeId>`), tự làm mới mỗi 30 giây.
- **UC-WK-02 – Start / Complete:**
  - 5 công đoạn của đơn (DB V11). Công đoạn 1 Preparation, 2 Surface, 5 Printing & Packing: nút trên từng dòng; ai bắt đầu JOB thì người đó hoàn thành (GBR-WK-01).
  - Công đoạn 3 Hard Coat, 4 AR Coat chạy theo mẻ (`coating_batch`, mã `HC-YYMMDD-NN` / `AR-YYMMDD-NN`): tick các dòng rồi bấm "Bắt đầu lô" / "Hoàn thành lô". Một thợ bắt đầu và hoàn thành cả mẻ; thợ khác không hoàn thành được; Hoàn thành lô phải gồm đủ JOB của mẻ.
  - Cổng: xong công đoạn 2 → "Chờ QC1"; Hard Coat chỉ bắt đầu khi mọi tròng đạt QC1 (G3); xong công đoạn 4 (AR Coat) → "Chờ QC2"; đạt QC2 (`PASS_2`) mới mở công đoạn 5 (Stamping & Packing). Start còn bị chặn khi đơn có yêu cầu thu hồi chờ CS, hoặc tròng đã phủ AR mà gặp lại AR Coat.
  - Complete: bấm là xong (develop 17/11), **không nhập OK / NG, máy, ghi chú** (`stage_execution` không có cột máy / ghi chú). NG ghi ngay lúc thợ báo lỗi: thợ báo lỗi khi công đoạn đang IN_PROCESS thì lần ghi công đoạn đó chuyển `STOPPED`, `ng_qty` = số mắt báo lỗi (BOTH = 2), `stop_reason` = mô tả/lý do; lần ghi `FINISHED` có OK = số tròng của JOB, NG = 0. KPI: sản lượng chỉ tính lần ghi FINISHED; NG cộng từ mọi lần ghi (cả STOPPED).
- **UC-WK-03 – Báo lỗi tròng (Cập nhật 21/11):** dùng chung quy trình & form chuẩn (`QcReportForm`) như QC: mã lỗi (nhóm G1–G8), mắt R / L / BOTH, công đoạn gây lỗi (mặc định công đoạn hiện tại), người chịu trách nhiệm (gợi ý theo log công đoạn), mô tả (≤ 500), **đề xuất xử lý (`REWORK` / `REMAKE`)**, ảnh đính kèm (tuỳ chọn). Báo cáo **gửi thẳng lên Lab Leader (`AWAITING_LAB_DECISION`) không qua QC duyệt**, tròng chuyển `FAIL_1` / `FAIL_2`, JOB chuyển "Không đạt - chờ Lab xử lý".
- **UC-WK-04 – Gỡ JOB:** chỉ bỏ khỏi danh sách trên máy, không đổi trạng thái hay thời gian của JOB.
- **UC-WK-05 – Sẵn sàng giao (đóng gói):** danh sách đơn đang sản xuất, cột "JOB đạt QC2" x/y. Nút chỉ bật khi mọi tròng của đơn đạt QC2 (cổng G5, `canMarkReady`); chưa đủ thì mở "Còn thiếu N tròng" để xem JOB / mắt / trạng thái tròng còn thiếu (`pendingLenses`). Có modal xác nhận.
- **Tự đăng xuất:** không thao tác quá tham số `IDLE` phút (mặc định 5) thì đăng xuất và mở form PIN; cảnh báo trước 30 giây.

## Test bằng mock (`npm run dev:mock`)

Đăng nhập PIN: `worker` / `1234` (Production Worker) hoặc `worker2` / `1234` (Tran Van Minh). Xoá localStorage `ipoms.mock.production.v2` để về dữ liệu ban đầu.

| Số JOB | Đơn | Tình huống |
| --- | --- | --- |
| `LW-260402` | 41001-2611-010 | Preparation chưa bắt đầu; Start đầu tiên chuyển đơn sang Đang sản xuất |
| `LW-260480` | 41001-2611-019 | Đang làm bởi `worker`, Complete được ngay |
| `LW-260420` | 41001-2611-013 | Đang làm bởi `worker2` → quét bị từ chối |
| `LW-260410`, `-411`, `-412` | 41001-2611-012 | Hard Coat, chạy theo lô |
| `LW-260470`, `-471` | 41001-2611-018 | AR Coat, chạy theo lô |
| `LW-260401` | 41003-KD001-2611-009 | Coat One ở Hard Coat → xong là Chờ QC2 |
| `LW-260450` | 41001-2611-016 | Đơn có change request chờ CS → Start bị chặn |
| `LW-260430` | 41001-2611-014 | Đang chờ QC1 → quét bị từ chối |
| `LW-260390` | 41002-2611-011 | Đơn đã hủy → quét bị từ chối |
| `LW-260441` | 41001-2611-015 | Printing & Packing; xong thì đơn …-015 đủ điều kiện sẵn sàng giao |
| – | 41001-2611-017 | Mọi JOB đã hoàn tất, ghi nhận sẵn sàng giao được ngay |

Lab Leader Release một đơn (vd. 41001-179-KD001-2611-001) sẽ tạo JOB mới; Worker quét số JOB vừa nhập để làm tiếp.

- i18n: tên 5 công đoạn được dịch theo stageCode tại lúc render, gồm tuyến, bảng JOB, modal hoàn thành, tìm kiếm và thông báo Start. Lỗi field Order Setup đã biết được chuyển sang key dịch; lỗi lạ dùng thông báo kiểm tra trường. Dữ liệu/ID/payload gốc giữ nguyên.

## Bố cục Trạm sản xuất

- Tiêu đề và mô tả gọn, không có thẻ nhân viên đang làm việc; vùng quét JOB không bọc card, dùng divider nhẹ, input/nút 48px và hỗ trợ Enter như cũ.
- Khu vực JOB của tôi gom tiêu đề, số lượng thực tế, bộ lọc, thao tác theo lô và bảng trong một surface đặc.
- Bảng tách mã JOB, mã đơn và tên tròng; công đoạn có số thứ tự, trạng thái dùng StatusBadge; thời gian bắt đầu/kết thúc gom chung cột, giữ đủ dữ liệu.
- Hoàn thành/bắt đầu là thao tác chính, báo lỗi tròng màu warning; gỡ JOB là nút icon riêng có xác nhận. Cột thao tác ở cuối và các nút gom sát phải, không chừa ô trống giữa các nút. Chỉ JOB thuộc công đoạn theo lô có checkbox.
- Mobile xếp vùng quét và bộ lọc theo chiều dọc. Hai màn dùng bảng trên desktop và danh sách từng mục trên mobile để luôn thấy dữ liệu và nút thao tác. Điều khiển lô chỉ hiện khi danh sách đang có JOB theo lô hoặc còn JOB được chọn.
- Màn Sẵn sàng giao gom bộ tìm kiếm và danh sách đơn. Tiến độ hiển thị số JOB hoàn tất cùng thanh tiến độ. Hai màn có thông báo riêng khi bộ lọc không khớp kết quả.
- Hai màn chạy trong layout trạm (cùng sidebar như văn phòng, control lớn); dải số trên đầu đếm JOB theo trạng thái trong danh sách đã quét. CSS ở styles/station.css (dùng chung với trạm QC), dùng token chung. Nhãn có vi/en và các thao tác tiếp tục dùng luồng xác nhận hiện có.
