# Hướng dẫn nối API thật vào frontend

Dành cho người nối endpoint thật của BE vào FE, bằng bất kỳ công cụ nào. **BE thiết kế API. Type FE và api-examples chỉ cho biết màn hình đang cần dữ liệu gì (tham khảo). Khi BE xong endpoint: FE sửa types/api + mapper theo DTO BE, không sửa component; tắt mock domain đó.**

Đây là tài liệu gốc; các file khác
(`AGENTS.md`, prompt trong `docs/prompts/`, `CLAUDE.md`, `.github/copilot-instructions.md`) chỉ trỏ về đây.

Đọc nhanh:
- Trạng thái từng hàm: [fe-be-mapping.md](fe-be-mapping.md).
- Ví dụ JSON từng endpoint: [api-examples/](api-examples/README.md).
- Gợi ý cho BE (dữ liệu màn hình FE cần): [be-missing-for-review.md](be-missing-for-review.md).
- Danh sách endpoint và ghi chú nghiệp vụ: [api-catalog.md](api-catalog.md).

## 1. Cấu trúc phía FE

| Ở đâu | Là gì |
|---|---|
| `frontend/src/services/apiClient.ts` | Axios duy nhất: base `/api/v1`, gắn token, bóc `ApiResponse.data`, chuẩn hoá lỗi thành `ApiError`, chọn mock / BE theo domain |
| `frontend/src/domains/<domain>/api/*.ts` | **Mỗi endpoint đúng 1 hàm.** Trên mỗi hàm có 1 dòng trạng thái (mục 5). Component / hook / role không gọi `http`, axios, fetch |
| `frontend/src/types/api/` | Type FE đang dùng (tham khảo, BE là chuẩn). `common.ts`: `ApiResponse`, `PageResponse`, `ErrorResponse`. `<domain>.ts`: DTO đã viết theo BE develop. `index.ts` re-export cả type cũ ở `types/<domain>.ts`, nên `@/types/api` có mọi DTO |
| `frontend/src/domains/<domain>/mappers/*.ts` | DTO → shape màn hình cần (vd `orderMapper.ts`, `catalogMapper.ts`, `dealerMapper.ts`). BE đổi DTO thì chỉ sửa type + mapper, **không sửa component** |
| `frontend/src/domains/<domain>/constants/<domain>Enums.ts` | Giá trị enum đúng enum Java (`vn.ipoms.entity.enums`); nhãn hiển thị qua i18n (`locales/<lang>/*.json`) |
| `frontend/src/services/mock/` | Mock trong trình duyệt, trả đúng shape DTO và bọc `ApiResponse` / `PageResponse` / `ErrorResponse` như BE |
| `frontend/src/services/mockDomains.ts` | Bảng path → domain dùng để bật / tắt mock theo domain |

Domain không import domain khác, **trừ lớp `api`**: domain được gọi `@/domains/<khác>/api/*`. Ví dụ form đơn gọi
`catalogApi`, `dealerApi`; màn Lab gọi `orderApi.getOrders` rồi đi qua mapper. Lint chặn mọi import khác giữa các domain.

## 2. Bật / tắt mock theo domain

Tên domain là tên thư mục trong `frontend/src/domains`: `auth, account, catalog, dealer, finance, order, production,
quality, report, warranty`. Muốn biết một path thuộc domain nào, xem `services/mockDomains.ts`.

| Cách chạy | Kết quả |
|---|---|
| `npm run dev:mock` | Mọi domain chạy mock (đăng nhập mock, tài khoản trong `src/data/mock-data.json`) |
| `npm run dev` | Không mock: mọi request đi BE qua proxy `/api` → `http://localhost:8080` |
| `npm run dev` + `.env.local` có `VITE_MOCK_DOMAINS=order,production,quality,warranty,finance,account,report` | Đăng nhập, dealer, catalog đi BE thật; các domain liệt kê vẫn chạy mock |
| `npm run dev:mock` + `VITE_MOCK_DOMAINS=dealer` | Chỉ dealer chạy mock, còn lại gọi BE (đăng nhập phải là BE thật, nên không nên để `auth` ngoài danh sách) |

