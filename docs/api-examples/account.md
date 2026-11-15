Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: account

Sinh tự động từ `frontend/src/domains/account/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/users`

- Hàm FE: `accountApi.getUsers`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-02

Query (`UserAccountFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "employeeId": 1,
  "roleId": 1,
  "status": "ACTIVE"
}
```

Response `data` (mock, vai trò `admin`, `/users`):
```json
{
  "content": [
    {
      "id": 3,
      "username": "accountant",
      "fullName": "Vũ Minh Châu",
      "email": "accountant@ipoms.test",
      "phone": "0910023757",
      "status": "ACTIVE",
      "employee": {
        "id": 3,
        "employeeCode": "accountant",
        "fullName": "Vũ Minh Châu",
        "department": "FINANCE"
      },
      "roles": [
        {
          "id": 8,
          "code": "ACCOUNTANT",
          "name": "Accountant"
        }
      ],
      "mustChangePassword": false,
      "lastLoginAt": "2026-11-12T08:12:00+07:00",
      "version": 0
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 9,
  "totalPages": 5,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/users`

- Hàm FE: `accountApi.createUser`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-02

Request body (`CreateUserAccountRequest`):
```json
{
  "username": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "employeeId": 1,
  "roleIds": [
    1
  ]
}
```

Response `data` (`CreatedUserAccountResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "username": "Tên mẫu",
  "fullName": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "status": "ACTIVE",
  "employee": {
    "id": 1,
    "employeeCode": "MA001",
    "fullName": "Tên mẫu",
    "department": "string"
  },
  "roles": [
    {
      "id": 1,
      "code": "MA001",
      "name": "Tên mẫu"
    }
  ],
  "mustChangePassword": false,
  "lastLoginAt": "2026-11-14T09:30:00",
  "version": 1,
  "pin": "string"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `PUT /api/v1/users/{id}`

- Hàm FE: `accountApi.updateUser`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-02

Request body (`UpdateUserAccountRequest`):
```json
{
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "version": 1
}
```

Response `data` (`UserAccountResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "username": "Tên mẫu",
  "fullName": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "status": "ACTIVE",
  "employee": {
    "id": 1,
    "employeeCode": "MA001",
    "fullName": "Tên mẫu",
    "department": "string"
  },
  "roles": [
    {
      "id": 1,
      "code": "MA001",
      "name": "Tên mẫu"
    }
  ],
  "mustChangePassword": false,
  "lastLoginAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/users/{id}/roles`

- Hàm FE: `accountApi.assignRoles`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-03, GBR-SA-02

Request body (`AssignRolesRequest`):
```json
{
  "roleIds": [
    1
  ],
  "version": 1
}
```

Response `data` (`UserAccountResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "username": "Tên mẫu",
  "fullName": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "status": "ACTIVE",
  "employee": {
    "id": 1,
    "employeeCode": "MA001",
    "fullName": "Tên mẫu",
    "department": "string"
  },
  "roles": [
    {
      "id": 1,
      "code": "MA001",
      "name": "Tên mẫu"
    }
  ],
  "mustChangePassword": false,
  "lastLoginAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/users/{id}/activate`

- Hàm FE: `accountApi.activateUser`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource)

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`UserAccountResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "username": "Tên mẫu",
  "fullName": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "status": "ACTIVE",
  "employee": {
    "id": 1,
    "employeeCode": "MA001",
    "fullName": "Tên mẫu",
    "department": "string"
  },
  "roles": [
    {
      "id": 1,
      "code": "MA001",
      "name": "Tên mẫu"
    }
  ],
  "mustChangePassword": false,
  "lastLoginAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/users/{id}/deactivate`

- Hàm FE: `accountApi.deactivateUser`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-02, UC-SA-03, GBR-SA-02 (theo resource)

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`UserAccountResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "username": "Tên mẫu",
  "fullName": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "status": "ACTIVE",
  "employee": {
    "id": 1,
    "employeeCode": "MA001",
    "fullName": "Tên mẫu",
    "department": "string"
  },
  "roles": [
    {
      "id": 1,
      "code": "MA001",
      "name": "Tên mẫu"
    }
  ],
  "mustChangePassword": false,
  "lastLoginAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/users/{id}/reset-password`

- Hàm FE: `accountApi.resetPassword`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-05, GBR-SA-04

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`UserAccountResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "username": "Tên mẫu",
  "fullName": "Tên mẫu",
  "email": "dai-ly-mau@example.test",
  "phone": "0900000000",
  "status": "ACTIVE",
  "employee": {
    "id": 1,
    "employeeCode": "MA001",
    "fullName": "Tên mẫu",
    "department": "string"
  },
  "roles": [
    {
      "id": 1,
      "code": "MA001",
      "name": "Tên mẫu"
    }
  ],
  "mustChangePassword": false,
  "lastLoginAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/users/{id}/reset-pin`

- Hàm FE: `accountApi.resetPin`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-05

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`ResetPinResponse`, mẫu sinh từ type):
```json
{
  "employeeCode": "MA001",
  "pin": "string"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/roles`

- Hàm FE: `accountApi.getRoles`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-01

Query (`RoleFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "type": "DEFAULT",
  "baseRoleId": 1
}
```

Response `data` (mock, vai trò `admin`, `/roles`):
```json
{
  "content": [
    {
      "id": 1,
      "code": "DEALER",
      "name": "Dealer – Head Office",
      "description": "Dealer head-office account",
      "type": "DEFAULT",
      "baseRole": {
        "id": 1,
        "code": "DEALER",
        "name": "Dealer – Head Office"
      },
      "dataScope": "OWN_DEALER",
      "assignedUsers": 0,
      "permissionCodes": [
        "ORDER_VIEW"
      ],
      "version": 0
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 11,
  "totalPages": 6,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/roles`

- Hàm FE: `accountApi.createRole`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-01

Request body (`SaveRoleRequest`):
```json
{
  "code": "MA001",
  "name": "Tên mẫu",
  "description": "Ghi chú mẫu",
  "baseRoleId": 1,
  "permissionCodes": [
    "string"
  ],
  "version": 1
}
```

Response `data` (`RoleResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "description": "Ghi chú mẫu",
  "type": "DEFAULT",
  "baseRole": {
    "id": 1,
    "code": "MA001",
    "name": "Tên mẫu"
  },
  "dataScope": "OWN_BRANCH",
  "assignedUsers": 1,
  "permissionCodes": [
    "string"
  ],
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/roles/{id}`

- Hàm FE: `accountApi.updateRole`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-01

Request body (`SaveRoleRequest`):
```json
{
  "code": "MA001",
  "name": "Tên mẫu",
  "description": "Ghi chú mẫu",
  "baseRoleId": 1,
  "permissionCodes": [
    "string"
  ],
  "version": 1
}
```

Response `data` (`RoleResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "description": "Ghi chú mẫu",
  "type": "DEFAULT",
  "baseRole": {
    "id": 1,
    "code": "MA001",
    "name": "Tên mẫu"
  },
  "dataScope": "OWN_BRANCH",
  "assignedUsers": 1,
  "permissionCodes": [
    "string"
  ],
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `DELETE /api/v1/roles/{id}`

- Hàm FE: `accountApi.deleteRole`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-01

Response `data` (`null`, mẫu sinh từ type):
```json
null
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/permissions`

- Hàm FE: `accountApi.getPermissions`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-01

Response `data` (mock, vai trò `admin`, `/permissions`):
```json
[
  {
    "code": "ORDER_VIEW",
    "name": "Xem đơn RX",
    "group": "ORDERS"
  },
  {
    "code": "ORDER_CREATE",
    "name": "Tạo và gửi đơn RX",
    "group": "ORDERS"
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/employees`

- Hàm FE: `accountApi.getEmployees`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-06

Query (`EmployeeFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "department": "string",
  "position": "string",
  "status": "ACTIVE"
}
```

Response `data` (mock, vai trò `admin`, `/employees`):
```json
{
  "content": [
    {
      "id": 3,
      "employeeCode": "accountant",
      "salesCode": null,
      "fullName": "Vũ Minh Châu",
      "phone": "0910023757",
      "department": "FINANCE",
      "position": "Accountant",
      "status": "ACTIVE",
      "linkedUser": {
        "id": 3,
        "username": "accountant",
        "status": "ACTIVE"
      },
      "version": 0
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 11,
  "totalPages": 6,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/employees`

- Hàm FE: `accountApi.createEmployee`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-06

Request body (`SaveEmployeeRequest`):
```json
{
  "employeeCode": "MA001",
  "fullName": "Tên mẫu",
  "phone": "0900000000",
  "department": "string",
  "position": "string",
  "salesCode": "MA001",
  "status": "ACTIVE",
  "version": 1
}
```

Response `data` (`EmployeeResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "employeeCode": "MA001",
  "salesCode": "MA001",
  "fullName": "Tên mẫu",
  "phone": "0900000000",
  "department": "string",
  "position": "string",
  "status": "ACTIVE",
  "linkedUser": {
    "id": 1,
    "username": "Tên mẫu",
    "status": "ACTIVE"
  },
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/employees/{id}`

- Hàm FE: `accountApi.updateEmployee`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-06 (theo resource)

Request body (`SaveEmployeeRequest`):
```json
{
  "employeeCode": "MA001",
  "fullName": "Tên mẫu",
  "phone": "0900000000",
  "department": "string",
  "position": "string",
  "salesCode": "MA001",
  "status": "ACTIVE",
  "version": 1
}
```

Response `data` (`EmployeeResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "employeeCode": "MA001",
  "salesCode": "MA001",
  "fullName": "Tên mẫu",
  "phone": "0900000000",
  "department": "string",
  "position": "string",
  "status": "ACTIVE",
  "linkedUser": {
    "id": 1,
    "username": "Tên mẫu",
    "status": "ACTIVE"
  },
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 409 `PARAMETER_AFFECTS_DEALERS`
