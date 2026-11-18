# Orders

Đọc [README frontend](../../../README.md) trước khi sửa. Nghiệp vụ: `docs/business/07-dealer-branch.md` (UC-DE-01, UC-DE-04), file 00 §2.

## Màn hình

| Màn | File | Dùng cho |
| --- | --- | --- |
| Danh sách đơn (UC-DE-04) | `pages/OrderListPage.tsx` (`loadOrderListPage`) | DEALER (Head Office + Branch), SALES, CS, DIRECTOR, ADMIN. Lab Leader có màn riêng (`roles/lab-lead`) |
| Tạo đơn RX / tiếp tục nháp (UC-DE-01) | `pages/RxOrderFormPage.tsx` (`loadRxOrderFormPage`), `/orders/new`, nháp: `/orders/new?draft={id}` | DEALER (Head Office + Branch); SALES đặt hộ đại lý được giao qua `roles/sales/pages/SalesOrderFormPage` (cùng form, prop `salesDealerId` + ô chọn đại lý `dealerSlot`) |
| Chi tiết đơn (UC-DE-02) | `pages/OrderDetailPage.tsx` (`loadOrderDetailPage`), `/orders/{id}` | DEALER. Role khác chưa khai báo route |
| Sửa đơn bị trả (UC-DE-13) | cùng form, `/orders/{id}/edit` (chế độ `returned`) | DEALER |
| Yêu cầu đổi đơn (thay Recall, file 00 §2) | cùng form, `/orders/{id}/change` (chế độ `change`) | DEALER |
| Thao tác CS (15/11) | `components/CsOrderDialogs.tsx` (nhận, trả, từ chối đơn, duyệt / từ chối đổi đơn), `OrderDetailPage` nhận `renderActions` / `renderDeliveryAction`; `pages/OrderPrintPage.tsx` (`/orders/print?ids=`, UC-CS-13) | CS (`roles/cs/pages/CsOrderDetailPage`), SALES (in) |
| Danh mục tròng kính | `roles/dealer/pages/LensCatalogPage.tsx` (dùng `useLensCatalog` của domain này), `/dealer/catalog` | DEALER (Head Office + Branch) |

**Head Office và Branch dùng chung một màn**, chỉ khác những chỗ nghiệp vụ khác nhau; sửa cho một bên là sửa cho cả hai:

| | Head Office (`branchId` null) | Branch |
| --- | --- | --- |
| Danh sách | thấy đơn mọi chi nhánh; có cột + bộ lọc Chi nhánh | chỉ đơn chi nhánh mình; không có cột / bộ lọc chi nhánh |
| Form | chọn chi nhánh nhận hàng (bắt buộc khi đại lý có chi nhánh) | chi nhánh cố định, chỉ hiển thị |
| Giá | chỉ giá lẻ (GBR-CM-08); server không trả `total`, chiết khấu | như Head Office |

## Danh sách đơn

- Mặc định đơn trong tháng hiện tại, mới nhất trước, 20 dòng/trang (GBR-CM-24, GBR-CM-21). Lọc: từ khoá (mã đơn hoặc khách hàng, ≤ 100),
  trạng thái (chữ màu theo `OrderStatusText`), chi nhánh (Head Office), khoảng ngày (từ ≤ đến, MSG-CM-39). "Xóa bộ lọc" về mặc định.
