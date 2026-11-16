# Rà lại code theo DB V11 (Migrate_V11.sql bản 15/11/2026)

Đối chiếu `docs/db/Migrate_V11.sql` với nhánh `longht` tại `eb7518d` (đã merge `origin/develop` `5a81511`). Chỉ kiểm tra, không sửa
code. Chỗ lệch đã ghi trong [db-v11-update-check.md](db-v11-update-check.md) và [fe-db-v11-gap.md](fe-db-v11-gap.md) không báo lại,
trừ khi trạng thái đã đổi (mục C).

**Cập nhật 16/11:** repo đã thay bằng bản 16/11 (`Migrate_V11 (2).sql`). Bản này chỉ khác bản 15/11 ở 4 chỗ:
`lens_product.lw_name` VARCHAR(100) → `lw_code` VARCHAR(20); bỏ `rx_order.lw_code`; `rx_order.order_code` VARCHAR(40) → VARCHAR(70);
ghi chú `production_job.job_no`. Số dòng SQL trích dưới đây theo bản 15/11 (lệch ±3 dòng sau dòng 584).

Cách kiểm:
- Enum: script so mọi `CHECK (... IN (...))` của SQL với tập chuỗi trong `frontend/src` và enum Java.
- Entity: script so tên bảng, cột, NOT NULL, độ dài, DECIMAL của mọi entity với SQL.
- Mock: quét `mock-data.json` và dữ liệu mock trả về theo các CHECK và độ dài.
- Còn lại (form, DTO, seed) kiểm tay từng file.

**Đã khớp, không báo:**
- 41 cột enum có CHECK: FE và Java trùng từng giá trị, trừ GIFT và `DEALER_DISCOUNT` (đã biết).
- 14 trạng thái đơn: `ORDER_STATUS_ID` ở `constants/orderRules.ts:12-15` ↔ seed SQL `order_status`.
- 10 role.
- 16 key tham số hệ thống FE dùng đều có trong seed `system_parameter` (SQL:1364-1380); `DIA_MAX` không có (đã biết, gap B23).
- Luật form:
  - bước 0.25 cho SPH / CYL / ADD, PD bước 0.5, AXIS 0–180 và để trống khi CYL = 0 (`utils/zenoptic/orderValidation.mjs:137-145`);
  - mã số thuế 10 / 13 số (`domains/dealer/constants/dealerPolicy.ts:5`);
  - file ≤ 10MB (`constants/systemParams.ts:26`);
  - lý do không sản xuất ≥ 20 ký tự (`constants/productionRules.ts:82`);
  - OK + NG = số tròng của JOB, nên NG ≤ 2 (`domains/production/constants/jobRules.ts:63-66`).
- Công đoạn của đơn: 1, 2, 3, 5 bắt buộc, 4 tuỳ chọn (`constants/productionRules.ts:95`; mock trả lỗi ở field `stageIds`).
- Đơn tối đa 3 dòng; mỗi mắt đặt 0 hoặc 1 tròng; gửi `pairType` (`constants/orderRules.ts:27`, `:35`).
- Mã nghiệp vụ trong mock khớp các REGEXP: CR, AP, PR, nội dung chuyển khoản, WT, WR, SH, HC/AR.
- Entity Java khớp SQL; chỉ thiếu các cột GENERATED, đúng thiết kế.

## A. FE lệch SQL

