# Domains – nghiệp vụ dùng chung

Đọc [README frontend](../../README.md) trước. Mỗi thư mục là **một module nghiệp vụ**, tên khớp module backend
(xem bảng ở [project-structure.md](../../../docs/project-structure.md#1-bản-đồ-module)). Màn hình theo role nằm ở [roles/](../roles/README.md).

## Một domain chứa gì

```text
domains/<module>/
├── api/<module>Api.ts   # MỌI lời gọi API của module (qua services/apiClient); không tạo file api thứ hai cho cùng resource
├── hooks/               # useQuery / useMutation bọc api/
├── components/          # Component nghiệp vụ dùng lại được: dialog thao tác, field, badge, bảng
├── constants/, utils/   # Luật nghiệp vụ, validation, luật chưa chốt (policy)
├── pages/ + screens.ts  # Màn hình nhiều role dùng y hệt; screens.ts export hàm nạp cho roles/*/routes.ts
└── README.md            # Phạm vi, API, luật, mock
```

## Quy tắc

- **Không biết role:** domain không import `roles/`, `layouts/`, `app/`. Muốn khác nhau theo role thì role tự ghép,
  hoặc component nhận prop/cấu hình (ví dụ danh sách cột).
- **Không import domain khác.** Trong domain dùng import tương đối; thứ nhiều domain cần → `types/`, `services/`, `components/common/`.
- Có luật nghiệp vụ, gọi API, hoặc ≥ 2 role dùng → đặt ở đây. Chỉ ghép giao diện cho 1 role → `roles/<role>/`.
- `npm run lint` kiểm tra các quy tắc import.

## Domain hiện có

| Domain | Đang có | Role dùng | README |
| --- | --- | --- | --- |
| `auth` | API, hook, form đăng nhập/khôi phục/hồ sơ | public, common (mọi role) | [auth](auth/README.md) |
| `order` | API danh sách/chi tiết đơn, `OrderStatusBadge`, `OrderListPage` (dùng chung) | SALES, CS, LAB_LEAD, DEALER, ADMIN, DIRECTOR | [order](order/README.md) |
| `production` | Lab review, Order Setup, Waiting Blank, Cannot Produce, Cancel/Restore; JOB (quét, Start/Complete, theo lô), Ready to Delivery; policy chưa chốt | LAB_LEAD, WORKER | [production](production/README.md) |
| `dealer` | API chi nhánh / tín dụng (`dealerApi`), hook `useDealerAccount`; `DealerListPage` (trang khung) | DEALER (Head Office), SALES, ACCOUNTANT, DIRECTOR, ADMIN | [dealer](dealer/README.md) |
| `delivery` | API giao hàng (`deliveryApi`), hook, hộp thoại Ghi đang giao / Ghi kết quả giao (UC-CS-08, 03); `ShipmentListPage` (trang khung cho Sales, Admin, Director) | CS (màn ở `roles/cs`), SALES, ADMIN, DIRECTOR | – |
| `quality` | API + form báo tròng lỗi, danh mục mã lỗi; `QcInspectionListPage` (trang khung, dùng chung) | WORKER, QC, LAB_LEAD, ADMIN, DIRECTOR | [quality](quality/README.md) |
| `report` | API + hook thống kê thợ, biểu đồ `StageOutputChart`; `KpiReportPage` (trang khung, dùng chung) | LAB_LEAD, ADMIN, DIRECTOR | – |
| `warranty` | API ticket + yêu cầu bảo hành, policy, `WarrantyRequestSummary`, badge, ô số đo lensmeter, tải ảnh/video; người gửi: `OrderWarrantySection`, `SubmitWarrantyRequestDialog`, `WarrantyRequestViewPage` | CS, QC, LAB_LEAD, SALES, DEALER | [warranty](warranty/README.md) |
| `finance` | Yêu cầu thanh toán (CR-07), đề xuất tín dụng / chiết khấu: API, hook, badge, khối chuyển khoản, policy | DEALER (Head Office), SALES | [finance](finance/README.md) |

| `account` | Tài khoản nội bộ, vai trò, quyền, nhân viên: API, hook, badge, policy (UC-SA-01…06) | ADMIN | [account](account/README.md) |
| `catalog` | Danh mục Admin: sản phẩm tròng, nhập Excel tròng / phôi, bảng giá, giới hạn kỹ thuật, dịch vụ (UC-SA-07…12, 14) | ADMIN | [catalog](catalog/README.md) |

`production` có thêm `ProductionConfigPage` (UC-SA-15) và tham số hệ thống (UC-SA-13, tạm đặt ở đây); `quality` có `DefectCodeCatalogPage` (UC-SA-16); cả hai dùng chung ADMIN và LAB_LEAD.
Module chưa có thư mục (`system`…) được tạo khi bắt đầu làm API/nghiệp vụ của chúng.
