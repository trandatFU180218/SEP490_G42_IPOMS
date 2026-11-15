# Domain: quality

Đọc [README frontend](../../../README.md) trước khi sửa. Nghiệp vụ chất lượng dùng chung: báo tròng lỗi, danh mục mã lỗi,
(sau này) kiểm định QC1/QC2, xác nhận lỗi, xử lý lỗi. Không biết role nào dùng mình.

| Thư mục | Nội dung |
| --- | --- |
| `api/defectApi.ts` | `getDefectCodes`, `getProductionEmployees` (tạm đặt ở đây, chuyển sang domain account khi có), `reportDefect` |
| `hooks/useDefectReport.ts` | `useDefectCodes`, `useProductionEmployees`, `useReportDefect` (làm mới danh sách JOB sau khi gửi) |
| `components/DefectReportDialog.tsx` | Form báo lỗi (UC-WK-03): mã lỗi, người chịu trách nhiệm, mô tả (≤ 255) bắt buộc; mắt, công đoạn gây lỗi tuỳ chọn. Danh sách công đoạn do nơi gọi truyền vào (domain không import domain khác) |
| `pages/QcInspectionListPage.tsx` | Trang khung Báo cáo QC, dùng chung |

Kiểu dữ liệu: `src/types/quality.ts`. Nhãn: namespace i18n `quality`. Endpoint: [API Catalog](../../../../docs/api-catalog.md) (nhóm quality, catalog, account; **FE only**).
Dữ liệu mẫu: `services/mock/mockQuality.ts` (mã lỗi trong khối `quality` của `mock-data.json`, nhân viên sản xuất = tài khoản role WORKER);
gửi báo lỗi đổi trạng thái JOB nên nằm trong `mockProduction.ts`.
Role đang dùng: [worker](../../roles/worker/README.md).

- Danh mục mã lỗi dịch theo code từ quality.defectCodes; mã hoặc tên mới chưa có bản dịch hiển thị tên do API cung cấp. Tên công đoạn nhận từ nơi gọi đã bản địa hóa; tên nhân viên và nội dung người dùng nhập giữ nguyên.


- Thông báo lỗi/thành công dùng popup toàn cục FeedbackNotice, gọn ở đầu màn hình và tự ẩn trong 3 giây. Không dòng lỗi/nút Thử lại nội tuyến; validation và thao tác nghiệp vụ giữ nguyên. Bố cục/button/status theo components/common/README.md.
