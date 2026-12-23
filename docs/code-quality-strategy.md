# Chiến lược cải thiện chất lượng code

Trạng thái: **đề xuất (đã bổ sung theo nhận xét review của giảng viên), chờ nhóm chốt** (23/12/2026).
Số liệu đo trên `develop` tại `5aec3222` (đã có Swagger annotation, 23/12).

File này nói **làm gì trước, làm thế nào cho an toàn**. Luật viết code nằm ở [conventions.md](conventions.md),
không chép lại ở đây. Luật mới nêu trong file này, nếu nhóm đồng ý, sẽ chuyển sang `conventions.md`.

## 1. Mục tiêu

| Thứ tự | Mục tiêu | Đạt khi |
| --- | --- | --- |
| 1 | **Đúng và an toàn** | Không tự gán người dùng hoặc dữ liệu thay thế khi thiếu; mỗi thao tác ghi đúng người làm; kiểm tra đủ trước khi ghi; mỗi role chỉ thấy dữ liệu trong phạm vi của mình |
| 2 | **Dễ bảo trì** | Mỗi tầng có vai trò rõ (mục 4, giai đoạn 2); sửa một luật nghiệp vụ chỉ phải sửa một chỗ và có test báo khi làm hỏng |
| 3 | **Dễ đọc** | Đọc tên các bước trong method là hiểu luồng: kiểm tra rồi mới xử lý; nhánh phức tạp viết thành vòng `for` và method nhỏ |
| 4 | **Nhanh** | Lọc, sắp xếp, phân trang trong DB; không truy vấn DB trong vòng lặp; chỉ tối ưu nơi đã đo |

Khi hai mục tiêu mâu thuẫn, ưu tiên mục đứng trên. Ví dụ: không viết code khó đọc để nhanh hơn vài mili giây.

## 2. Nguyên tắc

1. **Không viết lại toàn bộ.** Mỗi PR xử lý một vấn đề, trong một module.
2. **Chạm đâu, dọn đó.** Sửa method nào thì đưa method đó về đúng convention. Không sửa trình bày hàng loạt vì dễ gây conflict.
3. **Tách riêng refactor và đổi hành vi.** PR refactor không đổi kết quả API; PR sửa lỗi không kèm dọn dẹp ngoài phạm vi.
4. **Có test trước khi tách.** Chưa có test cho luồng sắp tách thì viết test ghi lại hành vi hiện tại trước.
5. **Đo trước khi tối ưu.** Ghi số câu SQL hoặc thời gian trước và sau vào PR (cách đo: mục 5).
6. **Dùng lại cái đã có trước khi tạo mới.** Helper, hằng số, mẫu package đã có thì làm theo.
7. **Việc máy kiểm tra được thì để máy làm.** Người review tập trung vào nghiệp vụ và ranh giới tầng.

## 3. Hiện trạng

Nền tảng tốt: 377 test backend và 105 test frontend đều đạt, lint sạch, frontend gần như đúng convention.
Vấn đề tập trung ở backend, chủ yếu `order`, `production`, `quality`, `warranty`.

| Vấn đề | Số liệu | Ảnh hưởng |
| --- | --- | --- |
| Tự điền giá trị khi thiếu dữ liệu | `SecurityUtils` trả về user 1; 9 chỗ `orElse(1L)` trong controller; tạo JOB với phôi đầu tiên khi không có phôi phù hợp | Sai người thực hiện, sai dữ liệu, che lỗi |
| Danh sách tải cả bảng rồi lọc bằng Java | 5 API danh sách dùng `findAll()`; 29 chỗ đọc DB trong vòng lặp | Chậm dần theo dữ liệu, khó đọc và debug |
| Class và method quá lớn | 5 class trên 800 dòng; 36 method trên 60 dòng; kiểm tra nghiệp vụ lẫn trong thân method | Khó đọc, dễ conflict |
| Chưa có quy chuẩn tầng backend | `conventions.md` đã rõ cho FE, chưa có cho BE | Mỗi người viết một kiểu |
| Message viết trong code | 67 chỗ ở 14 file | Lẫn tiếng Anh và tiếng Việt; nhiều câu không tới được người dùng |
| API trùng, nhiều URL | 40/223 endpoint có hơn một URL; `api-catalog.md` thiếu khoảng 40 endpoint | Không rõ dùng cái nào, dễ tạo thêm API trùng |
| DTO trên Swagger chưa có mô tả | 39/39 controller đã có `@Tag`, 223 API có `@Operation`, quyền truy cập tự đọc từ `@PreAuthorize`; nhưng 0/214 DTO có `@Schema` | Người đọc Swagger không biết ý nghĩa, đơn vị, giới hạn của từng field |
| Test phạm vi dữ liệu chưa đủ | Có một số test (`SalesOrderScopeTest`); chưa phủ đủ Branch, Head Office, Sales cho mọi API danh sách và chi tiết | Lộ dữ liệu giữa đại lý mà không ai biết |

