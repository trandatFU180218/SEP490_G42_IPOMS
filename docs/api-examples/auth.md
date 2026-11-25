Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: auth

Sinh tự động từ `frontend/src/domains/auth/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `- (no HTTP)`

- Hàm FE: `authApi.getPersonalProfile`
- Trạng thái: BE-MISSING
- Nguồn: UC-AU, GBR-AU-01, auth_event

FE không gọi HTTP (chỉ mock, bản thật báo 501). BE cần thiết kế endpoint.

## `- (no HTTP)`

- Hàm FE: `authApi.savePersonalProfile`
- Trạng thái: BE-MISSING
- Nguồn: UC-AU, GBR-AU-01, auth_event

FE không gọi HTTP (chỉ mock, bản thật báo 501). BE cần thiết kế endpoint.

## `- (no HTTP)`

- Hàm FE: `authApi.changeOwnPassword`
- Trạng thái: BE-MISSING
- Nguồn: UC-AU, GBR-AU-01, auth_event

FE không gọi HTTP (chỉ mock, bản thật báo 501). BE cần thiết kế endpoint.

## `POST /api/v1/auth/password-reset/request`

- Hàm FE: `authApi.requestPasswordReset`
- Trạng thái: BE-MISSING (khôi phục 26/11; chỉ DEALER / BRANCH)

Request:

```json
{ "email": "branch@ipoms.test" }
```

Response `data`: `null`, luôn như nhau dù email có tồn tại hay không.

## `GET /api/v1/auth/password-reset/validate?token=...`

- Hàm FE: `authApi.validateResetToken`
- Trạng thái: BE-MISSING

Response `data`:

```json
{ "valid": true }
```

## `POST /api/v1/auth/password-reset/confirm`

- Hàm FE: `authApi.resetPassword`
- Trạng thái: BE-MISSING

Request:

```json
{ "token": "5f0c…", "newPassword": "NewPass2026" }
```

Response `data`: `null`. Lỗi 400 `RESET_LINK_INVALID` / `RESET_PASSWORD_INVALID` / `RESET_PASSWORD_UNCHANGED`.

## `POST /api/v1/auth/login`

- Hàm FE: `authApi.login`
- Trạng thái: KHỚP BE
- Nguồn: UC-AU-01

Request body (`LoginRequest`):
```json
{
  "login": "string",
  "password": "string"
}
```

Response `data` (`AuthResponse`, mẫu sinh từ type):
```json
{
  "accessToken": "string",
  "tokenType": "string",
  "expiresIn": 1,
  "userId": 1,
  "userName": "Tên mẫu",
  "fullName": "Tên mẫu",
  "avatarUrl": "https://example.test/file.jpg",
  "roles": [
    "string"
  ],
  "dealerId": 1,
  "branchId": 1,
  "employeeId": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/auth/pin-login`

- Hàm FE: `authApi.employeeLogin`
- Trạng thái: KHỚP BE
- Nguồn: UC-AU-01, GBR-WK-02

Request body (`PinLoginRequest`):
```json
{
  "employeeCode": "MA001",
  "pin": "string"
}
```

Response `data` (`AuthResponse`, mẫu sinh từ type):
```json
{
  "accessToken": "string",
  "tokenType": "string",
  "expiresIn": 1,
  "userId": 1,
  "userName": "Tên mẫu",
  "fullName": "Tên mẫu",
  "avatarUrl": "https://example.test/file.jpg",
  "roles": [
    "string"
  ],
  "dealerId": 1,
  "branchId": 1,
  "employeeId": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).
