Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: finance

Sinh tự động từ `frontend/src/domains/finance/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/credit-requests`

- Hàm FE: `approvalRequestApi.getCreditRequests`
- Trạng thái: BE-MISSING
- Nguồn: UC-AC-06, UC-SL-02, GBR-AC-08, file 00 §6

Query (`CreditRequestFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "dealerId": 1,
  "status": "PENDING",
  "type": "RAISE_LIMIT",
  "salesEmployeeId": 1,
  "fromDate": "2026-11-14",
  "toDate": "2026-11-14",
  "keyword": "mau"
}
```

Response `data` (mock, vai trò `accountant`, `/credit-requests`):
```json
{
  "content": [
    {
      "id": 3,
      "requestCode": "CR-2611-006",
      "type": "RELEASE_HELD_ORDER",
      "dealerId": 10,
      "requestedBy": "Hệ thống",
      "requestedAt": "2026-11-15T09:00:00",
      "reason": null,
      "snapshot": {
        "creditLimit": 8000000,
        "currentDebt": 6580000,
        "openOrders": 0,
        "creditUsed": 6580000,
        "availableCredit": 1420000,
        "overdueCount": 0,
        "overdueAmount": 0
      },
      "proposedLimit": null,
      "approvedLimit": null,
      "heldOrder": {
        "orderId": 9019,
        "orderCode": "TMP41010-KD001-2611-034",
        "total": 2070000,
        "holdReasons": [
          "OVER_LIMIT"
        ],
        "branchName": null,
        "submittedAt": "2026-11-10T10:00:00",
        "pairCount": 1,
        "holdCredit": true,
        "holdDiscount": true
      },
      "status": "PENDING",
      "decidedBy": null,
      "decidedAt": null,
      "decisionNote": null,
      "closedReason": null,
      "dealerCode": "TMP41010",
      "dealerName": "Kính Mắt Hòa Bình",
      "salesName": "Nguyễn Thanh Hà (KD001)",
      "dealerOverdue": false
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 5,
  "totalPages": 3,
  "last": false,
  "pendingByType": [
    {
      "type": "RELEASE_HELD_ORDER",
      "count": 2
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/credit-requests/{id}`

- Hàm FE: `approvalRequestApi.getCreditRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-AC-07, UC-SL-13

Response `data` (mock, vai trò `accountant`, `/credit-requests/3`):
```json
{
  "id": 3,
  "requestCode": "CR-2611-006",
  "type": "RELEASE_HELD_ORDER",
  "dealerId": 10,
  "requestedBy": "Hệ thống",
  "requestedAt": "2026-11-15T09:00:00",
  "reason": null,
  "snapshot": {
    "creditLimit": 8000000,
    "currentDebt": 6580000,
    "openOrders": 0,
    "creditUsed": 6580000,
    "availableCredit": 1420000,
    "overdueCount": 0,
    "overdueAmount": 0
  },
  "proposedLimit": null,
  "approvedLimit": null,
  "heldOrder": {
    "orderId": 9019,
    "orderCode": "TMP41010-KD001-2611-034",
    "total": 2070000,
    "holdReasons": [
      "OVER_LIMIT"
    ],
    "branchName": null,
    "submittedAt": "2026-11-10T10:00:00",
    "pairCount": 1,
    "holdCredit": true,
    "holdDiscount": true
  },
  "status": "PENDING",
  "decidedBy": null,
  "decidedAt": null,
  "decisionNote": null,
  "closedReason": null,
  "dealerCode": "TMP41010",
  "dealerName": "Kính Mắt Hòa Bình",
  "salesName": "Nguyễn Thanh Hà (KD001)",
  "dealerOverdue": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/credit-requests`

- Hàm FE: `approvalRequestApi.createCreditLimitRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-12

Request body (`CreateCreditLimitRequest`):
```json
{
  "requestType": "RAISE_LIMIT",
  "dealerId": 1,
  "proposedLimit": 1200000,
  "reason": "Ghi chú mẫu"
}
```

Response `data` (`CreditRequestResponse`, mẫu sinh từ type):
```json
{
  "type": "RAISE_LIMIT",
  "snapshot": {
    "creditLimit": 1200000,
    "currentDebt": 1200000,
    "openOrders": 1,
    "creditUsed": 1,
    "availableCredit": 1200000,
    "overdueCount": 1,
    "overdueAmount": 1200000
  },
  "proposedLimit": 1200000,
  "approvedLimit": 1200000,
  "heldOrder": {
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "total": 1200000,
    "holdReasons": [
      "OVER_LIMIT"
    ],
    "branchName": "Tên mẫu",
    "submittedAt": "2026-11-14T09:30:00",
    "pairCount": 1,
    "holdCredit": false,
    "holdDiscount": false
  },
  "salesName": "Tên mẫu",
  "dealerOverdue": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/credit-requests/{id}/approve`

- Hàm FE: `approvalRequestApi.approveCreditRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-AC-08, GBR-AC-04, GBR-AC-08, GBR-CM-20

Request body (`ApproveCreditRequest`):
```json
{
  "note": "Ghi chú mẫu",
  "approvedLimit": 1200000,
  "version": 1
}
```

Response `data` (`CreditRequestResponse`, mẫu sinh từ type):
```json
{
  "type": "RAISE_LIMIT",
  "snapshot": {
    "creditLimit": 1200000,
    "currentDebt": 1200000,
    "openOrders": 1,
    "creditUsed": 1,
    "availableCredit": 1200000,
    "overdueCount": 1,
    "overdueAmount": 1200000
  },
  "proposedLimit": 1200000,
  "approvedLimit": 1200000,
  "heldOrder": {
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "total": 1200000,
    "holdReasons": [
      "OVER_LIMIT"
    ],
    "branchName": "Tên mẫu",
    "submittedAt": "2026-11-14T09:30:00",
    "pairCount": 1,
    "holdCredit": false,
    "holdDiscount": false
  },
  "salesName": "Tên mẫu",
  "dealerOverdue": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/credit-requests/{id}/reject`

- Hàm FE: `approvalRequestApi.rejectCreditRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-AC-08, GBR-AC-08, GBR-CM-20

Request body (`RejectRequest`):
```json
{
  "reason": "Ghi chú mẫu",
  "version": 1
}
```

Response `data` (`CreditRequestResponse`, mẫu sinh từ type):
```json
{
  "type": "RAISE_LIMIT",
  "snapshot": {
    "creditLimit": 1200000,
    "currentDebt": 1200000,
    "openOrders": 1,
    "creditUsed": 1,
    "availableCredit": 1200000,
    "overdueCount": 1,
    "overdueAmount": 1200000
  },
  "proposedLimit": 1200000,
  "approvedLimit": 1200000,
  "heldOrder": {
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "total": 1200000,
    "holdReasons": [
      "OVER_LIMIT"
    ],
    "branchName": "Tên mẫu",
    "submittedAt": "2026-11-14T09:30:00",
    "pairCount": 1,
    "holdCredit": false,
    "holdDiscount": false
  },
  "salesName": "Tên mẫu",
  "dealerOverdue": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `GET /api/v1/approval-requests`

- Hàm FE: `approvalRequestApi.getDiscountRequests`
- Trạng thái: BE-MISSING
- Nguồn: UC-DR-06, UC-SL-15

Query (`ApprovalRequestFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "dealerId": 1,
  "status": "PENDING",
  "type": "NEW_DEALER_TERMS",
  "salesEmployeeId": 1,
  "fromDate": "2026-11-14",
  "toDate": "2026-11-14"
}
```

Response `data` (mock, vai trò `director`, `/approval-requests`):
```json
{
  "content": [
    {
      "id": 5,
      "requestCode": "AP-2611-006",
      "type": "WARRANTY_PRICE",
      "dealerId": 1,
      "requestedBy": "Nguyễn Thanh Hà",
      "requestedAt": "2026-11-15T18:00:00",
      "reason": "Khách quen, đề nghị giảm 30% cho tròng làm lại.",
      "currentDiscount": null,
      "maxDiscount": 65,
      "requestedDiscount": null,
      "order": null,
      "warranty": {
        "warrantyRequestId": 7,
        "warrantyRequestCode": "WR-2611-007",
        "ticketCode": "WT-2510-001",
        "originalOrderCode": "41001-2611-018",
        "eyes": [
          "L"
        ],
        "qcResult": "CHARGEABLE",
        "standardPrice": 1090000,
        "requestedPrice": 763000
      },
      "status": "PENDING",
      "decidedBy": null,
      "decidedAt": null,
      "decisionNote": null,
      "closedReason": null,
      "dealerCode": "41001",
      "dealerName": "Kính Mắt Bình Minh",
      "salesName": "Nguyễn Thanh Hà (KD001)"
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 12,
  "totalPages": 6,
  "last": false,
  "pendingByType": [
    {
      "type": "NEW_DEALER_TERMS",
      "count": 1
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/approval-requests/{id}`

- Hàm FE: `approvalRequestApi.getDiscountRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-DR-07, UC-SL-15

Response `data` (mock, vai trò `director`, `/approval-requests/5`):
```json
{
  "id": 5,
  "requestCode": "AP-2611-006",
  "type": "WARRANTY_PRICE",
  "dealerId": 1,
  "requestedBy": "Nguyễn Thanh Hà",
  "requestedAt": "2026-11-15T18:00:00",
  "reason": "Khách quen, đề nghị giảm 30% cho tròng làm lại.",
  "currentDiscount": null,
  "maxDiscount": 65,
  "requestedDiscount": null,
  "order": null,
  "warranty": {
    "warrantyRequestId": 7,
    "warrantyRequestCode": "WR-2611-007",
    "ticketCode": "WT-2510-001",
    "originalOrderCode": "41001-2611-018",
    "eyes": [
      "L"
    ],
    "qcResult": "CHARGEABLE",
    "standardPrice": 1090000,
    "requestedPrice": 763000
  },
  "status": "PENDING",
  "decidedBy": null,
  "decidedAt": null,
  "decisionNote": null,
  "closedReason": null,
  "dealerCode": "41001",
  "dealerName": "Kính Mắt Bình Minh",
  "salesName": "Nguyễn Thanh Hà (KD001)"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/approval-requests`

- Hàm FE: `approvalRequestApi.createDiscountRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-14, GBR-SL-32

Request body (`CreateDiscountRequest`):
```json
{
  "dealerId": 1,
  "discountPercent": 30,
  "reason": "Ghi chú mẫu"
}
```

Response `data` (`DiscountRequestResponse`, mẫu sinh từ type):
```json
{
  "type": "NEW_DEALER_TERMS",
  "currentDiscount": 1,
  "maxDiscount": 1,
  "requestedDiscount": 1,
  "order": {
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "total": 1200000,
    "holdDiscount": false,
    "holdCredit": false
  },
  "warranty": {
    "warrantyRequestId": 1,
    "warrantyRequestCode": "MA001",
    "ticketCode": "MA001",
    "originalOrderCode": "41001-179-2611-001",
    "eyes": [
      "R"
    ],
    "qcResult": "CHARGEABLE",
    "standardPrice": 1200000,
    "requestedPrice": 1200000
  },
  "salesName": "Tên mẫu"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/approval-requests/{id}/approve`

- Hàm FE: `approvalRequestApi.approveApprovalRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-DR-08

Request body (`ApproveRequest`):
```json
{
  "note": "Ghi chú mẫu",
  "version": 1
}
```

Response `data` (`ApprovalRequestResponse`, mẫu sinh từ type):
```json
{
  "type": "NEW_DEALER_TERMS",
  "currentDiscount": 1,
  "maxDiscount": 1,
  "requestedDiscount": 1,
  "order": {
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "total": 1200000,
    "holdDiscount": false,
    "holdCredit": false
  },
  "warranty": {
    "warrantyRequestId": 1,
    "warrantyRequestCode": "MA001",
    "ticketCode": "MA001",
    "originalOrderCode": "41001-179-2611-001",
    "eyes": [
      "R"
    ],
    "qcResult": "CHARGEABLE",
    "standardPrice": 1200000,
    "requestedPrice": 1200000
  },
  "salesName": "Tên mẫu"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/approval-requests/{id}/reject`

- Hàm FE: `approvalRequestApi.rejectApprovalRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-DR-08

Request body (`RejectRequest`):
```json
{
  "reason": "Ghi chú mẫu",
  "version": 1
}
```

Response `data` (`ApprovalRequestResponse`, mẫu sinh từ type):
```json
{
  "type": "NEW_DEALER_TERMS",
  "currentDiscount": 1,
  "maxDiscount": 1,
  "requestedDiscount": 1,
  "order": {
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "total": 1200000,
    "holdDiscount": false,
    "holdCredit": false
  },
  "warranty": {
    "warrantyRequestId": 1,
    "warrantyRequestCode": "MA001",
    "ticketCode": "MA001",
    "originalOrderCode": "41001-179-2611-001",
    "eyes": [
      "R"
    ],
    "qcResult": "CHARGEABLE",
    "standardPrice": 1200000,
    "requestedPrice": 1200000
  },
  "salesName": "Tên mẫu"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `GET /api/v1/payment-requests`

- Hàm FE: `paymentApi.getRequests`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-08, UC-DE-09, GBR-SL-18, GBR-SL-01

Query (`PaymentRequestFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "dealerId": 1,
  "status": "WAITING_EVIDENCE",
  "fromDate": "2026-11-14",
  "toDate": "2026-11-14"
}
```

Response `data` (mock, vai trò `accountant`, `/payment-requests`):
```json
{
  "content": [
    {
      "id": 4,
      "dealerId": 1,
      "requestCode": "PR-2611-016",
      "amount": 5000000,
      "note": "Thanh toán đợt 2 tháng 11",
      "transferContent": "PR2611016 41001",
      "status": "WAITING_EVIDENCE",
      "createdBy": "Nguyễn Thanh Hà",
      "createdAt": "2026-11-15T09:00:00",
      "debtAtCreation": null,
      "confirmedAmount": null,
      "receivedDate": null,
      "confirmedBy": null,
      "confirmedAt": null,
      "cancelledBy": null,
      "cancelledAt": null,
      "cancelReason": null,
      "evidences": [],
      "dealerCode": "41001",
      "dealerName": "Kính Mắt Bình Minh",
      "dealerStatus": "WAITING_EVIDENCE",
      "salesName": "Nguyễn Thanh Hà (KD001)",
      "salesPhone": "0900 000 004",
      "bankAccount": {
        "bankName": "Vietcombank - CN TP.HCM (mẫu)",
        "accountNumber": "0071000000000",
        "accountHolder": "CONG TY TNHH ZENOPTIC (MAU)"
      },
      "evidenceSubmittedAt": null
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 13,
  "totalPages": 7,
  "last": false,
  "summary": [
    {
      "status": "WAITING_EVIDENCE",
      "count": 3,
      "amount": 14300000
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/payment-requests/{id}`

- Hàm FE: `paymentApi.getRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-09, UC-DE-10

Response `data` (mock, vai trò `accountant`, `/payment-requests/4`):
```json
{
  "id": 4,
  "dealerId": 1,
  "requestCode": "PR-2611-016",
  "amount": 5000000,
  "note": "Thanh toán đợt 2 tháng 11",
  "transferContent": "PR2611016 41001",
  "status": "WAITING_EVIDENCE",
  "createdBy": "Nguyễn Thanh Hà",
  "createdAt": "2026-11-15T09:00:00",
  "debtAtCreation": null,
  "confirmedAmount": null,
  "receivedDate": null,
  "confirmedBy": null,
  "confirmedAt": null,
  "cancelledBy": null,
  "cancelledAt": null,
  "cancelReason": null,
  "evidences": [],
  "dealerCode": "41001",
  "dealerName": "Kính Mắt Bình Minh",
  "dealerStatus": "WAITING_EVIDENCE",
  "salesName": "Nguyễn Thanh Hà (KD001)",
  "salesPhone": "0900 000 004",
  "bankAccount": {
    "bankName": "Vietcombank - CN TP.HCM (mẫu)",
    "accountNumber": "0071000000000",
    "accountHolder": "CONG TY TNHH ZENOPTIC (MAU)"
  },
  "evidenceSubmittedAt": null
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/payment-requests`

- Hàm FE: `paymentApi.createRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-07

Request body (`CreatePaymentRequest`):
```json
{
  "dealerId": 1,
  "amount": 1200000,
  "note": "Ghi chú mẫu",
  "confirmAboveDebt": false
}
```

Response `data` (`PaymentRequestResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "requestCode": "MA001",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "amount": 1200000,
  "note": "Ghi chú mẫu",
  "transferContent": "string",
  "status": "WAITING_EVIDENCE",
  "dealerStatus": "WAITING_EVIDENCE",
  "salesName": "Tên mẫu",
  "salesPhone": "0900000000",
  "createdBy": "Tên mẫu",
  "createdAt": "2026-11-14T09:30:00",
  "debtAtCreation": 1,
  "bankAccount": {
    "bankName": "Tên mẫu",
    "accountNumber": "string",
    "accountHolder": "string"
  },
  "evidenceSubmittedAt": "2026-11-14T09:30:00",
  "confirmedAmount": 1200000,
  "receivedDate": "2026-11-14",
  "confirmedBy": "Tên mẫu",
  "confirmedAt": "2026-11-14T09:30:00",
  "cancelledBy": "Tên mẫu",
  "cancelledAt": "2026-11-14T09:30:00",
  "cancelReason": "Ghi chú mẫu",
  "evidences": [
    {
      "id": 1,
      "submittedBy": "Tên mẫu",
      "submittedAt": "2026-11-14T09:30:00",
      "transferDate": "2026-11-14",
      "bankReference": "string",
      "note": "Ghi chú mẫu",
      "files": [
        {
          "id": 1,
          "name": "Tên mẫu",
          "type": "IMAGE",
          "url": "https://example.test/file.jpg"
        }
      ],
      "rejectedBy": "Tên mẫu",
      "rejectedAt": "2026-11-14T09:30:00",
      "rejectReason": "Ghi chú mẫu"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/payment-requests/{id}/evidence`

- Hàm FE: `paymentApi.submitEvidence`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-10

Request: `multipart/form-data` (xem hàm FE: phần JSON + file).

Response `data` (`PaymentRequestResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "requestCode": "MA001",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "amount": 1200000,
  "note": "Ghi chú mẫu",
  "transferContent": "string",
  "status": "WAITING_EVIDENCE",
  "dealerStatus": "WAITING_EVIDENCE",
  "salesName": "Tên mẫu",
  "salesPhone": "0900000000",
  "createdBy": "Tên mẫu",
  "createdAt": "2026-11-14T09:30:00",
  "debtAtCreation": 1,
  "bankAccount": {
    "bankName": "Tên mẫu",
    "accountNumber": "string",
    "accountHolder": "string"
  },
  "evidenceSubmittedAt": "2026-11-14T09:30:00",
  "confirmedAmount": 1200000,
  "receivedDate": "2026-11-14",
  "confirmedBy": "Tên mẫu",
  "confirmedAt": "2026-11-14T09:30:00",
  "cancelledBy": "Tên mẫu",
  "cancelledAt": "2026-11-14T09:30:00",
  "cancelReason": "Ghi chú mẫu",
  "evidences": [
    {
      "id": 1,
      "submittedBy": "Tên mẫu",
      "submittedAt": "2026-11-14T09:30:00",
      "transferDate": "2026-11-14",
      "bankReference": "string",
      "note": "Ghi chú mẫu",
      "files": [
        {
          "id": 1,
          "name": "Tên mẫu",
          "type": "IMAGE",
          "url": "https://example.test/file.jpg"
        }
      ],
      "rejectedBy": "Tên mẫu",
      "rejectedAt": "2026-11-14T09:30:00",
      "rejectReason": "Ghi chú mẫu"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/payment-requests/{id}/cancel`

- Hàm FE: `paymentApi.cancelRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-17, GBR-SL-22

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`PaymentRequestResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "requestCode": "MA001",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "amount": 1200000,
  "note": "Ghi chú mẫu",
  "transferContent": "string",
  "status": "WAITING_EVIDENCE",
  "dealerStatus": "WAITING_EVIDENCE",
  "salesName": "Tên mẫu",
  "salesPhone": "0900000000",
  "createdBy": "Tên mẫu",
  "createdAt": "2026-11-14T09:30:00",
  "debtAtCreation": 1,
  "bankAccount": {
    "bankName": "Tên mẫu",
    "accountNumber": "string",
    "accountHolder": "string"
  },
  "evidenceSubmittedAt": "2026-11-14T09:30:00",
  "confirmedAmount": 1200000,
  "receivedDate": "2026-11-14",
  "confirmedBy": "Tên mẫu",
  "confirmedAt": "2026-11-14T09:30:00",
  "cancelledBy": "Tên mẫu",
  "cancelledAt": "2026-11-14T09:30:00",
  "cancelReason": "Ghi chú mẫu",
  "evidences": [
    {
      "id": 1,
      "submittedBy": "Tên mẫu",
      "submittedAt": "2026-11-14T09:30:00",
      "transferDate": "2026-11-14",
      "bankReference": "string",
      "note": "Ghi chú mẫu",
      "files": [
        {
          "id": 1,
          "name": "Tên mẫu",
          "type": "IMAGE",
          "url": "https://example.test/file.jpg"
        }
      ],
      "rejectedBy": "Tên mẫu",
      "rejectedAt": "2026-11-14T09:30:00",
      "rejectReason": "Ghi chú mẫu"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/settings/factory-bank-account`

- Hàm FE: `paymentApi.getFactoryBankAccount`
- Trạng thái: BE-MISSING
- Nguồn: GBR-SL-14

Response `data` (mock, vai trò `sales`, `/settings/factory-bank-account`):
```json
{
  "bankName": "Vietcombank - CN TP.HCM (mẫu)",
  "accountNumber": "0071000000000",
  "accountHolder": "CONG TY TNHH ZENOPTIC (MAU)"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 409 `SIMILAR_DEALER`
- 422 `DISCOUNT_REASON_REQUIRED`
- 409 `DEALER_STATUS_NOT_ALLOWED`
- 409 `BANK_ACCOUNT_NOT_SET`
- 409 `AMOUNT_ABOVE_DEBT`
- 409 `PAYMENT_REQUEST_STATE_CHANGED`
- 409 `DEALER_NOT_ACTIVE`
- 409 `CREDIT_REQUEST_PENDING`
- 409 `DISCOUNT_REQUEST_PENDING`
- 409 `APPROVAL_REQUEST_STATE_CHANGED`
- 409 `OPTIMISTIC_LOCK`
- 409 `CREDIT_REQUEST_ALREADY_DECIDED` (MSG-AC-22)
- 409 `CREDIT_REQUEST_ORDER_NOT_HELD` (MSG-AC-24, request CLOSED)
- 409 `CREDIT_REQUEST_DEALER_NOT_ACTIVE` (MSG-CM-24, raise for a dealer not Active)