- Nháp chưa có mã, chỉ người tạo thấy (GBR-CM-18); nút "Tiếp tục" mở lại form. Đơn có cờ On Hold hiện nhãn "Chờ duyệt".
- Cột tròng gộp tên trùng: "Blue Relax 1.60 ×2". Role nội bộ thấy thêm cột Đại lý và Sales phụ trách, tổng sau chiết khấu.
- Chi tiết đơn (`pages/OrderDetailPage.tsx`, chỉ xem, UC-DE-02): mở bằng cả dòng ở Danh sách đơn (mã đơn chữ xanh như link; dòng nháp mở form). `GET /rx-orders/{id}` + mở rộng `deliveries`, `returnReason`, `changeRequests`. Gồm: thông tin đơn; từng cặp tròng với thuộc tính sản phẩm (thương hiệu, loại, thiết kế, chiết suất, chất liệu, màu, đổi màu / Polar X, lớp phủ, lấy từ danh mục) và bảng R/L; dịch vụ; giao hàng ("Chưa giao hàng" khi chưa có); yêu cầu đổi đơn (trường cũ → mới, lý do, lý do từ chối); cảnh báo giữ đơn; lý do CS trả đơn. Nút: "Sửa đơn" khi RETURN, "Yêu cầu đổi đơn" khi trạng thái cho phép và chưa có yêu cầu chờ. Đại lý chỉ thấy giá lẻ. **Chưa có:** công nợ / tình trạng tín dụng trên chi tiết đơn cho Head Office (GBR-CM-25), xem ảnh xác nhận giao hàng to (mock chỉ có tên file).
- **Sửa đơn bị trả (UC-DE-13):** form 4 bước điền sẵn đơn, hiện lý do CS trả, đầu đơn chỉ đọc (chi nhánh không đổi, GBR-DE-12), không có Lưu nháp; "Hủy" hỏi lại nếu đã sửa (MSG-DE-22); bước 4: Kiểm tra rồi "Gửi lại đơn" có hộp xác nhận (MSG-DE-20) → `POST /rx-orders/{id}/resubmit` → về chi tiết, toast MSG-DE-21. Đơn không còn RETURN → báo MSG-DE-23.
- **Yêu cầu đổi đơn** (Request Order Change thay Recall UC-DE-03, file 00 §2): cùng form, sửa thẳng trên form; bước 4 có ô "Lý do đổi đơn" (bắt buộc, ≤ 255); gửi có hộp xác nhận → `POST /rx-orders/{id}/change-requests`. Đơn gốc giữ nguyên tới khi CS quyết; chi tiết đơn hiện nhãn "Đang chờ duyệt đổi đơn". Chỉ một yêu cầu chờ mỗi đơn. Trạng thái được đổi: **CHƯA BIẾT**, tạm `ORDER_CHANGE_ALLOWED_STATUSES` trong `constants/orderRules.ts` (trước In Process) // PENDING.
- **Mock:** đơn mẫu sản xuất (id < 9001) dùng mã tròng 1-5 không có trong danh mục của form, nên mở "Yêu cầu đổi đơn" trên các đơn này sẽ phải chọn lại cấu hình tròng. Đơn tạo từ form (id ≥ 9001, có đơn mẫu 9001 đang RETURN) chạy trọn luồng.

## Form đặt đơn — đối chiếu Zenoptic (11/11/2026)

Theo yêu cầu mới nhất: bố cục, lựa chọn và validation đặt đơn lấy từ `D:/Zenoptic`; giao diện vẫn HeroUI/token IPOMS.
Đây là quy tắc của **form Dealer/Branch**, không đổi quy tắc trạm sản xuất, phân quyền hay backend.

