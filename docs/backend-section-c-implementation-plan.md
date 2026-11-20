# Backend Section C implementation plan

Nguồn nghiệp vụ cho các thay đổi sau review: Report 3 v1.6 và các đoạn cập nhật do người dùng cung cấp.
Các checklist cũ cần được đối chiếu với [Contract Section C](api-catalog.md#contract-section-c-theo-report-3-v16)
trước khi dùng để kết luận nghiệm thu.

Trạng thái: `[x]` đã có API phù hợp; `[~]` hoàn thành một phần nhưng còn phụ thuộc tài liệu đầu vào;
`[ ]` chưa triển khai.

## 1. Accountant / Kế toán (14 use cases)

- [x] AC-01 Xem danh sách đại lý: mở rộng `GET /api/v1/dealers` với công nợ, hạn mức khả dụng,
  trạng thái tín dụng, Sales phụ trách, số tiền quá hạn và sắp xếp theo cột được phép.
- [x] AC-02 Xem chi tiết đại lý: mở rộng `GET /api/v1/dealers/{id}` và
  `GET /api/v1/dealers/{id}/credit-status` với thông tin tín dụng, lịch sử Sales và lịch sử
  thay đổi đọc từ Envers.
- [x] AC-03 Cập nhật hạn mức/điều khoản: `PUT /api/v1/dealers/{id}/credit-terms`, bắt buộc lý do,
  audit; theo GBR-AC-04, đơn đã giữ không tự được gỡ cờ sau khi đổi hạn mức.
- [x] AC-04 Đổi Sales phụ trách: `POST /api/v1/dealers/{id}/sales-assignment`, lưu lịch sử và lý do.
- [x] AC-05 Danh sách yêu cầu tín dụng: `GET /api/v1/credit-requests`, gồm
  `pendingByType` trên toàn bộ kết quả theo phạm vi/bộ lọc chung.
- [x] AC-06 Chi tiết yêu cầu tín dụng: `GET /api/v1/credit-requests/{id}`, gồm snapshot tại lúc gửi
  (credit used đã tính cả đơn đang gửi), số liệu hiện tại, đơn đang giữ, chứng từ, thanh toán chờ
  đối soát và 5 quyết định gần nhất.
- [x] AC-07 Duyệt/từ chối yêu cầu tín dụng: action endpoints `approve` và `reject`.
- [x] AC-08 Danh sách yêu cầu thanh toán: `GET /api/v1/payment-requests`, gồm tổng số lượng/số
  tiền theo trạng thái và filter Sales phụ trách.
- [x] AC-09 Chi tiết yêu cầu thanh toán: `GET /api/v1/payment-requests/{id}` và
  `GET /api/v1/payment-requests/{id}/allocation-preview`.
- [x] AC-10 Đối soát thanh toán: action endpoints `confirm` và `reject`, áp dụng four-eyes và ghi
  `payment_allocation` theo hạn thanh toán cũ nhất.
- [x] AC-11 Xuất yêu cầu thanh toán: `GET /api/v1/payment-requests/export`, giới hạn 10.000 dòng,
  metadata, tổng theo trạng thái, tên file chuẩn và audit sự kiện export.
- [x] AC-12 Xuất thống kê sản xuất: `GET /api/v1/reports/production-statistics/export`, gồm
  `Summary` so sánh kỳ và `Details` nguồn số liệu, giới hạn 50.000 dòng và audit.
- [x] AC-13 Xem thống kê sản xuất và nguồn số liệu: `GET /api/v1/reports/production-statistics`
  và `/sources`.
- [x] AC-14 Xác minh mã đại lý: `PUT /api/v1/dealers/{id}/verify-code`.

## 2. Director / Giám đốc (9 use cases)

- [x] DR-01 Dashboard tổng quan: `GET /api/v1/dashboard/overview`; drill-down `/sources` lọc đúng
  số liệu được bấm (sản lượng, doanh thu, bảo hành, lỗi, tháng, nhóm lỗi, thiết kế, cảnh báo).
- [x] DR-02 Phân tích sản phẩm: `GET /api/v1/dashboard/products`; drill-down theo dòng/ô heatmap.
- [x] DR-03 Phân tích sử dụng phôi: `GET /api/v1/dashboard/blanks`; drill-down theo phôi dùng,
  remake, chiết suất/base, đường kính, ADD, hãng và family.
- [~] DR-04 Thống kê kỹ thuật RX: tách Smart Thin vượt Mcomp khỏi cờ vượt giới hạn chung.
  Tỷ lệ phụ phí và ba nhóm phủ đặc biệt để PENDING tới khi GBR-DR-07 được duyệt.
- [x] DR-05 Xuất dashboard: `GET /api/v1/dashboard/{screen}/export`, có kỳ hiện tại/so sánh/
  chênh lệch/%, sheet nguồn, giới hạn 50.000 dòng, tên file chuẩn và audit.
- [x] DR-06 Danh sách yêu cầu phê duyệt: `GET /api/v1/approval-requests`, gồm
  `pendingByType` không bị thu hẹp bởi filter type/status.
- [x] DR-07 Chi tiết yêu cầu phê duyệt: `GET /api/v1/approval-requests/{id}`, gồm hồ sơ đại lý,
  chi nhánh, chi tiết đơn/sản phẩm và 5 quyết định gần nhất.
- [x] DR-08 Khi duyệt `NEW_DEALER_TERMS`, kích hoạt tài khoản và gửi mật khẩu tạm sau commit.
  Director duyệt/từ chối được `DEALER_DISCOUNT`. Việc Sales tạo đề xuất thuộc UC-SL-14.
- [x] DR-09 Tra cứu tròng/phôi hoàn thành: dùng `GET /api/v1/lens-products?page=...`,
  `GET /api/v1/blanks?page=...` và `GET /api/v1/blanks?lensId=...`.

Director cũng dùng lại danh sách/chi tiết đại lý và yêu cầu tín dụng của Accountant với data scope toàn hệ thống.

## 3. System Admin (16 use cases)

- [x] SA-01 Vai trò/quyền: `roles`, `permissions`.
- [x] SA-02 Tài khoản người dùng: `users`.
- [x] SA-03 Gán vai trò: `PUT /api/v1/users/{id}/roles`.
- [x] SA-04 Kích hoạt/vô hiệu hóa tài khoản: action endpoints hiện có.
- [x] SA-05 Đặt lại mật khẩu/PIN: action endpoints hiện có.
- [x] SA-06 Nhân viên: controller/service/DTO/mapper/specification đúng package.
- [x] SA-07 Bảng giá: CRUD bảng giá và item theo phiên bản.
- [x] SA-08 Công bố phiên bản bảng giá: `POST /api/v1/price-lists/{id}/publish` và job kích hoạt theo ngày hiệu lực.
- [x] SA-09 Giới hạn kỹ thuật: `technical-limits`.
- [x] SA-10 Dịch vụ bổ sung: `additional-services`.
- [x] SA-11 Danh mục sản phẩm: `lens-products`.
- [x] SA-12 Import danh mục sản phẩm: endpoint import/validate/history hiện có.
- [x] SA-13 Tham số hệ thống: `system-parameters`.
- [~] SA-14 Có validate/import FILE-05, lịch sử và chi tiết. PENDING cho cách xử lý Brand/Material trống
  và Index số khớp nhiều mã danh mục. Preview báo lỗi các dòng đó.
- [x] SA-15 Công đoạn sản xuất: controller/service/DTO/repository đúng package, có version và bảo vệ QC step.
- [x] SA-16 Mã lỗi: controller/service/DTO/repository đúng package, không xoá mã đã được sử dụng.

## 4. Thứ tự thực hiện

1. Nền tảng tài chính: truy vấn công nợ, phân bổ thanh toán, DTO/filter/specification và migration bổ sung nếu cần.
2. Luồng Accountant: đại lý, yêu cầu tín dụng, đối soát thanh toán, thống kê sản xuất.
3. Luồng Director: yêu cầu phê duyệt, bốn dashboard, xuất báo cáo, tra cứu.
4. Khoảng trống Admin: nhân viên, bảng giá, import phôi, công đoạn sản xuất, mã lỗi.
5. Cập nhật `docs/api-catalog.md`, kiểm thử service/controller và chạy toàn bộ `mvnw.cmd test`.

Tiến độ endpoint và trạng thái nghiệm thu được ghi riêng trong API Catalog.
Mốc tính công nợ vẫn theo luồng tài chính hiện có. Báo cáo doanh thu dùng ngày giao thành công.
Test backend kiểm tra quyền truy cập, khóa xác nhận song song, điều kiện doanh thu, export, FILE-05
và việc cấp mật khẩu tạm. Chạy riêng smoke test MySQL khi áp dụng migration trên DB mới hoặc DB đã có dữ liệu.

## 5. Quy tắc không tự quyết

- Report 3 v1.6 là nguồn nghiệp vụ cho các thay đổi trong lượt này.
- Quy tắc chưa được chốt sẽ ghi `// PENDING` hoặc cấu hình bằng `system_parameter`; không hard-code.
- Mọi thay đổi schema mới đặt trong migration riêng, có chú thích `WHY` và `WHAT`; không sửa ý nghĩa baseline V11.
