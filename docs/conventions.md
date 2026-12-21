# Quy ước chung của dự án IPOMS

Chuyển từ `CLAUDE.md` / `AGENTS.md` (14/11/2026) để mọi công cụ dùng chung; `AGENTS.md` tóm tắt và trỏ về đây.
Nối API: [api-wiring-guide.md](api-wiring-guide.md).

## Cấu trúc frontend: `domains/` + `roles/`

- `frontend/src/domains/<module>/`: nghiệp vụ dùng chung, tên khớp module backend (`order`, `production`, `quality`…).
  Chứa `api/`, `hooks/`, `mappers/`, luật nghiệp vụ, component và màn hình dùng chung. Domain không biết role nào dùng mình,
  không import domain khác, **trừ lớp `api`** (`@/domains/<khác>/api/*`, mỗi endpoint một hàm).
- `frontend/src/roles/<role>/`: màn hình của từng role. `routes.ts` khai báo màn hình, menu, trang chủ; quyền vào URL
  sinh từ đây (`alsoFor` cho role dùng chung module, vd BRANCH dùng màn dealer). `pages/`, `components/` chỉ ghép giao diện
  từ domain. Role không import role khác.
- Quy tắc đặt file: có luật nghiệp vụ, gọi API, hoặc ≥ 2 role dùng → `domains/`; chỉ ghép giao diện cho 1 role → `roles/<role>/`.
- Chiều import được `npm run lint` kiểm tra: `app → layouts → roles → domains → (components, hooks, services, types, utils, constants)`.
- Chi tiết: [frontend/README.md](../frontend/README.md), [roles/README.md](../frontend/src/roles/README.md),
  [domains/README.md](../frontend/src/domains/README.md), cấu trúc package FE/BE: [project-structure.md](project-structure.md).

## Giao diện frontend

Áp dụng cho mọi nhiệm vụ thiết kế, tạo, sửa hoặc review màn hình, kể cả màn chưa triển khai.

1. Đọc [README frontend](../frontend/README.md) để nắm kiến trúc, quy ước UI và các thành phần dùng chung.
2. Áp dụng **thiết kế hiện hành** cho mọi màn:
   - Giao diện tham chiếu "IPOMS Control Center" trong [reference.css](../frontend/src/styles/reference.css), cùng mục
     "Quy chuẩn giao diện chung" của README frontend.
   - Cụ thể: Manrope; khối trắng viền xám bo 9px; nút chính, link và mục chọn cùng xanh `#0369a1`; bảng tiêu đề in hoa;
     thanh lọc gộp với bảng; form RX 4 bước; chữ đạt tương phản 4.5:1; không gạch dài; chuyển động animate-ui.
   - Dùng component chung (`PageHeader`, `Section`, `StatStrip`, `FilterBar`, `FilterSelect`, `DataTable`, `Pagination`,
     `DateInput`); không tự tô màu hay cỡ chữ trong màn.
   - Header Dealer và sidebar giữ kiểu của IPOMS.
   - Kiểm tra màn thật với BE chạy ở máy (`npm run dev`, BE `:8080`).
3. Đọc README của role hoặc domain liên quan và kiểm tra màn hình, layout hoặc component hiện có trước khi triển khai.

## Bắt buộc khi làm API (BE endpoint hoặc FE hàm gọi API)

1. Trước khi viết code, đọc [api-catalog.md](api-catalog.md) và tìm trong
   `backend/src/main/java/vn/ipoms/{controller,service,repository}` và `frontend/src/domains/*/api`
   xem đã có endpoint / service method / hàm API làm việc tương tự chưa.
2. Báo danh sách API liên quan đã có và đề xuất một trong ba hướng:
   - **dùng lại**;
   - **mở rộng** (thêm query param vào Filter, thêm field vào Response DTO);
   - **tạo mới** (kèm lý do; chờ xác nhận).
3. Không tạo endpoint chỉ khác cách lọc (`/by-dealer/{id}`, `/pending`...), không tạo hàm FE thứ hai cho cùng endpoint,
   không chép logic của service đã có. Hàm gọi API chỉ nằm trong `domains/<module>/api/`, không đặt trong `roles/`.
4. Thêm/cập nhật dòng tương ứng trong `api-catalog.md` cho mọi endpoint mới hoặc thay đổi, và dòng trạng thái trên hàm FE
   ([api-wiring-guide.md](api-wiring-guide.md) § 5).

## Xử lý lỗi

Theo [error-handling.md](error-handling.md):
- BE ném `AppException(ErrorCode, args...)`; message chỉ nằm trong `backend/src/main/resources/messages.properties`
  (key = mã MSG trong SRS = `ErrorCode.code`), không viết message trong code.
