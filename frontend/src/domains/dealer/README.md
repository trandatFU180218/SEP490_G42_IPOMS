# Đại lý và chi nhánh

Phạm vi: thông tin đại lý, chi nhánh của đại lý, tình trạng tín dụng. Dealer Head Office, Sales, Kế toán, Giám đốc, Admin dùng chung nghiệp vụ theo quyền.

Tham chiếu: UC-DE-05…07, UC-SL-01…04; Kế toán / Giám đốc: View Dealer List, View Dealer Detail, Update Dealer Credit Terms, Reassign Sales in Charge, Verify Dealer Code.

- API `api/dealerApi.ts`: `getBranches`, `getBranch`, `getBranchOrderSummary`, `getCreditStatus` (xem `docs/api-catalog.md`).
- Hook `hooks/useDealerAccount.ts`.
- `components/DealerBadges.tsx` (tình trạng tín dụng, trạng thái tài khoản), `constants/dealerPolicy.ts` (định dạng GBR-SL-03/05, trạng thái được thao tác), `utils/accountValidation.ts` (kiểm tra form đại lý / chi nhánh, lỗi trùng MSG-CM-16), `utils/termsValidation.ts` (chiết khấu mặc định, hạn mức đề xuất: UC-SL-03, 12, 14).
- API Sales (12/11): `getDealers` (Đại lý của tôi + công nợ), `getDealer`, `getCreationDefaults`, `createDealer`, `createBranch`, `getTiers`.
- Màn Dealer: `roles/dealer/pages/BranchListPage` (UC-DE-06), `BranchDetailPage` (UC-DE-07), `CreditStatusPage` (UC-DE-05). Màn Sales: `roles/sales/pages/DealerListPage`, `DealerDetailPage`, `CreateDealerPage`, `DebtListPage`, `DebtDetailPage` (UC-SL-01…06).
- Hạn mức và payment term là của từng đại lý (file 00 §6); code status TO_VERIFY / VERIFIED; chi tiết có lịch sử phân công Sales và lịch sử thay đổi. Tier chỉ còn hiển thị // PENDING(UC-SL-12).
- PENDING: lịch sử công nợ các kỳ trước (UC-SL-06 "View history" không có spec trong CR-07).
- `pages/DealerListPage.tsx`: trang khung "đang phát triển" cho Sales / Kế toán / Giám đốc / Admin.

Phạm vi dữ liệu: Head Office chỉ thấy chi nhánh của đại lý mình; Branch bị chặn khỏi các màn này (`headOfficeOnly` trong `roles/dealer/routes.ts`).
