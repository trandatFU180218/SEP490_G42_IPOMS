# Domain catalog

Danh mục của System Admin (Report 3 bản 15, UC-SA-07…12, 14; DB V11 `lens_product`, `price_list(_item)`, `technical_limit`,
`additional_service`, `service_rule`, `blank`, `lens_blank_conversion`, `catalog_import`). Màn hình: `roles/admin/pages/*`.

- `api/catalogApi.ts`: đọc các endpoint của form đặt đơn với cờ Admin (`includeUnavailable`, `includeInactive`, `admin`) để có
  thêm dòng ẩn và trường quản trị; ghi `/catalog/lens-products`, `/catalog/{lens,blank}-imports`, `/price-lists`, `/catalog/technical-limits`,
  `/catalog/additional-services` (docs/api-catalog.md § catalog). Form đặt đơn vẫn gọi qua `domains/order` (domain không import domain).
- `hooks/useCatalogAdmin.ts`: thay đổi làm mới nhóm `catalog`, dữ liệu form đặt đơn (`orders/form-data`) và `production` (gợi ý phôi).
- `constants/catalogPolicy.ts`: giới hạn trường theo cột DB, `parsePrice`, tone trạng thái.
- `components/CatalogBadges.tsx`: khả năng đặt, trạng thái bán, trạng thái / hiệu lực bảng giá.

Luật: khả năng đặt do server tính (đang bán, có giá hiệu lực, có phôi quy đổi; GBR-SA-01); giá chỉ đổi qua bảng giá; nhập phôi
tất cả hoặc không. PENDING: ánh xạ cột FILE-01. TODO(BE-V11): `additional_service` chưa có xoá mềm.
