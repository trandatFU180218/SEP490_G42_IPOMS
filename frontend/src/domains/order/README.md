# Orders

Đọc [README frontend](../../../README.md) trước khi sửa. Nghiệp vụ: `docs/business/07-dealer-branch.md` (UC-DE-01, UC-DE-04), file 00 §2.

## Màn hình

| Màn | File | Dùng cho |
| --- | --- | --- |
| Danh sách đơn (UC-DE-04) | `pages/OrderListPage.tsx` (`loadOrderListPage`) | DEALER (Head Office + Branch), SALES, CS, DIRECTOR, ADMIN. Lab Leader có màn riêng (`roles/lab-lead`) |
| Tạo đơn RX / tiếp tục nháp (UC-DE-01) | `pages/RxOrderFormPage.tsx` (`loadRxOrderFormPage`), `/orders/new`, nháp: `/orders/new?draft={id}` | DEALER (Head Office + Branch). Sales đặt hộ: chưa làm (cần ô chọn đại lý + chiết khấu) |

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
- Chi tiết đơn (UC-DE-02) **chưa làm**: dòng đơn đã gửi chưa mở được.

## Form đặt đơn — đối chiếu Zenoptic (11/11/2026)

Theo yêu cầu mới nhất: bố cục, lựa chọn và validation đặt đơn lấy từ `D:/Zenoptic`; giao diện vẫn HeroUI/token IPOMS.
Đây là quy tắc của **form Dealer/Branch**, không đổi quy tắc trạm sản xuất, phân quyền hay backend.

- Không có ô tìm tên/mã tròng, không chọn nhanh sản phẩm. Tám phần: I Thông tin chung → II Thiết kế/Corridor → III Chiết suất/vật liệu/tính năng → IV RX → V Gọng/lắp kính → VI Nhuộm/dịch vụ → VII Tổng kết → VIII Ghi chú.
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