| file:line | Hiện tại | SQL | Cách sửa | Mức |
|---|---|---|---|---|
| `frontend/src/data/mock-data.json:2414-2502`; luật dịch vụ dựa vào mã: `domains/order/utils/referenceOrder.ts:56-62`, `domains/order/components/RxAdditionalServices.tsx:46-53`, `services/mock/mockAdminSeed.ts:156` | `serviceCode` là mã gợi nhớ: `TINT_SOLID`, `TINT_GRADIENT`, `MIRROR`, `SMART_THIN`, `PRISM`, `SMART_MCOMP`, `BLUE_RELAX`, `OVER_LIMIT`, `RUSH`. Form RX nhận ra dịch vụ vượt giới hạn / Smart Mcomp / Blue Relax bằng các mã này | `additional_service.service_code` CHAR(6), CHECK `^[0-9]{6}$` (SQL:474, 492); dịch vụ vượt giới hạn đánh dấu bằng `is_mandatory_over_limit` (SQL:479) | Seed mock đổi sang mã 6 số. Luật FE không dựa vào mã gợi nhớ: OVER_LIMIT theo `is_mandatory_over_limit`; SMART_MCOMP, BLUE_RELAX, tint… cần BE cho cách nhận biết (xem D3) | Should (thành Blocker khi nối API dịch vụ) |
| `frontend/src/data/mock-data.json:411, 566, 576, 624, 634, 878, 888` (đơn 102, 104, 105, 109) | Mắt có `cyl: 0` nhưng `axis: 0` | `chk_order_eye_axis_cyl`: `cyl <> 0 OR axis IS NULL` (SQL:672) | Seed mock đặt `axis: null` khi CYL = 0 | Nice |
| Mock trả ngày giờ có múi giờ: 22 chỗ `new Date().toISOString()` trong `services/mock/*.ts` (vd `mockProduction.ts:242`, `:265`); 7 giá trị `+07:00` trong `mock-data.json` | Chuỗi có `Z` hoặc `+07:00` | DATETIME giờ Việt Nam, không offset (SQL dòng 4–7; `docs/api-wiring-guide.md`) | Không ảnh hưởng hiển thị: `constants/dateRules.ts:16-21` đọc được cả hai dạng. Khi tiện, cho mock trả `yyyy-MM-ddTHH:mm:ss` không offset cho giống BE | Nice |
| `frontend/src/roles/sales/components/CreateBranchDialog.tsx:14`, `:78` | `email` của chi nhánh là ô bắt buộc | `branch.email` VARCHAR(100) **NULL** (SQL:151) | CẦN XÁC NHẬN: nghiệp vụ (GBR-SL-05) có bắt buộc email chi nhánh không; không bắt buộc thì bỏ khỏi danh sách bắt buộc | Nice |
| `frontend/src/roles/sales/pages/CreateDealerPage.tsx:23` | `taxCode` bắt buộc khi tạo đại lý | `dealer.tax_code` **NULL**, ghi chú "required before ordering (DR-03)" (SQL:116) | CẦN XÁC NHẬN: cho tạo đại lý chưa có mã số thuế rồi chặn lúc đặt đơn (DR-03), hay giữ bắt buộc ngay khi tạo | Nice |

## B. BE (entity / DTO) lệch SQL — để báo trenpt

Entity: không lệch. Chỉ `Role.permissions` dùng `@JoinTable role_permission`, đúng thiết kế. Các DTO đơn hàng dưới đây hiện **chưa có
service nào dùng** (`service/order/impl` chỉ có `package-info.java`), nên nên sửa trước khi viết service.

| file:line | Hiện tại | SQL | Đề xuất |
|---|---|---|---|
| `backend/src/main/java/vn/ipoms/dto/request/order/SaveRxOrderRequest.java:34-35` | `storeStaffName` `@Size(max = 60)` | `rx_order.store_staff_name` VARCHAR(100) (SQL:558) | `@Size(max = 100)`. FE cho nhập 100, nên tên 61–100 ký tự sẽ bị BE trả 400 |
| `SaveRxOrderRequest.java:38` | `priorityId` (Long) | Không có cột mức ưu tiên; có `rx_order.is_urgent` TINYINT(1) NOT NULL (SQL:565) | Bỏ `priorityId`, thêm `Boolean isUrgent` |
| `backend/src/main/java/vn/ipoms/dto/request/order/OrderEyeRequest.java:33-37` | `prism` + 4 số `prismBaseIn/Out/Up/Down` | `order_eye.prism` DECIMAL(4,2) + `prism_base` VARCHAR(2) ∈ BI/BO/BU/BD, đi cặp (SQL:661-662, 674) | Đổi thành `prism` + `prismBase` (enum `PrismBase` đã có). FE cũng đang giữ 4 hướng đáy (gap B11, đã biết) |
| `OrderEyeRequest.java:40-41`; `backend/src/main/java/vn/ipoms/dto/request/order/OrderItemRequest.java:24-27` | Số lượng theo mắt `quantity` (`@PositiveOrZero`, không có trần); item không có `pairType`; `items` không giới hạn số dòng | SQL: `order_item.pair_type` (SQL:621), `order_item.quantity` (SQL:622), không có số lượng theo mắt. Quyết định 15/11: tối đa 3 dòng, bỏ `quantity` (xem D1) | Thêm `pairType` cho item; số lượng mắt 0 / 1 hoặc bỏ hẳn; `@Size(max = 3)` cho `items` |
| `OrderEyeRequest.java:22-31` | `sph`, `cyl`, `axis`, `addPower`, `pdFar`… kiểu `Double`, không ràng buộc | DECIMAL(5,2) / (4,2) / (4,1) / SMALLINT, cùng các CHECK bước và miền giá trị (SQL:653-674) | Dùng `BigDecimal` / `Integer` và kiểm bước 0.25 / 0.5, axis 0–180 ở service, để trả 400 thay vì lỗi constraint của MySQL (500) |
| `SaveRxOrderRequest.java` (cả file) | Không có `customerPhone` | `rx_order.customer_phone` VARCHAR(15) (SQL:560) | Thêm `@Size(max = 15) customerPhone` nếu form đơn cần (FE đang gửi `contactPhone`, PENDING BE) |
| `backend/src/main/java/vn/ipoms/dto/request/order/SubmitRxOrderRequest.java:19-20` | `discountApprovalReason` `@Size(max = 255)` | `rx_order.hold_reason` VARCHAR(500) (SQL:564) | Nâng 500 cho khớp, hoặc giữ 255 nếu cố ý (FE cũng giới hạn 255) |
| `backend/src/main/java/vn/ipoms/dto/request/auth/PinLoginRequest.java:18` | Mã nhân viên `@Size(max = 45)` | `employee.employee_code` VARCHAR(20) (SQL:88) | `@Size(max = 20)` nếu ô này chỉ nhận mã nhân viên |