- Khi `auth` không mock (đăng nhập BE thật), các domain còn mock dùng user đã lưu sau đăng nhập (`roles`, `dealerId`,
  `branchId`, `employeeId`) làm người gọi.
- Bản build production không chứa mock.
- Nối xong domain nào thì bỏ domain đó khỏi `VITE_MOCK_DOMAINS`.

## 3. Ai quyết định API

- **BE (trenpt) quyết định** endpoint, path, DTO, enum, mã lỗi. FE đổi theo BE khi BE làm xong.
- Type trong `frontend/src/types/api` và ví dụ trong `docs/api-examples/<domain>.md` chỉ cho biết màn hình đang cần dữ liệu gì
  (tham khảo), **không phải hợp đồng**. Tên field / path trong đó là tên FE đang dùng.
- Khi BE xong một endpoint: FE sửa `types/api/<domain>.ts` + mapper theo DTO BE, không sửa component; tắt mock domain đó.
- Field ghi **"FE keeps" / BE THIẾU FIELD** là dữ liệu màn hình cần, có nguồn UC / GBR / DB V11. Nếu DTO BE không có mà màn
  bắt buộc cần: báo BE (gợi ý ở [be-missing-for-review.md](be-missing-for-review.md) § A), FE không tự bịa dữ liệu.
- **DB:**
  - Develop chưa có file SQL V11.2; `docker/init-db` chỉ là khung.
  - Entity JPA của develop khớp `docs/db/Migrate_V11.sql`, chỉ khác bảng `order_code_sequence` thành `code_sequence`
    (`code_type`).
  - Các cột sinh tự động (`*_key`, `current_flag`, `mandatory_flag`) không map vào entity.

## 4. Quy trình nối một endpoint

1. **Đọc BE**: controller, DTO request / response, Filter, enum, `ErrorCode` của endpoint đó.
2. **So với FE**:
   - hàm trong `domains/<domain>/api` (dòng trạng thái), type ở `types/api`, ví dụ ở `api-examples/<domain>.md`;
   - ghi các chỗ lệch: path, tên field, kiểu, enum, query param, mã lỗi, có / không phân trang.
3. **Xử lý lệch** (một hướng): FE sửa `types/api/<domain>.ts` + mapper theo DTO BE. Không sửa component; component chỉ thấy
   view model. BE thiếu dữ liệu mà màn hình bắt buộc cần (có nguồn UC) → báo BE, không tự bịa.
4. **Tắt mock** domain đó: bỏ khỏi `VITE_MOCK_DOMAINS`.
5. **Test màn hình theo từng role** dùng endpoint (cột Nguồn trong `fe-be-mapping.md` cho biết UC → role). Chạy
   `cd frontend && npm run typecheck && npm run lint && npm test && npm run build`.
6. **Cập nhật trạng thái**:
   - sửa dòng comment trên hàm (`KHỚP BE` / `BE THIẾU FIELD: a,b` / `BE-MISSING`);
   - sinh lại `fe-be-mapping.md` (hoặc sửa tay dòng tương ứng);
   - cập nhật `api-catalog.md` và `be-missing-for-review.md`.

Prompt dùng được với mọi AI: [prompts/wire-api.md](prompts/wire-api.md), [prompts/check-contract.md](prompts/check-contract.md).

## 5. Dòng trạng thái trên hàm service

```ts
// GET /api/v1/dealers/me | BE THIẾU FIELD: salesName,address | UC-DE-01, GBR-CM-11
getMyDealer: () => http.get<DealerResponse>('/dealers/me'),
```

- Trạng thái:
  - `KHỚP BE`;
  - `BE THIẾU FIELD: <field FE giữ>` (endpoint có, DTO thiếu field);
  - `BE-MISSING` (chưa có endpoint, FE đang chạy mock).
