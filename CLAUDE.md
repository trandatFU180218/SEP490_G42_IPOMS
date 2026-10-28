# IPOMS – hướng dẫn cho AI assistant

Spring Boot 3.3 / Java 21 (`backend/`, package `vn.ipoms`) + React 19 / TypeScript / Vite (`frontend/`).

Đọc trước khi code: [docs/project-structure.md](docs/project-structure.md) (cấu trúc package FE/BE, quy ước entity, quy ước REST).

## Bắt buộc khi làm API (BE endpoint hoặc FE hàm gọi API)

1. Trước khi viết code, đọc [docs/api-catalog.md](docs/api-catalog.md) và tìm trong
   `backend/src/main/java/vn/ipoms/{controller,service,repository}` và `frontend/src/features/*/api`
   xem đã có endpoint / service method / hàm API làm việc tương tự chưa.
2. Báo cho người dùng danh sách API liên quan đã có và đề xuất: **dùng lại**, **mở rộng**
   (thêm query param vào Filter, thêm field vào Response DTO) hay **tạo mới** (kèm lý do). Chờ xác nhận nếu đề xuất tạo mới.
3. Không tạo endpoint chỉ khác cách lọc (`/by-dealer/{id}`, `/pending`...), không tạo file `xxxApi.ts` thứ hai cho cùng resource,
   không chép logic của service đã có.
4. Thêm/cập nhật dòng tương ứng trong `docs/api-catalog.md` cho mọi endpoint mới hoặc thay đổi.

## Kiểm tra

- Backend: `cd backend && ./mvnw test` (H2, tạo lại toàn bộ bảng từ entity).
- Frontend: `cd frontend && npm run typecheck && npm run lint`.
