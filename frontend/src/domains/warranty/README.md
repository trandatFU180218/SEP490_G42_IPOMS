# Bảo hành

Phạm vi: Yêu cầu bảo hành từ Dealer/Branch/Sales; phiếu tiếp nhận CS, xác minh QC và quyết định Lab Leader. Remake/rework trong sản xuất thuộc quality.

Tham chiếu: UC-CS-04…07, UC-CS-11, UC-QC-05 và UC-LL-12.

Đã có trang khung `pages/WarrantyListPage.tsx` (dùng chung, nạp qua `screens.ts`), mở tại `/warranties` cho CS.
Phần Lab Leader (UC-LL-12) đã làm: `api/warrantyApi.ts` (`/warranty-requests`, release, decision), `hooks/useWarrantyRequests.ts`,
`components/WarrantyRequestSummary.tsx`, luật chưa chốt ở `constants/warrantyPolicy.ts` (`WARRANTY_DECIDER`, `releaseBlock`). Màn ghép ở `roles/lab-lead/pages/WarrantyReleasePage`.
`/warranties/requests` (SALES, CS) và `/warranties/verification` (QC) chưa có page. Chưa triển khai chức năng nghiệp vụ hoặc API. Khi triển khai, chỉ tạo file thực sự cần;
đọc `frontend/README.md` và API Catalog trước, không tự tạo dữ liệu mẫu.
