# IPOMS – hướng dẫn cho AI assistant

Spring Boot 3.5 / Java 25 (`backend/`, package `vn.ipoms`) + React 19 / TypeScript / Vite (`frontend/`).

Đọc trước khi code: [docs/project-structure.md](docs/project-structure.md) (cấu trúc package FE/BE, quy ước entity, quy ước REST).

@AGENTS.md

## Cấu trúc frontend: `domains/` + `roles/`

- `frontend/src/domains/<module>/`: nghiệp vụ dùng chung, tên khớp module backend (`order`, `production`, `quality`…).
  Chứa `api/`, `hooks/`, luật nghiệp vụ, component và màn hình dùng chung. Domain không biết role nào dùng mình,
  không import domain khác.
- `frontend/src/roles/<role>/`: màn hình của từng role. `routes.ts` khai báo màn hình, menu, trang chủ; quyền vào URL
  sinh từ đây. `pages/`, `components/` chỉ ghép giao diện từ domain. Role không import role khác.
- Quy tắc đặt file: có luật nghiệp vụ, gọi API, hoặc ≥ 2 role dùng → `domains/`; chỉ ghép giao diện cho 1 role → `roles/<role>/`.
- Chiều import được `npm run lint` kiểm tra: `app → layouts → roles → domains → (components, hooks, services, types, utils, constants)`.
- Chi tiết: [frontend/README.md](frontend/README.md), [roles/README.md](frontend/src/roles/README.md), [domains/README.md](frontend/src/domains/README.md).

## Bắt buộc khi làm API (BE endpoint hoặc FE hàm gọi API)

1. Trước khi viết code, đọc [docs/api-catalog.md](docs/api-catalog.md) và tìm trong
   `backend/src/main/java/vn/ipoms/{controller,service,repository}` và `frontend/src/domains/*/api`
   xem đã có endpoint / service method / hàm API làm việc tương tự chưa.
2. Báo cho người dùng danh sách API liên quan đã có và đề xuất: **dùng lại**, **mở rộng**
   (thêm query param vào Filter, thêm field vào Response DTO) hay **tạo mới** (kèm lý do). Chờ xác nhận nếu đề xuất tạo mới.
3. Không tạo endpoint chỉ khác cách lọc (`/by-dealer/{id}`, `/pending`...), không tạo file `xxxApi.ts` thứ hai cho cùng resource,
   không chép logic của service đã có. Hàm gọi API chỉ nằm trong `domains/<module>/api/`, không đặt trong `roles/`.
4. Thêm/cập nhật dòng tương ứng trong `docs/api-catalog.md` cho mọi endpoint mới hoặc thay đổi.

## Xử lý lỗi

Theo [docs/error-handling.md](docs/error-handling.md): ném `AppException(ErrorCode, args...)`, message chỉ nằm trong
`backend/src/main/resources/messages.properties` (key = mã MSG trong SRS = `ErrorCode.code`), không viết message trong code.

## Mã nghiệp vụ

Theo [docs/code-rules.md](docs/code-rules.md): server sinh mã qua bảng chung `code_sequence` (enum `CodeType`),
không tạo bảng đếm riêng, không viết tiền tố cứng trong service.

## Trạng thái (`order_status`, `request_status`, `process_status`, `qc_status`...)

Bảng trạng thái là danh mục **cố định**, không phải dữ liệu admin tự quản lý.

1. Id cố định, chèn bằng **file seed** (SQL). Code tham chiếu qua hằng số trong `entity/enums` (ví dụ
   `OrderStatusCode.DRAFT`), không viết số id trực tiếp, không tra theo `name_status`.
2. **Không** nhận `statusId` từ FE để lưu thẳng. Mỗi lần đổi trạng thái là một endpoint hành động
   (`POST /rx-orders/{id}/submit`, `/approve`, `/cancel`...): server kiểm tra trạng thái hiện tại, quyền,
   điều kiện nghiệp vụ rồi **tự gán** trạng thái mới. Lý do: chặn việc gửi id tuỳ ý để nhảy cóc trạng thái.
3. FE chỉ đọc danh sách trạng thái qua API danh mục (`GET /catalog/order-statuses`) để hiển thị và lọc;
   `statusIds` chỉ dùng làm điều kiện lọc của API danh sách.
4. Đổi tên hiển thị: sửa `name_status` trong file seed. Thêm trạng thái mới: dev thêm dòng seed + hằng số
   + luật chuyển trạng thái. Không làm API thêm/sửa/xoá trạng thái.

## Phạm vi dữ liệu (data scope)

Lấy từ `SecurityUtils`, áp trong service: Branch (`getCurrentBranchScope()` có giá trị) chỉ thấy chi nhánh mình;
Head Office (`getCurrentDealerScope()` có giá trị, branch rỗng) thấy mọi chi nhánh của đại lý; Sales thấy các đại lý
đang được giao (`employee_has_dealer.end_time is null`); nhân viên nhà máy không giới hạn theo đại lý.

## Kiểm tra

- Backend: `cd backend && ./mvnw test` (H2, tạo lại toàn bộ bảng từ entity).
- Frontend: `cd frontend && npm run typecheck && npm run lint`.
## Tài liệu nghiệp vụ
- Nghiệp vụ nằm trong docs/business/. Luôn đọc docs/business/00-quyet-dinh-moi-nhat.md trước, rồi chỉ đọc file của role đang làm (01-lab-leader, 02-qc, 03-worker, 04-accountant, 05-director, 06-cs, 07-dealer-branch). Trạng thái và luật dùng chung ở 08-luong-trang-thai-luat-chung.md.
- Khi mâu thuẫn: file 00 > ghi chú ⚠ đầu mỗi UC > nội dung spec trích từ Report 3.
- Mục ghi "CHƯA BIẾT" hoặc [Nhóm]: không tự viết logic cứng; đưa vào file policy / cờ cấu hình và để comment "// PENDING".