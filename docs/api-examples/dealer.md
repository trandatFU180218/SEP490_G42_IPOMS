# Ví dụ API: dealer

Sinh tự động từ `frontend/src/domains/dealer/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
Hợp đồng là type; JSON ở đây minh hoạ. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/dealers`

- Hàm FE: `dealerApi.getDealers`
- Trạng thái: BE THIẾU FIELD: codeStatus,contactPerson,phone,branchCount,status,salesEmployeeId,salesName,creditLimit,paymentTermDays,currentDebt,openOrders,creditUsed,availableCredit,prepayment,pendingPayments,overdueCount,overdueAmount,creditStatus; filter creditStatus,codeStatus,salesEmployeeId,sort
- Nguồn: UC-SL-01, UC-SL-05, file 00 §6

Query (`DealerFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "dealerCode",
  "keyword": "mau",
  "status": "ACTIVE",
  "creditStatus": "NORMAL",
  "codeStatus": "TO_VERIFY",
  "salesEmployeeId": 1
}
```

Response `data` (mock, vai trò `sales`, `/dealers`):
```json
{
  "content": [
    {
      "id": 1,
      "dealerCode": "41001",
      "codeStatus": "VERIFIED",
      "taxCode": "9900000101",
      "contactPerson": "Lê Bình Minh",
      "phone": "0900000101",
      "branchCount": 3,
      "status": "ACTIVE",
      "tierCode": "B",
      "salesEmployeeId": 4,
      "salesName": "Nguyễn Thanh Hà (KD001)",
      "creditLimit": 80000000,
      "paymentTermDays": 30,
      "currentDebt": 17881000,
      "openOrders": 27804000,
      "creditUsed": 45685000,
      "availableCredit": 34315000,
      "prepayment": 0,
      "pendingPayments": 11500000,
      "overdueCount": 2,
      "overdueAmount": 8410000,
      "creditStatus": "OVERDUE",
      "name": "Kính Mắt Bình Minh",
      "defaultDiscountPct": 30
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 8,
  "totalPages": 4,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/dealers/me`

- Hàm FE: `dealerApi.getMyDealer`
- Trạng thái: BE THIẾU FIELD: salesName,address
- Nguồn: UC-DE-01, GBR-CM-11

Response `data` (mock, vai trò `dealer`, `/dealers/me`):
```json
{
  "id": 1,
  "dealerCode": "41001",
  "name": "Kính Mắt Bình Minh",
  "taxCode": "9900000101",
  "defaultDiscountPct": 30,
  "salesName": "Nguyễn Thanh Hà (KD001)",
  "address": "12 Đường Số 7, Phường Tân Định, TP.HCM"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/dealers/{dealerId}/branches`

- Hàm FE: `dealerApi.getDealerBranches`
- Trạng thái: BE THIẾU FIELD: branchCode,address
- Nguồn: UC-DE-01, GBR-CM-11

Response `data` (mock, vai trò `dealer`, `/dealers/1/branches`):
```json
[
  {
    "id": 1,
    "name": "District 3",
    "branchCode": "179",
    "address": "45 Đường Số 3, Quận 3, TP.HCM"
  },
  {
    "id": 2,
    "name": "Thu Duc",
    "branchCode": "182",
    "address": "8 Đường Số 12, TP. Thủ Đức"
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/dealers/{id}`

- Hàm FE: `dealerApi.getDealer`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-02, file 00 §6

Response `data` (mock, vai trò `sales`, `/dealers/1`):
```json
{
  "id": 1,
  "dealerCode": "41001",
  "codeStatus": "VERIFIED",
  "dealerName": "Kính Mắt Bình Minh",
  "taxCode": "9900000101",
  "contactPerson": "Lê Bình Minh",
  "phone": "0900000101",
  "branchCount": 3,
  "status": "ACTIVE",
  "tierCode": "B",
  "salesEmployeeId": 4,
  "salesName": "Nguyễn Thanh Hà (KD001)",
  "creditLimit": 80000000,
  "paymentTermDays": 30,
  "currentDebt": 17881000,
  "openOrders": 27804000,
  "creditUsed": 45685000,
  "availableCredit": 34315000,
  "prepayment": 0,
  "pendingPayments": 11500000,
  "overdueCount": 2,
  "overdueAmount": 8410000,
  "creditStatus": "OVERDUE",
  "address": "12 Đường Số 7, Phường Tân Định, TP.HCM",
  "email": "hq@binhminh-optical.example",
  "discountPercent": 30,
  "discountNote": null,
  "createdBy": "Nguyễn Thanh Hà",
  "createdAt": "2026-03-09T02:00:00.000Z",
  "loginLocked": false,
  "maxDiscountPercent": 65,
  "businessLicenseUrl": null,
  "version": 3,
  "salesAssignments": [
    {
      "salesEmployeeId": 99,
      "salesName": "Trần Quốc Bảo (KD002)",
      "startedAt": "2026-03-09T02:00:00.000Z",
      "endedAt": "2026-06-07T02:00:00.000Z",
      "reason": null,
      "assignedBy": null
    }
  ],
  "history": [
    {
      "at": "2026-03-09T02:00:00.000Z",
      "by": "Trần Quốc Bảo",
      "action": "CREATED",
      "field": null,
      "oldValue": null,
      "newValue": null,
      "reason": null
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/dealers/creation-defaults`

- Hàm FE: `dealerApi.getCreationDefaults`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12

Response `data` (mock, vai trò `sales`, `/dealers/creation-defaults`):
```json
{
  "dealerCode": "TMP41011",
  "defaultCreditLimit": 5000000,
  "defaultPaymentTermDays": 30,
  "defaultTier": {
    "code": "A",
    "rank": 1,
    "creditLimit": 30000000,
    "isDefault": true
  },
  "maxDiscountPercent": 65
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/dealers`

- Hàm FE: `dealerApi.createDealer`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-03, GBR-SL-08

Request body (`CreateDealerRequest`):
```json
{
  "dealerName": "Tên mẫu",
  "taxCode": "9900000000",
  "address": "string",
  "contactPerson": "string",
  "phone": "0900000000",
  "email": "dai-ly-mau@example.test",
  "discountPercent": 30,
  "discountNote": "Ghi chú mẫu",
  "overMaxReason": "Ghi chú mẫu",
  "confirmSimilar": false
}
```

Response `data` (`CreatedAccountResponse<DealerDetailResponse>`, mẫu sinh từ type):
```json
{
  "record": "T",
  "emailSent": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/catalog/dealer-tiers`

- Hàm FE: `dealerApi.getTiers`
- Trạng thái: BE-MISSING
- Nguồn: file 00 §6, UC-SL-12

Response `data` (mock, vai trò `sales`, `/catalog/dealer-tiers`):
```json
[
  {
    "code": "A",
    "rank": 1,
    "creditLimit": 30000000,
    "isDefault": true
  },
  {
    "code": "B",
    "rank": 2,
    "creditLimit": 50000000,
    "isDefault": false
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/branches`

- Hàm FE: `dealerApi.getBranches`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02

Query (`BranchFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "status": "ACTIVE",
  "dealerId": 1
}
```

Response `data` (mock, vai trò `dealer`, `/branches`):
```json
{
  "content": [
    {
      "id": 1,
      "branchCode": "179",
      "branchName": "District 3",
      "deliveryAddress": "45 Đường Số 3, Quận 3, TP.HCM",
      "receiverName": "Phạm Thu Trang",
      "phone": "0900 000 179",
      "email": "district3@binhminh-optical.example",
      "status": "ACTIVE",
      "loginUsername": "branch"
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 3,
  "totalPages": 2,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/branches/{id}`

- Hàm FE: `dealerApi.getBranch`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-07

Response `data` (mock, vai trò `dealer`, `/branches/1`):
```json
{
  "id": 1,
  "branchCode": "179",
  "branchName": "District 3",
  "deliveryAddress": "45 Đường Số 3, Quận 3, TP.HCM",
  "receiverName": "Phạm Thu Trang",
  "phone": "0900 000 179",
  "email": "district3@binhminh-optical.example",
  "status": "ACTIVE",
  "loginUsername": "branch"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/branches/{id}/order-summary`

- Hàm FE: `dealerApi.getBranchOrderSummary`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6

Response `data` (mock, vai trò `dealer`, `/branches/1/order-summary`):
```json
{
  "totalOrders": 7,
  "byStatus": [
    {
      "status": "RETURNED",
      "count": 1
    }
  ],
  "retailTotal": 26000000
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/branches`

- Hàm FE: `dealerApi.createBranch`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-04

Request body (`CreateBranchRequest`):
```json
{
  "dealerId": 1,
  "branchName": "Tên mẫu",
  "deliveryAddress": "string",
  "receiverName": "Tên mẫu",
  "phone": "0900000000",
  "email": "dai-ly-mau@example.test"
}
```

Response `data` (`CreatedAccountResponse<BranchResponse>`, mẫu sinh từ type):
```json
{
  "record": "T",
  "emailSent": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/dealers/{dealerId}/credit-status`

- Hàm FE: `dealerApi.getCreditStatus`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-05, file 00 §6

Response `data` (mock, vai trò `sales`, `/dealers/1/credit-status`):
```json
{
  "dealerId": 1,
  "creditLimit": 80000000,
  "paymentTermDays": 30,
  "currentDebt": 17881000,
  "openOrders": 27804000,
  "creditUsed": 45685000,
  "availableCredit": 34315000,
  "prepayment": 0,
  "pendingPayments": 11500000,
  "overdueCount": 2,
  "overdueAmount": 8410000,
  "status": "OVERDUE",
  "breakdown": {
    "orders": [
      {
        "orderId": 9002,
        "orderCode": "41001-179-2609-118",
        "branchName": "District 3",
        "deliveredDate": "2026-09-23",
        "dueDate": "2026-10-23",
        "total": 4830000,
        "allocated": 3000000,
        "remaining": 1830000,
        "overdueDays": 22
      }
    ],
    "prepayment": 0,
    "pendingPayments": 11500000,
    "payments": [
      {
        "requestId": 1,
        "requestCode": "YC-2610-011",
        "receivedDate": "2026-10-15",
        "amount": 3000000,
        "allocations": [
          {
            "paymentRequestId": 1,
            "rxOrderId": 9002,
            "amount": 3000000,
            "orderCode": "41001-179-2609-118",
            "allocatedAt": "2026-10-16T03:00:00.000Z"
          }
        ],
        "unallocated": 0
      }
    ]
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 409 `SIMILAR_DEALER`
- 422 `DISCOUNT_REASON_REQUIRED`
- 409 `DEALER_STATUS_NOT_ALLOWED`
- 409 `BANK_ACCOUNT_NOT_SET`
- 409 `AMOUNT_ABOVE_DEBT`
- 409 `PAYMENT_REQUEST_STATE_CHANGED`
- 409 `DEALER_NOT_ACTIVE`
- 409 `TIER_REQUEST_PENDING`
- 409 `DISCOUNT_REQUEST_PENDING`
- 409 `APPROVAL_REQUEST_STATE_CHANGED`
- 409 `OPTIMISTIC_LOCK`