## C. Chỗ lệch đã biết nay đã hết hoặc đã đổi

| Nguồn | Mục | Trạng thái mới |
|---|---|---|
| db-v11-update-check.md | A1 Tuyến → công đoạn theo đơn | **Hết**: `2053458` |
| db-v11-update-check.md | A2 Định dạng mã trong mock | **Hết**: `0c1a2ca` |
| db-v11-update-check.md | A3 `rx_order.lw_code` | **Hết** (DB 16/11): SQL chuyển sang `lens_product.lw_code`, bỏ `rx_order.lw_code`; FE hiện theo từng dòng (`2695da2`), Admin `lwCode` ≤ 20 |
| db-v11-update-check.md | A4 Độ dài ô nhập (tên khách, ghi chú, màu nhuộm, đại lý / chi nhánh, số JOB) | **Hết**: `91718d4` |
| fe-db-v11-gap.md | B12 Số lượng theo mắt | **Đổi**: FE chỉ cho 0 / 1 và gửi `pairType` (`d03a177`). Còn lệch SQL ở `order_item.quantity`, xem D1 |
| fe-db-v11-gap.md | C13 `route_stage` / `production_route_id` | **Hết**: DB bỏ, FE theo `rx_order_stage` (`2053458`) |

Còn nguyên, không đổi: `corridor_mm` dạng số (A31); GIFT; `DEALER_DISCOUNT`; 4 hướng đáy prism (B11); xoá mềm `warranty_ticket`;
`CodeType.AP` in `AR-` (Báo trenpt (a)); đơn lẫn lớp phủ (Báo trenpt (d)).

## D. Câu hỏi cần nhóm / DN chốt

1. **`order_item.quantity` và giới hạn 3 dòng.** SQL bản 15/11 vẫn có `quantity` SMALLINT NOT NULL CHECK > 0 (SQL:622, 642) và không
   có CHECK `line_no` 1–3 (SQL:619, 640). Quyết định 15/11 (cô My) là bỏ `quantity`, mỗi dòng một cặp hoặc một mắt, tối đa 3 dòng.
   Nhờ trenpt cập nhật SQL (Báo trenpt (c)). FE đã làm theo quyết định nên không tính là lỗi FE.
2. **LW code: đã chốt ở DB 16/11.** `lens_product.lw_code` VARCHAR(20) (cột "Ten ghep LW", vd PV5UWW), đọc qua
   `order_item.lens_product_id`, không chép vào đơn; `rx_order.lw_code` bị bỏ. FE đã theo: Admin dùng `lwCode` tối đa 20
   (`LW_CODE_MAX`), chi tiết đơn CS / Lab hiện `lwCode` theo từng dòng.
3. **Nhận biết dịch vụ đặc biệt khi `service_code` là 6 số.** Form RX có luật riêng cho dịch vụ vượt giới hạn, Smart Mcomp,
   Blue Relax (photochromic), nhuộm màu… Dịch vụ vượt giới hạn đã có cờ `is_mandatory_over_limit`; các dịch vụ khác nhận biết bằng
   gì? Thêm cột loại dịch vụ, hay chốt danh sách mã 6 số cố định trong seed? (liên quan mục A dòng 1)
4. **Email chi nhánh, mã số thuế đại lý lúc tạo** (mục A dòng 4, 5): FE đang bắt buộc, DB cho NULL. Nghiệp vụ muốn bắt buộc ở bước nào?

## Tổng số mục

| Phần | Blocker | Should | Nice | Cần xác nhận |
|---|---|---|---|---|
| A. FE | 0 | 1 | 4 | 2 (trong 4 mục Nice) |
| B. BE | 8 mục (không xếp mức; 2 mục ảnh hưởng FE ngay khi nối đơn: `storeStaffName` 60, `priorityId` / `isUrgent`) | | | |
| C. Đã đổi | 6 | | | |
| D. Câu hỏi | 4 | | | |
