# SEP490_G42 - IPOMS (Integrated Production Process and Operations Management System for Lens Manufacturing Factory)

[![Backend CI](https://github.com/SEP490-G42/IPOMS/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/SEP490-G42/IPOMS/actions/workflows/backend-ci.yml)
[![Frontend CI](https://github.com/SEP490-G42/IPOMS/actions/workflows/frontend-ci.yml/badge.svg)](https://github.com/SEP490-G42/IPOMS/actions/workflows/frontend-ci.yml)

Hệ thống tích hợp quy trình sản xuất và quản lý vận hành dành cho nhà máy sản xuất tròng kính mắt phục vụ đồ án tốt nghiệp **SEP490 - Nhóm G42**.

---

## 📁 1. Cấu trúc dự án (Project Structure)

```text
SEP490_G42_IPOMS/
├── .github/
│   └── workflows/
│       ├── backend-ci.yml          # CI tự động build & test cho Spring Boot
│       └── frontend-ci.yml         # CI tự động build & test cho React (Vite)
├── backend/                        # Source code Backend (Spring Boot 3.3, Java 21)
│   ├── src/
│   │   ├── main/java/com/sep490/g42/ipoms/
│   │   ├── main/resources/         # application.yml, profiles (dev, staging)
│   │   └── test/                   # Unit test với H2 in-memory
│   ├── pom.xml                     # Maven project descriptor
│   ├── mvnw / mvnw.cmd             # Maven Wrapper (không cần cài trước Maven)
│   └── Dockerfile                  # Multi-stage Docker build
├── frontend/                       # Source code Frontend (React 19, Vite, Node 20+)
│   ├── src/                        # React components, pages, styles
│   ├── package.json
│   ├── nginx.conf                  # Nginx config cho SPA routing trong container
│   └── Dockerfile                  # Multi-stage Docker build cho React
├── docker/
│   ├── docker-compose.dev.yml      # Chạy PostgreSQL local (+ pgAdmin)
│   ├── docker-compose.staging.yml  # Chạy Fullstack staging (DB + Backend + Frontend + Nginx)
│   ├── init-db/
│   │   └── 01-init.sql             # Thư mục đặt các script DDL/DML do nhóm tự thiết kế
│   └── nginx/
│       └── default.conf            # Nginx Reverse Proxy điều hướng /api và frontend
├── docs/                           # Tài liệu thiết kế hệ thống
│   ├── architecture.md             # Kiến trúc tổng quan & công nghệ
│   ├── data-dictionary.md          # Quy chuẩn đặt tên bảng, cột và từ điển dữ liệu
│   └── git-workflow.md             # Quy định phân nhánh git & conventional commits
├── .gitignore                      # Cấu hình bỏ qua file rác (Java, Node, IDEs, OS)
└── README.md                       # Hướng dẫn setup và quy ước chung
```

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
- **PostgreSQL**: `localhost:5432` (User: `ipoms_user` | Pass: `ipoms_secret` | DB: `ipoms_db`)
- **pgAdmin (Web UI quản lý DB)**: `http://localhost:5050` (Email: `admin@ipoms.com` | Pass: `admin`)
- Khi nhóm dựng xong bản thiết kế DB, chỉ cần đặt file `.sql` vào thư mục `init-db/` để tự động khởi tạo khi container bật lần đầu.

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
