# Ví dụ API: production

Sinh tự động từ `frontend/src/domains/production/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
Hợp đồng là type; JSON ở đây minh hoạ. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/jobs`

- Hàm FE: `jobApi.getJobs`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-07, UC-QC-03, UC-WK-02 (theo resource)

Query (`JobFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "code": "MA001",
  "ids": [
    1
  ],
  "displayStatuses": [
    "NOT_STARTED"
  ],
  "orderId": 1,
  "keyword": "mau"
}
```

Response `data` (mock, vai trò `lablead`, `/jobs`):
```json
{
  "content": [
    {
      "id": 15,
      "jobNumber": "LW-260480",
      "orderId": 119,
      "orderCode": "41001-2611-019",
      "orderStatus": "IN_PROCESS",
      "itemId": 1191,
      "lensName": "Blue Relax 1.60",
      "eyes": [
        "R"
      ],
      "lensCount": 2,
      "stage": {
        "id": 1,
        "stageCode": "PREPARATION",
        "stageName": "Preparation",
        "seqNo": 1
      },
      "step": null,
      "jobStatus": "ACTIVE",
      "stageStatus": "IN_PROCESS",
      "lensStatus": "IN_PRODUCTION",
      "qcGate": null,
      "owner": {
        "employeeId": 8,
        "name": "Production Worker"
      },
      "startedAt": "2026-11-08T07:45:00+07:00",
      "finishedAt": null,
      "arCoated": false,
      "hasPendingChangeRequest": false,
      "hasOpenDefect": false
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 18,
  "totalPages": 9,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/jobs/{jobId}`

- Hàm FE: `jobApi.getJob`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-07, UC-QC-03

Response `data` (mock, vai trò `lablead`, `/jobs/15`):
```json
{
  "id": 15,
  "jobNumber": "LW-260480",
  "orderId": 119,
  "orderCode": "41001-2611-019",
  "orderStatus": "IN_PROCESS",
  "itemId": 1191,
  "lensName": "Blue Relax 1.60",
  "eyes": [
    "R"
  ],
  "lensCount": 2,
  "stage": {
    "id": 1,
    "stageCode": "PREPARATION",
    "stageName": "Preparation",
    "seqNo": 1
  },
  "step": null,
  "jobStatus": "ACTIVE",
  "stageStatus": "IN_PROCESS",
  "lensStatus": "IN_PRODUCTION",
  "qcGate": null,
  "owner": {
    "employeeId": 8,
    "name": "Production Worker"
  },
  "startedAt": "2026-11-08T07:45:00+07:00",
  "finishedAt": null,
  "arCoated": false,
  "hasPendingChangeRequest": false,
  "hasOpenDefect": false,
  "coatingName": "AR Clear",
  "skipArCoat": false,
  "refractiveIndex": "1.60",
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
  "blankCode": "BL-160-B2-70",
  "routeStageIds": [
    1
  ],
  "replacesJob": null,
  "replacedBy": null,
  "reworkCount": 0
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/jobs/{jobId}/start`

- Hàm FE: `jobApi.start`
- Trạng thái: BE-MISSING
- Nguồn: UC-WK-02

Request body: không có.

Response `data` (`JobResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "jobNumber": "LW-260001",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "orderStatus": "RECEIVED",
  "itemId": 1,
  "lensName": "Tên mẫu",
  "eyes": [
    "R"
  ],
  "lensCount": 1,
  "stage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu",
    "seqNo": 1
  },
  "step": "PRINTING",
  "jobStatus": "ACTIVE",
  "stageStatus": "NOT_STARTED",
  "lensStatus": "IN_PRODUCTION",
  "qcGate": "QC1",
  "owner": {
    "employeeId": 1,
    "name": "Tên mẫu"
  },
  "startedAt": "2026-11-14T09:30:00",
  "finishedAt": "2026-11-14T09:30:00",
  "arCoated": false,
  "hasPendingChangeRequest": false,
  "hasOpenDefect": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/jobs/{jobId}/complete`

- Hàm FE: `jobApi.complete`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-07, UC-QC-03, UC-WK-02 (theo resource)

Request body (`CompleteJobRequest`):
```json
{
  "okQty": 1,
  "ngQty": 1,
  "machine": "string",
  "note": "Ghi chú mẫu"
}
```

Response `data` (`JobResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "jobNumber": "LW-260001",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "orderStatus": "RECEIVED",
  "itemId": 1,
  "lensName": "Tên mẫu",
  "eyes": [
    "R"
  ],
  "lensCount": 1,
  "stage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu",
    "seqNo": 1
  },
  "step": "PRINTING",
  "jobStatus": "ACTIVE",
  "stageStatus": "NOT_STARTED",
  "lensStatus": "IN_PRODUCTION",
  "qcGate": "QC1",
  "owner": {
    "employeeId": 1,
    "name": "Tên mẫu"
  },
  "startedAt": "2026-11-14T09:30:00",
  "finishedAt": "2026-11-14T09:30:00",
  "arCoated": false,
  "hasPendingChangeRequest": false,
  "hasOpenDefect": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/jobs/batch-start`

- Hàm FE: `jobApi.batchStart`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Request body (`BatchStartRequest`):
```json
{
  "jobIds": [
    1
  ]
}
```

Response `data` (`JobResponse[]`, mẫu sinh từ type):
```json
[
  {
    "id": 1,
    "jobNumber": "LW-260001",
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "orderStatus": "RECEIVED",
    "itemId": 1,
    "lensName": "Tên mẫu",
    "eyes": [
      "R"
    ],
    "lensCount": 1,
    "stage": {
      "id": 1,
      "stageCode": "MA001",
      "stageName": "Tên mẫu",
      "seqNo": 1
    },
    "step": "PRINTING",
    "jobStatus": "ACTIVE",
    "stageStatus": "NOT_STARTED",
    "lensStatus": "IN_PRODUCTION",
    "qcGate": "QC1",
    "owner": {
      "employeeId": 1,
      "name": "Tên mẫu"
    },
    "startedAt": "2026-11-14T09:30:00",
    "finishedAt": "2026-11-14T09:30:00",
    "arCoated": false,
    "hasPendingChangeRequest": false,
    "hasOpenDefect": false
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/jobs/batch-complete`

- Hàm FE: `jobApi.batchComplete`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Request body (`BatchCompleteRequest`):
```json
{
  "items": [
    {
      "jobId": 1,
      "okQty": 1,
      "ngQty": 1
    }
  ],
  "machine": "string",
  "note": "Ghi chú mẫu"
}
```

Response `data` (`JobResponse[]`, mẫu sinh từ type):
```json
[
  {
    "id": 1,
    "jobNumber": "LW-260001",
    "orderId": 1,
    "orderCode": "41001-179-2611-001",
    "orderStatus": "RECEIVED",
    "itemId": 1,
    "lensName": "Tên mẫu",
    "eyes": [
      "R"
    ],
    "lensCount": 1,
    "stage": {
      "id": 1,
      "stageCode": "MA001",
      "stageName": "Tên mẫu",
      "seqNo": 1
    },
    "step": "PRINTING",
    "jobStatus": "ACTIVE",
    "stageStatus": "NOT_STARTED",
    "lensStatus": "IN_PRODUCTION",
    "qcGate": "QC1",
    "owner": {
      "employeeId": 1,
      "name": "Tên mẫu"
    },
    "startedAt": "2026-11-14T09:30:00",
    "finishedAt": "2026-11-14T09:30:00",
    "arCoated": false,
    "hasPendingChangeRequest": false,
    "hasOpenDefect": false
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/jobs/{jobId}/qc-pass`

- Hàm FE: `jobApi.qcPass`
- Trạng thái: BE-MISSING
- Nguồn: UC-QC-01

Request body: không có.

Response `data` (`JobResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "jobNumber": "LW-260001",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "orderStatus": "RECEIVED",
  "itemId": 1,
  "lensName": "Tên mẫu",
  "eyes": [
    "R"
  ],
  "lensCount": 1,
  "stage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu",
    "seqNo": 1
  },
  "step": "PRINTING",
  "jobStatus": "ACTIVE",
  "stageStatus": "NOT_STARTED",
  "lensStatus": "IN_PRODUCTION",
  "qcGate": "QC1",
  "owner": {
    "employeeId": 1,
    "name": "Tên mẫu"
  },
  "startedAt": "2026-11-14T09:30:00",
  "finishedAt": "2026-11-14T09:30:00",
  "arCoated": false,
  "hasPendingChangeRequest": false,
  "hasOpenDefect": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/rx-orders/{orderId}/production-setup`

- Hàm FE: `productionApi.getSetup`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-01, GBR-CM-02, UC-LL-02

Response `data` (mock, vai trò `lablead`, `/rx-orders/111/production-setup`):
```json
{
  "orderId": 111,
  "note": null,
  "expectedBlankDate": null,
  "waitingBlankNote": null,
  "cannotProduce": null,
  "changeRequest": null,
  "draft": null,
  "orderCode": "41002-2611-011",
  "status": "CANCELLED",
  "customerName": "Trương Văn Lộc",
  "dueDate": "2026-11-09",
  "items": [
    {
      "itemId": 1111,
      "unitPrice": 1580000,
      "lensId": 1,
      "lensName": "Freeform PRO 1.67",
      "lensType": "Progressive",
      "lensDesign": "Freeform PRO",
      "refractiveIndex": "1.67",
      "coatingName": "AR Blue Cut",
      "ultraThin": false,
      "frameSize": {
        "a": 52,
        "b": 38,
        "dbl": 18
      },
      "requestedBase": 4,
      "eyes": [
        {
          "eye": "R",
          "sph": -1.75,
          "cyl": -0.5,
          "axis": 10,
          "add": 2,
          "pd": 31,
          "base": 4,
          "quantity": 1
        }
      ],
      "skipArCoat": false,
      "technicalLimit": 10
    }
  ],
  "total": 1185000,
  "deliveredDate": null,
  "paymentTermDays": null
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `PUT /api/v1/rx-orders/{orderId}/production-setup`

- Hàm FE: `productionApi.saveSetup`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)

Request body (`SaveProductionSetupRequest`):
```json
{
  "items": [
    {
      "itemId": 1,
      "jobNumber": "LW-260001",
      "blankId": 1,
      "base": 1,
      "baseChangeReason": "Ghi chú mẫu",
      "dia": 1,
      "diaSpecial": false,
      "diaReason": "Ghi chú mẫu",
      "stageIds": [
        1
      ]
    }
  ]
}
```

Response `data` (`ProductionSetupResponse`, mẫu sinh từ type):
```json
{
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "customerName": "Tên mẫu",
  "dueDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "expectedBlankDate": "2026-11-14",
  "waitingBlankNote": "Ghi chú mẫu",
  "cannotProduce": {
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "reportedBy": "Tên mẫu",
    "reportedAt": "2026-11-14T09:30:00"
  },
  "changeRequest": {
    "state": "PENDING",
    "changedFields": [
      {
        "itemId": 1,
        "field": "string"
      }
    ]
  },
  "items": [
    {
      "itemId": 1,
      "lensId": 1,
      "lensName": "Tên mẫu",
      "lensType": "string",
      "lensDesign": "string",
      "refractiveIndex": "string",
      "coatingName": "Tên mẫu",
      "skipArCoat": false,
      "ultraThin": false,
      "frameSize": {
        "a": 1,
        "b": 1,
        "dbl": 1
      },
      "requestedBase": 1,
      "technicalLimit": 1200000,
      "eyes": [
        {
          "eye": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "add": -1.25,
          "pd": 1,
          "base": 1,
          "quantity": 1
        }
      ]
    }
  ],
  "draft": {
    "items": [
      {
        "itemId": 1,
        "jobNumber": "LW-260001",
        "blankId": 1,
        "base": 1,
        "baseChangeReason": "Ghi chú mẫu",
        "dia": 1,
        "diaSpecial": false,
        "diaReason": "Ghi chú mẫu",
        "stageIds": [
          1
        ]
      }
    ],
    "savedAt": "2026-11-14T09:30:00",
    "savedBy": "Tên mẫu"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{orderId}/release`

- Hàm FE: `productionApi.release`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)

Request body (`SaveProductionSetupRequest`):
```json
{
  "items": [
    {
      "itemId": 1,
      "jobNumber": "LW-260001",
      "blankId": 1,
      "base": 1,
      "baseChangeReason": "Ghi chú mẫu",
      "dia": 1,
      "diaSpecial": false,
      "diaReason": "Ghi chú mẫu",
      "stageIds": [
        1
      ]
    }
  ]
}
```

Response `data` (`LabOrderSummaryResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "customerName": "Tên mẫu",
  "priority": "string",
  "dueDate": "2026-11-14",
  "itemCount": 1,
  "onHold": false,
  "expectedBlankDate": "2026-11-14",
  "waitingBlankNote": "Ghi chú mẫu",
  "cannotProduce": {
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "reportedBy": "Tên mẫu",
    "reportedAt": "2026-11-14T09:30:00"
  },
  "changeRequestState": "PENDING",
  "cancellation": {
    "previousStatus": "RECEIVED",
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "cancelledBy": "Tên mẫu",
    "cancelledAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{orderId}/waiting-blank`

- Hàm FE: `productionApi.recordWaitingBlank`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)

Request body (`WaitingBlankRequest`):
```json
{
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu"
}
```

Response `data` (`LabOrderSummaryResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "customerName": "Tên mẫu",
  "priority": "string",
  "dueDate": "2026-11-14",
  "itemCount": 1,
  "onHold": false,
  "expectedBlankDate": "2026-11-14",
  "waitingBlankNote": "Ghi chú mẫu",
  "cannotProduce": {
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "reportedBy": "Tên mẫu",
    "reportedAt": "2026-11-14T09:30:00"
  },
  "changeRequestState": "PENDING",
  "cancellation": {
    "previousStatus": "RECEIVED",
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "cancelledBy": "Tên mẫu",
    "cancelledAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{orderId}/cannot-produce`

- Hàm FE: `productionApi.reportCannotProduce`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)

Request body (`LabReasonRequest`):
```json
{
  "reasonCategory": "string",
  "reason": "Ghi chú mẫu"
}
```

Response `data` (`LabOrderSummaryResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "customerName": "Tên mẫu",
  "priority": "string",
  "dueDate": "2026-11-14",
  "itemCount": 1,
  "onHold": false,
  "expectedBlankDate": "2026-11-14",
  "waitingBlankNote": "Ghi chú mẫu",
  "cannotProduce": {
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "reportedBy": "Tên mẫu",
    "reportedAt": "2026-11-14T09:30:00"
  },
  "changeRequestState": "PENDING",
  "cancellation": {
    "previousStatus": "RECEIVED",
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "cancelledBy": "Tên mẫu",
    "cancelledAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{orderId}/cancel`

- Hàm FE: `productionApi.cancel`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)

Request body (`LabReasonRequest`):
```json
{
  "reasonCategory": "string",
  "reason": "Ghi chú mẫu"
}
```

Response `data` (`LabOrderSummaryResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "customerName": "Tên mẫu",
  "priority": "string",
  "dueDate": "2026-11-14",
  "itemCount": 1,
  "onHold": false,
  "expectedBlankDate": "2026-11-14",
  "waitingBlankNote": "Ghi chú mẫu",
  "cannotProduce": {
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "reportedBy": "Tên mẫu",
    "reportedAt": "2026-11-14T09:30:00"
  },
  "changeRequestState": "PENDING",
  "cancellation": {
    "previousStatus": "RECEIVED",
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "cancelledBy": "Tên mẫu",
    "cancelledAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{orderId}/restore`

- Hàm FE: `productionApi.restore`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)

Request body: không có.

Response `data` (`LabOrderSummaryResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "customerName": "Tên mẫu",
  "priority": "string",
  "dueDate": "2026-11-14",
  "itemCount": 1,
  "onHold": false,
  "expectedBlankDate": "2026-11-14",
  "waitingBlankNote": "Ghi chú mẫu",
  "cannotProduce": {
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "reportedBy": "Tên mẫu",
    "reportedAt": "2026-11-14T09:30:00"
  },
  "changeRequestState": "PENDING",
  "cancellation": {
    "previousStatus": "RECEIVED",
    "reasonCategory": "string",
    "reason": "Ghi chú mẫu",
    "cancelledBy": "Tên mẫu",
    "cancelledAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/blanks`

- Hàm FE: `productionApi.getBlankSuggestions`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Response `data` (mock, vai trò `lablead`, `/blanks`):
```json
[]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/catalog/reason-categories`

- Hàm FE: `productionApi.getReasonCategories`
- Trạng thái: BE-MISSING
- Nguồn: GBR-LL-20

Query (`ReasonCategoryApiGroup`):
```json
"CANNOT_PRODUCE"
```

Response `data` (mock, vai trò `lablead`, `/catalog/reason-categories`):
```json
[]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/catalog/production-stages`

- Hàm FE: `productionApi.getStages`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-15

Response `data` (mock, vai trò `lablead`, `/catalog/production-stages`):
```json
[
  {
    "id": 1,
    "stageCode": "PREPARATION",
    "stageName": "Preparation",
    "seqNo": 1,
    "qcPoint": false,
    "standardMinutes": 10,
    "isBatch": false,
    "isActive": true,
    "steps": [
      {
        "id": 1,
        "stageId": 1,
        "seq": 1,
        "name": "Prepare blank",
        "stdMinutes": null,
        "isQcStep": false,
        "isActive": true,
        "version": 0
      }
    ]
  },
  {
    "id": 2,
    "stageCode": "SURFACE",
    "stageName": "Surface",
    "seqNo": 2,
    "qcPoint": true,
    "standardMinutes": 40,
    "isBatch": false,
    "isActive": true,
    "steps": [
      {
        "id": 5,
        "stageId": 2,
        "seq": 1,
        "name": "Generating",
        "stdMinutes": null,
        "isQcStep": false,
        "isActive": true,
        "version": 0
      }
    ]
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/system-parameters/{key}`

- Hàm FE: `productionApi.getSystemParameter`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-13 (theo resource)

Response `data` (mock, vai trò `lablead`, `/system-parameters/MAX_DISCOUNT_PERCENT`):
```json
{
  "key": "MAX_DISCOUNT_PERCENT",
  "value": "65"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/system-parameters`

- Hàm FE: `productionApi.getSystemParameters`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-13

Response `data` (mock, vai trò `lablead`, `/system-parameters`):
```json
[
  {
    "key": "MIN_CREDIT_LIMIT",
    "value": "5000000"
  },
  {
    "key": "MAX_CREDIT_LIMIT",
    "value": "500000000"
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/rx-orders/{orderId}/ready-to-delivery`

- Hàm FE: `productionApi.markReadyToDelivery`
- Trạng thái: BE-MISSING
- Nguồn: UC-WK-05

Request body: không có.

Response `data` (`PackingOrderResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "RECEIVED",
  "priority": "string",
  "dueDate": "2026-11-14",
  "jobCount": 1,
  "finishedJobCount": 1,
  "canMarkReady": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/process-logs`

- Hàm FE: `productionApi.getProcessLogs`
- Trạng thái: BE-MISSING
- Nguồn: file 00 §3, UC-LL-11, GBR-QC-07

Query (`ProcessLogFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "jobId": 1,
  "fastOnly": false,
  "employeeId": 1,
  "from": "2026-11-14",
  "to": "2026-11-14"
}
```

Response `data` (mock, vai trò `lablead`, `/process-logs`):
```json
{
  "content": [
    {
      "id": 9004,
      "jobId": 9,
      "jobNumber": "LW-260440",
      "orderCode": "41001-2611-015",
      "stage": {
        "id": 5,
        "stageCode": "PRINTING_PACKING",
        "stageName": "Printing & Packing",
        "seqNo": 5
      },
      "worker": {
        "employeeId": 8,
        "name": "Production Worker"
      },
      "startedAt": "2026-11-07T15:50:00+07:00",
      "finishedAt": "2026-11-07T16:20:00+07:00",
      "durationMinutes": 30,
      "standardMinutes": 20,
      "machine": null,
      "okQty": 2,
      "ngQty": 0,
      "fastFlag": false
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 10,
  "totalPages": 5,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/production-stages/{stageId}/steps`

- Hàm FE: `productionApi.addStep`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-15

Request body (`SaveProductionStepRequest`):
```json
{
  "name": "Tên mẫu",
  "seq": 1,
  "stdMinutes": 1,
  "version": 1
}
```

Response `data` (`ProductionStepResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "stageId": 1,
  "seq": 1,
  "name": "Tên mẫu",
  "stdMinutes": 1,
  "isQcStep": false,
  "isActive": false,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/production-steps/{id}`

- Hàm FE: `productionApi.updateStep`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Request body (`SaveProductionStepRequest`):
```json
{
  "name": "Tên mẫu",
  "seq": 1,
  "stdMinutes": 1,
  "version": 1
}
```

Response `data` (`ProductionStepResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "stageId": 1,
  "seq": 1,
  "name": "Tên mẫu",
  "stdMinutes": 1,
  "isQcStep": false,
  "isActive": false,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/production-steps/{id}/{activate|deactivate}`

- Hàm FE: `productionApi.setStepActive`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`ProductionStepResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "stageId": 1,
  "seq": 1,
  "name": "Tên mẫu",
  "stdMinutes": 1,
  "isQcStep": false,
  "isActive": false,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `GET /api/v1/production-routes`

- Hàm FE: `productionApi.getRoutes`
- Trạng thái: BE-MISSING
- Nguồn: GBR-SA-07 (theo resource)

Response `data` (mock, vai trò `lablead`, `/production-routes`):
```json
[
  {
    "id": 1,
    "code": "HC_AR",
    "name": "Stages 1-2-3-4-5 (HC + AR)",
    "stageIds": [
      1
    ],
    "isActive": true,
    "updatedBy": null,
    "updatedAt": null,
    "version": 0,
    "coatings": [
      {
        "id": 2,
        "name": "Hydro Crystal"
      }
    ]
  },
  {
    "id": 2,
    "code": "COAT_ONE",
    "name": "Stages 1-2-3-5 (Coat One, no AR)",
    "stageIds": [
      1
    ],
    "isActive": true,
    "updatedBy": null,
    "updatedAt": null,
    "version": 0,
    "coatings": [
      {
        "id": 1,
        "name": "Coat One"
      }
    ]
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `POST /api/v1/production-routes`

- Hàm FE: `productionApi.createRoute`
- Trạng thái: BE-MISSING
- Nguồn: GBR-SA-07

Request body (`SaveProductionRouteRequest`):
```json
{
  "code": "MA001",
  "name": "Tên mẫu",
  "stageIds": [
    1
  ],
  "coatingIds": [
    1
  ],
  "version": 1
}
```

Response `data` (`ProductionRouteResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "stageIds": [
    1
  ],
  "coatings": [
    {
      "id": 1,
      "name": "Tên mẫu"
    }
  ],
  "isActive": false,
  "updatedBy": "Tên mẫu",
  "updatedAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/production-routes/{id}`

- Hàm FE: `productionApi.updateRoute`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Request body (`SaveProductionRouteRequest`):
```json
{
  "code": "MA001",
  "name": "Tên mẫu",
  "stageIds": [
    1
  ],
  "coatingIds": [
    1
  ],
  "version": 1
}
```

Response `data` (`ProductionRouteResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "stageIds": [
    1
  ],
  "coatings": [
    {
      "id": 1,
      "name": "Tên mẫu"
    }
  ],
  "isActive": false,
  "updatedBy": "Tên mẫu",
  "updatedAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/production-routes/{id}/{activate|deactivate}`

- Hàm FE: `productionApi.setRouteActive`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`ProductionRouteResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "stageIds": [
    1
  ],
  "coatings": [
    {
      "id": 1,
      "name": "Tên mẫu"
    }
  ],
  "isActive": false,
  "updatedBy": "Tên mẫu",
  "updatedAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/system-parameters/{key}`

- Hàm FE: `productionApi.updateSystemParameter`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-13

Request body (`UpdateSystemParameterRequest`):
```json
{
  "value": "string",
  "reason": "Ghi chú mẫu",
  "version": 1,
  "confirmAffected": false
}
```

Response `data` (`SystemParameterResponse`, mẫu sinh từ type):
```json
{
  "key": "string",
  "value": "string",
  "valueType": "INT",
  "minValue": "string",
  "maxValue": "string",
  "unit": "string",
  "description": "Ghi chú mẫu",
  "updatedBy": "Tên mẫu",
  "updatedAt": "2026-11-14T09:30:00",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 400 `SETUP_INCOMPLETE`
- 409 `ORDER_STATE_CHANGED`
- 409 `SETUP_LOCKED`
- 409 `ORDER_NOT_READY`
- 500 `HTTP_ERROR`
- 409 `JOB_STATE_CHANGED`
- 409 `CHANGE_REQUEST_PENDING`
- 409 `AR_COATED_ONCE`
- 403 `JOB_OWNER_ONLY`
- 400 `JOB_QTY_MISMATCH`
- 400 `BATCH_NOT_ALLOWED`
- 409 `DEFECT_ALREADY_OPEN`
- 409 `DEFECT_STATE_CHANGED`
- 409 `JOB_NUMBER_IN_USE`
