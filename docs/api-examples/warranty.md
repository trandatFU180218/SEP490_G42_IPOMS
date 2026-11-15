Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: warranty

Sinh tự động từ `frontend/src/domains/warranty/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/warranty-requests`

- Hàm FE: `warrantyApi.getRequests`
- Trạng thái: BE-MISSING
- Nguồn: GBR-SL-36

Query (`WarrantyRequestFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "requestStatus": [
    "SUBMITTED"
  ],
  "processingStatus": [
    "AWAITING_QC"
  ],
  "released": false,
  "productionReady": false,
  "ticketId": 1,
  "orderId": 1,
  "keyword": "mau"
}
```

Response `data` (mock, vai trò `cs`, `/warranty-requests`):
```json
{
  "content": [
    {
      "id": 17,
      "ticketId": 2,
      "ticketCode": "WT-2610-001",
      "requestCode": "WR-2610-017",
      "requestStatus": "ACCEPTED",
      "processingStatus": "CLOSED",
      "submittedBy": "Nguyễn Thanh Hà",
      "submittedAt": "2026-10-30T02:00:00.000Z",
      "dealerName": "Kính Mắt Bình Minh",
      "branchName": null,
      "orderId": 116,
      "orderCode": "41001-2611-016",
      "itemId": 1161,
      "itemLabel": "Blue Relax 1.60 · AR Clear",
      "eye": "R",
      "eyesToRework": [
        "R"
      ],
      "defectGroup": "G7",
      "qcResult": "FREE",
      "faultAttribution": "FACTORY",
      "oldLensStatus": "NOT_SENT",
      "repeatClaim": false,
      "qcVerifiedAt": "2026-11-01T07:00:00.000Z",
      "originalJobNumber": "LW-260450",
      "jobRecordedAt": "2026-09-16T02:00:00.000Z",
      "warrantyValidUntil": "2027-10-28",
      "pricing": null,
      "dealerResponse": null,
      "release": {
        "productionMode": "NEW_BH_ORDER",
        "orderCode": "41001-2611-016-BH",
        "jobNumber": "LW-260455",
        "releasedBy": "Lab Leader",
        "releasedAt": "2026-11-02T03:00:00.000Z"
      },
      "closure": {
        "outcome": "REWORK_DELIVERED",
        "closedAt": "2026-11-09T09:00:00.000Z"
      }
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 17,
  "totalPages": 9,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/warranty-requests/{requestId}`

- Hàm FE: `warrantyApi.getRequest`
- Trạng thái: BE-MISSING
- Nguồn: GBR-SL-35

Response `data` (mock, vai trò `cs`, `/warranty-requests/17`):
```json
{
  "id": 17,
  "ticketId": 2,
  "ticketCode": "WT-2610-001",
  "requestCode": "WR-2610-017",
  "requestStatus": "ACCEPTED",
  "processingStatus": "CLOSED",
  "submittedBy": "Nguyễn Thanh Hà",
  "submittedAt": "2026-10-30T02:00:00.000Z",
  "dealerName": "Kính Mắt Bình Minh",
  "branchName": null,
  "orderId": 116,
  "orderCode": "41001-2611-016",
  "itemId": 1161,
  "itemLabel": "Blue Relax 1.60 · AR Clear",
  "eye": "R",
  "eyesToRework": [
    "R"
  ],
  "defectGroup": "G7",
  "qcResult": "FREE",
  "faultAttribution": "FACTORY",
  "oldLensStatus": "NOT_SENT",
  "repeatClaim": false,
  "qcVerifiedAt": "2026-11-01T07:00:00.000Z",
  "originalJobNumber": "LW-260450",
  "jobRecordedAt": "2026-09-16T02:00:00.000Z",
  "warrantyValidUntil": "2027-10-28",
  "pricing": null,
  "dealerResponse": null,
  "release": {
    "productionMode": "NEW_BH_ORDER",
    "orderCode": "41001-2611-016-BH",
    "jobNumber": "LW-260455",
    "releasedBy": "Lab Leader",
    "releasedAt": "2026-11-02T03:00:00.000Z"
  },
  "closure": {
    "outcome": "REWORK_DELIVERED",
    "closedAt": "2026-11-09T09:00:00.000Z"
  },
  "lensId": 3,
  "coatingName": "AR Clear",
  "hasArCoat": true,
  "prescription": [
    {
      "eye": "R",
      "sph": -5,
      "cyl": -1.5,
      "axis": 180,
      "add": null,
      "quantity": 1
    }
  ],
  "description": "Lớp phủ tròng phải bong ở tâm.",
  "supplements": [],
  "media": [],
  "csReview": {
    "result": "ACCEPTED",
    "reason": null,
    "reviewedBy": "CS / Lab",
    "reviewedAt": "2026-10-31T03:00:00.000Z"
  },
  "qc": {
    "inspectionMode": "REMOTE",
    "symptomGroup": "COATING_PEELING",
    "faultAttribution": "FACTORY",
    "result": "FREE",
    "reworkEyes": [
      "R"
    ],
    "rejectReason": null,
    "measurements": [],
    "conclusion": "Bong lớp phủ do mẻ phủ lỗi.",
    "verifiedBy": "QC",
    "verifiedAt": "2026-11-01T07:00:00.000Z"
  },
  "physicalLensRequest": null,
  "quoteBasis": null,
  "quote": null,
  "preferentialProposal": null,
  "finalAmount": null,
  "previousRequests": [],
  "history": [
    {
      "action": "reworkDelivered",
      "detail": null,
      "by": "System",
      "at": "2026-11-09T09:00:00.000Z"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/warranty-requests`

- Hàm FE: `warrantyApi.createRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-11

Request body (`CreateWarrantyRequestDto`):
```json
"Omit<CreateWarrantyRequest, 'eyes'> & { eye: WarrantyEye }"
```

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/cancel`

- Hàm FE: `warrantyApi.cancelRequest`
- Trạng thái: BE-MISSING
- Nguồn: UC-SL-16

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/accept`

- Hàm FE: `warrantyApi.accept`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-11

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/reject`

- Hàm FE: `warrantyApi.reject`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-11

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/warranty-requests/{requestId}`

- Hàm FE: `warrantyApi.update`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-06

Request body (`UpdateWarrantyRequestDto`):
```json
"Omit<UpdateWarrantyRequest, 'defectEyes'> & { eye?: WarrantyEye }"
```

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back`

- Hàm FE: `warrantyApi.markOldLensSentBack`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-06

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/old-lens/received`

- Hàm FE: `warrantyApi.markOldLensReceived`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-06, GBR-CS-02

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/quote`

- Hàm FE: `warrantyApi.quote`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-14

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/dealer-response`

- Hàm FE: `warrantyApi.dealerResponse`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-14

Request body (`Exclude<DealerResponse`):
```json
"Exclude<DealerResponse"
```

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/qc-verification`

- Hàm FE: `warrantyApi.verify`
- Trạng thái: BE-MISSING
- Nguồn: UC-QC-05, GBR-QC-12

Request body (`QcVerificationRequest`):
```json
{
  "inspectionMode": "PHYSICAL",
  "symptomGroup": "COATING_PEELING",
  "faultAttribution": "FACTORY",
  "result": "FREE",
  "reworkEyes": [
    "R"
  ],
  "rejectReason": "Ghi chú mẫu",
  "measurements": [
    {
      "eye": "R",
      "sph": -1.25,
      "cyl": -1.25,
      "axis": 90,
      "add": -1.25
    }
  ],
  "conclusion": "string"
}
```

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/request-physical-lens`

- Hàm FE: `warrantyApi.requestPhysicalLens`
- Trạng thái: BE-MISSING
- Nguồn: UC-QC-05

Request body: không có.

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/warranty-requests/{requestId}/release`

- Hàm FE: `warrantyApi.release`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-12

Request body (`ReleaseWarrantyRequest`):
```json
{
  "productionMode": "REUSE_ORIGINAL",
  "lenswareJob": "string",
  "blankId": 1
}
```

Response `data` (`WarrantyRequestDetailDto`, mẫu sinh từ type):
```json
"Omit<WarrantyRequestDetail, 'defectEyes'> & { eye: WarrantyEye }"
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/warranty-tickets`

- Hàm FE: `warrantyTicketApi.getTickets`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-05, GBR-CS-01

Query (`WarrantyTicketFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "createdFrom": "2026-11-14",
  "createdTo": "2026-11-14",
  "validFrom": "2026-11-14",
  "validTo": "2026-11-14",
  "hasNew": false,
  "hasOngoing": false
}
```

Response `data` (mock, vai trò `cs`, `/warranty-tickets`):
```json
{
  "content": [
    {
      "id": 6,
      "ticketCode": "WT-2611-003",
      "orderId": 120,
      "orderCode": "41001-179-KD001-2610-090",
      "dealerName": "Kính Mắt Bình Minh",
      "branchName": "District 3",
      "deliveredAt": "2026-11-12T02:00:00.000Z",
      "validUntil": "2027-11-12",
      "newRequestCount": 0,
      "hasOngoingRequest": false,
      "createdBy": "System",
      "createdAt": "2026-11-12T02:00:00.000Z"
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 6,
  "totalPages": 3,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/warranty-tickets/{ticketId}`

- Hàm FE: `warrantyTicketApi.getTicket`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-07

Response `data` (mock, vai trò `cs`, `/warranty-tickets/6`):
```json
{
  "id": 6,
  "ticketCode": "WT-2611-003",
  "orderId": 120,
  "orderCode": "41001-179-KD001-2610-090",
  "dealerName": "Kính Mắt Bình Minh",
  "branchName": "District 3",
  "deliveredAt": "2026-11-12T02:00:00.000Z",
  "validUntil": "2027-11-12",
  "newRequestCount": 0,
  "hasOngoingRequest": false,
  "createdBy": "System",
  "createdAt": "2026-11-12T02:00:00.000Z",
  "items": [
    {
      "itemId": 1201,
      "itemLabel": "Freeform PRO 1.67 · AR Blue Cut",
      "eyes": [
        "R"
      ],
      "jobNumber": "LW-D1201"
    }
  ],
  "requests": [],
  "history": [
    {
      "action": "ticketCreated",
      "detail": null,
      "by": "System",
      "at": "2026-11-12T02:00:00.000Z"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/rx-orders/{orderId}/warranty-tickets`

- Hàm FE: `warrantyTicketApi.create`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-04

Request body: không có.

Response `data` (`WarrantyTicketDetail`, mẫu sinh từ type):
```json
{
  "id": 1,
  "ticketCode": "MA001",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "dealerName": "Tên mẫu",
  "branchName": "Tên mẫu",
  "deliveredAt": "2026-11-14T09:30:00",
  "validUntil": "2026-11-14",
  "newRequestCount": 1,
  "hasOngoingRequest": false,
  "createdBy": "Tên mẫu",
  "createdAt": "2026-11-14T09:30:00",
  "items": [
    {
      "itemId": 1,
      "itemLabel": "string",
      "eyes": [
        "R"
      ],
      "jobNumber": "LW-260001"
    }
  ],
  "requests": [
    {
      "version": 1,
      "id": 1,
      "ticketId": 1,
      "ticketCode": "MA001",
      "requestCode": "MA001",
      "requestStatus": "SUBMITTED",
      "processingStatus": "AWAITING_QC",
      "submittedBy": "Tên mẫu",
      "submittedAt": "2026-11-14T09:30:00",
      "dealerName": "Tên mẫu",
      "branchName": "Tên mẫu",
      "orderId": 1,
      "orderCode": "41001-179-2611-001",
      "itemId": 1,
      "itemLabel": "string",
      "defectEyes": [
        "R"
      ],
      "eyesToRework": [
        "R"
      ],
      "defectGroup": "G1",
      "qcResult": "FREE",
      "faultAttribution": "FACTORY",
      "oldLensStatus": "NOT_SENT",
      "repeatClaim": false,
      "qcVerifiedAt": "2026-11-14T09:30:00",
      "originalJobNumber": "LW-260001",
      "jobRecordedAt": "2026-11-14T09:30:00",
      "warrantyValidUntil": "2026-11-14",
      "pricing": {
        "type": "STANDARD",
        "preferentialApproval": "PENDING",
        "recorded": false
      },
      "dealerResponse": "PENDING",
      "release": {
        "productionMode": "REUSE_ORIGINAL",
        "orderCode": "41001-179-2611-001",
        "jobNumber": "LW-260001",
        "releasedBy": "Tên mẫu",
        "releasedAt": "2026-11-14T09:30:00"
      },
      "closure": {
        "outcome": "DEALER_DECLINED",
        "closedAt": "2026-11-14T09:30:00"
      }
    }
  ],
  "history": [
    {
      "action": "string",
      "detail": "string",
      "by": "Tên mẫu",
      "at": "2026-11-14T09:30:00"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `DELETE /api/v1/warranty-tickets/{ticketId}`

- Hàm FE: `warrantyTicketApi.remove`
- Trạng thái: BE-MISSING
- Nguồn: UC-CS-07 (chỉ CS; xoá mềm, DR-08)

Response `data` (`void`, mẫu sinh từ type):
```json
null
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 409 `WARRANTY_STATE_CHANGED`
- 409 `ORDER_STATE_CHANGED`
- 409 `WARRANTY_TICKET_EXISTS`
- 409 `WARRANTY_TICKET_HAS_REQUESTS`
- 409 `OLD_LENS_STATE_CHANGED`
- 409 `PRICE_NOT_APPROVED`
- 400 `OLD_LENS_REQUIRED`
- 400 `WARRANTY_VERIFICATION_INCOMPLETE`
- 409 `OLD_LENS_ALREADY_REQUESTED`
- 409 `WARRANTY_NOT_RELEASABLE`
- 409 `ORDER_NOT_DELIVERED`
- 409 `ITEM_HAS_NO_JOB`
- 409 `WARRANTY_REQUEST_OPEN`
- 409 `WARRANTY_REQUEST_LOCKED`