File nên chú ý nhất là `RxOrderServiceImpl`: 3.086 dòng, 33 dependency, 36 commit của 4 người trong 30 ngày.

**Đã có sẵn, dùng lại:**
- Package `report` đã chia 2 tầng: query ở `repository/report/*ReportRepository` và `ReportSql`, xử lý ở `service/report/impl`, mỗi màn một class.
- `AppConstants.MAX_PAGE_SIZE = 100` (mới dùng ở 1 chỗ), `DateTimeUtils`, `SortRules`, `StringUtils`, `NumberUtils`.
- Class luật: `StageExecutionPolicy`, `QcGatePolicy`, `WarrantyJobReusePolicy`.
- `infrastructure/` đã đúng vai trò: `excel`, `mail`, `storage`.
- Data demo: 8 file `docs/db/ipoms-data-demo*.sql` và [demo-data-setup.md](demo-data-setup.md).

## 4. Lộ trình

Cỡ việc: **S** = một PR nhỏ, **M** = một PR vừa, **L** = nhiều PR.

### Giai đoạn 1: Đúng và an toàn (làm ngay)

| Việc | Cỡ | Xong khi |
| --- | --- | --- |
| Bỏ `X-User-Id` và user 1 trong [SecurityUtils](../backend/src/main/java/vn/ipoms/security/SecurityUtils.java); bỏ các `orElse(1L)`, `: 1L` dùng thay ID người dùng / nhân viên | M | Không có người đăng nhập thì trả 401; có test |
| Bỏ việc lấy đại một phôi khi không có phôi phù hợp ([ProductionJobServiceImpl](../backend/src/main/java/vn/ipoms/service/production/impl/ProductionJobServiceImpl.java), dòng 84) | S | Báo lỗi rõ ràng, không tạo JOB với phôi sai |
| Bỏ mã `RMK-` sinh từ thời gian ([DefectReportOperationController](../backend/src/main/java/vn/ipoms/controller/quality/DefectReportOperationController.java)) | S | Theo luật số JOB của Remake (GBR-LL-18) và [code-rules.md](code-rules.md) |
| Bỏ `POST /rx-orders/{id}/transition` | S | Chỉ còn endpoint hành động; FE hiện không gọi endpoint này |
| Test phạm vi dữ liệu cho API danh sách và chi tiết của đơn, thanh toán, bảo hành, đại lý | M | Mỗi API có test: Branch chỉ thấy chi nhánh mình, Head Office thấy các chi nhánh của đại lý, Sales thấy đại lý được giao; ngoài phạm vi trả 404 |

### Giai đoạn 2: Chặn nợ mới và quy chuẩn backend

| Việc | Cỡ | Xong khi |
| --- | --- | --- |
| Đưa quy chuẩn tầng backend (bên dưới) vào [conventions.md](conventions.md) | S | Nhóm đồng ý, file được cập nhật |
| Thêm `npm test` vào CI frontend | S | PR có test hỏng không merge được |
| Thêm Checkstyle: dòng 120 ký tự, `{}`, cấm static import | M | Chỉ báo lỗi trên file thay đổi trong PR, chưa bắt code cũ |
| Thêm mục "chất lượng" vào checklist PR (mục 6) | S | Có trong [git-workflow.md](git-workflow.md) |

**Quy chuẩn tầng backend đề xuất:**

