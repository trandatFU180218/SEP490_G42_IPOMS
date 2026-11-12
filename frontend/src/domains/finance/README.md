# Tài chính và phê duyệt

Phạm vi: Công nợ/import dư nợ, hạn mức tín dụng, credit requests, approval requests về điều khoản/chiết khấu và payment transactions. Sales, Accountant, Director, Dealer dùng chung nghiệp vụ theo quyền.

Tham chiếu: UC-AC, UC-SL, UC-DR và UC-DE liên quan tài chính.

Thanh toán theo **Report 3 CR-07** (người dùng chọn 12/11/2026, thay mô hình "giao dịch" của file 00 §6): Sales tạo **yêu cầu thanh toán** → nộp chứng từ sau khi đại lý chuyển khoản → Kế toán xác nhận / từ chối; Sales huỷ được khi Chờ chứng từ / Bị từ chối. Chỉ yêu cầu Đã xác nhận trừ công nợ (GBR-SL-15). Đại lý thấy 4 trạng thái (Đang kiểm tra = đã nộp hoặc bị từ chối) và không thấy chứng từ, lý do (GBR-DE-09).

- API: `api/paymentApi.ts` (`/payment-requests`, `/settings/factory-bank-account`), `api/approvalRequestApi.ts` (`/credit-requests`, `/discount-requests`); hook `hooks/usePaymentRequests.ts`, `hooks/useApprovalRequests.ts`.
- Dùng chung: `components/FinanceStatusBadges.tsx`, `components/BankTransferInstructions.tsx` (tài khoản nhà máy + nội dung CK + nút sao chép), `constants/paymentPolicy.ts` (giới hạn GBR-SL-13/14/21/22/25), `utils/amountInWords.ts`, `utils/paymentDates.ts`.
- Màn: Dealer `roles/dealer/pages/PaymentListPage`, `PaymentDetailPage` (UC-DE-09/10); Sales `roles/sales/pages/PaymentRequestListPage`, `CreatePaymentRequestPage`, `PaymentRequestDetailPage` (+ `SubmitEvidenceDialog`, `CancelPaymentRequestDialog`), `TierRequestPage`, `DiscountRequestPage`, `ApprovalRequestDetailPage`.
- PENDING: số tài khoản nhà máy thật; độ dài tối đa lý do đề xuất chiết khấu (GBR-SL-32 không ghi, tạm 500); màn Kế toán / Giám đốc duyệt.

Các màn `/finance/*` trong menu của SALES, ACCOUNTANT, DIRECTOR chưa có page; chưa có chức năng nghiệp vụ hoặc API. Khi triển khai, chỉ tạo file thực sự cần;
đọc `frontend/README.md` và API Catalog trước, không tự tạo dữ liệu mẫu.
