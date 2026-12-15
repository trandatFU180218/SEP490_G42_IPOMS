# Director

Giám đốc xem toàn bộ dữ liệu (giá, chiết khấu, công nợ) nhưng không tạo hay sửa đơn. Nghiệp vụ: `docs/business/05-director.md`
(Report 3 bản 15). UC gọi theo tên vì mã đang được nhóm đánh lại.

## Màn đã làm

| Màn | Route | UC | Ghi chú |
|---|---|---|---|
| Yêu cầu phê duyệt | `/finance/approvals` | View Approval Request List | 3 loại: điều khoản đại lý mới, đổi chiết khấu đại lý, chiết khấu đơn (dữ liệu cũ loại WARRANTY_PRICE hiện nhãn "Khác"). Mặc định Pending, cũ nhất trước, có thời gian chờ; ô đếm số chờ theo loại (bấm để lọc); lọc loại, trạng thái, Sales, ngày gửi |
| Chi tiết yêu cầu phê duyệt | `/finance/approvals/:requestId` | View Approval Request Detail, Review Approval Request | Bảng Đề xuất / Tiêu chuẩn công ty (chiết khấu %, giá bảo hành theo mắt), đơn và cờ giữ đơn, ticket / yêu cầu / đơn gốc / mắt / kết quả QC, 5 yêu cầu gần nhất của đại lý. Duyệt (ghi chú tùy chọn) / Từ chối (lý do bắt buộc ≤ 500) |

Hàm nghiệp vụ: `constants/approvalRules.ts` (re-export `domains/finance/constants/approvalPolicy.ts`); API `domains/finance/api/approvalRequestApi.ts`.

## Kiểm tra

FE không còn mock (03/12). Thử với BE chạy ở máy và DB demo: cách dựng và tài khoản mẫu ở
[docs/db/README.md](../../../../docs/db/README.md); bản đồ màn / API ở [docs/code-map.md](../../../../docs/code-map.md).

## PENDING

- Từ chối giá làm lại bảo hành: giữ giá tiêu chuẩn; có cho Sales đề xuất lại không chưa chốt.
- Màn Sales tạo đề xuất giá ưu đãi bảo hành chưa có (seed sẵn đề xuất).
- Dashboard, Production Statistics, Credit Request, Dealer List / Detail: làm ở các đợt sau.
