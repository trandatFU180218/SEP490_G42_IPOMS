# Domain: quality

Đọc [README frontend](../../../README.md) trước khi sửa. Nghiệp vụ chất lượng dùng chung: báo tròng lỗi, danh mục mã lỗi,
(sau này) kiểm định QC1/QC2, xác nhận lỗi, xử lý lỗi. Không biết role nào dùng mình.

| Thư mục | Nội dung |
| --- | --- |
| `api/defectApi.ts` | `getDefectCodes`, `getDefectGroups`, `reportDefect`, `getDefectReports`, `decide` |
| `hooks/useDefectReport.ts` | `useDefectCodes`, `useProductionEmployees`, `useReportDefect`, `useDefectReports`, `useDecideDefect` (làm mới danh sách JOB & báo cáo sau khi gửi) |
| `components/QcReportForm.tsx` | Form báo lỗi dùng chung cho cả **QC** (`UC-QC-02`) và **Worker** (`UC-WK-03`): nhóm/mã lỗi, mắt lỗi, công đoạn gây lỗi, người chịu trách nhiệm (gợi ý từ log), mô tả (≤ 500), đề xuất xử lý (`REWORK`/`REMAKE`, khóa `REWORK` nếu đã phủ AR), ảnh (tuỳ chọn). Báo cáo gửi thẳng lên Lab Leader |
| `pages/QcInspectionListPage.tsx` | Trang khung Báo cáo QC, dùng chung |

Kiểu dữ liệu: `src/types/quality.ts`. Nhãn: namespace i18n `quality`. Endpoint: [API Catalog](../../../../docs/api-catalog.md) (nhóm quality, catalog, account; **FE only**).
Dữ liệu mẫu: `services/mock/mockQuality.ts` (mã lỗi trong khối `quality` của `mock-data.json`, nhân viên sản xuất = tài khoản role WORKER);
gửi báo lỗi đổi trạng thái JOB nên nằm trong `mockProduction.ts`.
Role đang dùng: [worker](../../roles/worker/README.md).

- Danh mục mã lỗi dịch theo code từ quality.defectCodes; mã hoặc tên mới chưa có bản dịch hiển thị tên do API cung cấp. Tên công đoạn nhận từ nơi gọi đã bản địa hóa; tên nhân viên và nội dung người dùng nhập giữ nguyên.


- Thông báo lỗi/thành công dùng popup toàn cục FeedbackNotice, gọn ở đầu màn hình và tự ẩn trong 3 giây. Không dòng lỗi/nút Thử lại nội tuyến; validation và thao tác nghiệp vụ giữ nguyên. Bố cục/button/status theo components/common/README.md.