| Tầng | Làm | Không làm |
| --- | --- | --- |
| `controller/` | Nhận request; kiểm tra input không cần DB (`@Valid`, `@NotNull`, khoảng số, `fromDate <= toDate`); giới hạn `size` bằng `AppConstants.MAX_PAGE_SIZE`; gọi service | Gọi repository; luật nghiệp vụ; dựng điều kiện lọc |
| `service/<module>/impl/` | Method ghi dữ liệu theo 2 bước: **(1) kiểm tra** (sai thì throw ngay), **(2) xử lý** | Trộn kiểm tra vào giữa các bước xử lý |
| `service/<module>/validator/` | Luật kiểm tra dài hoặc dùng ở nhiều method: trạng thái, phạm vi dữ liệu, công nợ, phôi | Tạo cho module chỉ có vài kiểm tra đơn giản; khi đó dùng private method trong service |
| `service/<module>/*Policy`, `*Calculator` | Luật tính toán thuần, không gọi DB, test được riêng | Đọc hoặc ghi DB |
| `repository/` | Truy vấn, lọc, sắp xếp, phân trang; SQL báo cáo | Luật nghiệp vụ |
| `infrastructure/` | Kỹ thuật bên ngoài: Excel, mail, lưu file | Luật nghiệp vụ |

Viết code dễ đọc:
- Nhánh nhiều `if/else`, gom nhóm, loại trùng: viết bằng vòng `for` và method nhỏ có tên rõ.
  Stream chỉ dùng cho thao tác ngắn 1–2 bước (`map`, `filter`, `toList`).
- Helper dùng chung đặt theo miền, cạnh nơi dùng. Dùng lại `util/` có sẵn trước khi tạo class mới.
  Không tạo `CommonUtils` gom mọi thứ.

### Giai đoạn 3: Tối ưu các danh sách

Chuyển lọc, sắp xếp, phân trang xuống DB. Lọc thông thường dùng **JPQL** hoặc `Specification`. Danh sách cần dữ liệu
từ bảng con (`StageExecution`, `JobLens`, `DefectReport`...) làm 2 bước để không truy vấn theo từng dòng:

1. Query lấy đúng **một trang** (id hoặc DTO projection) cùng tổng số dòng.
2. Lấy dữ liệu con của cả trang bằng **một** query (`findBy...IdIn(ids)`), gom vào `Map<Id, ...>` rồi map response.

Mỗi API một PR, theo thứ tự:

1. `JobOperationServiceImpl`: danh sách JOB (`findAll()`, lọc bằng stream, còn truy vấn trong vòng lặp)
2. `LabOrderServiceImpl`: danh sách đơn của Lab
3. `LabOrderServiceImpl.getPackingOrders`: đơn chờ đóng gói (khi tìm kiếm còn truy vấn JOB cho từng đơn)
4. `DefectReportServiceImpl.getDefectReports`: báo cáo lỗi
5. `ProcessLogServiceImpl`: nhật ký công đoạn

**Xong khi:** không còn `findAll()` trên bảng tăng theo thời gian (đơn, JOB, công đoạn, báo cáo lỗi); số câu SQL không
tăng theo số dòng trong trang; kết quả lọc và tổng số dòng giống trước.

Lưu ý:
- Test thường chạy trên **H2**. Query native phải chạy được trên H2, hoặc đặt test vào nhóm chạy MySQL bằng
  Testcontainers như test report (cần bật Docker).
- `findAll()` trên danh mục nhỏ (chất liệu, chiết suất...) chấp nhận được.
- Trong 29 chỗ đọc DB trong vòng lặp, chỉ sửa chỗ vòng lặp có thể dài hoặc nằm trong API gọi thường xuyên.

Mẫu để làm theo: package `report` (mục 3). Query nằm ở `repository/report`, công thức và định dạng nằm ở
`service/report/impl`, không trộn SQL với logic trình bày.

### Giai đoạn 4: Tách class lớn

Với `RxOrderServiceImpl`, giữ nguyên interface `RxOrderService` để controller không phải đổi, rồi tách từng phần:

