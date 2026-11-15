# SEP490_G42_IPOMS - Kiến Trúc Hệ Thống (System Architecture)

## 1. Giới thiệu tổng quan (Project Overview)

- **Tên tiếng Anh**: Integrated Production Process and Operations Management System for Lens Manufacturing Factory
- **Tên tiếng Việt**: Hệ thống tích hợp quy trình sản xuất và quản lý vận hành dành cho nhà máy sản xuất tròng kính
- **Mã dự án (Code)**: IPOMS
- **Nhóm thực hiện**: SEP490-G42
- **Loại phần mềm**: Ứng dụng Web (Web Application)

### Mục tiêu dự án
Hệ thống **IPOMS** được thiết kế nhằm chuẩn hóa và tích hợp toàn diện quy trình vận hành cho nhà máy sản xuất và gia công tròng kính mắt tại Việt Nam. Hệ thống giải quyết triệt để tình trạng phân mảnh thông tin giữa các bộ phận (Sales, Kỹ thuật, Sản xuất, QC, Kho, Kế toán, Quản lý) vốn trước đây dựa vào Excel và liên lạc thủ công.

Hệ thống hỗ trợ theo dõi vòng đời đơn hàng từ khi đại lý đặt tròng (bao gồm tròng thương mại và tròng thuốc theo toa - RX), xử lý kỹ thuật, theo dõi sản xuất chi tiết từng cặp tròng kính, kiểm định chất lượng (QC) và làm lại (rework), quản lý kho, giao hàng, quản lý công nợ và tự động tính toán KPI sản xuất cho công nhân.

---

## 2. Công nghệ sử dụng (Tech Stack)

| Thành phần | Công nghệ chính | Phiên bản | Mục đích & Vai trò |
| :--- | :--- | :--- | :--- |
| **Frontend** | React, Vite | React 19+, Vite 6+, Node 20+ | Web SPA giao diện đại lý & điều hành nhà máy |
| **Backend** | Spring Boot, Spring Data JPA | Java 25 (LTS), Spring Boot 3.5+ | RESTful API, xử lý nghiệp vụ đơn hàng & sản xuất |
| **Database** | PostgreSQL | PostgreSQL 16+ | CSDL quan hệ chính lưu trữ thông tin sản xuất & công nợ |
| **Reverse Proxy** | Nginx | Nginx Alpine | API Gateway, định tuyến request, phục vụ SPA tĩnh |
| **Container** | Docker & Docker Compose | Docker 24+, Compose v2 | Môi trường phát triển và Staging đồng nhất |
| **CI/CD** | GitHub Actions | Workflows | Tự động hóa build, test H2 in-memory, lint chất lượng code |

---

## 3. Sơ đồ kiến trúc tổng thể (High-level Architecture)

```mermaid
graph TD
    ClientDealers["Đại lý mắt kính (Dealers Web)"] -->|HTTPS| Nginx["Nginx Reverse Proxy / Gateway (:80 / :443)"]
    ClientStaff["Nhân viên nhà máy (Sales, Tech, QC, Kho, Manager)"] -->|HTTPS| Nginx

    subgraph "Docker Deployment Environment"
        Nginx -->|Route '/' (Static SPA)| Frontend["Frontend Container (React 19 / Vite / Nginx)"]
        Nginx -->|Route '/api/*' (REST APIs)| Backend["Backend Container (Spring Boot 3.5 / JDK 25)"]

        subgraph "Backend Core Modules"
            Backend --> M_Dealer["Dealer & Customer Module"]
            Backend --> M_Order["Order & RX Lens Intake Module"]
            Backend --> M_Tracking["Lens Pair Production Tracking Module"]
            Backend --> M_QC["Quality & Rework Module"]
            Backend --> M_Warehouse["Warehouse & Inventory Module"]
            Backend --> M_Debt["Payment & Dealer Debt Module"]
            Backend --> M_KPI["Workforce & KPI Module"]
        end
        
        Backend -->|JDBC Connection Pool| Database[("PostgreSQL Database 16 (:5432)")]
    end

    subgraph "Tích hợp hệ thống bên ngoài (External Services)"
        Backend -.-> PaymentGateway["Cổng thanh toán (VNPay / Ngân hàng)"]
        Backend -.-> BarcodeScanner["Hệ thống máy đọc Barcode / QR tại trạm sản xuất"]
    end
```