- Nguồn: UC / GBR / DR của Report 3 hoặc file 00. "(theo resource)" nghĩa là lấy từ dòng khác của cùng resource.
  Không có thì ghi "chưa tìm thấy nguồn".

## 6. Quy ước

### Wrapper

- Thành công: `ApiResponse<T>` = `{ success: true, message?, data, timestamp }`. Hàm FE trả `data`.
- Danh sách phân trang: `PageResponse<T>` = `{ content, page, size, totalElements, totalPages, last }`.
- Lỗi: `ErrorResponse` = `{ success: false, timestamp, status, code, message, path, errors?: [{ field, message }] }`.
  `code` là **tên** enum `ErrorCode` (vd `RESOURCE_NOT_FOUND`), không phải mã MSG.

### Filter và phân trang

- Query param phẳng; `page` tính từ 0, `size`, `sort=field,asc|desc` (Spring `Pageable`).
- Danh sách mã gửi dạng `a,b,c` (vd `statusCodes=PENDING,RETURNED`).
- BE lọc trạng thái đơn bằng id (`RxOrderFilter.statusIds`): đổi qua `ORDER_STATUS_ID` / `orderStatusIds()` trong
  `constants/orderRules.ts`. Đây là chỗ duy nhất biết id, id = seed V11 = `OrderStatusCode`.
- Catalog (16/11): form đơn gọi path của BE (`/lens-products`, `/additional-services`); bản Admin / tra cứu giữ path FE
  `/catalog/lens-products`, `/catalog/additional-services` (hàm `*Admin`, BE-MISSING). `/catalog/technical-limits`: không filter → form
  đơn, `admin=true` → bản Admin (BE-MISSING).

### Lỗi (FE xử lý tập trung trong `apiClient`)

Màn hình gọi `useApiErrorMessage()(error)` để lấy một câu thông báo:
1. Nếu `code` có câu dịch thì dùng câu đó.
2. Nếu không, dùng câu theo HTTP status.
3. Nếu vẫn không có, dùng `message` của BE.

Lỗi theo ô form: `error.fieldError('email')`, hoặc hook `useFieldErrors(error)`, đọc từ `errors[]`.

| HTTP | Mã BE (`ErrorCode`) | Câu FE (vi) |
|---|---|---|
| 400 | `VALIDATION_FAILED` (+ `errors[]`) | Vui lòng kiểm tra lại thông tin đã nhập. (từng ô hiện `errors[].message`) |
| 400 | `BAD_REQUEST` | Yêu cầu không hợp lệ. Vui lòng kiểm tra lại thông tin. |
| 400 | `EXCEL_PROCESSING_ERROR` | Không đọc được file Excel. Kiểm tra định dạng rồi thử lại. |
| 401 | `UNAUTHORIZED`, `INVALID_TOKEN` | Phiên đăng nhập đã hết hạn / không hợp lệ. Vui lòng đăng nhập lại. (FE tự đăng xuất) |
| 401 | `INVALID_CREDENTIALS` | Thông tin đăng nhập không chính xác. |
| 403 | `FORBIDDEN` | Bạn không có quyền thực hiện thao tác này. |
| 404 | `RESOURCE_NOT_FOUND` | Dữ liệu không tồn tại hoặc bạn không có quyền truy cập. (cũng dùng cho bản ghi ngoài phạm vi dữ liệu) |
| 409 | `DUPLICATE_RESOURCE` (+ `errors[{field}]`) | Giá trị này đã tồn tại trong hệ thống. |
| 409 | `OPTIMISTIC_LOCK` và mọi 409 chưa có câu riêng | Dữ liệu đã thay đổi, vui lòng tải lại. |
| 422 | `DEALER_TAX_CODE_REQUIRED`, `DISCOUNT_APPROVAL_REASON_REQUIRED`, `CREDIT_APPROVAL_CONFIRMATION_REQUIRED` | Câu riêng (màn form đơn mở hộp thoại tương ứng) |
| 5xx | `INTERNAL_ERROR`, `FILE_STORAGE_ERROR` | Máy chủ gặp lỗi / Không lưu được tệp. Vui lòng thử lại. |

