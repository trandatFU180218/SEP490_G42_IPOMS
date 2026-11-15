# Prompt: so type FE với OpenAPI của backend (BE là chuẩn)

Thay `<DOMAIN>` bằng resource cần kiểm (tên thư mục trong `frontend/src/domains`), hoặc `all`. Dán toàn bộ phần dưới vào
AI bạn dùng. Đọc hoặc đính kèm các file:

- JSON OpenAPI của backend đang chạy: `http://localhost:8080/v3/api-docs` (springdoc; lưu ra file rồi đính kèm nếu AI không gọi được URL)
- `docs/api-wiring-guide.md` (quy ước)
- `docs/fe-be-mapping.md`
- `frontend/src/domains/<DOMAIN>/api/*.ts` (hàm service + dòng trạng thái)
- `frontend/src/types/api/index.ts`, `frontend/src/types/api/*.ts`, `frontend/src/types/<DOMAIN>.ts`

---

Bạn so type FE với API backend IPOMS cho domain `<DOMAIN>`. BE thiết kế API; type FE chỉ là tham khảo. **Không sửa code**, chỉ báo cáo.

Với mỗi hàm service FE (dòng trạng thái ghi method + path), tìm operation tương ứng trong `/v3/api-docs` rồi so:
1. Path và method; path param; query param (tên, kiểu, bắt buộc; phân trang `page` / `size` / `sort`).
2. Request body: tên field, kiểu (id và tiền là số, ngày `yyyy-MM-dd`, ngày giờ không offset), nullable / bắt buộc.
3. Response: schema bên trong `ApiResponse.data` (và `PageResponse` nếu là danh sách), từng field như trên.
4. Enum: giá trị phải trùng khít (vd `FULL_RIM`, `WAITING_EVIDENCE`).
5. Mã lỗi khai báo (nếu OpenAPI có) so với bảng lỗi trong `docs/api-wiring-guide.md`.

Báo cáo theo endpoint: `METHOD path` | trạng thái mới đề xuất (KHỚP BE / BE THIẾU FIELD: … / BE-MISSING / LỆCH) |
từng chỗ lệch (FE → BE) | cách sửa type + mapper FE theo BE; dữ liệu màn hình cần mà BE không có (kèm nguồn UC) thì ghi để báo BE.

Cuối báo cáo:
- endpoint BE có mà FE không có hàm;
- hàm FE ghi KHỚP BE nhưng nay lệch.
