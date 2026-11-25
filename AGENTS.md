# IPOMS: hướng dẫn chung cho mọi công cụ (Claude Code, Copilot, Cursor, Codex…)

- Stack: Spring Boot 3.3 / Java 21 (`backend/`, package `vn.ipoms`; đúng `backend/pom.xml` của develop: Boot 3.3.4, Java 21) + React 19 / TypeScript / Vite (`frontend/`).
- Quy ước đầy đủ (cấu trúc domains / roles, giao diện, API, lỗi, trạng thái, data scope, tài liệu nghiệp vụ): [docs/conventions.md](docs/conventions.md).
- Chạy: `cd frontend && npm run dev:mock` (toàn mock) hoặc `npm run dev` (BE thật ở `:8080`); `cd backend && ./mvnw spring-boot:run`.
- Kiểm tra trước commit: `cd frontend && npm run typecheck && npm run lint && npm test && npm run build`; `cd backend && ./mvnw test`.
- Nghiệp vụ: đọc `docs/business/00-quyet-dinh-moi-nhat.md` trước; chưa chốt thì `// PENDING`, không có nguồn thì `TODO(CHECK)`.
- Việc đang mở và phần BE còn thiếu theo role / UC: `docs/viec-can-lam-*.md`, `docs/be-missing-*.md`, `docs/be-missing-for-review.md`. Đọc trước khi làm phần liên quan.

## Nối API (rút gọn)

1. BE thiết kế API. Type FE và api-examples chỉ cho biết màn hình đang cần dữ liệu gì (tham khảo). Khi BE xong endpoint: FE sửa types/api + mapper theo DTO BE, không sửa component; tắt mock domain đó.
2. Mỗi endpoint một hàm trong `frontend/src/domains/<domain>/api`, trên hàm có dòng trạng thái `// METHOD /api/v1/... | KHỚP BE | BE THIẾU FIELD: … | BE-MISSING | UC`.
3. Lệch với BE: FE sửa type + mapper (`domains/<domain>/mappers`), không sửa component. Enum theo enum Java, nhãn qua i18n.
4. Mock theo domain: `VITE_MOCK_DOMAINS` (xem `frontend/.env.example`); nối xong domain nào thì tắt mock domain đó.
5. Lỗi theo `ErrorCode` của BE (tên enum); ngày giờ VN không offset, DATE `yyyy-MM-dd`; tiền số nguyên VND; bảng có `version` → 409 `OPTIMISTIC_LOCK`.

Chi tiết và quy trình: [docs/api-wiring-guide.md](docs/api-wiring-guide.md). Prompt dùng được với mọi AI:
[docs/prompts/wire-api.md](docs/prompts/wire-api.md), [docs/prompts/check-contract.md](docs/prompts/check-contract.md).