---

## 4. Các phân hệ chức năng cốt lõi (Module Breakdown theo Report 1)

Dựa trên tài liệu đặc tả chức năng (Report 1), hệ thống gồm 9 nhóm chức năng chính:

1. **FE-01: Quản lý Đại lý & Khách hàng (Dealer & Customer Management)**: Quản lý hồ sơ đại lý tròng kính, hạn mức tín dụng (credit limit), chiết khấu và thông tin khách hàng cuối của đơn RX.
2. **FE-02: Quản lý Đơn hàng (Order Management)**: Tiếp nhận đơn hàng tròng thương mại và tròng gia công theo toa (Prescription RX), kiểm tra thông số kỹ thuật (độ cận, loạn, trục, chiết suất, lớp phủ).
3. **FE-03: Theo dõi sản xuất từng cặp tròng (Individual Lens Pair Production Tracking)**: Log tiến độ sản xuất theo thời gian thực qua các công đoạn (Tạo phôi, mài bề mặt, phủ màu/chống tia UV, cắt mài viền, kiểm tra).
4. **FE-04: Quản lý Chất lượng & Làm lại (Quality & Rework Management)**: Ghi nhận biên bản kiểm tra QC, đánh dấu tròng kính lỗi, tạo lệnh gia công lại (re-processing) giữ nguyên lịch sử đơn gốc.
5. **FE-05: Quản lý Giao nhận (Delivery Management)**: Theo dõi tình trạng giao tròng hoàn thiện cho đại lý, đơn vị vận chuyển, mã vận đơn và xác nhận nhận hàng.
6. **FE-06: Quản lý Thanh toán & Công nợ (Payment & Debt Management)**: Cập nhật biến động công nợ của đại lý, hạn mức nợ khi đặt hàng mới, tích hợp thanh toán trực tuyến.
7. **FE-07: Quản lý Kho (Warehouse Management)**: Nhập xuất kho phôi tròng kính, hóa chất, vật tư mài phủ và tròng thành phẩm.
8. **FE-08: Quản lý Năng suất & KPI Công nhân (Workforce & KPI Management)**: Tự động ghi nhận số lượng cặp tròng kính hoàn thành theo từng công nhân đứng máy/trạm để tính KPI sản xuất khách quan.
9. **FE-09: Giám sát vận hành & Báo cáo (Operational Monitoring & Reporting)**: Báo cáo tỷ lệ lỗi hỏng, năng suất ca làm việc, tiến độ đơn tròng RX và tình trạng tài chính đại lý cho ban giám đốc.

---

## 5. Cấu trúc tầng Backend (Spring Boot 3-Tier Layering)

Backend tổ chức theo chuẩn Clean N-Tier Architecture:
1. **Controller Layer (`com.sep490.g42.ipoms.controller`)**: Tiếp nhận request, phân quyền, validate DTO đầu vào, điều phối ResponseEntity.
2. **Service Layer (`com.sep490.g42.ipoms.service`)**: Xử lý logic nghiệp vụ tròng kính, tính toán công nợ, quản lý luồng sản xuất và `@Transactional`.
3. **Repository Layer (`com.sep490.g42.ipoms.repository`)**: Tương tác Spring Data JPA với PostgreSQL.
4. **Model/Entity Layer (`com.sep490.g42.ipoms.model`)**: Mapping thực thể CSDL (Dealers, Orders, LensPairs, Stages, QualityChecks, Warehouses).
5. **DTO Layer (`com.sep490.g42.ipoms.dto`)**: Data Transfer Objects cách ly cấu trúc bảng với Client.

---

## 6. Môi trường triển khai (Environments)

- **Local Development**:
  - PostgreSQL 16 & pgAdmin qua [docker/docker-compose.dev.yml](file:///d:/Learning%20Materials/Ky_9/Do-an/SEP490_G42_IPOMS/docker/docker-compose.dev.yml).
  - Backend Spring Boot 3.5 / Java 25 chạy local hot reload (`http://localhost:8080`).
  - Frontend React 19 / Vite chạy local (`http://localhost:5173`).
- **Staging / QA / Demo**:
  - Fullstack 4 container qua [docker/docker-compose.staging.yml](file:///d:/Learning%20Materials/Ky_9/Do-an/SEP490_G42_IPOMS/docker/docker-compose.staging.yml) điều hướng qua cổng `80` của Nginx.
