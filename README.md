# SEP490_G42 - IPOMS (Integrated Production Process and Operations Management System for Lens Manufacturing Factory)

[![Backend CI](https://github.com/SEP490-G42/IPOMS/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/SEP490-G42/IPOMS/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/SEP490-G42/IPOMS/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/SEP490-G42/IPOMS/actions/workflows/frontend-ci.yml)

Hệ thống tích hợp quy trình sản xuất và quản lý vận hành dành cho nhà máy sản xuất tròng kính mắt phục vụ đồ án tốt nghiệp **SEP490 - Nhóm G42**.

---

## 📁 1. Cấu trúc dự án (Project Structure)

### 1.1. Tổng quan repository

```text
SEP490_G42_IPOMS/
├── .github/workflows/
│   ├── backend-ci.yml              # CI: build & test Spring Boot khi thay đổi backend/
│   └── frontend-ci.yml             # CI: lint & build React khi thay đổi frontend/
├── backend/                        # Backend: Spring Boot 3.3, Java 21 (chi tiết ở mục 1.2)
│   ├── src/main/java/vn/ipoms/     # Source code, root package vn.ipoms
│   ├── src/main/resources/         # application.yml + profile dev, staging
│   ├── src/test/                   # Test chạy trên H2 in-memory
│   ├── pom.xml                     # Maven dependencies (Security/JWT, MapStruct, POI, OpenAPI...)
│   ├── mvnw / mvnw.cmd             # Maven Wrapper (không cần cài Maven)
│   └── Dockerfile                  # Multi-stage build
├── frontend/                       # Frontend: React 19 + TypeScript, Vite (chi tiết ở mục 1.3)
│   ├── src/                        # Source code
│   ├── package.json
│   ├── vite.config.ts              # Alias @ -> src, proxy /api -> localhost:8080 khi dev
│   ├── components.json             # Cấu hình shadcn/ui CLI
│   ├── .env.example                # Mẫu biến môi trường (VITE_API_BASE_URL)
│   ├── nginx.conf                  # Nginx phục vụ SPA trong container
│   └── Dockerfile                  # Multi-stage build
├── docker/
│   ├── docker-compose.dev.yml      # MySQL 8.4 + Adminer cho môi trường dev
│   ├── docker-compose.staging.yml  # Fullstack staging: DB + Backend + Frontend + Nginx
│   ├── init-db/01-init.sql         # Schema MySQL V11, tự chạy khi tạo DB lần đầu
│   ├── init-db/02-admin-foundation-v12.sql # Permission/audit foundation cho Admin
│   └── nginx/default.conf          # Reverse proxy: /api, /actuator -> backend; / -> frontend
├── docs/
│   ├── architecture.md             # Kiến trúc tổng quan & công nghệ
│   └── git-workflow.md             # Quy định phân nhánh & conventional commits
├── .gitignore
└── README.md
```

### 1.2. Backend (`backend/src/main/java/vn/ipoms/`)

```text
vn/ipoms/
├── IpomsApplication.java
├── config/          # SecurityConfig, CorsConfig, JpaAuditingConfig, AsyncConfig, OpenApiConfig
├── security/        # JwtTokenProvider, JwtAuthenticationFilter, CustomUserDetailsService, SecurityUtils
├── controller/      # REST API, mỗi module 1 sub-package; {Entity}Controller -> /api/v1/{plural-kebab-case}
├── dto/             # ApiResponse<T>, PageResponse<T>; request/{module}, response/{module}
├── mapper/          # {Entity}Mapper (MapStruct), DTO <-> Entity
├── service/         # {module}/{Entity}Service + {module}/impl/{Entity}ServiceImpl, @Transactional
├── repository/      # {Entity}Repository (Spring Data JPA), {Entity}Specification
├── entity/          # {module}/ entity theo module, enums/; BaseEntity cho cột dùng chung
├── audit/           # @Auditable, AuditAspect, AuditAction + Envers revision metadata
├── exception/       # ErrorCode, ErrorResponse, {Reason}Exception, GlobalExceptionHandler
├── infrastructure/  # mail/EmailService, storage/FileStorageService, excel/ExcelImporter, ExcelExporter
└── util/            # AppConstants, DateTimeUtils, StringUtils, NumberUtils
```

Module nghiệp vụ (sub-package trong `controller`, `dto`, `service`): `auth`, `account`, `dealer`, `catalog`, `order`, `production`, `quality`, `delivery`, `finance`, `report`.

Luồng phụ thuộc: `controller` → `service` → `repository` → `entity`. Controller chỉ nhận/trả DTO, không chứa logic nghiệp vụ; entity không bao giờ trả thẳng ra API mà luôn đi qua `mapper`.

### 1.3. Frontend (`frontend/src/`)

```text
src/
├── main.tsx         # Entry point
├── app/             # AppRouter (sinh route từ roles/), ProtectedRoute, HomeRedirect, providers/
├── layouts/         # AuthLayout, MainLayout (sidebar), StationLayout (trạm công nhân/QC), navigation.ts
├── roles/           # Mỗi role 1 thư mục: routes.ts (màn hình, menu, trang chủ), pages/, components/
├── domains/         # Nghiệp vụ dùng chung theo module backend: api/, hooks/, components/, luật nghiệp vụ
├── components/      # common/: component HeroUI dùng chung (DataTable, AppModal, Pagination...)
├── services/        # apiClient.ts (Axios, interceptor, JWT header, xử lý lỗi), tokenStorage.ts, mock/
├── hooks/           # useAuth, useDebounce, usePagination, useMediaQuery
├── types/           # ApiResponse<T>, PageResponse<T>, OrderResponse... (khớp DTO backend)
├── utils/           # cn, format (ngày, tiền VND, số), string
├── constants/       # ROUTES, ROLES, DEFAULT_PAGE_SIZE, QUERY_KEYS
└── styles/          # globals.css: Tailwind CSS + design token (CSS variables)
```

Role: `admin`, `director`, `accountant`, `sales`, `cs`, `lab-lead`, `qc`, `worker`, `dealer` (+ `public`, `common`).
Domain: `auth`, `order`, `production`, `quality`, `dealer`, `delivery`, `warranty`, `finance`, `report`.

Luồng phụ thuộc: `app` → `layouts` → `roles` → `domains` → lớp dùng chung (`components`, `hooks`, `services`, `types`, `utils`, `constants`); chỉ `domains/*/api` gọi Backend API qua `services/apiClient`. Role không import role khác, domain không import domain khác; `npm run lint` kiểm tra. Hướng dẫn: [frontend/README.md](frontend/README.md).

---

## ⚙️ 2. Yêu cầu cài đặt (Prerequisites)

Để phát triển dự án trên máy cá nhân, bạn cần cài đặt:
- **Git**: 2.30+
- **Docker & Docker Compose**: Docker Desktop 24+
- **Node.js**: v20+ (LTS) & npm 10+
- **JDK**: Java 21 (LTS) (Eclipse Temurin / Oracle OpenJDK)
- **IDE**: IntelliJ IDEA (khuyên dùng cho Backend) và VS Code / WebStorm (cho Frontend)

---

## 🚀 3. Hướng dẫn khởi chạy nhanh (Quick Start)

### Cách 1: Khởi chạy môi trường phát triển (Local Development - Khuyên dùng khi code)

Mô hình này giúp code có Hot-Reload (Frontend & Backend) kết hợp Database chạy trên Docker.

#### Bước 1: Khởi động Database
```bash
cd docker
docker compose -f docker-compose.dev.yml up -d
```
- **MySQL 8.4**: `localhost:3306` (User: `ipoms_user` | Pass: `ipoms_secret` | DB: `ipoms`)
- **Adminer (Web UI quản lý DB)**: `http://localhost:8081` (System: MySQL, Server: `mysql`)
- Các file trong `docker/init-db/` chỉ tự chạy theo thứ tự tên file khi volume MySQL được tạo lần đầu. Với DB đã tồn tại, áp dụng migration mới bằng quy trình migration/backup của môi trường thay vì xoá volume.
- **DB có sẵn dữ liệu demo** (dashboard, thống kê, công nợ có số liệu): `docker compose -f docker-compose.demo.yml up -d`, MySQL ở `localhost:3307`, volume riêng. Khi chạy Backend thêm `DB_PORT=3307`. Chi tiết: [docs/db/README.md](docs/db/README.md#bộ-file-gộp-dựng-nhanh-db-mới).

#### Bước 2: Chạy Backend (Spring Boot)
```bash
cd backend

# Trên Windows:
.\mvnw.cmd spring-boot:run

# Trên Linux/macOS:
./mvnw spring-boot:run
```
- API server khởi chạy tại: `http://localhost:8080`
- Kiểm tra trạng thái hệ thống: `http://localhost:8080/api/health`

#### Bước 3: Chạy Frontend (React Vite)
Mở một terminal mới:
```bash
cd frontend
npm install
npm run dev
```
- Giao diện Web: `http://localhost:5173`

---

### Cách 2: Khởi chạy trọn gói Staging (Fullstack with Docker & Nginx)

Dành cho kiểm thử môi trường đóng gói giống Production nhất:
```bash
cd docker
docker compose -f docker-compose.staging.yml up --build -d
```
Hệ thống sẽ tự động build và chạy:
- Nginx Gateway: `http://localhost` (Port 80)
- Frontend: `http://localhost/`
- Backend API: `http://localhost/api/health`

Dừng hệ thống staging:
```bash
docker compose -f docker-compose.staging.yml down
```

---

## 🧪 4. Kiểm thử & CI/CD (Testing & CI)

Dự án đã tích hợp sẵn GitHub Actions trong `.github/workflows/`:
- **Backend CI (`backend-ci.yml`)**: Tự động kích hoạt khi có commit/PR vào thư mục `backend/`, chạy Maven test trên Java 21.
- **Frontend CI (`frontend-ci.yml`)**: Tự động kích hoạt khi có commit/PR vào thư mục `frontend/`, chạy `npm ci`, lint và build bundle.

Kiểm tra thủ công trên máy:
```bash
# Backend test
cd backend && ./mvnw test

# Frontend build check
cd frontend && npm run build
```

---

## 📌 5. Quy chuẩn phát triển (Team Conventions)

Trước khi đóng góp code, tất cả thành viên trong nhóm **G42** bắt buộc đọc kỹ:
1. [docs/git-workflow.md](docs/git-workflow.md): Quy ước đặt tên nhánh (`feat/`, `fix/`) và định dạng commit (`feat:`, `fix:`, `chore:`).
2. [docs/data-dictionary.md](docs/data-dictionary.md): Quy ước đặt tên bảng (`snake_case`), khóa chính, trường kiểm toán (`created_at`, `updated_at`).
3. [docs/architecture.md](docs/architecture.md): Sơ đồ luồng dữ liệu và thiết kế các tầng xử lý.
4. [docs/project-structure.md](docs/project-structure.md): Cấu trúc package FE/BE, quy ước entity, **quy tắc kiểm tra & tái sử dụng API trước khi tạo mới**.
5. [docs/api-catalog.md](docs/api-catalog.md): Danh sách endpoint hiện có, cập nhật trong cùng PR khi thêm/sửa API.

---

## 👥 6. Thành viên nhóm (Team SEP490_G42 - Lens Factory IPOMS)
- **Đề tài**: Integrated Production Process and Operations Management System for Lens Manufacturing Factory (Hệ thống tích hợp quy trình sản xuất và quản lý vận hành dành cho nhà máy sản xuất tròng kính)
- **Giảng viên hướng dẫn**: ThS. Bùi Thanh Hòa (`hoabt13@fe.edu.vn`)
- **Danh sách thành viên**:
  1. **Lê Mạnh Thắng** (Leader) - `thanglmhe187393@fpt.edu.vn`
  2. **Phạm Thế Trển** (Member) - `trenpthe180392@fpt.edu.vn`
  3. **Phạm Đức Minh** (Member) - `minhpdhe181302@fpt.edu.vn`
  4. **Trần Tiến Đạt** (Member) - `dattthe182018@fpt.edu.vn`
  5. **Hoàng Tuấn Long** (Member) - `longhthe181551@fpt.edu.vn`
