# Set 3 – Nhật ký sửa code (theo `docs/report4/FIX_SET3_SPEC.md`)

Nhánh `thanglm`. Nguồn nghiệp vụ chốt: Report 3 v1.7 (`docs/report4/Report3_v1.7.txt`); khác `docs/business/` thì theo Report 3 và ghi ở mục "Khác docs/business".

## Mục 0 – Kiểm tra (26/11/2026)

| Câu | Kết quả | Quyết định của người dùng |
|---|---|---|
| Migration | Không có Flyway. Schema chạy tay theo số `01`…`10` ở `docker/init-db/` và `docs/db/workbench/`; tên V16 đã dùng (`docs/db/Migrate_V16_Warranty_Order_Index.sql`). | Migration mới: `11-set3-delivery-payment-fixes.sql` ở cả hai thư mục. |
| Cột giao lần đầu | `rx_order.delivered_date` kiểu **DATETIME** (`01-init.sql:583`, `03-section-c-finance-v13.sql:6-8`); entity `RxOrder.deliveredDate` (`LocalDateTime`). Không có `rx_order.delivered_at`. | Chọn (a): giữ `delivered_date`; spec/brief ghi `delivered_at` của `rx_order` hiểu là `delivered_date`. |
| `chk_payment_request_evidence` | `status IN ('WAITING_EVIDENCE','CANCELLED') OR evidence_submitted_at IS NOT NULL`: không bắt `transfer_date`. SL-10 có gán `evidenceSubmittedAt` nên lưu được. | Chưa chạy MySQL; chạy thử 01 → 11 sau Mục E. |

## Mục A – Tự gỡ đơn On Hold – Credit (GBR-AC-16) – XONG

Trước đó: chưa có logic gỡ tự động. `setHoldCredit(false)` chỉ có ở các chỗ gỡ thủ công (AC-07 duyệt RELEASE_HELD_ORDER, Director từ chối chiết khấu, sửa và gửi lại đơn). Vì vậy tạo mới, không tách từ code cũ.

| File | Thay đổi |
|---|---|
| `backend/.../service/finance/CreditCalculationService.java` | Thêm `List<RxOrder> releaseHeldOrders(Long dealerId)`. |
| `backend/.../service/finance/impl/CreditCalculationServiceImpl.java` | Cài đặt: khoá dòng dealer (`findByIdForUpdate`); lấy đơn hold credit theo `submitted_at` tăng dần; `base = calculate(dealerId,false).creditUsed()` (đã loại đơn hold credit, GBR-AC-03); `base + total < limit` thì gỡ, ngược lại thì dừng; bỏ qua đơn DRAFT/RETURNED/CANCELLED; credit_request PENDING RELEASE_HELD_ORDER chuyển CLOSED, `decided_by` NULL, `decided_at` = `DateTimeUtils.now()`, note "Auto-released: back within the credit limit". Gom tập trạng thái không phải open order thành hằng `NOT_OPEN_STATUSES` (dùng chung với `summarize`). |
| `backend/.../repository/order/RxOrderRepository.java` | Thêm `findByDealerIdAndHoldCreditTrueAndSubmittedAtIsNotNullAndDeliveredDateIsNullOrderBySubmittedAtAscIdAsc`. |
| `backend/.../service/finance/impl/PaymentRequestServiceImpl.java` | `confirm`: gọi `releaseHeldOrders` sau khi lưu phân bổ FIFO và flush, cùng transaction; trả `releasedOrderCodes`. |
| `backend/.../dto/response/finance/PaymentRequestResponse.java` | `@Builder(toBuilder = true)`; thêm `List<String> releasedOrderCodes` (chỉ có giá trị ở response của confirm, các response khác là `null`). |
| `backend/.../service/approval/impl/CreditRequestServiceImpl.java` | UC-AC-07 duyệt RAISE_LIMIT: gọi `releaseHeldOrders` sau khi lưu hạn mức mới. |
| `backend/.../service/dealer/impl/DealerServiceImpl.java` | UC-AC-03 `updateCreditTerms`: gọi `releaseHeldOrders` khi hạn mức **tăng**. |
| `docs/business/04-accountant.md:517` | "báo" thành "tự gỡ (GBR-AC-16)". |
| `docs/api-catalog.md:219` | Response confirm thêm `releasedOrderCodes[]`, ghi chú GBR-AC-16. |

