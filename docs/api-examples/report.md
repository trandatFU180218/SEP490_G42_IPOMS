Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: report

Sinh tự động từ `frontend/src/domains/report/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/reports/worker-statistics`

- Hàm FE: `reportApi.getWorkerStatistics`
- Trạng thái: BE-MISSING
- Nguồn: UC-LL-11, UC-LL-09

Query (`WorkerStatisticsFilter`):
```json
{
  "from": "2026-11-14",
  "to": "2026-11-14"
}
```

Response `data` (`WorkerStatisticsResponse`, mẫu sinh từ type):
```json
{
  "from": "2026-11-14",
  "to": "2026-11-14",
  "totalOutput": 1,
  "totalNg": 1,
  "totalAttributedDefects": 1,
  "avgMinutesPerLens": 1,
  "stages": [
    {
      "stage": {
        "id": 1,
        "stageCode": "MA001",
        "stageName": "Tên mẫu",
        "seqNo": 1
      },
      "output": 1,
      "ngQty": 1
    }
  ],
  "workers": [
    {
      "employeeId": 1,
      "employeeCode": "MA001",
      "name": "Tên mẫu",
      "output": 1,
      "okQty": 1,
      "ngQty": 1,
      "attributedDefects": 1,
      "defectRate": 1,
      "avgMinutesPerLens": 1,
      "fastFlagCount": 1
    }
  ]
}
```

Mock trả lỗi khi gọi thử với vai trò `lablead`: `VALIDATION_FAILED`.

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/reports/production-statistics`

- Hàm FE: `reportApi.getProductionStatistics`
- Trạng thái: BE-MISSING
- Nguồn: AC-13 bản 15, GBR-AC-12

Query: `from`, `to`, `compareFrom`, `compareTo` (yyyy-MM-dd), `stageId` (1 trong 5 công đoạn), `employeeId`.

Response `data` (rút gọn; 5 công đoạn, QC không phải công đoạn). Sản lượng / thời gian chỉ từ lần ghi FINISHED; `ngQty` cộng mọi lần ghi (cả STOPPED); `produced` = tròng đạt QC2; `qcInspectors` từ `qc_inspection`:
```json
{
  "period": { "from": "2026-10-01", "to": "2026-10-31" },
  "comparison": { "from": "2026-09-01", "to": "2026-09-30" },
  "comparisonHasData": true,
  "totals": {
    "current": { "lenses": 3120, "batches": 96, "remakes": 40, "qcInspected": 1040, "qcPassedFirst": 996, "actualMinutes": 48210, "standardMinutes": 51300, "fastScans": 21, "ngQty": 34, "finishedLenses": 4410, "produced": 508 },
    "previous": { "lenses": 2980, "batches": 90, "remakes": 46, "qcInspected": 998, "qcPassedFirst": 951, "actualMinutes": 47020, "standardMinutes": 49800, "fastScans": 25, "ngQty": 41, "finishedLenses": 4200, "produced": 487 }
  },
  "employees": [
    {
      "employeeId": 203, "employeeCode": "WK203", "name": "Lê Văn Dũng",
      "current": { "lenses": 412, "batches": 0, "remakes": 6, "qcInspected": 412, "qcPassedFirst": 392, "actualMinutes": 8350, "standardMinutes": 8240, "fastScans": 3, "ngQty": 5, "finishedLenses": 412, "produced": 0 },
      "previous": { "lenses": 398, "batches": 0, "remakes": 4, "qcInspected": 398, "qcPassedFirst": 380, "actualMinutes": 8010, "standardMinutes": 7960, "fastScans": 2, "ngQty": 4, "finishedLenses": 398, "produced": 0 },
      "stages": [{ "stage": { "id": 2, "stageCode": "SURFACE", "stageName": "Surface", "seqNo": 2 }, "unit": "LENS", "current": "…", "previous": "…" }]
    }
  ],
  "qcInspectors": [
    { "employeeId": 301, "employeeCode": "QC301", "name": "Lê Thị Kiểm Định", "current": { "qc1": 520, "qc2": 254, "passed": 750, "failed": 24 }, "previous": { "qc1": 498, "qc2": 240, "passed": 712, "failed": 26 } }
  ]
}
```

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
