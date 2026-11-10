---
name: impeccable
description: >-
  Tiêu chuẩn thiết kế, sửa và rà soát UI frontend IPOMS: giao diện theo HeroUI mặc định, bố cục chỉ sidebar (Dealer có
  header), đủ trạng thái, responsive, quyền dữ liệu đúng, kiểm tra trên màn thật bằng ảnh chụp từng role.
  Dùng khi tạo/sửa màn hình, component, layout, hoặc khi được hỏi giao diện đã ổn chưa.
---

# Impeccable – tiêu chuẩn UI của IPOMS

Gốc từ skill Impeccable (dự án ZenOptic), điều chỉnh cho IPOMS. Nguồn chi tiết: [frontend/README.md](../../../frontend/README.md)
(mục Giao diện), [components/common/README.md](../../../frontend/src/components/common/README.md),
[layouts/README.md](../../../frontend/src/layouts/README.md). README thắng khi mâu thuẫn; sửa skill cho khớp.

## 1. Nguyên tắc

### A. HeroUI quyết định giao diện
- Màu, bo góc, bóng, kiểu nút / ô nhập / bảng / tab / modal **là mặc định của HeroUI 3** (`@heroui/styles`).
- Màu nhấn `--accent` = `#1A73E0` (xanh logo ZenOptic #0050A4 làm sáng lên). Màu trạng thái giữ mặc định HeroUI, chỉ chữ trong chip (`--*-soft-foreground`) được chỉnh cho tươi hơn, vẫn đạt tương phản 4.5:1. Xanh lá của logo VNOPTICTECH chỉ dùng trong logo.
- Muốn đổi cả dự án: đổi **biến theme HeroUI** (`--accent`, `--radius`, `--field-border`…) ở đầu `globals.css`.
  **Không** viết CSS đè lên class của component HeroUI (`.button`, `.input`, `.tabs__tab`…).
- Màu nghiệp vụ dùng màu theme: `StatusBadge` tone → `Chip color` (accent / success / warning / danger / default).
  Không dùng mã màu cứng, không tạo palette riêng theo role.
- **Không gradient, không kính mờ (glass), không dark mode.** Nền trang đặc (`--background`), panel đặc (`--surface`).
- Font: Plus Jakarta Sans cho tiêu đề, Inter cho nội dung; số, mã, tiền, thời gian dùng `tabular-nums`.

### B. Bố cục
- **Role nội bộ: chỉ có sidebar, không có thanh trên.** Desktop: rail 72px, rê chuột / focus thì mở 248px đè lên nội dung
  (màn cảm ứng luôn mở). Dưới 1024px: nút menu nổi mở sidebar dạng drawer. Màn trạm (Worker/QC) dùng cùng sidebar,
  thêm kích thước control lớn và tự đăng xuất. Đáy sidebar giữ avatar + Đăng xuất. Góc trên bên phải nội dung: chuông thông báo + avatar
  (menu Cài đặt có icon bánh răng / Đăng xuất có icon), đối xứng nút quay lại bên trái.
- **Dealer / Branch: header** (logo, ngôn ngữ, chuông thông báo, avatar + tên) + tab ngang. Không sidebar.
- Ngôn ngữ của nhân viên đổi ở trang Tài khoản. Không có breadcrumb; màn chi tiết dùng nút quay lại tròn màu xanh nhấn (icon ←) của `PageHeader` (`back`), tự nằm ở góc trên bên trái vùng nội dung (ngang logo sidebar; Dealer: dưới header). Không dùng link chữ "← Danh sách…". Màn chưa có: xem frontend/README.md.
- Nhịp màn: `PageHeader` → `StatStrip` (chỉ số thật) → `Toolbar` / Tabs → `Section` / `DataTable` → `Pagination`.
  Chi tiết dài hoặc form quyết định mở `DetailPanel`; form dài dùng `.sticky-actions`.
- Không card lồng card. Khoảng cách theo bội số 4/8: 8 / 12 / 16 / 24 / 32px.

### C. Tương tác
- Mọi nút, link, ô nhập có hover / pressed / focus-visible / disabled (HeroUI lo phần lớn; phần tự viết phải có).
- Chuyển cảnh 150–300ms (modal, panel, sidebar 250ms); quét JOB, lọc, đổi trạng thái phản hồi ngay. Không animate từng dòng bảng.
  Tôn trọng `prefers-reduced-motion`.
- Đủ 4 trạng thái: loading (Skeleton), empty (`EmptyState` có hướng dẫn bước tiếp), error, success (`FeedbackNotice`, toast 3 giây).

## 2. Quy trình

1. **Xem màn thật trước khi sửa** (mục 4): đúng role, dữ liệu mock, desktop 1440px và điện thoại 390px.
2. Đọc README role/domain liên quan; tìm component chung trước khi viết mới. Thiếu component dùng ≥ 2 nơi → thêm vào
   `components/common/` và ghi vào README của nó.
3. Sửa bằng component chung + HeroUI. Chạy lại checklist (mục 3) trên ảnh chụp mới, cả hai kích thước.
4. `npm run typecheck && npm run lint`; `npm run build` khi đổi CSS chung, provider hoặc dependency.
5. Báo cáo: kiểm tra bằng ảnh chụp hay chỉ đọc code; phần chưa kiểm tra (bàn phím, modal…).

## 3. Checklist (mỗi mục là lỗi thật đã gặp)

### Giao diện
- [ ] Không có CSS đè component HeroUI, không gradient, không glass, không màu cứng.
- [ ] Ô nhập trên panel trắng nhìn thấy viền (biến `--field-border` đã đặt; không tự vẽ viền riêng).
- [ ] Trạng thái **luôn** là `StatusBadge` / badge của domain, không chữ thường.
- [ ] Dropdown lọc trạng thái: lựa chọn chỉ đổi màu chữ (`StatusText` / `XxxStatusText`), cùng tone với chip. Role chưa có: xem frontend/README.md.
- [ ] **Icon chỉ khi cần:** icon menu sidebar (rail chỉ còn icon), nút chỉ có icon (⋯, ghim, menu, xoá, hiện mật khẩu, phân trang),
      mũi tên quay lại, icon trạng thái trong toast / khung cảnh báo, minh hoạ trạng thái trống, dấu video. **Không** icon cạnh chữ
      trên nút, menu, tab, tiêu đề khối, badge trạng thái.
- [ ] Không lặp một nút mờ trên mọi dòng: thao tác chưa làm được thì ẩn (cột khác đã nói lý do), chỉ hiện ở dòng làm được.

### Bố cục
- [ ] Không có gì bị cắt hoặc tràn ngang ở 1440px. Bảng chỉ cuộn ngang khi màn hẹp.
- [ ] Không thêm thanh trên cho role nội bộ; điều hướng chỉ qua sidebar.
- [ ] Bộ lọc không có ô/checkbox rơi lẻ xuống dòng; nhiều bộ lọc thì chia hai hàng có chủ đích.

### Bảng
- [ ] Thao tác mỗi dòng: **tối đa 1 nút chính + 1 nút phụ**; còn lại vào menu "⋯" bằng `RowActions`. Hành động phá huỷ nằm
      cuối menu, có xác nhận.
- [ ] Cột thao tác đặt key `actions` (căn phải, ghim mép phải khi bảng hẹp, xuống cuối thẻ trên điện thoại).
- [ ] Cột gồm nhiều badge đặt `wrap: true`. Kiểm tra cả 1280px khi sidebar được ghim: nút thao tác không được bị cắt.
- [ ] Cột gần như cùng một giá trị → chỉ đánh dấu ngoại lệ. Không hiện cột thừa với người xem (vd. cột "Đại lý" cho đại lý).

### Form
- [ ] Ngày dùng `DateInput` (DD/MM/YYYY), không `<input type="date">`.
- [ ] Lỗi field hiện tại field; lỗi/thành công thao tác qua `FeedbackNotice`.
- [ ] Nút disabled có lý do khi không hiển nhiên.

### Điện thoại (390px)
- [ ] Mã chính, trạng thái, thao tác chính thấy được không cần cuộn ngang (`DataTable` tự chuyển thành danh sách dưới 640px;
      bảng tự dựng phải làm tương tự). Nhãn tab không xuống dòng.
- [ ] Nút menu nổi không che tiêu đề trang.

### Dữ liệu và quyền
- [ ] Lab Leader, QC, Worker không thấy giá, chiết khấu, công nợ, mã số thuế, tên đại lý.
- [ ] Dealer chỉ thấy đại lý mình; Branch chỉ chi nhánh mình; mock lọc theo `dealerId` / `branchId` của phiên.
- [ ] Màn chưa làm hiện trang "đang phát triển", không dựng bảng/số liệu giả.

### Hoàn thiện
- [ ] Văn bản dài (tên chi nhánh, mã đơn dài) không vỡ bố cục.
- [ ] Nhãn có cả vi và en; đổi ngôn ngữ không vỡ bố cục.
- [ ] Không còn `console.log`, biến/import thừa, comment rác.

## 4. Xem màn thật bằng mock

```bash
cd frontend && npm run dev:mock            # http://localhost:5173
```

Nhân viên: mặt "Đăng nhập nhân viên", mã = username, PIN `1234` (`admin`, `director`, `accountant`, `sales`, `cs`,
`lablead`, `qc`, `worker`, `worker2`). Đại lý: `dealer` (Head Office) / `branch`, mật khẩu `Test1234`.
Dữ liệu tình huống: README của từng role.

Chụp hàng loạt bằng [scripts/shoot.cjs](scripts/shoot.cjs) (headless Chrome, tự ghi phiên mock vào localStorage):

```bash
# cài puppeteer-core ở thư mục tạm, KHÔNG thêm vào package.json của dự án
mkdir -p <tmp>/shot && cd <tmp>/shot && npm init -y && npm i puppeteer-core
node <repo>/.agents/skills/impeccable/scripts/shoot.cjs ./out \
  lablead:/production lablead:/production@390 cs:/warranties dealer:/orders worker:/station/production
```

Đặt `BASE_URL` nếu Vite chạy cổng khác. Ảnh tĩnh không thay kiểm tra tương tác (focus, bàn phím, modal); nói rõ khi chưa kiểm tra.
