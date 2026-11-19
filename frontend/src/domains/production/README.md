# Domain: production

Đọc [README frontend](../../../README.md) trước khi sửa. Domain này chứa nghiệp vụ sản xuất dùng chung: duyệt kỹ thuật Lab,
thiết lập JOB, chờ phôi, báo không sản xuất được, hủy/khôi phục đơn; xử lý JOB theo công đoạn, ghi nhận sẵn sàng giao.
Không biết role nào dùng mình. Role đang dùng: [lab-lead](../../roles/lab-lead/README.md), [worker](../../roles/worker/README.md);
màn hình và luồng thao tác mô tả ở README của role.

## Thành phần

| Thư mục | Nội dung |
| --- | --- |
| `api/productionApi.ts` | Hàm API resource `/rx-orders`, `/blanks`, danh mục công đoạn, tham số hệ thống (gồm danh sách Ready to Delivery, `markReadyToDelivery`) |
| `api/jobApi.ts` | Hàm API resource `/jobs`: danh sách/quét, start, complete, batch-start, batch-complete |
| `hooks/` | `useLabOrders` (+ `useLabOrderList`), `useOrderSetup` (+ `useBlankSuggestions`, `useProductionStages`, `useDiaMax`), `useLabOrderActions` (mutation); `useJobs` (`useJobsByIds`, `useScanJob`, `useStationIdleMinutes`), `useJobActions` (start/complete/lô, ready to delivery), `usePackingOrders`, `useScanList` (danh sách quét trên máy) |
| `constants/orderStages.ts` | Công đoạn của đơn (rx_order_stage), 5 công đoạn của DB V11: 1, 2, 3, 5 bắt buộc; 4 AR Coat tick sẵn khi lớp phủ `hasArCoat` (Coat One = 0). QC1 / QC2 là bước kiểm của công đoạn 2 / 4, không phải công đoạn. Luật gốc và cổng QC G1–G5 ở `constants/productionRules.ts` |
| `components/OrderPhotoGallery.tsx` | Ảnh sản phẩm của đơn (V12, chỉ xem), tải qua `orderApi.getPhoto` |
| `constants/jobRules.ts` | Luật JOB đã chốt: quét được khi nào, Start/Complete, chỉ người bắt đầu JOB / mẻ mới hoàn thành (GBR-WK-01), cổng G1 / G3 ("Chờ QC1 / QC2"), AR chỉ phủ một lần; Complete không nhập OK / NG (server tính NG) |
| `constants/labLeaderPolicy.ts`, `constants/workerPolicy.ts` | Luật **chưa chốt** (bảng dưới) |
| `utils/` | `setupValidation` (điều kiện Release), `labDate` (ngày theo giờ nhà máy) |
| `components/` | Dialog thao tác (`WaitingBlankDialog`, `CannotProduceDialog`, `CancelOrderButton`, `RestoreOrderButton`, `LabReasonDialog`), field (`ReasonField`, `BlankSelect`, `DiaField`, `OrderStageEditor`), hiển thị (`LabOrderStatusChip`, `ExpectedDateBadge`, `CannotProduceLabel`, `ChangeRequestBanner`, `ChangedFieldHighlight`, `NoCodedBlankState`, `LabOrderListView`); JOB: `ScanJobInput`, `JobStatusChip`, `ReadyToDeliveryDialog`; ảnh đơn: `OrderPhotoGallery` (Complete không còn hộp thoại OK / NG, 17/11) |

Kiểu dữ liệu: `src/types/production.ts` (không có trường giá, chiết khấu, công nợ, mã số thuế). Nhãn: namespace i18n `production`.

## Mục chưa chốt (B) – `constants/labLeaderPolicy.ts`

Mỗi chỗ dùng có comment `// PENDING: chờ DN chốt – xem labLeaderPolicy.ts`.

