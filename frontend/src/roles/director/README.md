# Director

Giám đốc xem toàn bộ dữ liệu (giá, chiết khấu, công nợ) nhưng không tạo hay sửa đơn. Nghiệp vụ: `docs/business/05-director.md`
(Report 3 bản 15). UC gọi theo tên vì mã đang được nhóm đánh lại.

## Màn đã làm

| Màn | Route | UC | Ghi chú |
|---|---|---|---|
| Yêu cầu phê duyệt | `/finance/approvals` | View Approval Request List | 4 loại: điều khoản đại lý mới, đổi chiết khấu đại lý, chiết khấu đơn, giá làm lại bảo hành. Mặc định Pending, cũ nhất trước, có thời gian chờ; ô đếm số chờ theo loại (bấm để lọc); lọc loại, trạng thái, Sales, ngày gửi |
| Chi tiết yêu cầu phê duyệt | `/finance/approvals/:requestId` | View Approval Request Detail, Review Approval Request | Bảng Đề xuất / Tiêu chuẩn công ty (chiết khấu %, giá bảo hành theo mắt), đơn và cờ giữ đơn, ticket / yêu cầu / đơn gốc / mắt / kết quả QC, 5 yêu cầu gần nhất của đại lý. Duyệt (ghi chú tùy chọn) / Từ chối (lý do bắt buộc ≤ 500) |

Hàm nghiệp vụ: `constants/approvalRules.ts` (re-export `domains/finance/constants/approvalPolicy.ts`); API `domains/finance/api/approvalRequestApi.ts`.

## Thử trên mock (`npm run dev:mock`, tài khoản `director`)

- Yêu cầu chờ của từng loại: CK-2611-002 (đại lý mới TMP41004), CK-2611-007 (chiết khấu đại lý 41006), CK-2611-005 (chiết khấu đơn của đơn
  mang cả 2 cờ), CK-2611-006 (giá làm lại bảo hành WR-2611-007). Mỗi loại có thêm 1 mẫu đã duyệt, 1 mẫu đã từ chối.
- Duyệt CK-2611-005 → báo "vẫn chờ duyệt công nợ" vì đơn còn cờ công nợ.
- Duyệt lại một yêu cầu đã quyết (mở 2 tab) → 409.

## PENDING

- Từ chối giá làm lại bảo hành: giữ giá tiêu chuẩn; có cho Sales đề xuất lại không chưa chốt.
- Màn Sales tạo đề xuất giá ưu đãi bảo hành chưa có (seed sẵn đề xuất).
- Đơn seed của sản xuất không có cờ chiết khấu, nên yêu cầu chiết khấu đơn trên mock trỏ tới đơn tạo từ form RX.
- Dashboard, Production Statistics, Credit Request, Dealer List / Detail: làm ở các đợt sau.
