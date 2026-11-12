# Tài chính và phê duyệt

Phạm vi: công nợ theo đơn, hạn mức tín dụng, credit requests, approval requests (điều khoản đại lý mới, chiết khấu đại lý, chiết khấu đơn, giá làm lại bảo hành) và payment requests. Sales, Accountant, Director, Dealer dùng chung nghiệp vụ theo quyền.

Tham chiếu: UC-AC, UC-SL, UC-DR và UC-DE liên quan tài chính.

Thanh toán theo **Report 3 CR-07** (người dùng chọn 12/11/2026, thay mô hình "giao dịch" của file 00 §6): Sales tạo **yêu cầu thanh toán** → nộp chứng từ sau khi đại lý chuyển khoản → Kế toán xác nhận / từ chối; Sales huỷ được khi Chờ chứng từ / Bị từ chối. Chỉ yêu cầu Đã xác nhận trừ công nợ (GBR-SL-15), phân bổ FIFO vào các đơn đã giao còn nợ, dư thành trả trước. Đại lý thấy 4 trạng thái (Đang kiểm tra = đã nộp hoặc bị từ chối) và không thấy chứng từ, lý do (GBR-DE-09).

- **Công nợ theo đơn (file 00 §6, Report 3 bản 15)**: hàm thuần và tham số ở `constants/creditRules.ts` (`creditFigures`, `allocatePayments`, `creditStatusOf`, `holdsForCredit`; payment term mặc định 30 ngày, Near limit 80%), dùng chung cho mock và màn hình; BE đối chiếu theo cùng luật. Không còn import công nợ, ngày chốt, nợ xấu, quá hạn > 3 tháng.
- API: `api/paymentApi.ts` (`/payment-requests`, `/settings/factory-bank-account`), `api/approvalRequestApi.ts` (`/credit-requests`, `/approval-requests` – đổi tên từ `/discount-requests` 12/11); hook `hooks/usePaymentRequests.ts`, `hooks/useApprovalRequests.ts`.
- Dùng chung: `components/FinanceStatusBadges.tsx`, `components/BankTransferInstructions.tsx` (tài khoản nhà máy + nội dung CK + nút sao chép), `constants/paymentPolicy.ts` (giới hạn GBR-SL-13/14/21/22/25), `utils/amountInWords.ts`, `utils/paymentDates.ts`.
- Màn: Dealer `roles/dealer/pages/PaymentListPage`, `PaymentDetailPage` (UC-DE-09/10); Sales `roles/sales/pages/PaymentRequestListPage`, `CreatePaymentRequestPage`, `PaymentRequestDetailPage` (+ `SubmitEvidenceDialog`, `CancelPaymentRequestDialog`), `TierRequestPage`, `DiscountRequestPage`, `ApprovalRequestDetailPage`.
- PENDING: số tài khoản nhà máy thật; độ dài tối đa lý do đề xuất chiết khấu (GBR-SL-32 không ghi, tạm 500); màn Kế toán / Giám đốc duyệt.

Màn Kế toán / Giám đốc (`/finance/*`) đang làm theo đợt. Dữ liệu mẫu (giả hoàn toàn): `services/mock/mockFinanceSeed.ts` và đơn mẫu `FINANCE_ORDER_SEED` trong `mockRxOrder.ts`.