- Không có ô tìm tên/mã tròng, không chọn nhanh sản phẩm. Form dạng 4 bước theo giao diện tham chiếu, mỗi lần hiện một bước: 1 Thông tin chung → 2 Tròng & thông số R/L (thiết kế/corridor, chiết suất/vật liệu/tính năng, bảng thông số khúc xạ và bảng lăng kính: mỗi mắt một hàng, ô nhập phẳng liền lưới) → 3 Lắp kính & dịch vụ (gọng, nhuộm, dịch vụ) → 4 Kiểm tra & gửi (từng cặp tròng, tổng kết, ghi chú). Chân form dính: tổng giá lẻ, Xóa form, Lưu nháp, Quay lại, Tiếp; bước 4 là Kiểm tra / Lưu đơn. Kiểm tra lỗi thì tự mở bước chứa ô lỗi đầu tiên (`stepOf` theo khoá lỗi của validator) và focus vào ô đó.
- Thanh điều hướng theo phần; thông tin chung chia hai nhóm khách hàng/đại lý và giá/nhân viên. Tổng kết nằm cuối, thanh thao tác dính đáy. Lần đầu **Kiểm tra**, hợp lệ mới đổi thành **Lưu đơn**; sửa bất kỳ field nào phải kiểm tra lại. Giữ thêm Lưu nháp và khả năng thêm item của IPOMS.
- Cascade đúng `CONFIG_STEPS`: loại tròng → thiết kế → vùng nhìn → chiết suất → vật liệu → lớp phủ → Đổi màu/Polar X → màu. Tự chọn giá trị duy nhất, giữ mục Không áp dụng, xoá/chọn lại cấu hình. Các lựa chọn lấy từ 20 sản phẩm mẫu hợp lệ; không nạp toàn bộ 3.844 dòng của catalogue nguồn.
- RX/gọng/nhuộm dùng hàm kiểm tra thực tế từ `utils/zenoptic/orderValidation.mjs`, cùng các module thuần của thư mục nguồn; có README truy vết. **Không áp thêm luật cũ**: source cho phép bỏ SPH, không bắt bội số 0.25, AXIS 0–180 và không tự bắt AXIS khi có CYL; Prism là text (giữ ở `prismText`). Đây là khác biệt với mô tả Report 3 trước đó, được ưu tiên theo yêu cầu đối chiếu form của người dùng.
- Số lượng 0–3, mắt SL 0 khoá/bỏ thông số; SPH/CYL khác 0 phải có dấu và hai số lẻ; ADD chỉ dương có dấu +. RX không âm 0–999.9 (trừ các độ có dấu); gọng 0–9999.9, Panto/Z-tilt ±9999.9; không tự giới hạn số lẻ ngoài validator nguồn. Ngày đặt hiện tại (giờ VN), hẹn trả bắt buộc và không trước hôm nay. Tên khách ≤255, NV lên đơn ≤100; đại lý 41001 bắt buộc NV lên đơn như policy nguồn.
- Nhuộm Solid/Gradient cần mật độ 0–100 và mã màu; chọn mẫu/ảnh thì xoá/khoá hai field này. Photochromic (Light Adapt/Active Spin/Transition) khoá nhuộm, xoá dịch vụ nhuộm. **Polar X không bị coi là photochromic**, đúng `isPhotochromic` của nguồn.
- Dịch vụ hiển thị checkbox hai cột, đúng thứ tự và hướng dẫn từ danh mục DB Zenoptic: Mono-tone, Gradient, tráng gương, Smart Thin, lăng kính, phụ phí Smart Mcomp, Blue Relax, vượt kỹ thuật, đánh gấp. Không chia theo nhóm cũ hay thêm mã dịch vụ mẫu tuỳ ý.
- Smart Thin chỉ đơn tròng; phí theo số lượng lens. Mcomp dưới -20/-22/-24 cho 1.60/1.67/1.74 tự chọn phụ phí và vượt kỹ thuật. Dịch vụ vượt kỹ thuật chỉ bật khi có mắt vượt, tính theo số mắt R/L vượt (không nhân theo số lỗi). Blue Relax chỉ photochromic. Tráng gương cần màu; cắt tròng cần mã Daisy nếu catalogue sau này có dịch vụ đó. Giá thuần của nguồn nằm trong JSON để test; không coi là giá chính thức.
- Giá lens = giá một chiếc × tổng SL. Dealer/Branch chỉ thấy giá lẻ lens như nguồn; không hiển thị chiết khấu/giá buôn. Mock giữ tổng phí và snapshot phía dịch vụ; phí đánh gấp không chiết khấu.

## Dữ liệu và trạng thái tích hợp