| Mục | Hằng / cờ | Component |
| --- | --- | --- |
| B0 Lý do | `REASON_MIN_LENGTH` (0), `REASON_MAX_LENGTH` (255), `REASON_CATEGORIES.cannotProduce` / `.cancel`, `REASON_CATEGORY_REQUIRED` (false) | `ReasonField`, `LabReasonDialog` |
| B2 Hủy / khôi phục | `CANCEL_ENABLED`, `CANCELLABLE_STATUSES`, `RESTORE_TARGET` (IN_PROCESS → WAITING_FOR_PROCESS) | `CancelOrderButton`, `RestoreOrderButton`; tab Released/Cancelled ở `roles/lab-lead` |
| B4 Change request | `CHANGE_REQUEST_LOCKS_SETUP`, `HIGHLIGHT_CHANGED_FIELDS`, `isSetupLocked`, `isFieldChanged` | `ChangeRequestBanner`, `ChangeRequestChip`, `ChangedFieldHighlight` |
| B5 Dia | `DIA_OPTIONS` [60, 65, 70], `DIA_SPECIAL_ENABLED`, `DIA_SPECIAL_MIN` (40), `DIA_MAX_PARAM_KEY` / `DIA_MAX_DEFAULT` (70), `DIA_SUGGESTED_VALUE`, `DIA_SUGGEST_DESIGNS` (FT), `suggestDia` | `DiaField`, hook `useDiaMax` |
| B7 Không có phôi có mã | `SHOW_NO_CODED_BLANK_ACTIONS` | `NoCodedBlankState` |

Để bỏ một tính năng: tắt cờ, hoặc xoá component và chỗ render nó. Các phần khác không phụ thuộc vào nhau.

Worker – `constants/workerPolicy.ts` (chỗ dùng có comment `// PENDING: chờ DN chốt – xem workerPolicy.ts`):

| Hằng / cờ | Giá trị | Chỗ dùng |
| --- | --- | --- |
| `BATCH_STAGE_CODES` | HARD_COAT, AR_COAT chạy theo lô; công đoạn khác làm từng JOB | `jobRules.isBatchStage`, toolbar lô ở `roles/worker` |
| `IDLE_PARAM_KEY` / `IDLE_DEFAULT_MINUTES` | Tham số `IDLE`, mặc định 5 phút tự đăng xuất trạm | `useStationIdleMinutes`, `StationIdleGuard` |
| `NG_FROM_WORKER_REPORTS` | Complete không nhập OK / NG / máy / ghi chú; server tính NG từ báo lỗi của thợ (chốt 17/11) | `jobApi.complete` |
| `DEFECT_DESCRIPTION_MAX_LENGTH` | 500 (`defect_report.description`) | `DefectReportDialog` |

## API

Endpoint, request và response ghi trong [API Catalog](../../../../docs/api-catalog.md) (nhóm order/catalog/production/system, trạng thái **FE only**).
Backend chưa có các endpoint này, chưa có trạng thái `CANCELLED` trong `OrderStatusCode`, chưa seed `process_status` cho trạng thái JOB.

## Dữ liệu mẫu (`npm run dev:mock`)

`services/mock/mockProduction.ts` đọc khối `production` trong `src/data/mock-data.json` và mô phỏng luật server
(trùng JOB, phôi có mã, khoá khi có change request, quyền theo role, chuyển công đoạn JOB, lô tất cả-hoặc-không).
Release của Lab tạo JOB thật, nên Worker quét được ngay đơn vừa phát lệnh.
Thay đổi được lưu tại localStorage `ipoms.mock.production.v2`; xoá key này để về dữ liệu ban đầu.
Mock trả `DIA_MAX = 75`, `IDLE = 5`. Dữ liệu mẫu và cách test: [roles/lab-lead/README.md](../../roles/lab-lead/README.md), [roles/worker/README.md](../../roles/worker/README.md).

- i18n: tên 5 công đoạn được dịch theo stageCode tại lúc render, gồm công đoạn của đơn, bảng JOB, modal hoàn thành, tìm kiếm và thông báo Start. Lỗi field Order Setup đã biết được chuyển sang key dịch; lỗi lạ dùng thông báo kiểm tra trường. Dữ liệu/ID/payload gốc giữ nguyên.


- Thông báo lỗi/thành công dùng popup toàn cục FeedbackNotice, gọn ở đầu màn hình và tự ẩn trong 3 giây. Không dòng lỗi/nút Thử lại nội tuyến; validation và thao tác nghiệp vụ giữ nguyên. Bố cục/button/status theo components/common/README.md.
