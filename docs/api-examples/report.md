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