- Cùng màn/hook cho Head Office và Branch. Chi nhánh cố định theo phiên; Head Office vẫn có lựa chọn chi nhánh trong scope IPOMS. Thông tin master đã có là chỉ đọc; có thể bổ sung MST thiếu trên đơn mà không sửa master.
- `catalog.lenses`: 20 sản phẩm **thật từ seed Zenoptic**, ID 101–120, bao phủ 6 nhóm tròng, photochromic/Polar X và các index Smart Thin. `catalog.additionalServices`: 9 lựa chọn theo migration DB (giá mẫu). Không thay fixture sản xuất khác. Nháp cũ dùng sản phẩm mẫu đã bỏ cần chọn lại cấu hình.
- Dùng lại `GET /catalog/*`, `GET /dealers/me`, tạo/sửa nháp và submit của `orderApi`; không thêm endpoint hay sửa backend. Mock (`services/mock/mockRxOrder.ts`) kiểm tra lại cùng validator và tự tính snapshot; đơn lưu localStorage `ipoms.mock.rx-orders`.
- **PENDING BE**: các trường gọng, Corridor, kiểu nhuộm, Prism text/bốn đáy, bổ sung contact/MST, metadata và quy tắc giá dịch vụ của mẫu. `npm run dev:mock` là chế độ kiểm tra đầy đủ hiện tại. Công nợ/discount approval vẫn theo workflow IPOMS hiện hữu.
- `useOrderFormData` và TanStack Query cung cấp dữ liệu, form không import JSON trực tiếp. Chỉ thay README tại domain/role vì đây không phải quy ước UI toàn dự án.

## Sales đặt đơn hộ (UC-DE-01 flow 1.1, 12/11/2026)

- Cùng `RxOrderFormPage`: role Sales chọn đại lý trước (chỉ đại lý ACTIVE được giao), form lấy đầu đơn qua `GET /dealers/me?dealerId=`; đổi đại lý giữa chừng thì hỏi lại rồi mở form trống. Nháp, sửa đơn bị trả, yêu cầu đổi đơn giữ đại lý của đơn.
- Giá kinh doanh (chỉ đơn do Sales đặt, `sourceCode` khác null; đơn đại lý tự đặt giữ chiết khấu mặc định của đại lý) theo **Report 3** GBR-CM-15/19, cộng "hàng tặng" của Zenoptic (người dùng chốt 12/11/2026):
  - Chiết khấu %: 0–100, tối đa 2 số lẻ. Tự nhập số tiền: **tổng tiền đơn** sau chiết khấu (số nguyên, 0 … tổng giá lẻ). Hàng tặng: tổng 0 = chiết khấu 100%.
  - Chiết khấu tương đương > 65% (`SALES_DISCOUNT_MAX`, tham số hệ thống), kể cả hàng tặng: khi gửi phải nhập lý do (MSG-CM-22), đơn PENDING kèm cờ giữ đơn – chiết khấu và đề xuất "Chiết khấu đơn" cho Giám đốc (thấy trong tab Đề xuất của chi tiết đại lý); thông báo MSG-CM-37.
  - Form ước tính trên tổng giá lẻ của form (tròng + dịch vụ), server tính lại. Luật chung: `constants/orderRules.ts` (`salesOrderTotal`, `discountNeedsApproval`). Validator Zenoptic giữ 60% trung tính cho mọi đơn, không kiểm giá của Sales.
  - Yêu cầu đổi đơn có chiết khấu vượt mức: chưa có quy định duyệt → chặn // PENDING.
- NV lên đơn: chỉ bắt buộc với tài khoản đại lý 41001 (Zenoptic `usesDealer41001StaffPolicy` yêu cầu role dealer), không bắt với Sales.
- Mã đơn `{Đại lý}-{Chi nhánh?}-{Mã Sales}-{YYMM}-{STT}` (file 00 §2). Mock lấy mã Sales trong ngoặc của tên Sales phụ trách (KD001).
