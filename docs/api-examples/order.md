# Ví dụ API: order

Sinh tự động từ `frontend/src/domains/order/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
Hợp đồng là type; JSON ở đây minh hoạ. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/rx-orders`

- Hàm FE: `orderApi.getOrders`
- Trạng thái: BE-MISSING
- Nguồn: file 00 §2, UC-LL-10, file 00 §6

Query (`OrderFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "statusCodes": "string",
  "onHold": false,
  "dealerId": 1,
  "branchId": 1,
  "fromDate": "2026-11-14",
  "toDate": "2026-11-14"
}
```

Response `data` (mock, vai trò `dealer`, `/rx-orders`):
```json
{
  "content": [
    {
      "id": 9001,
      "orderCode": "41001-179-2611-021",
      "status": "RETURNED",
      "createdAt": "2026-11-14T16:05:05.699Z",
      "submittedAt": "2026-11-09T10:20:00+07:00",
      "dealerId": 1,
      "dealerCode": "41001",
      "dealerName": "Kính Mắt Bình Minh",
      "branchId": 1,
      "branchName": "District 3",
      "customerName": "Trịnh Thu Phương",
      "lensNames": [
        "Tròng kính ZENOPTIC SV P-VIEW 1.50 UVCARE COAT ONE"
      ],
      "retailTotal": 1650000,
      "total": null,
      "salesName": "Nguyễn Thanh Hà (KD001)",
      "holdDiscount": false,
      "holdCredit": false,
      "deliveredDate": null
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 20,
  "totalPages": 10,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/rx-orders/{id}`

- Hàm FE: `orderApi.getOrder`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-02, GBR-CM-08, UC-DE-13

Response `data` (mock, vai trò `dealer`, `/rx-orders/9001`):
```json
{
  "id": 9001,
  "orderCode": "41001-179-2611-021",
  "status": "RETURNED",
  "sourceCode": null,
  "dealerId": 1,
  "dealerCode": "41001",
  "dealerName": "Kính Mắt Bình Minh",
  "dealerTaxCode": "9900000101",
  "branchId": 1,
  "branchName": "District 3",
  "salesName": "Nguyễn Thanh Hà (KD001)",
  "customerName": "Trịnh Thu Phương",
  "storeStaffName": "Phạm Thu Trang",
  "priorityId": null,
  "expectedDate": "2026-11-18",
  "note": "",
  "items": [
    {
      "lensId": 113,
      "eyes": [
        {
          "side": "R",
          "sph": -2.25,
          "cyl": -0.5,
          "axis": 90,
          "addPower": null,
          "pdFar": 31.5,
          "pdNear": null,
          "decentration": null,
          "base": null,
          "dia": null,
          "prism": null,
          "prismBase": null,
          "quantity": 1
        }
      ],
      "frame": null,
      "tint": null,
      "id": 90011,
      "lensName": "Tròng kính ZENOPTIC SV P-VIEW 1.50 UVCARE COAT ONE",
      "unitPrice": 1650000
    }
  ],
  "additionalServices": [],
  "photoNames": [],
  "contactAddress": "",
  "contactPhone": "",
  "serviceCode": "",
  "mirrorColor": "",
  "retailTotal": 1650000,
  "discountPercent": null,
  "discountAmount": null,
  "businessPriceMode": null,
  "total": null,
  "createdAt": "2026-11-14T16:05:05.702Z",
  "submittedAt": "2026-11-09T10:20:00+07:00",
  "holdDiscount": false,
  "holdCredit": false,
  "deliveredDate": null,
  "warningCodes": [],
  "returnReason": "Mắt R thiếu thông số AXIS khớp với đơn kính của khách (đơn ghi 90, phiếu đo ghi 95). Vui lòng kiểm tra lại và gửi lại.",
  "returnInfo": {
    "reason": "Mắt R thiếu thông số AXIS khớp với đơn kính của khách (đơn ghi 90, phiếu đo ghi 95). Vui lòng kiểm tra lại và gửi lại.",
    "by": "CS / Lab",
    "at": "2026-11-10T09:15:00+07:00",
    "source": "CS_RETURN"
  },
  "returnedContent": {
    "branchId": 1,
    "customerName": "Trịnh Thu Phương",
    "storeStaffName": "Phạm Thu Trang",
    "priorityId": null,
    "expectedDate": "2026-11-18",
    "note": "",
    "items": [
      {
        "lensId": 113,
        "eyes": [
          {
            "side": "R",
            "sph": -2.25,
            "cyl": -0.5,
            "axis": 90,
            "addPower": null,
            "pdFar": 31.5,
            "pdNear": null,
            "decentration": null,
            "base": null,
            "dia": null,
            "prism": null,
            "prismBase": null,
            "quantity": 1
          }
        ],
        "frame": null,
        "tint": null
      }
    ],
    "additionalServiceIds": [],
    "photoNames": []
  },
  "deliveries": [],
  "changeRequests": [],
  "lastResubmission": null
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/rx-orders`

- Hàm FE: `orderApi.createDraft`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-01, GBR-CM-15, GBR-CM-16

Request body (`SaveRxOrderRequest`):
```json
{
  "version": 1,
  "dealerId": 1,
  "businessPriceMode": "PERCENT",
  "discountPercent": 30,
  "netAmount": 1200000,
  "branchId": 1,
  "customerName": "Tên mẫu",
  "storeStaffName": "Tên mẫu",
  "priorityId": 1,
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "items": [
    {
      "corridor": "string",
      "lensId": 1,
      "eyes": [
        {
          "side": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "addPower": 1,
          "pdFar": 1,
          "pdNear": 1,
          "decentration": 1,
          "base": 1,
          "dia": 1,
          "prism": 1,
          "prismText": "Ghi chú mẫu",
          "prismBase": "BI",
          "prismBaseIn": 1,
          "prismBaseOut": 1,
          "prismBaseUp": 1,
          "prismBaseDown": 1,
          "quantity": 1
        }
      ],
      "frame": {
        "frameType": "FULL_RIM",
        "lensShape": "string",
        "a": 1,
        "b": 1,
        "c": 1,
        "d": 1,
        "fhR": 1,
        "fhL": 1,
        "bvd": 1,
        "pantoscopicTilt": 1,
        "zTilt": 1
      },
      "tint": {
        "type": "SOLID",
        "color": "string",
        "density": 1
      }
    }
  ],
  "additionalServiceIds": [
    1
  ],
  "photoNames": [
    "string"
  ],
  "taxCode": "9900000000",
  "contactAddress": "string",
  "contactPhone": "0900000000",
  "serviceCode": "MA001",
  "mirrorColor": "string"
}
```

Response `data` (`RxOrderResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "DRAFT",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "dealerTaxCode": "9900000000",
  "branchId": 1,
  "branchName": "Tên mẫu",
  "salesName": "Tên mẫu",
  "customerName": "Tên mẫu",
  "storeStaffName": "Tên mẫu",
  "priorityId": 1,
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "items": [
    {
      "corridor": "string",
      "lensId": 1,
      "eyes": [
        {
          "side": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "addPower": 1,
          "pdFar": 1,
          "pdNear": 1,
          "decentration": 1,
          "base": 1,
          "dia": 1,
          "prism": 1,
          "prismText": "Ghi chú mẫu",
          "prismBase": "BI",
          "prismBaseIn": 1,
          "prismBaseOut": 1,
          "prismBaseUp": 1,
          "prismBaseDown": 1,
          "quantity": 1
        }
      ],
      "frame": {
        "frameType": "FULL_RIM",
        "lensShape": "string",
        "a": 1,
        "b": 1,
        "c": 1,
        "d": 1,
        "fhR": 1,
        "fhL": 1,
        "bvd": 1,
        "pantoscopicTilt": 1,
        "zTilt": 1
      },
      "tint": {
        "type": "SOLID",
        "color": "string",
        "density": 1
      },
      "id": 1,
      "lensName": "Tên mẫu",
      "unitPrice": 1200000
    }
  ],
  "additionalServices": [
    {
      "additionalServiceId": 1,
      "serviceCode": "MA001",
      "serviceName": "Tên mẫu",
      "unitPrice": 1200000,
      "quantity": 1,
      "lineTotal": 1200000
    }
  ],
  "photoNames": [
    "string"
  ],
  "taxCode": "9900000000",
  "contactAddress": "string",
  "contactPhone": "0900000000",
  "serviceCode": "MA001",
  "mirrorColor": "string",
  "retailTotal": 1200000,
  "discountPercent": 30,
  "discountAmount": 1200000,
  "sourceCode": "MA001",
  "businessPriceMode": "PERCENT",
  "total": 1200000,
  "createdAt": "2026-11-14T09:30:00",
  "submittedAt": "2026-11-14T09:30:00",
  "holdDiscount": false,
  "holdCredit": false,
  "deliveredDate": "2026-11-14",
  "warningCodes": [
    "string"
  ],
  "deliveries": [
    {
      "deliveryCode": "MA001",
      "method": "SHIPPER",
      "carrier": "string",
      "trackingCode": "MA001",
      "status": "ON_DELIVERING",
      "deliveredAt": "2026-11-14T09:30:00",
      "failReason": "Ghi chú mẫu",
      "proofImageName": "Tên mẫu"
    }
  ],
  "returnReason": "Ghi chú mẫu",
  "returnInfo": {
    "reason": "Ghi chú mẫu",
    "by": "Tên mẫu",
    "at": "2026-11-14T09:30:00",
    "source": "CS_RETURN"
  },
  "returnedContent": {
    "version": 1,
    "dealerId": 1,
    "businessPriceMode": "PERCENT",
    "discountPercent": 30,
    "netAmount": 1200000,
    "branchId": 1,
    "customerName": "Tên mẫu",
    "storeStaffName": "Tên mẫu",
    "priorityId": 1,
    "expectedDate": "2026-11-14",
    "note": "Ghi chú mẫu",
    "items": [
      {
        "corridor": "string",
        "lensId": 1,
        "eyes": [
          {
            "side": null,
            "sph": null,
            "cyl": null,
            "axis": null,
            "addPower": null,
            "pdFar": null,
            "pdNear": null,
            "decentration": null,
            "base": null,
            "dia": null,
            "prism": null,
            "prismText": null,
            "prismBase": null,
            "prismBaseIn": null,
            "prismBaseOut": null,
            "prismBaseUp": null,
            "prismBaseDown": null,
            "quantity": null
          }
        ],
        "frame": {
          "frameType": "FULL_RIM",
          "lensShape": "string",
          "a": 1,
          "b": 1,
          "c": 1,
          "d": 1,
          "fhR": 1,
          "fhL": 1,
          "bvd": 1,
          "pantoscopicTilt": 1,
          "zTilt": 1
        },
        "tint": {
          "type": "SOLID",
          "color": "string",
          "density": 1
        }
      }
    ],
    "additionalServiceIds": [
      1
    ],
    "photoNames": [
      "string"
    ],
    "taxCode": "9900000000",
    "contactAddress": "string",
    "contactPhone": "0900000000",
    "serviceCode": "MA001",
    "mirrorColor": "string"
  },
  "lastResubmission": {
    "at": "2026-11-14T09:30:00",
    "by": "Tên mẫu",
    "changedFields": [
      {
        "field": "string",
        "oldValue": "string",
        "newValue": "string"
      }
    ]
  },
  "changeRequests": [
    {
      "id": 1,
      "status": "PENDING",
      "reason": "Ghi chú mẫu",
      "requestedBy": "Tên mẫu",
      "requestedAt": "2026-11-14T09:30:00",
      "changedFields": [
        {
          "field": "string",
          "oldValue": "string",
          "newValue": "string"
        }
      ],
      "decisionReason": "Ghi chú mẫu",
      "decidedAt": "2026-11-14T09:30:00"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `PUT /api/v1/rx-orders/{id}`

- Hàm FE: `orderApi.updateDraft`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-13, GBR-DE-12

Request body (`SaveRxOrderRequest`):
```json
{
  "version": 1,
  "dealerId": 1,
  "businessPriceMode": "PERCENT",
  "discountPercent": 30,
  "netAmount": 1200000,
  "branchId": 1,
  "customerName": "Tên mẫu",
  "storeStaffName": "Tên mẫu",
  "priorityId": 1,
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "items": [
    {
      "corridor": "string",
      "lensId": 1,
      "eyes": [
        {
          "side": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "addPower": 1,
          "pdFar": 1,
          "pdNear": 1,
          "decentration": 1,
          "base": 1,
          "dia": 1,
          "prism": 1,
          "prismText": "Ghi chú mẫu",
          "prismBase": "BI",
          "prismBaseIn": 1,
          "prismBaseOut": 1,
          "prismBaseUp": 1,
          "prismBaseDown": 1,
          "quantity": 1
        }
      ],
      "frame": {
        "frameType": "FULL_RIM",
        "lensShape": "string",
        "a": 1,
        "b": 1,
        "c": 1,
        "d": 1,
        "fhR": 1,
        "fhL": 1,
        "bvd": 1,
        "pantoscopicTilt": 1,
        "zTilt": 1
      },
      "tint": {
        "type": "SOLID",
        "color": "string",
        "density": 1
      }
    }
  ],
  "additionalServiceIds": [
    1
  ],
  "photoNames": [
    "string"
  ],
  "taxCode": "9900000000",
  "contactAddress": "string",
  "contactPhone": "0900000000",
  "serviceCode": "MA001",
  "mirrorColor": "string"
}
```

Response `data` (`RxOrderResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "DRAFT",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "dealerTaxCode": "9900000000",
  "branchId": 1,
  "branchName": "Tên mẫu",
  "salesName": "Tên mẫu",
  "customerName": "Tên mẫu",
  "storeStaffName": "Tên mẫu",
  "priorityId": 1,
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "items": [
    {
      "corridor": "string",
      "lensId": 1,
      "eyes": [
        {
          "side": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "addPower": 1,
          "pdFar": 1,
          "pdNear": 1,
          "decentration": 1,
          "base": 1,
          "dia": 1,
          "prism": 1,
          "prismText": "Ghi chú mẫu",
          "prismBase": "BI",
          "prismBaseIn": 1,
          "prismBaseOut": 1,
          "prismBaseUp": 1,
          "prismBaseDown": 1,
          "quantity": 1
        }
      ],
      "frame": {
        "frameType": "FULL_RIM",
        "lensShape": "string",
        "a": 1,
        "b": 1,
        "c": 1,
        "d": 1,
        "fhR": 1,
        "fhL": 1,
        "bvd": 1,
        "pantoscopicTilt": 1,
        "zTilt": 1
      },
      "tint": {
        "type": "SOLID",
        "color": "string",
        "density": 1
      },
      "id": 1,
      "lensName": "Tên mẫu",
      "unitPrice": 1200000
    }
  ],
  "additionalServices": [
    {
      "additionalServiceId": 1,
      "serviceCode": "MA001",
      "serviceName": "Tên mẫu",
      "unitPrice": 1200000,
      "quantity": 1,
      "lineTotal": 1200000
    }
  ],
  "photoNames": [
    "string"
  ],
  "taxCode": "9900000000",
  "contactAddress": "string",
  "contactPhone": "0900000000",
  "serviceCode": "MA001",
  "mirrorColor": "string",
  "retailTotal": 1200000,
  "discountPercent": 30,
  "discountAmount": 1200000,
  "sourceCode": "MA001",
  "businessPriceMode": "PERCENT",
  "total": 1200000,
  "createdAt": "2026-11-14T09:30:00",
  "submittedAt": "2026-11-14T09:30:00",
  "holdDiscount": false,
  "holdCredit": false,
  "deliveredDate": "2026-11-14",
  "warningCodes": [
    "string"
  ],
  "deliveries": [
    {
      "deliveryCode": "MA001",
      "method": "SHIPPER",
      "carrier": "string",
      "trackingCode": "MA001",
      "status": "ON_DELIVERING",
      "deliveredAt": "2026-11-14T09:30:00",
      "failReason": "Ghi chú mẫu",
      "proofImageName": "Tên mẫu"
    }
  ],
  "returnReason": "Ghi chú mẫu",
  "returnInfo": {
    "reason": "Ghi chú mẫu",
    "by": "Tên mẫu",
    "at": "2026-11-14T09:30:00",
    "source": "CS_RETURN"
  },
  "returnedContent": {
    "version": 1,
    "dealerId": 1,
    "businessPriceMode": "PERCENT",
    "discountPercent": 30,
    "netAmount": 1200000,
    "branchId": 1,
    "customerName": "Tên mẫu",
    "storeStaffName": "Tên mẫu",
    "priorityId": 1,
    "expectedDate": "2026-11-14",
    "note": "Ghi chú mẫu",
    "items": [
      {
        "corridor": "string",
        "lensId": 1,
        "eyes": [
          {
            "side": null,
            "sph": null,
            "cyl": null,
            "axis": null,
            "addPower": null,
            "pdFar": null,
            "pdNear": null,
            "decentration": null,
            "base": null,
            "dia": null,
            "prism": null,
            "prismText": null,
            "prismBase": null,
            "prismBaseIn": null,
            "prismBaseOut": null,
            "prismBaseUp": null,
            "prismBaseDown": null,
            "quantity": null
          }
        ],
        "frame": {
          "frameType": "FULL_RIM",
          "lensShape": "string",
          "a": 1,
          "b": 1,
          "c": 1,
          "d": 1,
          "fhR": 1,
          "fhL": 1,
          "bvd": 1,
          "pantoscopicTilt": 1,
          "zTilt": 1
        },
        "tint": {
          "type": "SOLID",
          "color": "string",
          "density": 1
        }
      }
    ],
    "additionalServiceIds": [
      1
    ],
    "photoNames": [
      "string"
    ],
    "taxCode": "9900000000",
    "contactAddress": "string",
    "contactPhone": "0900000000",
    "serviceCode": "MA001",
    "mirrorColor": "string"
  },
  "lastResubmission": {
    "at": "2026-11-14T09:30:00",
    "by": "Tên mẫu",
    "changedFields": [
      {
        "field": "string",
        "oldValue": "string",
        "newValue": "string"
      }
    ]
  },
  "changeRequests": [
    {
      "id": 1,
      "status": "PENDING",
      "reason": "Ghi chú mẫu",
      "requestedBy": "Tên mẫu",
      "requestedAt": "2026-11-14T09:30:00",
      "changedFields": [
        {
          "field": "string",
          "oldValue": "string",
          "newValue": "string"
        }
      ],
      "decisionReason": "Ghi chú mẫu",
      "decidedAt": "2026-11-14T09:30:00"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{id}/submit`

- Hàm FE: `orderApi.submit`
- Trạng thái: BE-MISSING
- Nguồn: file 00 §6, GBR-CM-20

Request body (`SubmitRxOrderRequest`):
```json
{
  "discountApprovalReason": "Ghi chú mẫu",
  "creditApprovalConfirmed": false
}
```

Response `data` (`RxOrderResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "DRAFT",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "dealerTaxCode": "9900000000",
  "branchId": 1,
  "branchName": "Tên mẫu",
  "salesName": "Tên mẫu",
  "customerName": "Tên mẫu",
  "storeStaffName": "Tên mẫu",
  "priorityId": 1,
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "items": [
    {
      "corridor": "string",
      "lensId": 1,
      "eyes": [
        {
          "side": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "addPower": 1,
          "pdFar": 1,
          "pdNear": 1,
          "decentration": 1,
          "base": 1,
          "dia": 1,
          "prism": 1,
          "prismText": "Ghi chú mẫu",
          "prismBase": "BI",
          "prismBaseIn": 1,
          "prismBaseOut": 1,
          "prismBaseUp": 1,
          "prismBaseDown": 1,
          "quantity": 1
        }
      ],
      "frame": {
        "frameType": "FULL_RIM",
        "lensShape": "string",
        "a": 1,
        "b": 1,
        "c": 1,
        "d": 1,
        "fhR": 1,
        "fhL": 1,
        "bvd": 1,
        "pantoscopicTilt": 1,
        "zTilt": 1
      },
      "tint": {
        "type": "SOLID",
        "color": "string",
        "density": 1
      },
      "id": 1,
      "lensName": "Tên mẫu",
      "unitPrice": 1200000
    }
  ],
  "additionalServices": [
    {
      "additionalServiceId": 1,
      "serviceCode": "MA001",
      "serviceName": "Tên mẫu",
      "unitPrice": 1200000,
      "quantity": 1,
      "lineTotal": 1200000
    }
  ],
  "photoNames": [
    "string"
  ],
  "taxCode": "9900000000",
  "contactAddress": "string",
  "contactPhone": "0900000000",
  "serviceCode": "MA001",
  "mirrorColor": "string",
  "retailTotal": 1200000,
  "discountPercent": 30,
  "discountAmount": 1200000,
  "sourceCode": "MA001",
  "businessPriceMode": "PERCENT",
  "total": 1200000,
  "createdAt": "2026-11-14T09:30:00",
  "submittedAt": "2026-11-14T09:30:00",
  "holdDiscount": false,
  "holdCredit": false,
  "deliveredDate": "2026-11-14",
  "warningCodes": [
    "string"
  ],
  "deliveries": [
    {
      "deliveryCode": "MA001",
      "method": "SHIPPER",
      "carrier": "string",
      "trackingCode": "MA001",
      "status": "ON_DELIVERING",
      "deliveredAt": "2026-11-14T09:30:00",
      "failReason": "Ghi chú mẫu",
      "proofImageName": "Tên mẫu"
    }
  ],
  "returnReason": "Ghi chú mẫu",
  "returnInfo": {
    "reason": "Ghi chú mẫu",
    "by": "Tên mẫu",
    "at": "2026-11-14T09:30:00",
    "source": "CS_RETURN"
  },
  "returnedContent": {
    "version": 1,
    "dealerId": 1,
    "businessPriceMode": "PERCENT",
    "discountPercent": 30,
    "netAmount": 1200000,
    "branchId": 1,
    "customerName": "Tên mẫu",
    "storeStaffName": "Tên mẫu",
    "priorityId": 1,
    "expectedDate": "2026-11-14",
    "note": "Ghi chú mẫu",
    "items": [
      {
        "corridor": "string",
        "lensId": 1,
        "eyes": [
          {
            "side": null,
            "sph": null,
            "cyl": null,
            "axis": null,
            "addPower": null,
            "pdFar": null,
            "pdNear": null,
            "decentration": null,
            "base": null,
            "dia": null,
            "prism": null,
            "prismText": null,
            "prismBase": null,
            "prismBaseIn": null,
            "prismBaseOut": null,
            "prismBaseUp": null,
            "prismBaseDown": null,
            "quantity": null
          }
        ],
        "frame": {
          "frameType": "FULL_RIM",
          "lensShape": "string",
          "a": 1,
          "b": 1,
          "c": 1,
          "d": 1,
          "fhR": 1,
          "fhL": 1,
          "bvd": 1,
          "pantoscopicTilt": 1,
          "zTilt": 1
        },
        "tint": {
          "type": "SOLID",
          "color": "string",
          "density": 1
        }
      }
    ],
    "additionalServiceIds": [
      1
    ],
    "photoNames": [
      "string"
    ],
    "taxCode": "9900000000",
    "contactAddress": "string",
    "contactPhone": "0900000000",
    "serviceCode": "MA001",
    "mirrorColor": "string"
  },
  "lastResubmission": {
    "at": "2026-11-14T09:30:00",
    "by": "Tên mẫu",
    "changedFields": [
      {
        "field": "string",
        "oldValue": "string",
        "newValue": "string"
      }
    ]
  },
  "changeRequests": [
    {
      "id": 1,
      "status": "PENDING",
      "reason": "Ghi chú mẫu",
      "requestedBy": "Tên mẫu",
      "requestedAt": "2026-11-14T09:30:00",
      "changedFields": [
        {
          "field": "string",
          "oldValue": "string",
          "newValue": "string"
        }
      ],
      "decisionReason": "Ghi chú mẫu",
      "decidedAt": "2026-11-14T09:30:00"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{id}/resubmit`

- Hàm FE: `orderApi.resubmit`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13

Request body (`SaveRxOrderRequest & SubmitRxOrderRequest`):
```json
"SaveRxOrderRequest & SubmitRxOrderRequest"
```

Response `data` (`RxOrderResponse`, mẫu sinh từ type):
```json
{
  "version": 1,
  "id": 1,
  "orderCode": "41001-179-2611-001",
  "status": "DRAFT",
  "dealerId": 1,
  "dealerCode": "MA001",
  "dealerName": "Tên mẫu",
  "dealerTaxCode": "9900000000",
  "branchId": 1,
  "branchName": "Tên mẫu",
  "salesName": "Tên mẫu",
  "customerName": "Tên mẫu",
  "storeStaffName": "Tên mẫu",
  "priorityId": 1,
  "expectedDate": "2026-11-14",
  "note": "Ghi chú mẫu",
  "items": [
    {
      "corridor": "string",
      "lensId": 1,
      "eyes": [
        {
          "side": "R",
          "sph": -1.25,
          "cyl": -1.25,
          "axis": 90,
          "addPower": 1,
          "pdFar": 1,
          "pdNear": 1,
          "decentration": 1,
          "base": 1,
          "dia": 1,
          "prism": 1,
          "prismText": "Ghi chú mẫu",
          "prismBase": "BI",
          "prismBaseIn": 1,
          "prismBaseOut": 1,
          "prismBaseUp": 1,
          "prismBaseDown": 1,
          "quantity": 1
        }
      ],
      "frame": {
        "frameType": "FULL_RIM",
        "lensShape": "string",
        "a": 1,
        "b": 1,
        "c": 1,
        "d": 1,
        "fhR": 1,
        "fhL": 1,
        "bvd": 1,
        "pantoscopicTilt": 1,
        "zTilt": 1
      },
      "tint": {
        "type": "SOLID",
        "color": "string",
        "density": 1
      },
      "id": 1,
      "lensName": "Tên mẫu",
      "unitPrice": 1200000
    }
  ],
  "additionalServices": [
    {
      "additionalServiceId": 1,
      "serviceCode": "MA001",
      "serviceName": "Tên mẫu",
      "unitPrice": 1200000,
      "quantity": 1,
      "lineTotal": 1200000
    }
  ],
  "photoNames": [
    "string"
  ],
  "taxCode": "9900000000",
  "contactAddress": "string",
  "contactPhone": "0900000000",
  "serviceCode": "MA001",
  "mirrorColor": "string",
  "retailTotal": 1200000,
  "discountPercent": 30,
  "discountAmount": 1200000,
  "sourceCode": "MA001",
  "businessPriceMode": "PERCENT",
  "total": 1200000,
  "createdAt": "2026-11-14T09:30:00",
  "submittedAt": "2026-11-14T09:30:00",
  "holdDiscount": false,
  "holdCredit": false,
  "deliveredDate": "2026-11-14",
  "warningCodes": [
    "string"
  ],
  "deliveries": [
    {
      "deliveryCode": "MA001",
      "method": "SHIPPER",
      "carrier": "string",
      "trackingCode": "MA001",
      "status": "ON_DELIVERING",
      "deliveredAt": "2026-11-14T09:30:00",
      "failReason": "Ghi chú mẫu",
      "proofImageName": "Tên mẫu"
    }
  ],
  "returnReason": "Ghi chú mẫu",
  "returnInfo": {
    "reason": "Ghi chú mẫu",
    "by": "Tên mẫu",
    "at": "2026-11-14T09:30:00",
    "source": "CS_RETURN"
  },
  "returnedContent": {
    "version": 1,
    "dealerId": 1,
    "businessPriceMode": "PERCENT",
    "discountPercent": 30,
    "netAmount": 1200000,
    "branchId": 1,
    "customerName": "Tên mẫu",
    "storeStaffName": "Tên mẫu",
    "priorityId": 1,
    "expectedDate": "2026-11-14",
    "note": "Ghi chú mẫu",
    "items": [
      {
        "corridor": "string",
        "lensId": 1,
        "eyes": [
          {
            "side": null,
            "sph": null,
            "cyl": null,
            "axis": null,
            "addPower": null,
            "pdFar": null,
            "pdNear": null,
            "decentration": null,
            "base": null,
            "dia": null,
            "prism": null,
            "prismText": null,
            "prismBase": null,
            "prismBaseIn": null,
            "prismBaseOut": null,
            "prismBaseUp": null,
            "prismBaseDown": null,
            "quantity": null
          }
        ],
        "frame": {
          "frameType": "FULL_RIM",
          "lensShape": "string",
          "a": 1,
          "b": 1,
          "c": 1,
          "d": 1,
          "fhR": 1,
          "fhL": 1,
          "bvd": 1,
          "pantoscopicTilt": 1,
          "zTilt": 1
        },
        "tint": {
          "type": "SOLID",
          "color": "string",
          "density": 1
        }
      }
    ],
    "additionalServiceIds": [
      1
    ],
    "photoNames": [
      "string"
    ],
    "taxCode": "9900000000",
    "contactAddress": "string",
    "contactPhone": "0900000000",
    "serviceCode": "MA001",
    "mirrorColor": "string"
  },
  "lastResubmission": {
    "at": "2026-11-14T09:30:00",
    "by": "Tên mẫu",
    "changedFields": [
      {
        "field": "string",
        "oldValue": "string",
        "newValue": "string"
      }
    ]
  },
  "changeRequests": [
    {
      "id": 1,
      "status": "PENDING",
      "reason": "Ghi chú mẫu",
      "requestedBy": "Tên mẫu",
      "requestedAt": "2026-11-14T09:30:00",
      "changedFields": [
        {
          "field": "string",
          "oldValue": "string",
          "newValue": "string"
        }
      ],
      "decisionReason": "Ghi chú mẫu",
      "decidedAt": "2026-11-14T09:30:00"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `POST /api/v1/rx-orders/{id}/change-requests`

- Hàm FE: `orderApi.requestChange`
- Trạng thái: BE-MISSING
- Nguồn: UC-DE-03, file 00 §2

Request body (`OrderChangeRequest`):
```json
{
  "reason": "Ghi chú mẫu",
  "order": {
    "version": 1,
    "dealerId": 1,
    "businessPriceMode": "PERCENT",
    "discountPercent": 30,
    "netAmount": 1200000,
    "branchId": 1,
    "customerName": "Tên mẫu",
    "storeStaffName": "Tên mẫu",
    "priorityId": 1,
    "expectedDate": "2026-11-14",
    "note": "Ghi chú mẫu",
    "items": [
      {
        "corridor": "string",
        "lensId": 1,
        "eyes": [
          {
            "side": null,
            "sph": null,
            "cyl": null,
            "axis": null,
            "addPower": null,
            "pdFar": null,
            "pdNear": null,
            "decentration": null,
            "base": null,
            "dia": null,
            "prism": null,
            "prismText": null,
            "prismBase": null,
            "prismBaseIn": null,
            "prismBaseOut": null,
            "prismBaseUp": null,
            "prismBaseDown": null,
            "quantity": null
          }
        ],
        "frame": {
          "frameType": "FULL_RIM",
          "lensShape": "string",
          "a": 1,
          "b": 1,
          "c": 1,
          "d": 1,
          "fhR": 1,
          "fhL": 1,
          "bvd": 1,
          "pantoscopicTilt": 1,
          "zTilt": 1
        },
        "tint": {
          "type": "SOLID",
          "color": "string",
          "density": 1
        }
      }
    ],
    "additionalServiceIds": [
      1
    ],
    "photoNames": [
      "string"
    ],
    "taxCode": "9900000000",
    "contactAddress": "string",
    "contactPhone": "0900000000",
    "serviceCode": "MA001",
    "mirrorColor": "string"
  }
}
```

Response `data` (`OrderChangeRequestResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "status": "PENDING",
  "reason": "Ghi chú mẫu",
  "requestedBy": "Tên mẫu",
  "requestedAt": "2026-11-14T09:30:00",
  "changedFields": [
    {
      "field": "string",
      "oldValue": "string",
      "newValue": "string"
    }
  ],
  "decisionReason": "Ghi chú mẫu",
  "decidedAt": "2026-11-14T09:30:00"
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/catalog/order-priorities`

- Hàm FE: `orderFormApi.getPriorities`
- Trạng thái: BE-MISSING
- Nguồn: chưa tìm thấy nguồn (DB V11 chỉ có rx_order.is_urgent, gap B3)

Response `data` (mock, vai trò `dealer`, `/catalog/order-priorities`):
```json
[
  {
    "id": 1,
    "priorityName": "Normal"
  },
  {
    "id": 2,
    "priorityName": "Urgent"
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 507 `MOCK_STORAGE_FULL`
- 422 `DISCOUNT_NEEDS_SALES`
- 409 `OPTIMISTIC_LOCK`
- 409 `ORDER_STATE_CHANGED`
