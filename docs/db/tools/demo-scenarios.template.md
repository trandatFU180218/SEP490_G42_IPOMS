# Kịch bản demo IPOMS – ngày demo {{demo_date}}

> File này do `python docs/db/tools/build_demo_data.py --demo-date {{demo_date}}` sinh ra cùng `docs/db/ipoms-data-demo.sql`.
> Đổi ngày demo thì chạy lại lệnh, mã trong bảng đổi theo. Đừng sửa tay: sửa `docs/db/tools/demo-scenarios.template.md`.

Dữ liệu có {{orders}} đơn, {{jobs}} JOB, từ {{start}} tới {{last_moment}}. Đồng hồ máy chạy BE phải đúng ngày demo thì các màn lọc
theo tháng hiện tại mới có số.

## Trước giờ demo

1. Sinh lại dữ liệu theo đúng ngày demo, nạp vào DB rỗng, chép ảnh vào thư mục upload (xem [docs/db/README.md](db/README.md)).
2. Bật BE, chạy `check_demo_screens.py` (lệnh đầy đủ ở README trên) để chắc màn nào cũng có số.
3. Đăng nhập thử từng tài khoản. Mật khẩu và PIN là bộ dùng chung của dữ liệu seed, không ghi ở đây.
4. Mỗi dòng dưới đây dùng bản ghi riêng, làm theo thứ tự nào cũng được, trừ các điểm ghi ở [Lưu ý khi demo](#lưu-ý-khi-demo). Bản ghi đã bấm rồi thì dùng bản dự phòng; diễn tập
   xong phải nạp lại dữ liệu.

| Tài khoản | Vai trò | Ghi chú |
|---|---|---|
| `dealer`, `branch` | Đại lý DLR-HN-001 và chi nhánh CN-01 | Còn nhiều hạn mức: đã dùng {{dealer.DLR-HN-001.used}} / {{dealer.DLR-HN-001.limit}} đ, có {{dealer.DLR-HN-001.overdue}} đơn quá hạn |
| `dealer_hcm`, `branch_hcm1`, `branch_hcm2` | Đại lý DLR-HCM-002, 2 chi nhánh | Gần hạn mức: {{dealer.DLR-HCM-002.used}} / {{dealer.DLR-HCM-002.limit}} đ |
| `dealer_dn`, `branch_dn1` | Đại lý DLR-DN-003 | Vượt hạn mức: {{dealer.DLR-DN-003.used}} / {{dealer.DLR-DN-003.limit}} đ, {{dealer.DLR-DN-003.overdue}} đơn quá hạn, đơn mới bị giữ |
| `dealer_hp` | Đại lý DLR-HP-004, không có chi nhánh | Trong hạn mức: {{dealer.DLR-HP-004.used}} / {{dealer.DLR-HP-004.limit}} đ |
| `sales`, `cs`, `lablead`, `qc`, `accountant`, `director`, `admin` | Nhân viên | Đăng nhập web |
| `worker` | Công nhân | Trạm sản xuất: mã `worker` + PIN. `W02`–`W05` dùng cùng PIN |

## Đại lý và chi nhánh

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Đại lý | `dealer` | Đơn mới | Tạo đơn RX → chọn chi nhánh, cấu hình tròng, nhập thông số → Gửi đơn | Đơn được cấp mã tiếp theo trong tháng, trạng thái Chờ tiếp nhận; không hiện chiết khấu | Tạo đơn khác |
| Đại lý | `dealer` | {{dealer_returned.1.code}} | Đơn hàng → mở đơn bị trả → sửa thông số → Gửi lại đơn | Đơn về Chờ tiếp nhận, CS thấy phần đã sửa | {{dealer_returned.2.code}} |
| Đại lý | `dealer` | {{dealer_recall.1.code}} | Đơn hàng → mở đơn → Yêu cầu thu hồi đơn → nhập lý do → Gửi yêu cầu thu hồi | Yêu cầu chờ CS quyết định | {{dealer_recall.2.code}} |
| Đại lý | `dealer` | Công nợ DLR-HN-001 | Tình trạng tín dụng | Có đơn trong hạn, sắp đến hạn, quá hạn; phiếu thanh toán đang chờ | `dealer_hcm` |
| Chi nhánh | `branch` | {{branch_returned.1.code}} | Đơn hàng → mở đơn bị trả → sửa → Gửi lại đơn | Đơn về Chờ tiếp nhận | {{branch_returned.2.code}} |
| Chi nhánh | `branch` | {{branch_recall.1.code}} | Mở đơn → Yêu cầu thu hồi đơn → nhập lý do → Gửi yêu cầu thu hồi | Yêu cầu chờ CS quyết định | {{branch_recall.2.code}} |
| Chi nhánh | `branch_hcm1` | Đơn của CN-01 | Đơn hàng | Chỉ thấy đơn của chi nhánh mình; `dealer_hcm` thấy cả hai chi nhánh | `branch_hcm2` |

## CS

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| CS | `cs` | {{cs_receive.1.code}} | Đơn hàng → mở đơn → Nhận đơn | Đã tiếp nhận, đơn vào hàng chờ của Lab | {{cs_receive.2.code}}, {{cs_receive.3.code}}, {{cs_receive.4.code}} |
| CS | `cs` | {{cs_return.1.code}} | Mở đơn → Trả đơn để làm rõ → nhập lý do → Gửi | Trả lại để làm rõ, người đặt thấy lý do | {{cs_return.2.code}} |
| CS | `cs` | {{cs_recall.1.code}} (chờ tiếp nhận) | Mở đơn → Duyệt thu hồi | Đơn về Trả lại để làm rõ | {{cs_recall.2.code}} (đã tiếp nhận) |
| CS | `cs` | {{cs_recall.3.code}} (đã phát lệnh, JOB {{cs_recall.3.job}} chưa bắt đầu) | Mở đơn → Từ chối thu hồi → nhập lý do | Đơn giữ nguyên, người đặt thấy lý do từ chối | {{cs_recall.4.code}} |
| CS | `cs` | {{cs_cannot.1.code}} | Mở đơn Lab báo không sản xuất được → Trả đơn cho người đặt | Đơn về Trả lại để làm rõ kèm lý do | {{cs_cannot.2.code}} |
| CS | `cs` | {{cs_ship.1.code}} | Giao hàng → mở đơn sẵn sàng → Ghi đang giao → nhập đơn vị, mã vận đơn | Đang giao; bắt đầu tính công nợ và hạn thanh toán | {{cs_ship.2.code}}, {{cs_ship.3.code}} |
| CS | `cs` | {{cs_deliver.1.code}} | Giao hàng → Ghi kết quả giao → thành công, thêm ảnh | Giao thành công, tự tạo phiếu bảo hành | {{cs_deliver.3.code}} |
| CS | `cs` | {{cs_deliver.2.code}} | Ghi kết quả giao → không thành công, nhập lý do | Giao thất bại, giao lại được | {{cs_deliver.4.code}} |
| CS | `cs` | {{cs_failed.1.code}} | Giao hàng → tab giao thất bại → Ghi đang giao | Đang giao lần 2, hạn thanh toán vẫn tính từ lần giao đầu | {{cs_failed.2.code}} |
| CS | `cs` | {{cs_claim.1.code}} (đơn {{cs_claim.1.order}}) | Yêu cầu bảo hành → mở, xem ảnh → Tiếp nhận | Chuyển sang chờ QC xác minh | {{cs_claim.2.code}} |
| CS | `cs` | {{cs_claim.3.code}} | Yêu cầu bảo hành → Từ chối → nhập lý do | Người gửi thấy lý do từ chối | {{cs_claim.4.code}} |
| CS | `cs` | {{cs_lens.1.code}} | Mở yêu cầu đang chờ tròng cũ → Đại lý đã gửi tròng cũ → Lab đã nhận tròng cũ | QC ghi được kết quả | {{cs_lens.2.code}} |
| CS | `cs` | {{cs_charge.1.code}} (có phí) | Mở yêu cầu → Tạo đơn bảo hành → nhập chiết khấu → Tạo đơn | Đơn `{{cs_charge.1.order}}-BH` tính theo giá hiện hành, chờ tiếp nhận | {{cs_charge.2.code}} |

## Lab Leader

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Lab Leader | `lablead` | {{lab_release.1.code}} | Duyệt kỹ thuật Lab → mở đơn → chọn phôi được gợi ý, nhập số JOB, công đoạn → Phát lệnh sản xuất | Sẵn sàng sản xuất, JOB xuất hiện ở trạm | {{lab_release.2.code}} |
| Lab Leader | `lablead` | {{lab_release.4.code}} | Mở đơn → Ghi nhận chờ phôi → chọn ngày dự kiến | Chờ phôi, đại lý và CS thấy ngày dự kiến | {{lab_release.3.code}} |
| Lab Leader | `lablead` | {{lab_blank.1.code}} | Duyệt kỹ thuật Lab → đơn chờ phôi → Phát lệnh sản xuất | Sẵn sàng sản xuất | {{lab_blank.2.code}} |
| Lab Leader | `lablead` | {{lab_release.5.code}} | Mở đơn → Báo không sản xuất được → chọn nhóm lý do, giải thích từ 20 ký tự | CS thấy đơn cần trả cho người đặt | {{lab_release.6.code}} |
| Lab Leader | `lablead` | JOB {{lab_qc1.1.job}} (lỗi QC1) | Xử lý lỗi → mở báo cáo → Rework, chọn công đoạn 2 → Xác nhận quyết định | JOB về công đoạn 2, dòng cũ vẫn giữ | JOB {{lab_qc1.2.job}} |
| Lab Leader | `lablead` | JOB {{lab_qc2.1.job}} (lỗi QC2 sau phủ AR) | Mở báo cáo → chỉ chọn được Remake → nhập JOB mới | JOB mới cho mắt lỗi, mắt còn lại giữ Đạt QC2 | JOB {{lab_qc2.2.job}} |
| Lab Leader | `lablead` | JOB {{lab_worker.1.job}} (công nhân báo) | Mở báo cáo của công nhân → chọn Rework hoặc Remake | JOB chạy tiếp hoặc có JOB mới | JOB {{lab_worker.2.job}} |
| Lab Leader | `lablead` | {{lab_free.1.bh}} ({{lab_free.1.code}}) | Mở đơn -BH miễn phí → giữ số JOB cũ (chưa quá 30 ngày) → Phát lệnh sản xuất | Yêu cầu bảo hành sang đang sản xuất | {{lab_free.2.bh}} (quá 30 ngày, phải nhập JOB mới) |
| Lab Leader | `lablead` | Số liệu tháng | Thống kê sản xuất, Log công đoạn / làm nhanh, Dashboard | Có số tháng này, có lượt làm nhanh bất thường | – |

## Trạm sản xuất và QC

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Worker | `worker` (PIN) | JOB {{worker_start.1.job}} | JOB và công đoạn → nhập JOB → Bắt đầu | Công đoạn 1 đang làm, đơn sang Đang sản xuất | JOB {{worker_start.2.job}}, {{worker_start.3.job}} |
| Worker | `worker` (PIN) | JOB {{worker_s1.1.job}} (đang ở công đoạn 1) | Nhập JOB → Hoàn thành | Chờ công đoạn 2 | JOB {{worker_s1.2.job}} |
| Worker | `worker` (PIN) | JOB {{worker_wait_s2.1.job}} (chờ công đoạn 2) | Nhập JOB → Bắt đầu | Đang làm công đoạn 2 | JOB {{worker_wait_s2.2.job}} |
| Worker | `worker` (PIN) | JOB {{worker_s2.1.job}} (đang ở công đoạn 2) | Nhập JOB → Hoàn thành | Chờ QC1 | JOB {{worker_s2.2.job}} |
| Worker | `worker` (PIN) | JOB {{worker_wait_s3.1.job}}, {{worker_wait_s3.2.job}} (chờ phủ cứng) | Nhập các JOB → chọn → Bắt đầu lô | Các JOB cùng vào công đoạn 3 | JOB {{worker_wait_s3.3.job}} |
| Worker | `worker` (PIN) | JOB {{worker_s3.1.job}} (đang phủ cứng) | Nhập JOB → Hoàn thành lô | Sang công đoạn 4, hoặc chờ QC2 nếu tròng không phủ AR | JOB {{worker_s3.2.job}} |
| Worker | `worker` (PIN) | JOB {{worker_wait_s4.1.job}}, {{worker_wait_s4.2.job}} (chờ phủ AR) | Nhập các JOB → Bắt đầu lô | Các JOB cùng vào công đoạn 4 | JOB {{worker_wait_s4.3.job}} |
| Worker | `worker` (PIN) | JOB {{worker_s4.1.job}} (đang phủ AR) | Nhập JOB → Hoàn thành lô | Chờ QC2 | JOB {{worker_s4.2.job}} |
| Worker | `worker` (PIN) | JOB {{worker_rework.1.job}} (Rework) | Nhập JOB → Bắt đầu | Làm lại đúng công đoạn Lab chọn, có nhãn làm lại | JOB {{worker_rework.2.job}} |
| Worker | `worker` (PIN) | JOB {{worker_remake.1.job}} (Remake) | Nhập JOB → Bắt đầu | Làm lại từ công đoạn 1 với JOB mới | JOB {{worker_remake.2.job}} |
| QC | `qc` | JOB {{qc1.1.job}} | Trạm kiểm định → QC1 → Đạt cả cặp | Đạt QC1, chờ công đoạn 3 | JOB {{qc1.2.job}} |
| QC | `qc` | JOB {{qc1.3.job}} | QC1 → Không đạt một mắt → chọn lỗi, người chịu trách nhiệm, ảnh → Lưu báo cáo QC | Báo cáo chờ Lab Leader quyết định | JOB {{qc1.4.job}} |
| QC | `qc` | JOB {{qc2.1.job}} | QC2 → Đạt cả cặp | Đạt QC2, chờ in và đóng gói | JOB {{qc2.2.job}} |
| QC | `qc` | JOB {{qc2.3.job}} | QC2 → Không đạt một mắt → Lưu báo cáo QC | Chờ Lab Leader; tròng đã phủ AR thì chỉ đề xuất Remake | JOB {{qc2.4.job}} |
| Worker | `worker` (PIN) | JOB {{worker_wait_s5.1.job}} (chờ in và đóng gói) | Nhập JOB → Bắt đầu → Hoàn thành | Xong công đoạn 5, đơn vào màn Đóng gói | JOB {{worker_s5.1.job}}, {{worker_s5.2.job}} (đang làm) |
| Worker | `worker` | {{packing.1.code}} | Đóng gói / Sẵn sàng giao → Ghi nhận sẵn sàng giao | Sẵn sàng giao, CS thấy ở màn Giao hàng | {{packing.2.code}}, {{packing.3.code}} |
| QC | `qc` | {{qc_claim.1.code}} (tròng đã về Lab) | Xác minh lỗi bảo hành → mở → lỗi nhà máy, miễn phí → Lưu kết quả | Tự tạo đơn -BH 0 đ ở trạng thái Đã tiếp nhận | {{qc_claim.2.code}} |
| QC | `qc` | {{qc_claim.3.code}} (tròng đã về Lab) | Mở → do khách sử dụng, có phí → Lưu kết quả | CS tạo được đơn bảo hành có phí | {{qc_claim.4.code}} |
| QC | `qc` | {{qc_claim.5.code}} (chỉ có ảnh) | Mở → Yêu cầu gửi tròng thật → nhập lý do | Yêu cầu chờ nhận tròng cũ | {{qc_claim.6.code}} |

## Sales

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Sales | `sales` | {{sales_returned.1.code}} | Đơn hàng → mở đơn bị trả → sửa → Gửi lại đơn | Đơn về Chờ tiếp nhận | {{sales_returned.2.code}} |
| Sales | `sales` | {{sales_evidence.1.code}} | Yêu cầu thanh toán → mở phiếu → nộp ảnh chuyển khoản | Đã nộp chứng từ, vào hàng chờ của Kế toán | {{sales_evidence.2.code}} |
| Sales | `sales` | {{sales_rejected.1.code}} (bị Kế toán từ chối) | Mở phiếu, xem lý do → nộp lại ảnh | Đã nộp chứng từ | {{sales_rejected.2.code}} |
| Sales | `sales` | Đơn cho DLR-HN-001 | Tạo đơn RX → chiết khấu trên 65% → nhập lý do → Gửi đơn | Đơn đang chờ Giám đốc duyệt, CS chưa thấy | Tạo đơn khác |
| Sales | `sales` | Đại lý mới | Đại lý → Tạo tài khoản đại lý → điền thông tin | Mã tạm TMP00005, mật khẩu tạm hiện một lần | Tạo đại lý khác |
| Sales | `sales` | DLR-HN-001 | Chi tiết đại lý → Đề xuất tăng hạn mức → Gửi đề xuất | Kế toán và Giám đốc thấy yêu cầu | DLR-DN-003 (chỉ gửi đề xuất, chưa duyệt) |

## Kế toán và Giám đốc

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Kế toán | `accountant` | {{acc_payment.1.code}} (DLR-HN-001) | Yêu cầu thanh toán → mở, xem ảnh và phân bổ dự kiến → nhập số tiền, mã giao dịch → Xác nhận | Đơn cũ nhất được trừ nợ trước | {{acc_payment.3.code}} (DLR-HCM-002) |
| Kế toán | `accountant` | {{acc_payment.2.code}} | Mở phiếu → Từ chối → nhập lý do | Sales thấy lý do, nộp lại được | {{acc_payment.4.code}} |
| Kế toán | `accountant` | {{acc_release.1.code}} (đơn {{acc_release.1.order}}) | Yêu cầu tín dụng → mở → Duyệt | Đơn được nhả, CS thấy đơn chờ tiếp nhận | {{acc_release.2.code}} |
| Kế toán | `accountant` | {{acc_release.3.code}} (đơn {{acc_release.3.order}}) | Mở → Từ chối → nhập lý do | Đơn trả về người đặt | {{acc_release.4.code}} |
| Kế toán | `accountant` | Đại lý {{acc_verify.1.code}} | Xác minh mã đại lý → nhập mã chính thức (chỉ gồm số) → Lưu | Mã đổi trên hồ sơ, trạng thái Đã xác minh | {{acc_verify.2.code}} |
| Giám đốc | `director` | {{dir_order_discount.1.code}} (đơn {{dir_order_discount.1.order}}) | Yêu cầu phê duyệt → mở → Duyệt | Đơn được nhả, CS thấy đơn | {{dir_order_discount.3.code}} |
| Giám đốc | `director` | {{dir_order_discount.2.code}} (đơn {{dir_order_discount.2.order}}) | Mở → Từ chối → nhập lý do | Đơn trả về Sales | {{dir_order_discount.4.code}} |
| Giám đốc | `director` | {{dir_dealer_discount.1.code}} ({{dir_dealer_discount.1.dealer}}) | Yêu cầu phê duyệt → chiết khấu đại lý → Duyệt | Chiết khấu mặc định của đại lý đổi | {{dir_dealer_discount.2.code}} |
| Giám đốc | `director` | {{dir_new_dealer.1.code}} ({{dir_new_dealer.1.dealer}}) | Mở điều khoản đại lý mới → Duyệt | Đại lý và tài khoản được mở | {{dir_new_dealer.2.code}} |
| Giám đốc | `director` | {{dir_limit.1.code}} ({{dir_limit.1.dealer}}) | Yêu cầu tín dụng → Nâng hạn mức → Duyệt | Hạn mức mới có hiệu lực ngay | {{dir_limit.2.code}} |
| Giám đốc | `director` | Dashboard tháng này | Dashboard → 4 tab → bấm vào số để xem nguồn | Có số tháng này và cùng kỳ tháng trước, có cảnh báo tỷ lệ lỗi | – |

## Quản trị

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Admin | `admin` | Tham số `FACTORY_BANK_*` | Tham số hệ thống | Tài khoản nhận tiền là giá trị DEMO | – |
| Admin | `admin` | Bảng giá nháp | Bảng giá → mở bản nháp → Phát hành | Bản nháp hiệu lực từ đầu tháng sau, giá hiện tại chưa đổi | Tạo phiên bản mới từ file Excel |
| Admin | `admin` | Nhân viên, tài khoản | Nhân viên → Thêm nhân viên → Tạo tài khoản | Tài khoản mới, mật khẩu tạm | Tạo nhân viên khác |

## Lưu ý khi demo

- Không xác nhận thanh toán hay nâng hạn mức cho DLR-DN-003 trước luồng nhả đơn: hệ thống tự nhả các đơn đang giữ khi đại lý
  về dưới hạn mức.
- DLR-HCM-002 gần chạm hạn mức: tạo thêm đơn lớn cho đại lý này sẽ bị giữ, dùng được để minh hoạ.
- Công đoạn 3 và 4 làm theo lô; công nhân nào bắt đầu thì người đó mới hoàn thành được. Các JOB đang làm đều do `worker` bắt đầu.
- Ảnh chuyển khoản, giao hàng, tròng lỗi là hình tự vẽ, có chữ DEMO.