| Bước | Tách ra | Vì sao theo thứ tự này |
| --- | --- | --- |
| 1 | Xuất Excel, ảnh | Ít phụ thuộc, ít rủi ro |
| 2 | Tìm kiếm, tổng hợp (chỉ đọc) | Không ghi dữ liệu |
| 3 | Tính tiền (`OrderPricingCalculator`) | Nhiều luật, cần test kỹ; tách ra thì test được riêng |
| 4 | Kiểm tra nghiệp vụ (`OrderValidator`); thu hồi, tiếp nhận, trả đơn | Tách bước kiểm tra khỏi bước đổi trạng thái |
| 5 | Nộp đơn, đơn bảo hành | Rủi ro cao nhất nên làm cuối |

Sau đó đến `LabOrderServiceImpl` (1.263 dòng), `WarrantyRequestServiceImpl` (1.129 dòng), `DefectReportServiceImpl` (750 dòng).

Tách theo **nghiệp vụ**, không cắt theo số dòng. Không tạo interface cho class chỉ dùng nội bộ, không tạo lớp trung gian
chỉ để gọi chuyển tiếp.

### Giai đoạn 5: Dọn API, Swagger và message

| Việc | Cỡ | Ghi chú |
| --- | --- | --- |
| Chọn một URL cho mỗi endpoint, bỏ alias | M | Kiểm tra FE trước khi bỏ |
| Bỏ API trùng: `/qc/dispositions/*`, `/qc/defect-groups`, `/qc/defect-codes`, `/deliveries/{id}/result` | M | Giữ bản FE đang gọi |
| Rà `/station`, `/coating-batches`, `/production-jobs`: dùng tiếp hay bỏ | S | FE chưa gọi qua lớp `api`; cần nhóm quyết định |
| Thêm `@Schema` cho DTO có field khó hiểu (đơn vị, giới hạn, giá trị enum) | M | Controller đã có `@Tag`, `@Operation`. Làm theo module, khi chạm DTO nào thì thêm cho DTO đó |
| Chuyển message sang `messages.properties`, mỗi lỗi một `ErrorCode` | L | Làm theo module; xong hết mới bỏ nhánh `BAD_REQUEST` trong `GlobalExceptionHandler` |
| Gọn lại [api-catalog.md](api-catalog.md) | M | Làm sau khi bỏ API trùng (mục bên dưới) |

**Swagger và `api-catalog.md`:** Swagger UI sinh từ code nên là nguồn đúng cho đường dẫn, tham số, kiểu dữ liệu.
Quyền truy cập cũng đã hiện trên Swagger, đọc thẳng từ `@PreAuthorize` (`OpenApiConfig`).
`api-catalog.md` giữ phần Swagger không có: UC, luật nghiệp vụ, hàm FE đang gọi, trạng thái nối API.

### Giai đoạn 6: Test và data demo (trước bảo vệ)

| Việc | Cỡ | Xong khi |
| --- | --- | --- |
| Chia rõ hai loại test | M | **Unit test** cho `Validator`, `Calculator`, `Policy` (nhánh biên, luật nghiệp vụ); **integration test** cho luồng API và query (lọc, phân trang, trạng thái, phân quyền, phạm vi dữ liệu) |
| Test hồi quy cho luồng lõi và lỗi vừa sửa | M | Đơn hàng, Rework/Remake, thanh toán và công nợ, bảo hành đều có test |
| Gộp và rà lại data demo có sẵn | M | Từ các file `ipoms-data-demo*.sql`: mỗi role (Dealer, Branch, Sales, CS, Lab Leader, QC, Worker, Accountant, Director) có kịch bản và dữ liệu riêng, không đụng trạng thái của nhau; chạy lại từ đầu được |

## 5. Quy trình một PR refactor

1. Chọn một mục trong lộ trình, báo nhóm để tránh hai người cùng sửa một file lớn.
2. Chạy test hiện có. Thiếu test cho luồng sắp sửa thì viết trước.
3. Tách hoặc sửa từng bước nhỏ, mỗi commit vẫn build được.
4. Chạy lại test. API danh sách thì so kết quả và số câu SQL trước và sau trên cùng dữ liệu.
5. Tạo PR vào `develop`, ghi rõ: có đổi hành vi không, số liệu trước và sau, cách kiểm tra.
6. Merge sớm. Nhánh refactor để lâu sẽ conflict.

Dừng lại và hỏi nhóm khi phát hiện hành vi hiện tại khác với tài liệu nghiệp vụ. Không tự sửa trong PR refactor.

