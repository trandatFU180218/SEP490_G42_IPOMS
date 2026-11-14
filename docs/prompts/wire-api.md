# Prompt: nối API thật cho một domain

Thay `<DOMAIN>` bằng resource cần nối (tên thư mục trong `frontend/src/domains`, vd `dealer`). Dán toàn bộ phần dưới
vào AI bạn dùng. Đọc hoặc đính kèm các file:

- `docs/api-wiring-guide.md` (quy trình, quy ước lỗi / ngày giờ / tiền / version / phân trang)
- `docs/fe-be-mapping.md` (trạng thái từng hàm)
- `docs/api-examples/<DOMAIN>.md` (ví dụ JSON, mã lỗi)
- `docs/be-missing-for-review.md` (field / endpoint BE còn thiếu)
- `frontend/src/domains/<DOMAIN>/api/*.ts` (hàm service, dòng trạng thái trên mỗi hàm)
- `frontend/src/types/api/index.ts`, `frontend/src/types/api/<DOMAIN>.ts` (nếu có), `frontend/src/types/<DOMAIN>.ts`
- `frontend/src/domains/<DOMAIN>/mappers/*.ts` (nếu có)
- `frontend/src/services/mockDomains.ts`, `frontend/.env.example`
- `backend/src/main/java/vn/ipoms/controller/<DOMAIN>/`, `backend/src/main/java/vn/ipoms/dto/`, `backend/src/main/java/vn/ipoms/entity/enums/`,
  `backend/src/main/java/vn/ipoms/exception/ErrorCode.java`

---

Bạn là dev nối API thật của backend IPOMS vào frontend cho domain `<DOMAIN>`. Làm đúng thứ tự, không bỏ bước:

1. So sánh. Với mỗi hàm service trong `frontend/src/domains/<DOMAIN>/api`, đối chiếu với controller / DTO / Filter / enum /
   `ErrorCode` của backend. Lập bảng: hàm FE | method + path FE → BE | field khớp | field lệch (tên, kiểu, nullable) |
   field BE thiếu mà FE giữ | enum lệch | mã lỗi lệch | đề xuất (sửa BE theo hợp đồng / sửa type + mapper FE).
2. DỪNG. Gửi bảng cho người dùng duyệt. Không sửa code trước khi được trả lời.
3. Sửa đúng phía đã được chốt:
   - Phía BE: theo hợp đồng `frontend/src/types/api` và `docs/api-examples/<DOMAIN>.md`.
   - Phía FE: chỉ sửa `frontend/src/types/api/<DOMAIN>.ts` (hoặc `types/<DOMAIN>.ts`) và mapper. Không sửa component, hook
     màn hình, i18n trừ khi được yêu cầu.
   - Không đổi tên field / enum / path của hợp đồng khi chưa được đồng ý.
4. Tắt mock domain `<DOMAIN>`: bỏ khỏi `VITE_MOCK_DOMAINS` trong `frontend/.env.local`.
5. Chạy `cd frontend && npm run typecheck && npm run lint && npm test && npm run build` và (nếu sửa BE) `cd backend && ./mvnw test`.
   Báo nguyên văn lỗi nếu có.
6. Cập nhật:
   - dòng trạng thái trên từng hàm (`// METHOD /api/v1/... | KHỚP BE | BE THIẾU FIELD: a,b | BE-MISSING | UC/GBR`);
   - `docs/fe-be-mapping.md`, `docs/api-catalog.md`, `docs/be-missing-for-review.md`.
7. Báo lại:
   - các hàm đã KHỚP;
   - chỗ còn lệch và lý do;
   - danh sách màn hình cần test tay theo từng role (lấy role từ UC ở cột Nguồn), gồm cả role không có quyền
     (mong đợi 403 / 404).