- Mã nghiệp vụ mock đang trả mà BE chưa có (vd `ORDER_STATE_CHANGED`, `JOB_STATE_CHANGED`) được liệt kê ở
  `be-missing-for-review.md` § F. Câu tiếng Việt nằm ở `frontend/src/locales/vi/common.json` → `errors`.
- BE thêm mã mới: thêm vào `ErrorCode` + `messages.properties`, FE thêm câu vào `common.json` cùng tên mã.

### Ngày giờ

- DATETIME: giờ Việt Nam, **không offset**, vd `2026-11-14T09:30:00` (Jackson mặc định cho `LocalDateTime`).
- DATE: `yyyy-MM-dd`.
- FE đọc / tính bằng `frontend/src/constants/dateRules.ts` (`parseFactoryDateTime`, `factoryDate`, `addFactoryDays`…).
  Không cắt chuỗi ISO UTC để lấy ngày. `timestamp` của wrapper là `Instant` (có `Z`), FE đọc được.
- Hạn nợ = `dueDate` nếu BE gửi; nếu không, `deliveredDate` + `paymentTermDays` của đơn, tính theo ngày lịch.

### Tiền

- Số nguyên VND (`DECIMAL(15,0)`), JSON là number; giá đã gồm VAT.
- FE hiển thị bằng `utils/format.ts`, không tự làm tròn rồi gửi lại.

### Version / 409

- Bảng có cột `version` (DB V11): BE trả `version` trong response; FE gửi lại `version` khi sửa / duyệt.
- Lệch version → 409 `OPTIMISTIC_LOCK`. Hiện FE gửi ở PUT / resubmit đơn trả về và approve / reject approval request.
  Các thao tác khác liệt kê ở `fe-db-v11-gap.md` (Rà soát trước push).

### Enum

- Giá trị là tên enum Java. Nhãn hiển thị luôn qua i18n, không hiển thị mã thô.
- Trạng thái JOB:
  - BE có 3 enum: `jobStatus` (`ProductionJobStatus`), `stageStatus` (`StageExecutionStatus`), `lensStatus` (`LensStatus`).
  - Nhãn ở trạm Worker / QC suy ra bằng `jobDisplayStatus()` (`constants/productionRules.ts`, đang PENDING chờ BE xác nhận).
  - `GET /jobs` lọc theo `displayStatuses`; câu hỏi cho BE nằm ở be-missing § G.

## 7. Bảng domain → hàm → trạng thái

Xem [fe-be-mapping.md](fe-be-mapping.md), sinh từ dòng trạng thái trong code. Tổng quát hiện nay:
- Có endpoint BE: auth (2 / 8 hàm), dealer (3 / 12), catalog (2 / 22: `/lens-products`, `/additional-services`, nối 16/11).
- Các domain account, finance, order, production, quality, report, warranty: BE-MISSING toàn bộ.
- `RxOrderController` đã xoá ở develop để làm lại. DTO đơn cũ còn trong develop chưa theo V11, nên FE **không** theo DTO đó.

## 8. Checklist trước khi merge

- [ ] Type FE (`types/api`) và mapper đã theo đúng DTO / path / enum của BE; component không phải sửa.
- [ ] Enum và mã lỗi đúng tên; field theo ô có `errors[].field` khớp tên field trong request.
- [ ] Ngày giờ không offset, tiền là số nguyên.
- [ ] `version` trả về và được kiểm khi sửa (bảng có cột `version`).
- [ ] Mock của domain đã tắt khi test; đã test màn hình với từng role liên quan, kể cả role không có quyền (403 / 404).
- [ ] `npm run typecheck && npm run lint && npm test && npm run build` (frontend), `./mvnw test` (backend) đều qua.
- [ ] Đã cập nhật dòng trạng thái trên hàm, `fe-be-mapping.md`, `api-catalog.md`, `be-missing-for-review.md`.
