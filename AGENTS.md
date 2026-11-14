# IPOMS: hướng dẫn chung cho mọi công cụ (Claude Code, Copilot, Cursor, Codex…)

- Stack: Spring Boot (`backend/`, package `vn.ipoms`; phiên bản Java / Boot theo `backend/pom.xml`) + React 19 / TypeScript / Vite (`frontend/`).
- Quy ước đầy đủ (cấu trúc domains / roles, giao diện, API, lỗi, trạng thái, data scope, tài liệu nghiệp vụ): [docs/conventions.md](docs/conventions.md).
- Chạy: `cd frontend && npm run dev:mock` (toàn mock) hoặc `npm run dev` (BE thật ở `:8080`); `cd backend && ./mvnw spring-boot:run`.
- Kiểm tra trước commit: `cd frontend && npm run typecheck && npm run lint && npm test && npm run build`; `cd backend && ./mvnw test`.
- Nghiệp vụ: đọc `docs/business/00-quyet-dinh-moi-nhat.md` trước; chưa chốt thì `// PENDING`, không có nguồn thì `TODO(CHECK)`.

## Nối API (rút gọn)

1. Hợp đồng = `frontend/src/types/api` + `docs/api-examples/<domain>.md`. Đổi field / enum / path thì sửa hợp đồng trước, báo FE.
2. Mỗi endpoint một hàm trong `frontend/src/domains/<domain>/api`, trên hàm có dòng trạng thái `// METHOD /api/v1/... | KHỚP BE | BE THIẾU FIELD: … | BE-MISSING | UC`.
3. Lệch shape: sửa type + mapper (`domains/<domain>/mappers`), không sửa component. Enum theo enum Java, nhãn qua i18n.
4. Mock theo domain: `VITE_MOCK_DOMAINS` (xem `frontend/.env.example`); nối xong domain nào thì tắt mock domain đó.
5. Lỗi theo `ErrorCode` của BE (tên enum); ngày giờ VN không offset, DATE `yyyy-MM-dd`; tiền số nguyên VND; bảng có `version` → 409 `OPTIMISTIC_LOCK`.

Chi tiết và quy trình: [docs/api-wiring-guide.md](docs/api-wiring-guide.md). Prompt dùng được với mọi AI:
[docs/prompts/wire-api.md](docs/prompts/wire-api.md), [docs/prompts/check-contract.md](docs/prompts/check-contract.md).
