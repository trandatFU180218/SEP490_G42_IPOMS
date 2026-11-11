# Bảo hành

Phạm vi: ticket bảo hành và yêu cầu bảo hành từ Dealer/Branch/Sales; tiếp nhận + báo giá có phí của CS, kiểm tra của QC,
quyết định + Release của Lab Leader. Remake/rework trong sản xuất thuộc `quality`.

Tham chiếu: UC-CS-04…07, UC-CS-11, UC-CS-14, UC-QC-05, UC-LL-12; file 00 §5 và câu trả lời của nhóm ngày 09/11.

- `api/warrantyApi.ts`: `warrantyApi` (list, detail, accept, reject, update, old-lens/sent-back, old-lens/received, quote (giá tiêu chuẩn), dealer-response,
  qc-verification, request-physical-lens, release) và `warrantyTicketApi` (list, detail, create, delete).
- `hooks/useWarrantyRequests.ts`, `hooks/useWarrantyTickets.ts`: mọi mutation làm mới toàn bộ query `warranty` (cả khi 409).
- `constants/warrantyPolicy.ts`: nhãn + màu badge, mọi luật (`canAcceptOrReject`, `editableFields`, `oldLensNextStatuses`,
  `canQuote`, `canRecordStandardPrice`, `isPriceFinal`, `canRecordDealerResponse`, `canVerify`, `qcVerificationErrors`, `readingErrors` (GBR-CM-13),
  `canApproveFree`, `canApproveProduction`, `releaseModes`, `suggestProductionMode`). Giá trị dùng chung
  với mock ở `constants/warrantyRules.ts`, gồm các cờ chưa chốt (PENDING): `AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY`,
  `CHARGEABLE_ORDER_CREATED_AT`, `CLOSE_ON_REWORK_DELIVERED`, `PREFERENTIAL_APPROVER`, `CS_CAN_SEE_DEALER_CONTACT` và `warrantyFinalPrice`.
- Giá ưu đãi do Sales đề xuất, Giám đốc duyệt; CS chỉ ghi giá tiêu chuẩn và xem đề xuất (mục A3).
- `components/`: `WarrantyRequestSummary` (+ `WarrantyHistory`, `PowerTable`), `WarrantyStatusBadges`, `LensmeterFields`,
  `MediaUploadField`, `ChoiceCards`.

Màn ghép theo role:
- CS: `roles/cs/pages/WarrantyTicketListPage` (`/warranties`), `WarrantyTicketDetailPage` (`/warranties/:ticketId?request=`),
  `WarrantyRequestQueuePage` (`/warranties/requests`); dialog ở `roles/cs/components`.
- QC: `roles/qc/pages/WarrantyVerificationPage` (`/warranties/verification`) + `components/WarrantyVerifyDialog`.
- Lab Leader: `roles/lab-lead/pages/WarrantyReleasePage` (`/warranties`) + `WarrantyReleaseDialog` (duyệt sản xuất).

Dữ liệu: Lab Leader / QC không nhận tên đại lý và số tiền (file 00 §2). CS thấy số tiền chỉ trong dialog báo giá bảo hành.
Mock: `services/mock/mockWarranty.ts` + `mockWarrantySeed.ts`. Chưa có: Sales/Dealer gửi request (UC-SL-11/16), Director duyệt giá
ưu đãi (UC-DR-06…08), ghi giao hàng (UC-CS-03 – mock có sẵn `ensureWarrantyTicket` và `closeDeliveredRework` nhưng chưa màn nào gọi).

- Luồng (nhóm chốt 10/11, chờ DN xác nhận lại): QC chốt Free / Chargeable / Rejected và mắt làm lại ở UC-QC-05; Lab Leader chỉ duyệt
  sản xuất (`/release` → IN_PRODUCTION); IN_PRODUCTION → CLOSED khi hàng làm lại giao xong (`closeDeliveredRework`, cờ PENDING).
