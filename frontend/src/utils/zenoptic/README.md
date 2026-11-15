# Quy tắc tham khảo Zenoptic

Bản chụp 11/11/2026 theo yêu cầu đối chiếu form đặt đơn. Nguồn: `D:/Zenoptic/shared/*.mjs`, `FE/src/features/orders/create/validation/orderValidation.js`, `constants/rxOptions.js`, `FE/src/shared/utils/dateOnly.js`.

Giữ nguyên logic các hàm thuần (đổi đường dẫn import sang nội bộ, bỏ import icon Ant Design không dùng trong rxOptions). `.d.mts` chỉ khai báo type cho TypeScript; `orderRequest.ts` map DTO IPOMS để mock gọi cùng validator. Không phụ thuộc Ant Design hay backend Zenoptic.

Sửa lỗi nghiệp vụ tại đây phải đối chiếu hàm nguồn và kiểm tra các trường hợp biên, không viết một validator thứ hai trong UI. Các khác biệt với Report 3, nguồn mẫu, phạm vi chưa tích hợp backend ghi ở README domain order. Hai phía vẫn độc lập; thay nguồn Zenoptic không tự cập nhật bản chụp này.
