# Rà lại Kế toán (C.10) — 08/12/2026

Đối chiếu ghi nhận của người kiểm thử với mã nguồn hiện tại và Report 3 v1.7. Lần này chỉ rà soát, không gửi yêu cầu lưu, duyệt hay từ chối. API local không chạy, nên kết luận dưới đây dựa vào mã nguồn và ghi nhận trên màn đã có.

## Các điểm khớp và hai lưu ý

- **Chi tiết đại lý:** đúng 5 tab Tổng quan, Tín dụng, Sales phụ trách, Chi nhánh và Lịch sử. Luồng xác minh mã `TMP` có màn riêng và có điểm vào từ danh sách. [Chi tiết đại lý](../../frontend/src/domains/dealer/pages/DealerDetailPage.tsx#L121) · [Xác minh mã](../../frontend/src/roles/accountant/pages/DealerCodeVerificationPage.tsx#L60)
- **Điều khoản tín dụng:** lời nhắc ghi hạn mức mới áp cho đơn gửi sau, kỳ hạn mới áp cho đơn giao sau. Câu tiếp theo, “Đơn đã gửi hoặc đang bị giữ không đổi”, cần làm rõ: nếu **tăng** hạn mức, BE kiểm tra lại và có thể tự gỡ giữ đơn đủ điều kiện theo GBR-AC-16. Đã bổ sung ngoại lệ vào lời nhắc ngày 08/12. [Lời nhắc](../../frontend/src/locales/vi/dealer.json#L371) · [BE gỡ giữ đơn](../../backend/src/main/java/vn/ipoms/service/dealer/impl/DealerServiceImpl.java#L560)
- **Xác nhận thanh toán:** bảng phân bổ dự kiến có mã đơn, hạn trả, số còn nợ trước/sau, tiền phân bổ và phần dư trả trước. BE xếp mốc giao sớm nhất trước, trùng mốc thì mã đơn nhỏ nhất trước. Phần tổng hợp đối chiếu **công nợ** và **hạn mức còn lại** trước/sau. Hạn mức đã cấp không thay đổi khi xác nhận thanh toán. [Dialog](../../frontend/src/domains/finance/components/ReconcilePaymentDialogs.tsx#L90) · [Thứ tự phân bổ](../../backend/src/main/java/vn/ipoms/repository/order/RxOrderRepository.java#L149)
- **Từ chối thanh toán:** BE lưu lý do và quyết định, không tạo phân bổ nên công nợ giữ nguyên. Sales xem lý do trên chi tiết phiếu. Lần rà này chưa xác nhận một thông báo chủ động ngoài màn hình. [BE](../../backend/src/main/java/vn/ipoms/service/finance/impl/PaymentRequestServiceImpl.java#L507) · [Màn Sales](../../frontend/src/roles/sales/pages/PaymentRequestDetailPage.tsx#L160)

## ĐX-21 · Chuẩn hóa CYL — chờ nghiệp vụ xác nhận

Ghi nhận phương án nhận cả hai dạng và chuyển về dạng CYL âm, đồng bộ SPH/CYL/AXIS trước khi kiểm giới hạn và tính phí. Chờ cô My hoặc chú Thế Anh xác nhận nhà máy dùng dạng CYL âm và duyệt quy tắc chuẩn hóa. Giữ riêng lỗi hiển thị phí trên đơn 67, đã có đầu việc trả số lượng và thành tiền dịch vụ. [Đơn 67](../be-missing-for-review.md#L636) · [Case 12](../be-missing-for-review.md#L664)

## ĐX-22 · Bỏ hai dòng cũ khỏi khối Chứng từ

**Đã sửa FE 08/12** ([statistics-check-261208.md](statistics-check-261208.md#việc-2-thay-đổi)). Ghi nhận trước khi sửa: API nộp chứng từ chỉ nhận `files`, đúng UC-SL-10. `EvidenceBlock` vẫn render “Ngày chuyển khoản” và “Số tham chiếu ngân hàng”. Đề xuất FE bỏ hai dòng này khỏi khối Chứng từ và kiểm tra các màn dùng chung component, gồm Kế toán và Sales. Giữ người/thời điểm nộp và file biên lai. Ngày nhận và mã tham chiếu vẫn là trường Kế toán nhập khi xác nhận và được hiển thị trong phần kết quả xác nhận. Report giữ nguyên luật chứng từ. [API nộp file](../../backend/src/main/java/vn/ipoms/controller/finance/PaymentRequestController.java#L62) · [Hai dòng đang hiện](../../frontend/src/domains/finance/components/EvidenceBlock.tsx#L63) · [Ô nhập khi xác nhận](../../frontend/src/domains/finance/components/ReconcilePaymentDialogs.tsx#L103)

## ĐX-23 · Một định nghĩa thống kê cho hai vai trò

- **Lab Leader:** `/reports/production` mở Thống kê thợ, mặc định **Tháng này**, gọi `/reports/worker-statistics` và xuất CSV. Có sản lượng gộp, phút trung bình và số lần làm nhanh. [Route](../../frontend/src/roles/lab-lead/routes.ts#L38) · [Màn thống kê thợ](../../frontend/src/roles/lab-lead/pages/WorkerStatisticsPage.tsx#L24)
- **Kế toán:** cùng URL mở Thống kê sản xuất, mặc định **Tháng trước**, có kỳ so sánh và gọi `/reports/production-statistics`. Màn có nhóm chỉ số tròng đạt QC2, sản lượng theo công đoạn, tỷ lệ đạt QC lần đầu và năng suất QC. API thống kê sản xuất đã có `fastScans`, nhưng phần tính Remake hiện gộp `is_rework` với `REMAKE`, chưa có nhóm Rework riêng và chưa phân loại rõ `WARRANTY_REMAKE`. [Route](../../frontend/src/roles/accountant/routes.ts#L33) · [Màn Kế toán](../../frontend/src/domains/report/pages/ProductionStatisticsPage.tsx#L29) · [BE tổng hợp](../../backend/src/main/java/vn/ipoms/service/report/impl/ProductionStatisticsServiceImpl.java#L210)
- **Đã sửa 08/12, theo quyết định giữ 2 màn riêng và 2 kỳ mặc định riêng:** hai API dùng chung nguồn và hàm `WorkerOutputRules` cho Sản lượng (Gốc / Rework / Remake, `WARRANTY_REMAKE` vào Remake), NG, Lỗi quy cho thợ và Làm nhanh bất thường. Tên ĐX-24 dùng ở cả 2 màn và 2 file xuất. `/worker-statistics` có kiểm quyền. Bản trước của mục này ghi "chốt kỳ mặc định chung" và "SC-36 mục tiêu là một màn". Hai ý đó **sai** so với quyết định 08/12 và đã bỏ. Chi tiết, số kiểm thử Case 13 và đề xuất tách SC-36 nằm ở [statistics-check-261208.md](statistics-check-261208.md).

## Nội dung đề xuất cập nhật Report

### SC-09 · Biến thể Kế toán

- **Tìm và lọc:** mã/tên/MST đại lý, Sales phụ trách, trạng thái tín dụng, trạng thái mã và trạng thái tài khoản. Mặc định đại lý hoạt động, mã tăng dần.
- **Cột:** mã và nhãn mã tạm, tên, Sales, hạn mức, công nợ, đơn mở, tín dụng đã dùng/còn lại, trạng thái tín dụng, trạng thái đại lý và số tiền/số đơn quá hạn.
- **Thao tác:** mở chi tiết. Nhãn mã cần xác minh mở luồng xác minh khi đại lý đủ điều kiện. Mục Field Description hiện ghi Export nhưng biến thể Kế toán trên web chưa có nút này. Nhóm cần chốt bỏ mục Export ở biến thể Kế toán hay bổ sung tính năng. [SC-09](Report3_v1.7#L9298) · [Cột và bộ lọc hiện tại](../../frontend/src/domains/dealer/pages/DealerListPage.tsx#L65)

### SC-31 · Field Description

- **Danh sách:** tìm kiếm và lọc theo loại, trạng thái, đại lý, Sales, khoảng ngày. Mặc định chờ duyệt, cũ nhất trước. Cột gồm mã, loại, đại lý, Sales, đơn liên quan, số tiền, người lập, thời điểm lập, thời gian chờ và trạng thái.
- **Chi tiết:** thông tin yêu cầu và đại lý, đơn bị giữ hoặc hạn mức đề xuất, lý do và tệp đính kèm nếu có. Bảng tín dụng đối chiếu lúc lập với hiện tại. Hiển thị yêu cầu gần đây và thông tin quyết định/đóng khi có.
- **Duyệt/từ chối:** chỉ có thao tác quyết định với yêu cầu đang chờ và người có quyền. Duyệt tăng hạn mức nhập hạn mức duyệt, có thể ghi chú. Từ chối bắt buộc lý do. Cả hai có bước xác nhận. Mô tả này đối chiếu từ mã, chưa kiểm thử trạng thái chờ trên web. [SC-31](Report3_v1.7#L3225) · [Danh sách](../../frontend/src/domains/finance/pages/CreditRequestListPage.tsx#L60) · [Chi tiết và quyết định](../../frontend/src/domains/finance/pages/CreditRequestDetailPage.tsx#L216)

### SC-40 · Field Description cho Kế toán

- **Thông tin phiếu:** mã và trạng thái, nội dung chuyển khoản, người/thời điểm tạo, ghi chú, mã/tên đại lý, Sales, số tiền yêu cầu và công nợ lúc tạo.
- **Công nợ và chứng từ:** công nợ hiện tại, đơn mở, tín dụng đã dùng/còn lại, chứng từ và lịch sử. Ghi người/thời điểm nộp và file. Hai dòng cũ thuộc ĐX-22.
- **Xác nhận:** số tiền RX thực nhận, ngày nhận và mã tham chiếu bắt buộc. Bảng phân bổ dự kiến có số còn nợ và số phân bổ theo đơn, tiền trả trước, công nợ và tín dụng còn lại trước/sau. Sau xác nhận hiển thị kết quả và phân bổ đã lưu.
- **Từ chối:** lý do bắt buộc. Chỉ hiện thao tác xác nhận/từ chối khi chứng từ đã nộp, và kiểm quyền quyết định theo nguyên tắc người nộp không tự duyệt. [SC-40](Report3_v1.7#L3273) · [Chi tiết phiếu](../../frontend/src/roles/accountant/pages/PaymentReviewDetailPage.tsx#L73) · [Hai dialog](../../frontend/src/domains/finance/components/ReconcilePaymentDialogs.tsx#L90)

## UC-AC-06/07 · Chưa kiểm trên web

Phiên review không có yêu cầu tín dụng đang chờ. Dùng dữ liệu demo đã có một `RELEASE_HELD_ORDER` và một `RAISE_LIMIT` ở trạng thái `PENDING` để kiểm tra chi tiết và mở hai dialog. Đóng lại trước bước xác nhận nếu vòng rà vẫn chỉ xem. Kết quả lưu, tự gỡ giữ và tranh chấp xử lý đồng thời là phạm vi kiểm thử riêng có dữ liệu thử nghiệm.
