Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: quality

Sinh tự động từ `frontend/src/domains/quality/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/catalog/defect-codes`

- Hàm FE: `defectApi.getDefectCodes`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource)

Query (`DefectCodeFilter`):
```json
{
  "includeInactive": false
}
```

Response `data` (mock, vai trò `lablead`, `/catalog/defect-codes`):
```json
[
  {
    "id": 1,
    "code": "SCR",
    "name": "Scratch",
    "defectGroupCode": "G5",
    "isActive": true,
    "defectGroupId": 5,
    "usageCount": 0,
    "version": 0
  },
  {
    "id": 2,
    "code": "PWR",
    "name": "Power out of tolerance",
    "defectGroupCode": "G5",
    "isActive": true,
    "defectGroupId": 5,
    "usageCount": 0,
    "version": 0
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/catalog/defect-groups`

- Hàm FE: `defectApi.getDefectGroups`
- Trạng thái: BE-MISSING
- Nguồn: GBR-QC-11

Response `data` (mock, vai trò `lablead`, `/catalog/defect-groups`):
```json
[
  {
    "id": 1,
    "code": "G1",
    "name": "Design",
    "version": 0
  },
  {
    "id": 2,
    "code": "G2",
    "name": "Wrong design",
    "version": 0
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `PUT /api/v1/catalog/defect-groups/{id}`

- Hàm FE: `defectApi.renameDefectGroup`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-16

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`DefectGroupResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/catalog/defect-codes`

- Hàm FE: `defectApi.createDefectCode`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-16

Request body (`SaveDefectCodeRequest`):
```json
{
  "code": "MA001",
  "name": "Tên mẫu",
  "defectGroupId": 1,
  "version": 1
}
```

Response `data` (`DefectCodeResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "defectGroupCode": "MA001",
  "isActive": false,
  "defectGroupId": 1,
  "usageCount": 1,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/catalog/defect-codes/{id}`

- Hàm FE: `defectApi.updateDefectCode`
- Trạng thái: BE-MISSING
- Nguồn: GBR-SA-08

Request body (`SaveDefectCodeRequest`):
```json
{
  "code": "MA001",
  "name": "Tên mẫu",
  "defectGroupId": 1,
  "version": 1
}
```

Response `data` (`DefectCodeResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "defectGroupCode": "MA001",
  "isActive": false,
  "defectGroupId": 1,
  "usageCount": 1,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/catalog/defect-codes/{id}/{activate|deactivate}`

- Hàm FE: `defectApi.setDefectCodeActive`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource)

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`DefectCodeResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "code": "MA001",
  "name": "Tên mẫu",
  "defectGroupCode": "MA001",
  "isActive": false,
  "defectGroupId": 1,
  "usageCount": 1,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/jobs/{jobId}/defect-reports`

- Hàm FE: `defectApi.reportDefect`
- Trạng thái: BE-MISSING
- Nguồn: UC-WK-03, UC-QC-02

Request: `multipart/form-data`, part `request` (JSON `DefectReportRequest`) + part `photos` (tuỳ chọn).

Thợ báo lỗi (UC-WK-03): JOB + mắt, mã lỗi và công đoạn gây lỗi bắt buộc; người chịu trách nhiệm, mô tả (≤ 500) tuỳ chọn.
```json
{
  "eye": "BOTH",
  "defectCodeId": 5,
  "originStageId": 2,
  "responsibleEmployeeId": null,
  "description": ""
}
```

QC báo lỗi tại QC1 / QC2 (UC-QC-02): thêm `qcRecommendation` (REWORK / REMAKE) và `inspection`; `eye` = các mắt FAIL.
```json
{
  "eye": "R",
  "defectCodeId": 2,
  "originStageId": 2,
  "responsibleEmployeeId": 8,
  "description": "Lệch độ cầu mắt phải 0.25D.",
  "qcRecommendation": "REWORK",
  "inspection": {
    "checkpoint": "QC1",
    "eyes": [
      { "eye": "R", "result": "FAIL", "measuredSph": -4.75, "measuredCyl": -0.5, "measuredAxis": 90, "remarks": null },
      { "eye": "L", "result": "PASS", "measuredSph": null, "measuredCyl": null, "measuredAxis": null, "remarks": null }
    ]
  }
}
```

Response `data` (`DefectReportResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "jobId": 1,
  "status": "WAITING_QC_CONFIRMATION",
  "reportedBy": "Tên mẫu",
  "reportedAt": "2026-11-14T09:30:00"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/defect-reports`

- Hàm FE: `defectApi.getDefectReports`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-04

Query (`DefectReportFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "jobId": 1,
  "statusCodes": [
    "WAITING_QC_CONFIRMATION"
  ],
  "decision": "REMAKE",
  "keyword": "mau"
}
```

Response `data` (mock, vai trò `lablead`, `/defect-reports`):
```json
{
  "content": [
    {
      "id": 3,
      "status": "WAITING_QC_CONFIRMATION",
      "source": "WORKER",
      "checkpoint": null,
      "failLevel": null,
      "qcRecommendation": null,
      "orderId": 112,
      "orderCode": "41001-2611-012",
      "isUrgent": false,
      "itemId": 1123,
      "lensId": 3,
      "lensName": "Blue Relax 1.60",
      "coatingName": "AR Clear",
      "prescription": [
        {
          "eye": "R",
          "sph": -5,
          "cyl": -1.5,
          "axis": 180,
          "add": null
        }
      ],
      "hasArCoat": true,
      "jobId": 6,
      "jobNumber": "LW-260412",
      "jobStage": {
        "id": 3,
        "stageCode": "HARD_COAT",
        "stageName": "Hard Coat"
      },
      "orderStageIds": [
        1
      ],
      "blankCode": "BL-160-B2-70",
      "arCoated": false,
      "reworkCount": 0,
      "eye": "BOTH",
      "defectCode": {
        "id": 1,
        "code": "SCR",
        "name": "Scratch",
        "defectGroupCode": "G5",
        "isActive": true
      },
      "originStage": {
        "id": 2,
        "stageCode": "SURFACE",
        "stageName": "Surface"
      },
      "responsible": {
        "employeeId": 8,
        "name": "Production Worker"
      },
      "description": "Thợ thấy vết xước nhẹ trước khi mạ cứng.",
      "inspections": [
        { "eye": "R", "result": "FAIL", "measuredSph": -4.75, "measuredCyl": -0.5, "measuredAxis": 90, "remarks": null, "checkpoint": "QC1", "inspectedBy": "QC", "inspectedAt": "2026-11-08T09:10:00" }
      ],
      "photoCount": 0,
      "dismissal": null,
      "reportedBy": "Production Worker",
      "reportedAt": "2026-11-08T10:05:00",
      "confirmedBy": null,
      "confirmedAt": null,
      "decision": null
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

## `POST /api/v1/defect-reports/{reportId}/disposition`

- Hàm FE: `defectApi.decide`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21

Request body (`DispositionRequest`):
```json
{
  "decision": "REMAKE",
  "reworkStageId": 1,
  "blankId": 1,
  "jobNumber": "LW-260001",
  "reason": "Ghi chú mẫu"
}
```

Response `data` (`DefectReportDetailResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "status": "WAITING_QC_CONFIRMATION",
  "source": "QC",
  "checkpoint": "QC1",
  "failLevel": "FAIL_1",
  "qcRecommendation": "REMAKE",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "isUrgent": false,
  "itemId": 1,
  "lensId": 1,
  "lensName": "Tên mẫu",
  "coatingName": "Tên mẫu",
  "hasArCoat": false,
  "prescription": [
    {
      "eye": "R",
      "sph": -1.25,
      "cyl": -1.25,
      "axis": 90,
      "add": -1.25
    }
  ],
  "jobId": 1,
  "jobNumber": "LW-260001",
  "jobStage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu"
  },
  "orderStageIds": [
    1
  ],
  "blankCode": "MA001",
  "arCoated": false,
  "reworkCount": 1,
  "eye": "R",
  "defectCode": {
    "id": 1,
    "code": "MA001",
    "name": "Tên mẫu",
    "defectGroupCode": "MA001",
    "isActive": false,
    "defectGroupId": 1,
    "usageCount": 1,
    "version": 1
  },
  "originStage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu"
  },
  "responsible": {
    "employeeId": 1,
    "name": "Tên mẫu"
  },
  "description": "Ghi chú mẫu",
  "photoCount": 1,
  "reportedBy": "Tên mẫu",
  "reportedAt": "2026-11-14T09:30:00",
  "confirmedBy": "Tên mẫu",
  "confirmedAt": "2026-11-14T09:30:00",
  "decision": {
    "decision": "REMAKE",
    "reworkStage": {
      "id": 1,
      "stageCode": "MA001",
      "stageName": "Tên mẫu"
    },
    "newJobNumber": "LW-260001",
    "newBlankCode": "MA001",
    "reason": "Ghi chú mẫu",
    "decidedBy": "Tên mẫu",
    "decidedAt": "2026-11-14T09:30:00"
  },
  "dismissal": {
    "reason": "Ghi chú mẫu",
    "dismissedBy": "Tên mẫu",
    "dismissedAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/defect-reports/{reportId}/confirm`

- Hàm FE: `defectApi.confirm`
- Trạng thái: BE-MISSING
- Nguồn: UC-WK-03, UC-QC-02

Request body (`ConfirmDefectRequest`):
```json
{
  "eye": "R",
  "defectCodeId": 1,
  "originStageId": 1,
  "responsibleEmployeeId": 1,
  "description": "Ghi chú mẫu",
  "qcRecommendation": "REMAKE"
}
```

Response `data` (`DefectReportDetailResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "status": "WAITING_QC_CONFIRMATION",
  "source": "QC",
  "checkpoint": "QC1",
  "failLevel": "FAIL_1",
  "qcRecommendation": "REMAKE",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "isUrgent": false,
  "itemId": 1,
  "lensId": 1,
  "lensName": "Tên mẫu",
  "coatingName": "Tên mẫu",
  "hasArCoat": false,
  "prescription": [
    {
      "eye": "R",
      "sph": -1.25,
      "cyl": -1.25,
      "axis": 90,
      "add": -1.25
    }
  ],
  "jobId": 1,
  "jobNumber": "LW-260001",
  "jobStage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu"
  },
  "orderStageIds": [
    1
  ],
  "blankCode": "MA001",
  "arCoated": false,
  "reworkCount": 1,
  "eye": "R",
  "defectCode": {
    "id": 1,
    "code": "MA001",
    "name": "Tên mẫu",
    "defectGroupCode": "MA001",
    "isActive": false,
    "defectGroupId": 1,
    "usageCount": 1,
    "version": 1
  },
  "originStage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu"
  },
  "responsible": {
    "employeeId": 1,
    "name": "Tên mẫu"
  },
  "description": "Ghi chú mẫu",
  "photoCount": 1,
  "reportedBy": "Tên mẫu",
  "reportedAt": "2026-11-14T09:30:00",
  "confirmedBy": "Tên mẫu",
  "confirmedAt": "2026-11-14T09:30:00",
  "decision": {
    "decision": "REMAKE",
    "reworkStage": {
      "id": 1,
      "stageCode": "MA001",
      "stageName": "Tên mẫu"
    },
    "newJobNumber": "LW-260001",
    "newBlankCode": "MA001",
    "reason": "Ghi chú mẫu",
    "decidedBy": "Tên mẫu",
    "decidedAt": "2026-11-14T09:30:00"
  },
  "dismissal": {
    "reason": "Ghi chú mẫu",
    "dismissedBy": "Tên mẫu",
    "dismissedAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/defect-reports/{reportId}/dismiss`

- Hàm FE: `defectApi.dismiss`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-05, GBR-LL-18, GBR-CM-26 (theo resource)

Request body (`DismissDefectRequest`):
```json
{
  "reason": "Ghi chú mẫu"
}
```

Response `data` (`DefectReportDetailResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "status": "WAITING_QC_CONFIRMATION",
  "source": "QC",
  "checkpoint": "QC1",
  "failLevel": "FAIL_1",
  "qcRecommendation": "REMAKE",
  "orderId": 1,
  "orderCode": "41001-179-2611-001",
  "isUrgent": false,
  "itemId": 1,
  "lensId": 1,
  "lensName": "Tên mẫu",
  "coatingName": "Tên mẫu",
  "hasArCoat": false,
  "prescription": [
    {
      "eye": "R",
      "sph": -1.25,
      "cyl": -1.25,
      "axis": 90,
      "add": -1.25
    }
  ],
  "jobId": 1,
  "jobNumber": "LW-260001",
  "jobStage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu"
  },
  "orderStageIds": [
    1
  ],
  "blankCode": "MA001",
  "arCoated": false,
  "reworkCount": 1,
  "eye": "R",
  "defectCode": {
    "id": 1,
    "code": "MA001",
    "name": "Tên mẫu",
    "defectGroupCode": "MA001",
    "isActive": false,
    "defectGroupId": 1,
    "usageCount": 1,
    "version": 1
  },
  "originStage": {
    "id": 1,
    "stageCode": "MA001",
    "stageName": "Tên mẫu"
  },
  "responsible": {
    "employeeId": 1,
    "name": "Tên mẫu"
  },
  "description": "Ghi chú mẫu",
  "photoCount": 1,
  "reportedBy": "Tên mẫu",
  "reportedAt": "2026-11-14T09:30:00",
  "confirmedBy": "Tên mẫu",
  "confirmedAt": "2026-11-14T09:30:00",
  "decision": {
    "decision": "REMAKE",
    "reworkStage": {
      "id": 1,
      "stageCode": "MA001",
      "stageName": "Tên mẫu"
    },
    "newJobNumber": "LW-260001",
    "newBlankCode": "MA001",
    "reason": "Ghi chú mẫu",
    "decidedBy": "Tên mẫu",
    "decidedAt": "2026-11-14T09:30:00"
  },
  "dismissal": {
    "reason": "Ghi chú mẫu",
    "dismissedBy": "Tên mẫu",
    "dismissedAt": "2026-11-14T09:30:00"
  }
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 400 `SETUP_INCOMPLETE`
- 409 `ORDER_STATE_CHANGED`
- 409 `SETUP_LOCKED`
- 409 `ORDER_NOT_READY`
- 500 `HTTP_ERROR`
- 409 `JOB_STATE_CHANGED`
- 409 `RECALL_PENDING`
- 409 `AR_COATED_ONCE`
- 403 `JOB_OWNER_ONLY`
- 400 `JOB_QTY_MISMATCH`
- 400 `BATCH_NOT_ALLOWED`
- 409 `DEFECT_ALREADY_OPEN`
- 409 `DEFECT_STATE_CHANGED`
- 409 `JOB_NUMBER_IN_USE`