**Cách đếm số câu SQL:** dự án chưa có công cụ đo. Trong test tối ưu, bật thống kê của Hibernate
(`spring.jpa.properties.hibernate.generate_statistics=true`), gọi API với trang 20 dòng, đọc
`Statistics.getPrepareStatementCount()`. Gọi lại với dữ liệu gấp đôi: số câu SQL phải giữ nguyên. Ghi assert này vào
test để lần sau không bị chậm lại mà không biết.

## 6. Checklist chất lượng khi review

- [ ] Tên method và biến nói đúng nghiệp vụ?
- [ ] Method chỉ làm một việc, kiểm tra xong mới xử lý? Trên 60 dòng thì có lý do không?
- [ ] Controller chỉ kiểm tra input và gọi service; luật nghiệp vụ nằm ở service, `*Validator` hoặc `*Policy`?
- [ ] Nhánh phức tạp viết bằng vòng `for` và method nhỏ, không lồng chuỗi stream khó đọc?
- [ ] Thiếu dữ liệu thì báo lỗi, không tự điền giá trị mặc định?
- [ ] Danh sách lọc và phân trang trong DB, không truy vấn DB trong vòng lặp?
- [ ] API mới hoặc API sửa có kiểm tra và test phạm vi dữ liệu?
- [ ] Đã tìm API, method, helper tương tự trước khi tạo mới? Controller mới có `@Operation`, field DTO khó hiểu có `@Schema`?
- [ ] Có test cho luật mới hoặc lỗi vừa sửa?
- [ ] Comment giải thích **vì sao**, không nhắc lại code làm gì?

Mốc 60 dòng (method) và 800 dòng (class) là dấu hiệu để xem lại, không phải giới hạn cứng.

## 7. Theo dõi

Cập nhật bảng này sau mỗi giai đoạn.

| Chỉ số | 23/12/2026 | Mục tiêu |
| --- | --- | --- |
| `orElse(1L)` cho người dùng trong controller | 9 | 0 |
| API danh sách tải cả bảng (`findAll()`) | 5 | 0 |
| Message viết trong code | 67 | 0 |
| Endpoint có hơn một URL | 40 | 0 |
| Endpoint thiếu trong catalog | ~40 | 0 |
| DTO có `@Schema` | 0/214 | Tăng dần theo module được sửa |
| Class trên 800 dòng | 5 | Giảm dần, không có class mới |
| Method trên 60 dòng | 36 | Giảm dần, không có method mới |
| Test đạt (BE / FE) | 377 / 105 | Không giảm; thêm theo giai đoạn 1 và 6 |
| Role có kịch bản data demo | Chưa rà | 9/9 |

## 8. Nếu ít thời gian

Trước buổi demo hoặc bảo vệ chỉ làm:

1. **Giai đoạn 1**, gồm test phạm vi dữ liệu.
2. Thêm `npm test` vào CI.
3. Tối ưu 2 danh sách đầu của giai đoạn 3 (`JobOperationServiceImpl`, `LabOrderServiceImpl`) nếu đo thấy chậm trên data demo.
4. Rà data demo theo role (giai đoạn 6).

**Không tách class lớn và không gắn `@Schema` hàng loạt sát ngày bảo vệ**: người dùng không thấy lợi ích, nhưng lỗi mới
thì thấy ngay.

## 9. Cần nhóm chốt

1. Ngày ngừng refactor trước buổi bảo vệ là ngày nào?
2. Đồng ý quy chuẩn tầng backend ở giai đoạn 2 không? Module nào cần `validator/` riêng?
3. `/station`, `/coating-batches`, `/production-jobs` còn dùng không?
4. Chia việc giữa Swagger và `api-catalog.md` như giai đoạn 5 được không?
5. Message lỗi thống nhất tiếng Anh theo SRS hay cần cả tiếng Việt?
6. Ai phụ trách từng module khi tối ưu query hoặc tách class, và ai rà data demo cho từng role?
7. Nguồn nghiệp vụ ưu tiên: Report 3 v1.7 hay `docs/business/00-quyet-dinh-moi-nhat.md`? `conventions.md` đang ghi file 00.
