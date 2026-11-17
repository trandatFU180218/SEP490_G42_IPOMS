# Ghi chú cho minhpd: form đặt đơn RX theo DB V11 bản gộp + V12

Người viết: longht, 17/11/2026. Nguồn: `docs/db/Migrate_V11.sql` (develop 4ace2cb, đã gộp V12) và BE develop
(`5266d7f` lưu 4 đáy prism / địa chỉ / màu gương / ảnh, `7e13e69` nhận biết dịch vụ tráng gương bằng cờ).
longht **không sửa** form đặt đơn (UC-DE-01). Màn Lab / QC / Giám đốc đã đọc các field mới (chỉ hiển thị).
Đường dẫn file:line tính theo `longht` sau commit `a367603`.

## 1. Prism 4 hướng + validate

**DB (`order_eye`):**
- `prism` DECIMAL(4,2) là lăng kính tổng.
- `prism_base_in`, `prism_base_out`, `prism_base_up`, `prism_base_down` DECIMAL(4,2): một mắt có thể có nhiều hướng.
- **Không còn `prism_base`.**

**Lệch hiện tại:** form giữ 4 ô số nhưng vẫn suy ra một `prismBase` để gửi đi.
- [rxOrderFormState.ts:61](../frontend/src/domains/order/components/rxOrderFormState.ts#L61): lấy hướng của ô đầu tiên có số.
- [orderMapper.ts:28](../frontend/src/domains/order/mappers/orderMapper.ts#L28) gửi `prismBase`; dòng 30 gửi thêm 4 đáy.
- Dòng 96–99: đọc ngược `prismBase` về 4 ô.
- Type còn `prismBase`: [types/order.ts:129](../frontend/src/types/order.ts#L129), [types/api/order.ts:32](../frontend/src/types/api/order.ts#L32).

**Cần làm:**
- Bỏ `prismBase` ở form state, request, mapper, type và mock (`mockRxOrder.ts` đang có `prismBase: null`).
- Gửi và đọc thẳng `prismBaseIn/Out/Up/Down` cùng `prism`.

**Validate theo CHECK `chk_order_eye_prism`:**
- `prism` để trống khi và chỉ khi cả 4 đáy đều trống.
- `prism` và từng đáy, nếu có, phải trong khoảng `> 0` và `≤ 20`.
- Không có cùng lúc B.I và B.O.
- Không có cùng lúc B.U và B.D.
- Chưa chốt: bước nhập (0.25 hay 0.5) và việc `prism` có phải bằng tổng vector các đáy không. Nên hỏi nhóm.

**Hiển thị dùng chung:** đã có [utils/prism.ts](../frontend/src/utils/prism.ts) với `formatPrism`, `prismBases`, `hasPrism`. Có thể dùng cho chi tiết đơn.

## 2. Địa chỉ giao / liên hệ của đơn

**DB:** `rx_order.contact_address` VARCHAR(255), có thể trống. Trống nghĩa là dùng địa chỉ chi nhánh / trụ sở.

**Cần làm:**
- Form đã có ô `contactAddress`. Đặt `maxLength` = 255.
- Trống thì gửi `null`, không gửi chuỗi rỗng.
- Hiển thị gợi ý "Theo địa chỉ chi nhánh / trụ sở" như màn Lab đang làm.

## 3. Màu tráng gương theo cờ `is_mirror_coating`

**DB:**
- `additional_service.is_mirror_coating` là cờ trên dịch vụ.
- `order_item.mirror_color` VARCHAR(50) thuộc **từng dòng tròng**, không phải cấp đơn.

**Lệch hiện tại:**
- Nhận biết dịch vụ tráng gương bằng `serviceCode === 'MIRROR'`: [RxAdditionalServices.tsx:18](../frontend/src/domains/order/components/RxAdditionalServices.tsx#L18), [RxOrderFormPage.tsx:292](../frontend/src/domains/order/pages/RxOrderFormPage.tsx#L292).
- `mirrorColor` đang là field cấp đơn ([rxOrderFormState.ts:37](../frontend/src/domains/order/components/rxOrderFormState.ts#L37)).
- `maxLength` đang là 100.

**Cần làm:**
- Đọc cờ `isMirrorCoating` của dịch vụ (BE `7e13e69`).
- Bắt buộc nhập màu khi dòng tròng có dịch vụ tráng gương. BE cho nháp được thiếu, chỉ bắt khi gửi.
- Chuyển `mirrorColor` vào `items[]` và đặt `maxLength` = 50.

## 4. Ảnh sản phẩm của đơn

**DB:** `attachment.rx_order_id`, mỗi file tối đa 10 MB (`chk_attachment_size`).

**BE (api-catalog, các dòng `/rx-orders/{id}/photos`):**
- `POST /rx-orders/{id}/photos` (multipart `photos[]`, chỉ ảnh): chỉ gọi được khi đơn còn là nháp và đã có id.
- `DELETE /rx-orders/{id}/photos/{photoId}`.
- `GET /rx-orders/{id}/photos/{photoId}` trả file.
- `RxOrderResponse.photos[]` {id, fileName, mimeType, fileSize, uploadedAt}.

**Lệch hiện tại:** form chỉ giữ `photoNames` và không gửi file ([types/api/order.ts:102](../frontend/src/types/api/order.ts#L102), `RxOrderPhotos`).

**Cần làm:**
- Lưu nháp trước, sau đó upload ảnh. Xoá ảnh qua `DELETE`.
- Xem ảnh bằng `orderApi.getPhoto` (longht đã thêm hàm này, đọc blob vì cần token).
- Bỏ `photoNames` khỏi request.

## 5. Mã dịch vụ 6 chữ số

**DB:** `additional_service.service_code` CHAR(6), `^[0-9]{6}$` (vd `100023`). Đây là mã Daisy.

**Lệch hiện tại:** FE dùng mã chữ làm khoá nghiệp vụ (`MIRROR`, `BLUE_RELAX`, `OVER_LIMIT`, `SMART_MCOMP`) ở [RxAdditionalServices.tsx:45-52](../frontend/src/domains/order/components/RxAdditionalServices.tsx#L45) và i18n `reference.serviceNames.*`. Mock catalog cũng dùng các mã này.

**Cần làm:** hiển thị `serviceCode` 6 số kèm tên. Không suy luật từ mã: xem mục 6.

**Ô "Mã Daisy" cấp đơn** (`form.serviceCode` cho dịch vụ cắt lắp, [RxAdditionalServices.tsx:61](../frontend/src/domains/order/components/RxAdditionalServices.tsx#L61)): `rx_order` không có cột này. Cần hỏi nhóm bỏ đi hay đưa vào `note`.

## 6. Luật dịch vụ theo cờ (không theo mã)

| Luật hiện tại (theo mã chữ) | Thay bằng (DB V11) |
|---|---|
| `OVER_LIMIT` bắt buộc khi có mắt vượt giới hạn | `additional_service.is_mandatory_over_limit = 1` (chỉ một dịch vụ ACTIVE có cờ này, `uq_additional_service_mandatory`) |
| `MIRROR` bật ô màu gương | `is_mirror_coating = 1` (mục 3) |
| `BLUE_RELAX` không dùng với tròng đổi màu | `service_rule.photochromic_allowed = 0` |
| Dịch vụ theo loại tròng / chiết suất | `service_rule.lens_type_id` (NULL = mọi loại), `min_index_value` (chiết suất tối thiểu) |
| Dịch vụ không dùng với nhuộm màu | `service_rule.tint_allowed = 0` |
| `SMART_MCOMP` (Smart Thin vượt M_comp) | **DB không có cờ.** Hỏi BE / nhóm: thêm cờ hay dùng `technical_limit.lens_design_id` (Smart Thin) |

Dịch vụ không có dòng `service_rule` nào thì hợp với mọi tròng (SC-08). Đã có `useServicesByLens` (dịch vụ theo dòng tròng) nhưng chưa nối vào form.

## Không thuộc V12 nhưng liên quan

- **Mỗi đơn chỉ 1 cặp tròng** (file 00, 16/11): `MAX_ORDER_ITEMS = 1`. Màn Lab đã bỏ cảnh báo "lẫn lớp phủ".
- **be-missing § A** (dòng `SaveRxOrderRequest` ghi "BE bỏ qua contactAddress, mirrorColor, photoNames"): BE `5266d7f` đã lưu địa chỉ, màu gương và ảnh. Khi nối xong thì cập nhật lại dòng này.
