# Cấu trúc dự án & quy tắc làm API

Tài liệu bắt buộc đọc trước khi code (người hoặc AI). Gồm 4 phần:

1. [Bản đồ module](#1-bản-đồ-module): module Backend ↔ domain Frontend ↔ bảng DB
2. [Backend](#2-backend-backendsrcmainjavavnipoms): cấu trúc package, quy ước entity, các bước thêm API
3. [Frontend](#3-frontend-frontendsrc): cấu trúc thư mục, các bước thêm trang / gọi API
4. [Quy tắc tái sử dụng API](#4-quy-tắc-tái-sử-dụng-api-bắt-buộc): **kiểm tra API đã có trước khi tạo mới**

Danh sách API hiện có: [api-catalog.md](api-catalog.md).

---

## 1. Bản đồ module

Một nghiệp vụ dùng **cùng một tên module** ở mọi tầng Backend (`entity`, `repository`, `service`, `controller`, `dto`, `mapper`).

| Module BE | Domain FE (`frontend/src/domains/`) | Entity (`vn.ipoms.entity.<module>`) |
| --- | --- | --- |
| `auth` | `auth` | dùng `account.User`, `account.AuthEvent` |
| `account` | `account` (màn hình Admin ở `roles/admin`) | `User`, `Role`, `RolePermission`, `Employee`, `AuthEvent` |
| `dealer` | `dealer` | `Dealer`, `Branch`, `TierAccount`, `EmployeeHasDealer` |
| `catalog` | `catalog` (màn hình Admin ở `roles/admin`; form đơn đọc danh mục qua `order`) | `Lens`, `Coating`, `LensColor`, `ChangingColorAndPolarx`, `LensType`, `LensDesign`, `VisualPriority`, `RefractiveIndex`, `LensMaterial`, `TechnicalLimit`, `Blank`, `AdditionalService`, `ServiceGroup` |
| `order` | `order` | `RxOrder`, `OrderItem`, `OrderEye`, `RxOrderHasAdditionalService`, `OrderStatus`, `PriorityOrder`, `Request`, `RequestStatus`, `RequestType`, `OrderReport`, `ReasonCategory` |
| `production` | `production` | `Process`, `ProcessStatus`, `ProductionStage`, `EmployeeHasProcess`, `WorkerEvaluation` |
| `quality` | `quality` | `QualityControl`, `QcStatus`, `DefectCode`, `OrderItemReport`, `ReworkRequest`, `PriorityRequestRw`, `StatusRequestRw` |
| `delivery` | `delivery` | `Delivery` |
| `finance` | `finance` (mới có trang khung) | `DealerCredit`, `CreditTransaction` |
| `report` | `report` | không có entity riêng, đọc từ các module khác |
| (hệ thống) | - | `entity.common`: `CodeSequence`, `SystemParameter`, `Attachment` |
| (hệ thống) | - | `entity.audit`: `AuditRevision`, `AuditRevisionEntity`, `RxOrderAud`; `entity.AuditLog` |

### Quan hệ chính

```text
TierAccount 1─n Dealer 1─n Branch
Dealer 1─1 DealerCredit, Dealer 1─n CreditTransaction
Dealer n─n Employee (qua EmployeeHasDealer: sales phụ trách, có start/end_time)
User n─1 Dealer / Branch (tài khoản đại lý), User 1─1 Employee (tài khoản nhân viên), User n─n Role (user_has_)
Role 1─n RolePermission

RxOrder n─1 Dealer, Branch, OrderStatus, PriorityOrder, Employee(sales)
RxOrder 1─n OrderItem 1─n OrderEye                  (cascade ALL: lưu/xoá cùng đơn)
RxOrder 1─n RxOrderHasAdditionalService n─1 AdditionalService n─1 ServiceGroup
RxOrder 1─n Request, OrderReport, Delivery
OrderItem n─1 Lens n─1 (Coating, LensColor, ChangingColorAndPolarx, LensType, LensDesign, VisualPriority, RefractiveIndex, LensMaterial)
TechnicalLimit n─1 RefractiveIndex, LensType

OrderItem n─n Process (order_item_has_process)
Process n─1 ProductionStage, ProcessStatus, Process(previousProcess)
Process n─n Employee (qua EmployeeHasProcess: công nhân làm bước, start/end_time → KPI)
WorkerEvaluation n─1 Employee(employee), User(evaluator)   (mỗi công nhân 1 đánh giá mỗi kỳ)
QualityControl n─1 Process, QcStatus, DefectCode, Employee(inspectedBy, defectedBy)
OrderItem 1─n OrderItemReport, ReworkRequest
```

---

## 2. Backend (`backend/src/main/java/vn/ipoms/`)

```text
vn/ipoms/
├── IpomsApplication.java
├── config/                 # SecurityConfig, CorsConfig, JpaAuditingConfig, AsyncConfig, OpenApiConfig
├── security/               # JWT, UserPrincipal, SecurityUtils (getCurrentUserId, getCurrentDealerScope)
├── entity/
│   ├── <module>/           # Entity theo module (xem bảng mục 1)
│   ├── audit/              # AuditRevision, AuditRevisionEntity, RxOrderAud
│   ├── enums/              # Enum dùng trong entity (PascalCase, giá trị UPPER_SNAKE)
│   ├── AuditLog.java
│   └── BaseEntity.java
├── repository/<module>/    # {Entity}Repository, {Entity}Specification (lọc động)
├── service/<module>/       # {Entity}Service (interface)
│   └── impl/               # {Entity}ServiceImpl, @Transactional
├── controller/<module>/    # {Entity}Controller -> /api/v1/{plural-kebab-case}
├── dto/
│   ├── ApiResponse.java, PageResponse.java
│   ├── request/<module>/   # Create{Entity}Request, Update{Entity}Request, {Entity}Filter
│   └── response/<module>/  # {Entity}Response, {Entity}DetailResponse, {Entity}SummaryResponse
├── mapper/<module>/        # {Entity}Mapper (MapStruct, config = MapStructConfig)
├── audit/                  # @Auditable + AuditAspect -> bảng audit_log
├── exception/              # ErrorCode, AppException, ResourceNotFoundException, GlobalExceptionHandler
├── infrastructure/         # mail, storage (upload ảnh), excel (import/export)
└── util/                   # AppConstants (API_V1, page size), DateTimeUtils, StringUtils, NumberUtils
```

### 2.1. Luồng phụ thuộc

`controller` → `service` → `repository` → `entity`

- Controller chỉ nhận/trả DTO, validate bằng `@Valid`, bọc kết quả bằng `ApiResponse.ok(...)`. Không có logic nghiệp vụ.
- Service chứa nghiệp vụ và `@Transactional`. Service module A được gọi service module B (ví dụ `RxOrderService` gọi `DealerCreditService` để trừ hạn mức), **không** gọi thẳng repository của module khác.
- Entity **không bao giờ** trả thẳng ra API, luôn đi qua mapper → Response DTO.
- Lỗi nghiệp vụ: ném `AppException(ErrorCode, args...)` (hoặc `ResourceNotFoundException`, `DuplicateResourceException`); message lấy từ `messages.properties` theo `ErrorCode.code` (mã MSG trong SRS), không viết message trong code; không tự `try/catch` để trả `ResponseEntity` lỗi. Chi tiết và cách thêm mã lỗi: [error-handling.md](error-handling.md).

### 2.2. Quy ước entity (đã áp dụng cho toàn bộ entity hiện có)

| Quy ước | Chi tiết |
| --- | --- |
| Lombok | `@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor`. **Không** dùng `@Data`, `@ToString`, `@EqualsAndHashCode` trên entity (gây vòng lặp/lazy load). Field mặc định dùng `@Builder.Default`. |
| Khoá chính | Field Java luôn tên `id` kiểu `Long`, `@Column(name = "idxxx")` giữ tên cột DB. |
| Sinh id | Bảng nghiệp vụ: `GenerationType.IDENTITY`. Bảng danh mục (lookup: `*_status`, `*_type`, `role`, `coating`, `production_stage`, `defect_code`...): **không** auto-increment, id được seed cố định để code tham chiếu. |
| Khoá ngoại | `@ManyToOne(fetch = FetchType.LAZY)` + `@JoinColumn(name = "xxx_id")`. Cột NOT NULL thì thêm `optional = false, nullable = false`. |
| Một-nhiều | Chỉ khai báo `@OneToMany` ở **aggregate root** cần thao tác cùng con: `RxOrder.items`, `RxOrder.additionalServices`, `OrderItem.eyes` (cascade ALL + orphanRemoval, có hàm `addItem/addEye`), `Dealer.branches`, `Role.permissions`. Các quan hệ khác truy vấn qua repository. |
| Bảng nối | Chỉ có 2 khoá ngoại → `@ManyToMany` + `@JoinTable` (`user_has_`, `order_item_has_process`). Có thêm cột → entity riêng với `@EmbeddedId` + `@MapsId` (`EmployeeHasDealer`, `EmployeeHasProcess`, `RxOrderHasAdditionalService`). |
| Người tạo/sửa | `created_by`, `updated_by` là `Long` = `iduser`, set trong service bằng `SecurityUtils.getCurrentUserId()`. Người thực hiện có ý nghĩa nghiệp vụ (`requestedBy`, `approvedBy`, `inspectedBy`, `reportedBy`, `responsibleBy`) là quan hệ `@ManyToOne`. |
| Thời gian | `created_at` dùng `@CreationTimestamp`, `updated_at` dùng `@UpdateTimestamp`. `DATETIME` → `LocalDateTime`, `DATE` → `LocalDate`. |
| Tiền / phần trăm | Luôn `BigDecimal`: tiền `precision = 15, scale = 2` (công nợ `scale = 0`), phần trăm `precision = 5, scale = 2`. Không dùng `double` cho tiền. |
| Khoá lạc quan | `DealerCredit.version` dùng `@Version`: cập nhật công nợ đồng thời sẽ báo `OptimisticLockException` thay vì ghi đè. |
| Từ khoá SQL | Tên trùng từ khoá được quote bằng backtick: bảng `` `user` ``, cột `` `index` ``, `` `add` ``, `` `timestamp` ``. |

#### Điểm khác so với `migrate_v4.sql`

Entity là nguồn sự thật (DB tạo bằng `ddl-auto`). Các chỗ đã sửa so với file SQL gốc:

- Mọi id/khoá ngoại dùng `BIGINT` (`Long`) để khớp `UserPrincipal.id`, `BaseEntity.id`.
- Bảng nghiệp vụ có auto-increment (SQL gốc chỉ có ở `employee`, `branch`, `user`, `audit_revision`, `auth_event`).
- Tiền `DOUBLE`/`DECIMAL` không scale (`rx_order.total`, `additional_service.*_price`, `unit_price`...) → `DECIMAL(15,2)`; `discount_percent` → `DECIMAL(5,2)`; `blank.refractive_index` → `DECIMAL(5,3)`.
- `user.user_name` thêm UNIQUE (dùng để đăng nhập); bỏ UNIQUE sai trên `user.failed_attempts`; `user.deleted_date` từ VARCHAR → `DATETIME`.
- `dealer_credit.dealer_id` thêm UNIQUE (mỗi đại lý 1 dòng hạn mức).
- Đổi tên cột không hợp lệ: `order_eye.B.I/B.O/B.U/B.D` → `prism_base_in/out/up/down`; `blank."OVERLAY/COMPLEMENTARY FEATURE"` → `overlay_complementary_feature`.
- Bỏ cột thừa do Workbench tự sinh: `credit_transaction.credit_transactioncol`, `rx_order_AUD.rx_order_AUDcol`; `rx_order_AUD` → `rx_order_aud`, `order_status_id` trong đó → `BIGINT`.
- Các UNIQUE INDEX lặp lại trên khoá chính bị bỏ (PK đã unique).
- Từ `Migrate_v8.sql`: `lens.unit_price_pair`, `unit_price_single` → `DECIMAL(15,2)` (SQL gốc `DECIMAL(5,2)` không đủ cho giá VND); bỏ `lens.unit_price_after_discount`; `worker_evaluation` thêm UNIQUE `evaluation_code` và UNIQUE (`employee_id`, `evaluation_period`).
- Từ `migrate_v9.sql`: `rx_order.hold_discount`, `hold_credit` → `boolean`.
- Từ V11: bộ đếm mã gộp vào bảng chung `code_sequence` (PK `code_type` + `period`), xem [code-rules.md](code-rules.md).

Khi đổi DB, sửa entity trước, sau đó cập nhật lại file SQL/ERD cho khớp.

### 2.3. Các bước thêm một API (Backend)

0. **Làm mục 4 (kiểm tra trùng) trước.**
1. Repository: `repository/<module>/{Entity}Repository extends JpaRepository<{Entity}, Long>`, thêm `JpaSpecificationExecutor` nếu cần lọc động. Dùng `@EntityGraph` / `join fetch` khi cần đọc quan hệ LAZY để tránh N+1.
2. DTO: `dto/request/<module>/...Request` (có Bean Validation), `dto/response/<module>/...Response`.
3. Mapper: `mapper/<module>/{Entity}Mapper` với `@Mapper(config = MapStructConfig.class)`.
4. Service: interface trong `service/<module>/`, cài đặt trong `service/<module>/impl/`. Áp `SecurityUtils.getCurrentDealerScope()` cho dữ liệu của đại lý.
5. Controller: `controller/<module>/{Entity}Controller`, `@RequestMapping(AppConstants.API_V1 + "/{plural-kebab-case}")`, phân quyền bằng `@PreAuthorize`.
6. Thêm dòng vào [api-catalog.md](api-catalog.md) trong cùng PR.

### 2.4. Quy ước REST

| Hành động | Method + path | Ghi chú |
| --- | --- | --- |
| Danh sách + lọc + phân trang | `GET /api/v1/rx-orders?dealerId=&status=&keyword=&page=&size=&sort=` | Trả `PageResponse<T>`. **Mọi cách lọc đều là query param của endpoint này**, không tạo `/by-dealer`, `/by-status`... |
| Chi tiết | `GET /api/v1/rx-orders/{id}` | |
| Tạo | `POST /api/v1/rx-orders` | |
| Sửa toàn bộ / một phần | `PUT` / `PATCH /api/v1/rx-orders/{id}` | |
| Xoá (mềm nếu có `status`/`deleted_date`) | `DELETE /api/v1/rx-orders/{id}` | |
| Hành động nghiệp vụ | `POST /api/v1/rx-orders/{id}/submit`, `/cancel`, `/approve` | Động từ cho chuyển trạng thái có luật riêng. |
| Tài nguyên con | `GET /api/v1/rx-orders/{id}/items`, `/deliveries` | |
| Danh mục cho dropdown | `GET /api/v1/catalog/{lookup}` (ví dụ `/catalog/coatings`) | Một controller dùng chung cho các bảng lookup, không mỗi bảng một controller. |

---

## 3. Frontend (`frontend/src/`)

Frontend có hai lớp: **`roles/`** (màn hình của từng role) và **`domains/`** (nghiệp vụ dùng chung, tên theo module backend).

```text
src/
├── main.tsx
├── app/                    # AppRouter (sinh route từ roles/), roleRoutes, RoleSwitch, ProtectedRoute, HomeRedirect, providers/
├── layouts/                # AuthLayout, MainLayout, StationLayout, navigation.ts (menu sinh từ roles/)
├── roles/
│   ├── index.ts            # Registry ROLE_MODULES, homeFor(), canOpen(); chỉ app/ và layouts/ import
│   ├── types.ts            # RoleModule, RoleScreen, ScreenNav
│   ├── <role>/             # admin, director, accountant, sales, cs, lab-lead, qc, worker, dealer
│   │   ├── routes.ts       # Màn hình của role: path, layout, page, menu (nav), trang chủ (home)
│   │   ├── pages/          # Trang chỉ role này dùng
│   │   ├── components/     # Component chỉ role này dùng (ghép từ domain)
│   │   └── README.md
│   ├── public/             # Trang chưa đăng nhập (login, quên/đặt lại mật khẩu)
│   └── common/             # Trang mọi role đã đăng nhập (/account)
├── domains/<module>/       # auth, order, production, quality, dealer, delivery, warranty, finance, report
│   ├── api/<module>Api.ts  # MỌI lời gọi API của module, dùng http.get/post/... từ services/apiClient
│   ├── hooks/useXxx.ts     # TanStack Query: useQuery / useMutation bọc hàm trong api/
│   ├── components/         # Component nghiệp vụ dùng lại được (dialog thao tác, field, badge...)
│   ├── constants/, utils/  # Luật nghiệp vụ, validation
│   ├── pages/ + screens.ts # Màn hình nhiều role dùng y hệt; screens.ts export hàm nạp cho roles/*/routes.ts
│   └── README.md
├── components/common/      # HeroUI wrappers dùng chung (AppModal, DataTable, Pagination, PageHeader, EmptyState...)
├── services/               # apiClient.ts (Axios + JWT + chuẩn hoá lỗi ApiError), tokenStorage.ts, mock/
├── hooks/                  # useAuth, useDebounce, usePagination, useMediaQuery
├── types/                  # Kiểu khớp DTO backend: api.ts, order.ts, production.ts...
├── constants/              # ROUTES, ROLES + hasRole, QUERY_KEYS, DEFAULT_PAGE_SIZE
├── utils/                  # cn, format (ngày, VND), string
└── styles/globals.css
```

### 3.1. Quy tắc

- Chiều import: `app` → `layouts` → `roles` → `domains` → lớp dùng chung (`components`, `hooks`, `services`, `types`, `utils`, `constants`).
  Role không import role khác; domain không import domain khác và không biết role nào dùng mình.
  `npm run lint` kiểm tra (`no-restricted-imports` trong `.oxlintrc.json`).
- Đặt file: **có luật nghiệp vụ, gọi API, hoặc ≥ 2 role dùng → `domains/`; chỉ ghép giao diện cho 1 role → `roles/<role>/`.**
- Chỉ `domains/<module>/api` gọi Backend (qua `services/apiClient`). Component/page không gọi `axios` hay `http` trực tiếp.
- Thứ nhiều domain cần (kiểu dữ liệu, API danh mục, component) đưa xuống `types/`, `components/common/`, hoặc tạo `services/catalogApi.ts` dùng chung.
- Quyền vào màn hình = màn hình khai báo trong `roles/<role>/routes.ts`; route guard, sidebar, trang chủ và chuyển hướng sau đăng nhập đều sinh từ đó.
  Thao tác bên trong màn hình dùng chung kiểm tra bằng `hasRole()`. Backend luôn kiểm tra lại quyền.
- Tên kiểu trong `types/` trùng tên DTO backend (`OrderResponse`, `CreateOrderRequest`, `OrderFilter`).
- Query key khai báo tập trung trong `constants/queryKeys.ts`, nhóm theo resource để invalidate cả nhóm.

### 3.2. Các bước thêm trang / gọi API (Frontend)

0. **Làm mục 4 (kiểm tra trùng) trước**: API đã có hàm trong `domains/*/api` chưa, đã có hook chưa.
1. Thêm kiểu vào `types/<resource>.ts`.
2. Thêm hàm vào `domains/<module>/api/<module>Api.ts` (không tạo file api thứ hai cho cùng resource),
   hook trong `domains/<module>/hooks/`, query key trong `constants/queryKeys.ts`.
3. Tạo page: chỉ một role dùng → `roles/<role>/pages/`; nhiều role dùng y hệt → `domains/<module>/pages/` + hàm nạp trong `domains/<module>/screens.ts`.
4. Thêm một dòng vào `roles/<role>/routes.ts` của mỗi role được mở màn hình (`nav` nếu có menu, nhãn trong `locales/*/navigation.json`).
   Không sửa `app/AppRouter.tsx` hay `layouts/navigation.ts` cho từng màn. Cập nhật bảng màn hình trong [roles/README.md](../frontend/src/roles/README.md).

---

## 4. Quy tắc tái sử dụng API (bắt buộc)

> **Trước khi viết bất kỳ API mới nào (BE) hoặc hàm gọi API mới (FE), phải kiểm tra API tương tự đã tồn tại chưa. Có rồi thì dùng lại hoặc mở rộng; chỉ tạo mới khi không thể mở rộng.**

Quy tắc áp dụng cho cả người viết code và **mọi prompt gửi cho AI** (Claude, Copilot, ChatGPT, Cursor...).

### 4.1. Bước 1: Tìm API đã có

1. Đọc [api-catalog.md](api-catalog.md): tìm theo resource (`rx-orders`, `dealers`...) và theo entity liên quan.
2. Quét code Backend (catalog có thể chưa được cập nhật):

   ```bash
   # Mọi endpoint đang có
   grep -rnE "@(Get|Post|Put|Patch|Delete|Request)Mapping" backend/src/main/java/vn/ipoms/controller
   # Có service/repository nào đã xử lý entity này chưa
   grep -rln "RxOrder" backend/src/main/java/vn/ipoms/service backend/src/main/java/vn/ipoms/repository
   ```

3. Quét code Frontend:

   ```bash
   grep -rn "BASE = \|http\.\(get\|post\|put\|patch\|delete\)" frontend/src/domains/*/api
   grep -rn "QUERY_KEYS\." frontend/src/constants/queryKeys.ts
   ```

### 4.2. Bước 2: Quyết định

| Tình huống | Làm gì | Ví dụ |
| --- | --- | --- |
| Đã có endpoint trả đúng dữ liệu | **Dùng lại**, không viết mới | Màn công nợ cần danh sách đơn của 1 đại lý → `GET /rx-orders?dealerId=5`. |
| Có endpoint cùng resource, chỉ thiếu điều kiện lọc | **Thêm query param** vào `Filter` + `Specification` | Cần lọc theo khoảng ngày → thêm `fromDate`, `toDate` vào `RxOrderFilter`, không tạo `/rx-orders/by-date`. |
| Có endpoint, thiếu vài trường trả về | **Thêm trường vào Response DTO** (hoặc dùng `DetailResponse` có sẵn) | Cần thêm `dealerName` → bổ sung vào `RxOrderResponse`. |
| Cần cùng logic nghiệp vụ nhưng ở module khác | **Gọi lại service** đã có, không chép logic | `DeliveryService` cần kiểm tra trạng thái đơn → gọi `RxOrderService`. |
| FE: domain khác đã có hàm gọi cùng API | Chuyển hàm/kiểu xuống lớp dùng chung (`services/`, `types/`) rồi cả hai cùng dùng | `order` và `quality` cùng cần danh sách `defect-codes`. |
| Hành động nghiệp vụ mới, khác hẳn CRUD đã có | Tạo endpoint mới theo [quy ước REST](#24-quy-ước-rest) và ghi vào catalog | `POST /rx-orders/{id}/submit`. |

**Không được làm:**

- Tạo endpoint mới chỉ khác cách lọc: `/rx-orders/by-dealer/{id}`, `/rx-orders/pending`, `/dealer-orders`.
- Tạo endpoint thứ hai trả cùng entity cho màn hình khác: `/rx-orders/list-for-qc`. Dùng query param hoặc DTO tóm tắt có sẵn.
- Viết repository query / service method thứ hai làm cùng việc với method đã có.
- Tạo file `xxxApi.ts` thứ hai cho cùng resource ở FE, hoặc gọi thẳng `apiClient` trong component.

Nếu buộc phải tạo endpoint gần giống một endpoint đã có, ghi lý do trong cột **Ghi chú** của catalog và trong mô tả PR.

### 4.3. Bước 3: Cập nhật catalog

API mới hoặc thay đổi (thêm param, đổi response) phải được ghi vào [api-catalog.md](api-catalog.md) **trong cùng PR**. Reviewer từ chối PR thêm endpoint mà không cập nhật catalog.

### 4.4. Mẫu prompt khi nhờ AI viết API

Dán đoạn sau vào đầu prompt (Claude Code tự đọc từ `CLAUDE.md` ở gốc repo):

```text
Trước khi viết code:
1. Đọc docs/project-structure.md và docs/api-catalog.md.
2. Tìm trong backend/src/main/java/vn/ipoms/controller, service, repository và frontend/src/domains/*/api
   xem đã có endpoint / service method / hàm API nào làm việc tương tự chưa.
3. Báo lại: danh sách API liên quan đã có, và đề xuất DÙNG LẠI / MỞ RỘNG (thêm query param, thêm field DTO)
   hay TẠO MỚI kèm lý do. Chờ tôi xác nhận rồi mới code.
4. Code theo đúng cấu trúc package và quy ước trong docs/project-structure.md.
5. Cập nhật docs/api-catalog.md cho mọi endpoint thêm mới hoặc thay đổi.

Yêu cầu: <mô tả chức năng>
```