- FE: xem [api-wiring-guide.md](api-wiring-guide.md) § 6 Lỗi.

## Trình bày code Java

Áp dụng cho code mới và khi sửa class đang có; không sửa hàng loạt module khác chỉ để đổi trình bày.

1. Dòng tối đa **120 ký tự** (trừ chuỗi SQL và dòng `import`).
2. `if`, `else`, `for`, `while` luôn có `{}`, kể cả khi thân chỉ có một lệnh.
3. Trong method, các bước cách nhau một dòng trống. Method làm nhiều bước thì tách thành method nhỏ có tên rõ nghĩa.
4. Không dùng static import trong `src/main`: gọi `TênClass.method(...)` để thấy method đến từ đâu.
5. Hằng số (`static final`) đặt đầu class, trước field và constructor; không khai báo xen giữa các method.
6. Tham số đặt tên đầy đủ (`filter`, không phải `f`); biến một chữ cái chỉ dùng trong lambda ngắn.

## Mã nghiệp vụ

Theo [code-rules.md](code-rules.md): server sinh mã qua bảng chung `code_sequence` (enum `CodeType`),
không tạo bảng đếm riêng, không viết tiền tố cứng trong service.

## Trạng thái (`order_status`, `request_status`, `process_status`, `qc_status`...)

Bảng trạng thái là danh mục **cố định**, không phải dữ liệu admin tự quản lý.

1. Id cố định, chèn bằng **file seed** (SQL). Code tham chiếu qua hằng số trong `entity/enums` (ví dụ
   `OrderStatusCode.DRAFT`), không viết số id trực tiếp, không tra theo `name_status`. FE: bảng mã → id duy nhất ở
   `frontend/src/constants/orderRules.ts` (`ORDER_STATUS_ID`).
2. **Không** nhận `statusId` từ FE để lưu thẳng.
   - Mỗi lần đổi trạng thái là một endpoint hành động (`POST /rx-orders/{id}/submit`, `/approve`, `/cancel`...).
   - Server kiểm tra trạng thái hiện tại, quyền, điều kiện nghiệp vụ rồi **tự gán** trạng thái mới.
   - Lý do: chặn việc gửi id tuỳ ý để nhảy cóc trạng thái.
3. FE chỉ đọc danh sách trạng thái qua API danh mục (`GET /catalog/order-statuses`) để hiển thị và lọc;
   `statusIds` chỉ dùng làm điều kiện lọc của API danh sách.
4. Đổi tên hiển thị: sửa `name_status` trong file seed. Thêm trạng thái mới: dev thêm dòng seed + hằng số
   + luật chuyển trạng thái. Không làm API thêm/sửa/xoá trạng thái.

## Phạm vi dữ liệu (data scope)

Lấy từ `SecurityUtils`, áp trong service:
- Branch (`getCurrentBranchScope()` có giá trị): chỉ thấy chi nhánh mình.
- Head Office (`getCurrentDealerScope()` có giá trị, branch rỗng): thấy mọi chi nhánh của đại lý.
- Sales: thấy các đại lý đang được giao (`employee_has_dealer.end_time is null`).
- Nhân viên nhà máy: không giới hạn theo đại lý.
- Bản ghi ngoài phạm vi trả 404 `RESOURCE_NOT_FOUND` như không tồn tại.

## Tài liệu nghiệp vụ

- Nghiệp vụ nằm trong `docs/business/`.
  - Luôn đọc `00-quyet-dinh-moi-nhat.md` trước.
  - Sau đó chỉ đọc file của role đang làm (01-lab-leader, 02-qc, 03-worker, 04-accountant, 05-director, 06-cs,
    07-dealer-branch).
  - Trạng thái và luật dùng chung ở `08-luong-trang-thai-luat-chung.md`.
- Khi mâu thuẫn: file 00 > ghi chú ⚠ đầu mỗi UC > nội dung spec trích từ Report 3.
- Mục ghi "CHƯA BIẾT" hoặc [Nhóm]: không tự viết logic cứng; đưa vào file policy / cờ cấu hình và để comment "// PENDING".
- Field / hàm FE không có nguồn nghiệp vụ: không xoá, gắn `TODO(CHECK)`.

## Kiểm tra

- Backend: `cd backend && ./mvnw test` (H2, tạo lại toàn bộ bảng từ entity; riêng test report chạy trên MySQL 8.4 bằng Testcontainers nên **phải bật Docker**, không có Docker thì test fail).
- Frontend: `cd frontend && npm run typecheck && npm run lint && npm test && npm run build`.