Đơn được gỡ giữ trạng thái Pending. Đơn còn `hold_discount` không vào hàng CS vì hàng CS đã lọc theo cả hai cờ (`OrderOperationServiceImpl:65`, `RxOrderServiceImpl:402`, `LabOrderServiceImpl:996`), nên không cần sửa thêm.

**Test** (`./mvnw test`: 114 test, 0 lỗi):
- `CreditReleaseHeldOrdersTest` (mới, 6 case):
  - thanh toán 3tr thì gỡ cả 2 đơn;
  - thanh toán 0,5tr thì gỡ đơn cũ rồi dừng (10,5 không < 10);
  - đơn cũ nhất không vừa (6 + 4 = 10, không < 10) thì không gỡ đơn sau, dù đơn sau nhỏ hơn;
  - đơn có cả hold_discount: gỡ hold_credit, giữ hold_discount và Pending;
  - credit request chuyển CLOSED, `decided_by` NULL, có note;
  - không có đơn hold thì không tính.
- `PaymentRequestServiceImplTest.overpaymentConfirmsOnceAndKeepsTheUnallocatedAmount`: thêm kiểm tra `releasedOrderCodes` và thứ tự flush phân bổ trước, gỡ hold sau.

**FE (đã sửa sau khi người dùng đồng ý):**
- `frontend/src/types/finance.ts`: `PaymentRequestResponse.releasedOrderCodes?: string[] | null`.
- `frontend/src/domains/finance/components/ReconcilePaymentDialogs.tsx`: `onSuccess` ghép MSG-AC-27 (`reconcile.confirmed`) với MSG-AC-42 (`reconcile.heldOrdersReleased`, danh sách mã đơn) khi có đơn được gỡ.
- `frontend/src/locales/{en,vi}/finance.json`: thêm key `reconcile.heldOrdersReleased`. FE không có file message chung; message theo namespace i18n `finance`, cạnh `reconcile.confirmed`.
- `frontend/src/services/mock/mockDealerFinance.ts`: `confirmPayment` gọi `releaseHeldOrders` (cùng thuật toán với BE) và trả `releasedOrderCodes`. Mock của `updateCreditTerms` / duyệt RAISE_LIMIT chưa gỡ tự động (ngoài 3 chỗ đã duyệt).
- Kiểm tra: `npm run typecheck` sạch, `npm run lint` sạch, `npm test` 71/71.
- **TODO(CHECK):** nội dung MSG-AC-42 là câu tạm (en: "Back within the credit limit: {{codes}} released from On Hold – Credit."). Report 3 v1.7 chưa có trên đĩa, repo cũng chưa có nội dung MSG-AC-42; khi có thì thay đúng nguyên văn.

**JOB-05:** không tạo job. Theo GBR-AC-16, việc gỡ chỉ chạy sau khi xác nhận thanh toán và khi tăng hạn mức (UC-AC-03, UC-AC-07).

## Khác docs/business

| Chỗ | docs/business | Theo (Report 3 v1.7 / spec) |
|---|---|---|
| `04-accountant.md:517` | Đại lý về trong hạn mức mà còn đơn bị giữ thì **báo**. | **Tự gỡ** theo GBR-AC-16 (đã sửa doc). |
| `04-accountant.md:538` (UC-AC-10 Step 8.1) | "Dealer back within the credit limit": hiện MSG-AC-29, đơn giữ vẫn chờ quyết định ở Credit Requests. | "Held orders released": tự gỡ, hiện MSG-AC-42 cùng MSG-AC-27 (theo spec trích Report 3; đã sửa doc). |

## Ghi chú

- **Đối chiếu Report 3 chưa làm được:** `docs/report4/Report3_v1.7.txt` vẫn chưa có trên đĩa (26/11 01:20). File `Report3_Software Requirement Specification.docx` trong `1_SEP490/` là template trống (15/9), không phải v1.7. Thuật toán Mục A theo phần trích GBR-AC-16 / GBR-AC-03 / GBR-CM-20 trong spec. Còn chờ đối chiếu: GBR-AC-16, GBR-AC-08, UC-AC-10 Step 8.1, UC-AC-03, UC-AC-07, nguyên văn MSG-AC-42.
