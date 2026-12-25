# Kịch bản demo IPOMS – ngày demo 2027-01-03

> File này do `python docs/db/tools/build_demo_data.py --demo-date 2027-01-03` sinh ra cùng `docs/db/ipoms-data-demo.sql`.
> Đổi ngày demo thì chạy lại lệnh, mã trong bảng đổi theo. Đừng sửa tay: sửa `docs/db/tools/demo-scenarios.template.md`.

Dữ liệu có 233 đơn, 204 JOB, từ 2026-09-01 tới 2027-01-02 17:30:00. Đồng hồ máy chạy BE phải đúng ngày demo thì các màn lọc
theo tháng hiện tại mới có số.

## Trước giờ demo

1. Sinh lại dữ liệu theo đúng ngày demo, nạp vào DB rỗng, chép ảnh vào thư mục upload (xem [docs/db/README.md](db/README.md)).
2. Bật BE, chạy `check_demo_screens.py` (lệnh đầy đủ ở README trên) để chắc màn nào cũng có số.
3. Đăng nhập thử từng tài khoản. Mật khẩu và PIN là bộ dùng chung của dữ liệu seed, không ghi ở đây.
4. Mỗi dòng dưới đây dùng bản ghi riêng, làm theo thứ tự nào cũng được, trừ các điểm ghi ở [Lưu ý khi demo](#lưu-ý-khi-demo). Bản ghi đã bấm rồi thì dùng bản dự phòng; diễn tập
   xong phải nạp lại dữ liệu.

| Tài khoản | Vai trò | Ghi chú |
|---|---|---|
| `dealer`, `branch` | Đại lý DLR-HN-001 và chi nhánh CN-01 | Còn nhiều hạn mức: đã dùng 247.921.500 / 425.000.000 đ, có 6 đơn quá hạn |
| `dealer_hcm`, `branch_hcm1`, `branch_hcm2` | Đại lý DLR-HCM-002, 2 chi nhánh | Gần hạn mức: 59.284.000 / 65.000.000 đ |
| `dealer_dn`, `branch_dn1` | Đại lý DLR-DN-003 | Vượt hạn mức: 40.946.000 / 40.000.000 đ, 7 đơn quá hạn, đơn mới bị giữ |
| `dealer_hp` | Đại lý DLR-HP-004, không có chi nhánh | Trong hạn mức: 50.957.500 / 90.000.000 đ |
| `sales`, `cs`, `lablead`, `qc`, `accountant`, `director`, `admin` | Nhân viên | Đăng nhập web |
| `worker` | Công nhân | Trạm sản xuất: mã `worker` + PIN. `W02`–`W05` dùng cùng PIN |

## Đại lý và chi nhánh

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Đại lý | `dealer` | Đơn mới | Tạo đơn RX → chọn chi nhánh, cấu hình tròng, nhập thông số → Gửi đơn | Đơn được cấp mã tiếp theo trong tháng, trạng thái Chờ tiếp nhận; không hiện chiết khấu | Tạo đơn khác |
| Đại lý | `dealer` | DLR-HN-001_CN-01-2701-084 | Đơn hàng → mở đơn bị trả → sửa thông số → Gửi lại đơn | Đơn về Chờ tiếp nhận, CS thấy phần đã sửa | DLR-HN-001_CN-01-2701-051 |
| Đại lý | `dealer` | DLR-HN-001_CN-01-2701-088 | Đơn hàng → mở đơn → Yêu cầu thu hồi đơn → nhập lý do → Gửi yêu cầu thu hồi | Yêu cầu chờ CS quyết định | DLR-HN-001_CN-01-2701-074 |
| Đại lý | `dealer` | Công nợ DLR-HN-001 | Tình trạng tín dụng | Có đơn trong hạn, sắp đến hạn, quá hạn; phiếu thanh toán đang chờ | `dealer_hcm` |
| Chi nhánh | `branch` | DLR-HN-001_CN-01-2701-075 | Đơn hàng → mở đơn bị trả → sửa → Gửi lại đơn | Đơn về Chờ tiếp nhận | DLR-HN-001_CN-01-2701-047 |
| Chi nhánh | `branch` | DLR-HN-001_CN-01-2701-086 | Mở đơn → Yêu cầu thu hồi đơn → nhập lý do → Gửi yêu cầu thu hồi | Yêu cầu chờ CS quyết định | DLR-HN-001_CN-01-2701-076 |
| Chi nhánh | `branch_hcm1` | Đơn của CN-01 | Đơn hàng | Chỉ thấy đơn của chi nhánh mình; `dealer_hcm` thấy cả hai chi nhánh | `branch_hcm2` |

## CS

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| CS | `cs` | DLR-HN-001_CN-01-2701-090 | Đơn hàng → mở đơn → Nhận đơn | Đã tiếp nhận, đơn vào hàng chờ của Lab | DLR-HN-001_CN-01-2701-087, DLR-HCM-002_CN-02-2701-079, DLR-HP-004-2701-070 |
| CS | `cs` | DLR-HN-001_CN-01-2701-065 | Mở đơn → Trả đơn để làm rõ → nhập lý do → Gửi | Trả lại để làm rõ, người đặt thấy lý do | DLR-HN-001_CN-01-sales-2701-060 |
| CS | `cs` | DLR-HN-001_CN-01-2701-081 (chờ tiếp nhận) | Mở đơn → Duyệt thu hồi | Đơn về Trả lại để làm rõ | DLR-HN-001_CN-01-2701-080 (đã tiếp nhận) |
| CS | `cs` | DLR-HN-001_CN-01-2701-078 (đã phát lệnh, JOB J2701-058 chưa bắt đầu) | Mở đơn → Từ chối thu hồi → nhập lý do | Đơn giữ nguyên, người đặt thấy lý do từ chối | DLR-HN-001_CN-01-2701-073 |
| CS | `cs` | DLR-HN-001_CN-01-2701-064 | Mở đơn Lab báo không sản xuất được → Trả đơn cho người đặt | Đơn về Trả lại để làm rõ kèm lý do | DLR-HP-004-2701-056 |
| CS | `cs` | DLR-HP-004-2701-016 | Giao hàng → mở đơn sẵn sàng → Ghi đang giao → nhập đơn vị, mã vận đơn | Đang giao; bắt đầu tính công nợ và hạn thanh toán | DLR-HN-001_CN-01-2701-015, DLR-HN-001_CN-01-2701-011 |
| CS | `cs` | DLR-HN-001_CN-01-sales-2701-001 | Giao hàng → Ghi kết quả giao → thành công, thêm ảnh | Giao thành công, tự tạo phiếu bảo hành | DLR-HP-004-2701-007 |
| CS | `cs` | DLR-HN-001_CN-01-sales-2701-002 | Ghi kết quả giao → không thành công, nhập lý do | Giao thất bại, giao lại được | DLR-HCM-002_CN-01-2701-004 |
| CS | `cs` | DLR-HN-001_CN-01-2612-041 | Giao hàng → tab giao thất bại → Ghi đang giao | Đang giao lần 2, hạn thanh toán vẫn tính từ lần giao đầu | DLR-HN-001_CN-01-sales-2612-046 |
| CS | `cs` | WR-2701-017 (đơn DLR-HN-001_CN-01-2612-017) | Yêu cầu bảo hành → mở, xem ảnh → Tiếp nhận | Chuyển sang chờ QC xác minh | WR-2701-015 |
| CS | `cs` | WR-2701-009 | Yêu cầu bảo hành → Từ chối → nhập lý do | Người gửi thấy lý do từ chối | WR-2701-002 |
| CS | `cs` | WR-2701-013 | Mở yêu cầu đang chờ tròng cũ → Đại lý đã gửi tròng cũ → Lab đã nhận tròng cũ | QC ghi được kết quả | WR-2701-012 |
| CS | `cs` | WR-2701-006 (có phí) | Mở yêu cầu → Tạo đơn bảo hành → nhập chiết khấu → Tạo đơn | Đơn `DLR-HN-001_CN-01-2611-036-BH` tính theo giá hiện hành, chờ tiếp nhận | WR-2701-007 |

## Lab Leader

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Lab Leader | `lablead` | DLR-HN-001_CN-01-2701-082 | Duyệt kỹ thuật Lab → mở đơn → chọn phôi được gợi ý, nhập số JOB, công đoạn → Phát lệnh sản xuất | Sẵn sàng sản xuất, JOB xuất hiện ở trạm | DLR-HN-001_CN-01-sales-2701-083 |
| Lab Leader | `lablead` | DLR-HN-001_CN-01-sales-2701-066 | Mở đơn → Ghi nhận chờ phôi → chọn ngày dự kiến | Chờ phôi, đại lý và CS thấy ngày dự kiến | DLR-HP-004-2701-072 |
| Lab Leader | `lablead` | DLR-HN-001_CN-01-2701-057 | Duyệt kỹ thuật Lab → đơn chờ phôi → Phát lệnh sản xuất | Sẵn sàng sản xuất | DLR-HN-001_CN-01-2701-031 |
| Lab Leader | `lablead` | DLR-HCM-002_CN-02-2701-052 | Mở đơn → Báo không sản xuất được → chọn nhóm lý do, giải thích từ 20 ký tự | CS thấy đơn cần trả cho người đặt | DLR-HN-001_CN-01-2701-042 |
| Lab Leader | `lablead` | JOB J2701-046 (lỗi QC1) | Xử lý lỗi → mở báo cáo → Rework, chọn công đoạn 2 → Xác nhận quyết định | JOB về công đoạn 2, dòng cũ vẫn giữ | JOB J2701-039 |
| Lab Leader | `lablead` | JOB J2701-013 (lỗi QC2 sau phủ AR) | Mở báo cáo → chỉ chọn được Remake → nhập JOB mới | JOB mới cho mắt lỗi, mắt còn lại giữ Đạt QC2 | JOB J2701-019 |
| Lab Leader | `lablead` | JOB J2701-045 (công nhân báo) | Mở báo cáo của công nhân → chọn Rework hoặc Remake | JOB chạy tiếp hoặc có JOB mới | JOB J2701-047 |
| Lab Leader | `lablead` | DLR-HN-001_CN-01-2612-018-BH (WR-2701-016) | Mở đơn -BH miễn phí → giữ số JOB cũ (chưa quá 30 ngày) → Phát lệnh sản xuất | Yêu cầu bảo hành sang đang sản xuất | DLR-HN-001_CN-01-sales-2610-006-BH (quá 30 ngày, phải nhập JOB mới) |
| Lab Leader | `lablead` | Số liệu tháng | Thống kê sản xuất, Log công đoạn / làm nhanh, Dashboard | Có số tháng này, có lượt làm nhanh bất thường | – |

## Trạm sản xuất và QC

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Worker | `worker` (PIN) | JOB J2701-054 | JOB và công đoạn → nhập JOB → Bắt đầu | Công đoạn 1 đang làm, đơn sang Đang sản xuất | JOB J2701-057, J2701-049 |
| Worker | `worker` (PIN) | JOB J2701-053 (đang ở công đoạn 1) | Nhập JOB → Hoàn thành | Chờ công đoạn 2 | JOB J2701-055 |
| Worker | `worker` (PIN) | JOB J2701-048 (chờ công đoạn 2) | Nhập JOB → Bắt đầu | Đang làm công đoạn 2 | JOB J2701-052 |
| Worker | `worker` (PIN) | JOB J2701-041 (đang ở công đoạn 2) | Nhập JOB → Hoàn thành | Chờ QC1 | JOB J2701-044 |
| Worker | `worker` (PIN) | JOB J2701-040, J2701-035 (chờ phủ cứng) | Nhập các JOB → chọn → Bắt đầu lô | Các JOB cùng vào công đoạn 3 | JOB J2701-038 |
| Worker | `worker` (PIN) | JOB J2701-033 (đang phủ cứng) | Nhập JOB → Hoàn thành lô | Sang công đoạn 4, hoặc chờ QC2 nếu tròng không phủ AR | JOB J2701-028 |
| Worker | `worker` (PIN) | JOB J2701-022, J2701-026 (chờ phủ AR) | Nhập các JOB → Bắt đầu lô | Các JOB cùng vào công đoạn 4 | JOB J2701-027 |
| Worker | `worker` (PIN) | JOB J2701-023 (đang phủ AR) | Nhập JOB → Hoàn thành lô | Chờ QC2 | JOB J2701-024 |
| Worker | `worker` (PIN) | JOB J2701-031 (Rework) | Nhập JOB → Bắt đầu | Làm lại đúng công đoạn Lab chọn, có nhãn làm lại | JOB J2701-036 |
| Worker | `worker` (PIN) | JOB J2701-050 (Remake) | Nhập JOB → Bắt đầu | Làm lại từ công đoạn 1 với JOB mới | JOB J2701-056 |
| QC | `qc` | JOB J2701-032 | Trạm kiểm định → QC1 → Đạt cả cặp | Đạt QC1, chờ công đoạn 3 | JOB J2701-042 |
| QC | `qc` | JOB J2701-043 | QC1 → Không đạt một mắt → chọn lỗi, người chịu trách nhiệm, ảnh → Lưu báo cáo QC | Báo cáo chờ Lab Leader quyết định | JOB J2701-037 |
| QC | `qc` | JOB J2701-001 | QC2 → Đạt cả cặp | Đạt QC2, chờ in và đóng gói | JOB J2701-002 |
| QC | `qc` | JOB J2701-018 | QC2 → Không đạt một mắt → Lưu báo cáo QC | Chờ Lab Leader; tròng đã phủ AR thì chỉ đề xuất Remake | JOB J2701-025 |
| Worker | `worker` (PIN) | JOB J2701-014 (chờ in và đóng gói) | Nhập JOB → Bắt đầu → Hoàn thành | Xong công đoạn 5, đơn vào màn Đóng gói | JOB J2701-020, J2701-003 (đang làm) |
| Worker | `worker` | DLR-HP-004-sales-2701-008 | Đóng gói / Sẵn sàng giao → Ghi nhận sẵn sàng giao | Sẵn sàng giao, CS thấy ở màn Giao hàng | DLR-HN-001_CN-01-2701-014, DLR-HN-001_CN-01-sales-2701-012 |
| QC | `qc` | WR-2701-004 (tròng đã về Lab) | Xác minh lỗi bảo hành → mở → lỗi nhà máy, miễn phí → Lưu kết quả | Tự tạo đơn -BH 0 đ ở trạng thái Đã tiếp nhận | WR-2701-005 |
| QC | `qc` | WR-2701-010 (tròng đã về Lab) | Mở → do khách sử dụng, có phí → Lưu kết quả | CS tạo được đơn bảo hành có phí | WR-2701-011 |
| QC | `qc` | WR-2701-008 (chỉ có ảnh) | Mở → Yêu cầu gửi tròng thật → nhập lý do | Yêu cầu chờ nhận tròng cũ | WR-2701-003 |

## Sales

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Sales | `sales` | DLR-HN-001_CN-01-sales-2701-085 | Đơn hàng → mở đơn bị trả → sửa → Gửi lại đơn | Đơn về Chờ tiếp nhận | DLR-HN-001_CN-01-sales-2701-050 |
| Sales | `sales` | PR-2701-010 | Yêu cầu thanh toán → mở phiếu → nộp ảnh chuyển khoản | Đã nộp chứng từ, vào hàng chờ của Kế toán | PR-2701-001 |
| Sales | `sales` | PR-2701-003 (bị Kế toán từ chối) | Mở phiếu, xem lý do → nộp lại ảnh | Đã nộp chứng từ | PR-2701-002 |
| Sales | `sales` | Đơn cho DLR-HN-001 | Tạo đơn RX → chiết khấu trên 65% → nhập lý do → Gửi đơn | Đơn đang chờ Giám đốc duyệt, CS chưa thấy | Tạo đơn khác |
| Sales | `sales` | Đại lý mới | Đại lý → Tạo tài khoản đại lý → điền thông tin | Mã tạm TMP00005, mật khẩu tạm hiện một lần | Tạo đại lý khác |
| Sales | `sales` | DLR-HN-001 | Chi tiết đại lý → Đề xuất tăng hạn mức → Gửi đề xuất | Kế toán và Giám đốc thấy yêu cầu | DLR-DN-003 (chỉ gửi đề xuất, chưa duyệt) |

## Kế toán và Giám đốc

| Role | Tài khoản | Bản ghi | Các bước bấm | Kết quả mong đợi | Bản dự phòng |
|---|---|---|---|---|---|
| Kế toán | `accountant` | PR-2701-009 (DLR-HN-001) | Yêu cầu thanh toán → mở, xem ảnh và phân bổ dự kiến → nhập số tiền, mã giao dịch → Xác nhận | Đơn cũ nhất được trừ nợ trước | PR-2701-008 (DLR-HCM-002) |
| Kế toán | `accountant` | PR-2701-004 | Mở phiếu → Từ chối → nhập lý do | Sales thấy lý do, nộp lại được | PR-2701-006 |
| Kế toán | `accountant` | CR-2701-006 (đơn DLR-DN-003_CN-01-2701-091) | Yêu cầu tín dụng → mở → Duyệt | Đơn được nhả, CS thấy đơn chờ tiếp nhận | CR-2701-005 |
| Kế toán | `accountant` | CR-2701-003 (đơn DLR-DN-003_CN-01-sales-2701-061) | Mở → Từ chối → nhập lý do | Đơn trả về người đặt | CR-2701-002 |
| Kế toán | `accountant` | Đại lý TMP00001 | Xác minh mã đại lý → nhập mã chính thức (chỉ gồm số) → Lưu | Mã đổi trên hồ sơ, trạng thái Đã xác minh | TMP00002 |
| Giám đốc | `director` | AP-2701-008 (đơn DLR-HN-001_CN-01-sales-2701-089) | Yêu cầu phê duyệt → mở → Duyệt | Đơn được nhả, CS thấy đơn | AP-2701-004 |
| Giám đốc | `director` | AP-2701-007 (đơn DLR-HN-001_CN-01-sales-2701-067) | Mở → Từ chối → nhập lý do | Đơn trả về Sales | AP-2701-003 |
| Giám đốc | `director` | AP-2701-006 (DLR-HCM-002) | Yêu cầu phê duyệt → chiết khấu đại lý → Duyệt | Chiết khấu mặc định của đại lý đổi | AP-2701-001 |
| Giám đốc | `director` | AP-2701-002 (TMP00003) | Mở điều khoản đại lý mới → Duyệt | Đại lý và tài khoản được mở | AP-2701-005 |
| Giám đốc | `director` | CR-2701-004 (DLR-HCM-002) | Yêu cầu tín dụng → Nâng hạn mức → Duyệt | Hạn mức mới có hiệu lực ngay | CR-2701-001 |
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
