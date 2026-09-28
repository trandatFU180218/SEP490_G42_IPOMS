# SEP490_G42_IPOMS - Kiến Trúc Hệ Thống (System Architecture)

## 1. Giới thiệu tổng quan
Hệ thống **IPOMS** (*Integrated Pharmacy & Order Management System* hoặc tương đương) được thiết kế theo mô hình kiến trúc **Client - Server / 3-Tier Architecture** kết hợp phân tách Frontend - Backend độc lập, hỗ trợ container hóa toàn diện với Docker.

---

## 2. Tech Stack

| Thành phần | Công nghệ chính | Phiên bản khuyến nghị | Mục đích |
| :--- | :--- | :--- | :--- |
| **Frontend** | React, Vite | React 19+, Vite 6+, Node 20+ | Giao diện người dùng Web SPA, hiệu năng cao |
| **Backend** | Spring Boot, Spring Data JPA | Java 21 (LTS), Spring Boot 3.3+ | RESTful API, xử lý nghiệp vụ, bảo mật |
| **Database** | PostgreSQL | PostgreSQL 16+ | Cơ sở dữ liệu quan hệ chính |
| **Reverse Proxy** | Nginx | Nginx Alpine | Định tuyến API, cân bằng tải, phục vụ static SPA |
| **Container** | Docker & Docker Compose | Docker 24+, Compose v2 | Môi trường phát triển và staging đồng nhất |
| **CI/CD** | GitHub Actions | Workflows | Tự động hóa build, test, lint kiểm soát chất lượng |

---

## 3. Sơ đồ kiến trúc tổng thể (High-level Architecture)

```mermaid
graph TD
    Client["Trình duyệt người dùng (Client Web)"] -->|HTTP / HTTPS| Nginx["Nginx Reverse Proxy (:80 / :443)"]

    subgraph "Docker Staging / Production Environment"
        Nginx -->|Route '/' (Static Files)| Frontend["Frontend Web Container (React/Vite)"]
        Nginx -->|Route '/api/*' (REST API)| Backend["Backend Container (Spring Boot :8080)"]
        
        Backend -->|JDBC / Connection Pool| Database[("PostgreSQL Database (:5432)")]
    end

    subgraph "External Integrations"
        Backend -.-> MailServer["SMTP Mail Service"]
        Backend -.-> PaymentGateway["Payment Gateway (VNPay/MoMo)"]
    end
```

---

## 4. Cấu trúc tầng Backend (Spring Boot Layering)

Backend tuân thủ nghiêm ngặt nguyên lý Clean Architecture / N-Tier:
1. **Controller Layer (`com.sep490.g42.ipoms.controller`)**: Tiếp nhận HTTP Request, validate DTO đầu vào, điều phối và trả về HTTP Response / ResponseEntity.
2. **Service Layer (`com.sep490.g42.ipoms.service`)**: Xử lý logic nghiệp vụ cốt lõi, quản lý transaction (`@Transactional`).
3. **Repository Layer (`com.sep490.g42.ipoms.repository`)**: Tương tác với Database thông qua Spring Data JPA và Hibernate.
4. **Entity / Model Layer (`com.sep490.g42.ipoms.model` / `entity`)**: Đại diện cho các bảng dữ liệu trong CSDL.
5. **DTO Layer (`com.sep490.g42.ipoms.dto`)**: Request/Response payload, bảo vệ không làm lộ trực tiếp cấu trúc Entity.

---

## 5. Môi trường triển khai (Environments)

- **Local Development**:
  - Chạy Database bằng `docker-compose.dev.yml` (`localhost:5432`).
  - Chạy Backend qua IDE (IntelliJ, VS Code, Eclipse) hoặc `./mvnw spring-boot:run`.
  - Chạy Frontend qua `npm run dev` (`localhost:5173`).
- **Staging / QA**:
  - Chạy toàn bộ hệ thống đóng gói qua `docker-compose.staging.yml`.
  - Truy cập thông qua cổng 80 chuẩn (Nginx làm Gateway định tuyến).
