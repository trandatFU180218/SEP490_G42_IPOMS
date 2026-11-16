Ví dụ theo mock FE, tham khảo; BE có thể khác.

# Ví dụ API: catalog

Sinh tự động từ `frontend/src/domains/catalog/api` (comment trạng thái), type ở `frontend/src/types` và mock (`npm run dev:mock`). Dữ liệu **giả**.
BE thiết kế API; JSON ở đây chỉ cho biết màn hình đang cần dữ liệu gì. Response thật được bọc `ApiResponse` (`{ success, message?, data, timestamp }`); dưới đây chỉ ghi `data`.
Danh sách đọc từ mock đã cắt còn 1–2 dòng. Quy ước lỗi, ngày giờ, tiền: [docs/api-wiring-guide.md](../api-wiring-guide.md).

## `GET /api/v1/catalog/attributes`

- Hàm FE: `catalogApi.getAttributes`
- Trạng thái: BE-MISSING
- Nguồn: bảng lookup DB V11 (brand, lens_type, lens_design, refractive_index, coating…)

Query (`LensProductFilter`, chỉ bản Admin):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "lensTypeId": 1,
  "refractiveIndexId": 1,
  "coatingId": 1,
  "availability": "AVAILABLE",
  "includeUnavailable": false
}
```

Response `data` (mock, vai trò `admin`, `/catalog/attributes`, không filter = list của form đơn):
```json
{
  "brands": [
    {
      "id": 1,
      "name": "ZenOptic"
    }
  ],
  "lensTypes": [
    {
      "id": 1,
      "name": "ĐƠN TRÒNG",
      "code": "SV1"
    }
  ],
  "designs": [
    {
      "id": 1,
      "name": "Pure View"
    }
  ],
  "visionZones": [
    {
      "id": 1,
      "name": "Near"
    }
  ],
  "materials": [
    {
      "id": 1,
      "name": "UVCARE"
    }
  ],
  "colors": [
    {
      "id": 1,
      "name": "Gray"
    }
  ],
  "colorFeatures": [
    {
      "id": 1,
      "name": "Light Adapt"
    }
  ],
  "refractiveIndexes": [
    {
      "id": 1,
      "name": "1.50",
      "value": 1.5
    }
  ],
  "serviceGroups": [
    {
      "id": 1,
      "name": "Dịch vụ cộng thêm"
    }
  ],
  "coatings": [
    {
      "id": 1,
      "name": "Coat One",
      "hasArCoat": false
    }
  ]
}
```

Response `data` bản Admin (có filter):
```json
{
  "brands": [
    {
      "id": 1,
      "name": "ZenOptic"
    }
  ],
  "lensTypes": [
    {
      "id": 1,
      "name": "ĐƠN TRÒNG",
      "code": "SV1"
    }
  ],
  "designs": [
    {
      "id": 1,
      "name": "Pure View"
    }
  ],
  "visionZones": [
    {
      "id": 1,
      "name": "Near"
    }
  ],
  "materials": [
    {
      "id": 1,
      "name": "UVCARE"
    }
  ],
  "colors": [
    {
      "id": 1,
      "name": "Gray"
    }
  ],
  "colorFeatures": [
    {
      "id": 1,
      "name": "Light Adapt"
    }
  ],
  "refractiveIndexes": [
    {
      "id": 1,
      "name": "1.50",
      "value": 1.5
    }
  ],
  "serviceGroups": [
    {
      "id": 1,
      "name": "Dịch vụ cộng thêm"
    }
  ],
  "coatings": [
    {
      "id": 1,
      "name": "Coat One",
      "hasArCoat": false
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/catalog/lens-products`

- Hàm FE: `catalogApi.getLensProducts`
- Trạng thái: LỆCH BE: BE path GET /api/v1/lens-products (5a81511); tên field lensMaterialName,lensColorName (FE materialName,colorName); BE bỏ refractiveIndexValue; BE THIẾU FIELD: lwName; bản Admin (filter: phân trang, includeUnavailable, trường quản trị) BE-MISSING
- Nguồn: UC-DE-01, GBR-CM-14, UC-SA-11

Query (`LensProductFilter`, chỉ bản Admin):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "lensTypeId": 1,
  "refractiveIndexId": 1,
  "coatingId": 1,
  "availability": "AVAILABLE",
  "includeUnavailable": false
}
```

Response `data` (mock, vai trò `admin`, `/catalog/lens-products`, không filter = list của form đơn):
```json
[
  {
    "id": 113,
    "daisyCode": "011165",
    "nameDaisy": "Tròng kính ZENOPTIC SV P-VIEW 1.50 UVCARE COAT ONE",
    "brandId": 1,
    "brandName": "ZenOptic",
    "lensTypeId": 1,
    "lensTypeName": "ĐƠN TRÒNG",
    "lensDesignId": 1,
    "lensDesignName": "Pure View",
    "refractiveIndexId": 1,
    "refractiveIndexName": "1.50",
    "refractiveIndexValue": 1.5,
    "coatingId": 1,
    "coatingName": "Coat One",
    "colorFeatureId": null,
    "colorFeatureName": null,
    "retailPricePair": 1650000,
    "retailPricePiece": 825000,
    "lwName": "PV5UWW",
    "materialName": "UVCARE",
    "visionZoneName": null,
    "colorName": null,
    "sourceRow": 2
  },
  {
    "id": 105,
    "daisyCode": "011168",
    "nameDaisy": "Tròng kính ZENOPTIC SV P-VIEW 1.60 UVCARE COAT ONE",
    "brandId": 1,
    "brandName": "ZenOptic",
    "lensTypeId": 1,
    "lensTypeName": "ĐƠN TRÒNG",
    "lensDesignId": 1,
    "lensDesignName": "Pure View",
    "refractiveIndexId": 4,
    "refractiveIndexName": "1.60",
    "refractiveIndexValue": 1.6,
    "coatingId": 1,
    "coatingName": "Coat One",
    "colorFeatureId": null,
    "colorFeatureName": null,
    "retailPricePair": 2950000,
    "retailPricePiece": 1475000,
    "lwName": "PV6UWW",
    "materialName": "UVCARE",
    "visionZoneName": null,
    "colorName": null,
    "sourceRow": 5
  }
]
```

Response `data` bản Admin (có filter):
```json
{
  "content": [
    {
      "id": 113,
      "daisyCode": "011165",
      "nameDaisy": "Tròng kính ZENOPTIC SV P-VIEW 1.50 UVCARE COAT ONE",
      "lwName": "PV5UWW",
      "brandId": 1,
      "brandName": "ZenOptic",
      "lensTypeId": 1,
      "lensTypeName": "ĐƠN TRÒNG",
      "designId": 1,
      "designName": "Pure View",
      "visionZoneId": null,
      "visionZoneName": null,
      "refractiveIndexId": 1,
      "refractiveIndex": 1.5,
      "refractiveIndexName": "1.50",
      "materialId": 1,
      "materialName": "UVCARE",
      "coatingId": 1,
      "coatingName": "Coat One",
      "colorId": null,
      "colorName": null,
      "colorFeatureId": null,
      "colorFeatureName": null,
      "retailPricePair": 1650000,
      "retailPricePiece": 825000,
      "status": "ACTIVE",
      "availability": "AVAILABLE",
      "unavailableReasons": [],
      "priceListVersion": "BG-2026-10",
      "blankCount": 1,
      "version": 0
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 20,
  "totalPages": 10,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/catalog/lens-products`

- Hàm FE: `catalogApi.createLensProduct`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-11

Request body (`SaveLensProductRequest`):
```json
{
  "daisyCode": "MA001",
  "nameDaisy": "string",
  "lwName": "Tên mẫu",
  "brandId": 1,
  "lensTypeId": 1,
  "designId": 1,
  "visionZoneId": 1,
  "refractiveIndexId": 1,
  "materialId": 1,
  "coatingId": 1,
  "colorId": 1,
  "colorFeatureId": 1,
  "status": "ACTIVE",
  "version": 1
}
```

Response `data` (`LensProductAdminResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "daisyCode": "MA001",
  "nameDaisy": "string",
  "lwName": "Tên mẫu",
  "brandId": 1,
  "brandName": "Tên mẫu",
  "lensTypeId": 1,
  "lensTypeName": "Tên mẫu",
  "designId": 1,
  "designName": "Tên mẫu",
  "visionZoneId": 1,
  "visionZoneName": "Tên mẫu",
  "refractiveIndexId": 1,
  "refractiveIndex": 1,
  "refractiveIndexName": "Tên mẫu",
  "materialId": 1,
  "materialName": "Tên mẫu",
  "coatingId": 1,
  "coatingName": "Tên mẫu",
  "colorId": 1,
  "colorName": "Tên mẫu",
  "colorFeatureId": 1,
  "colorFeatureName": "Tên mẫu",
  "retailPricePair": 1,
  "retailPricePiece": 1,
  "status": "ACTIVE",
  "availability": "AVAILABLE",
  "unavailableReasons": [
    "NOT_ACTIVE"
  ],
  "priceListVersion": "string",
  "blankCount": 1,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/catalog/lens-products/{id}`

- Hàm FE: `catalogApi.updateLensProduct`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-11

Request body (`SaveLensProductRequest`):
```json
{
  "daisyCode": "MA001",
  "nameDaisy": "string",
  "lwName": "Tên mẫu",
  "brandId": 1,
  "lensTypeId": 1,
  "designId": 1,
  "visionZoneId": 1,
  "refractiveIndexId": 1,
  "materialId": 1,
  "coatingId": 1,
  "colorId": 1,
  "colorFeatureId": 1,
  "status": "ACTIVE",
  "version": 1
}
```

Response `data` (`LensProductAdminResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "daisyCode": "MA001",
  "nameDaisy": "string",
  "lwName": "Tên mẫu",
  "brandId": 1,
  "brandName": "Tên mẫu",
  "lensTypeId": 1,
  "lensTypeName": "Tên mẫu",
  "designId": 1,
  "designName": "Tên mẫu",
  "visionZoneId": 1,
  "visionZoneName": "Tên mẫu",
  "refractiveIndexId": 1,
  "refractiveIndex": 1,
  "refractiveIndexName": "Tên mẫu",
  "materialId": 1,
  "materialName": "Tên mẫu",
  "coatingId": 1,
  "coatingName": "Tên mẫu",
  "colorId": 1,
  "colorName": "Tên mẫu",
  "colorFeatureId": 1,
  "colorFeatureName": "Tên mẫu",
  "retailPricePair": 1,
  "retailPricePiece": 1,
  "status": "ACTIVE",
  "availability": "AVAILABLE",
  "unavailableReasons": [
    "NOT_ACTIVE"
  ],
  "priceListVersion": "string",
  "blankCount": 1,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `GET /api/v1/catalog/{lens|blank}-imports`

- Hàm FE: `catalogApi.getImports`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-12, UC-SA-14, catalog_import

Query (`CatalogImportType`):
```json
"LENS"
```

Response `data` (`CatalogImportVersion[]`, mẫu sinh từ type):
```json
[
  {
    "id": 1,
    "importType": "LENS",
    "versionNo": 1,
    "fileName": "Tên mẫu",
    "rowCount": 1,
    "rowsChanged": 1,
    "isCurrent": false,
    "importedBy": "Tên mẫu",
    "importedAt": "2026-11-14T09:30:00",
    "blankCount": 1,
    "conversionCount": 1
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/catalog/blank-imports/{id}`

- Hàm FE: `catalogApi.getBlankImport`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-14

Response `data` (mock, vai trò `admin`, `/catalog/blank-imports/2`):
```json
{
  "id": 2,
  "importType": "BLANK",
  "versionNo": 1,
  "fileName": "Phoi_quy_doi_2026-10.xlsx",
  "rowCount": 33,
  "rowsChanged": 33,
  "isCurrent": true,
  "importedBy": "System Admin",
  "importedAt": "2026-10-01T09:00:00",
  "blankCount": 8,
  "conversionCount": 25,
  "blanks": [
    {
      "id": 1,
      "blankCode": "BL-167-B4-70",
      "brandName": "Sample Optical",
      "refractiveIndex": 1.67,
      "materialName": "Organic",
      "base": 4,
      "dia": 70,
      "addPower": null,
      "blankType": "SV"
    }
  ],
  "conversions": [
    {
      "daisyCode": "011165",
      "nameDaisy": "Tròng kính ZENOPTIC SV P-VIEW 1.50 UVCARE COAT ONE",
      "blankCode": "BL-150-B4-70"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/catalog/{lens|blank}-imports`

- Hàm FE: `catalogApi.importFile`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-12, UC-SA-14, catalog_import

Request: `multipart/form-data` (xem hàm FE: phần JSON + file).

Response `data` (`CatalogImportResult`, mẫu sinh từ type):
```json
{
  "dryRun": false,
  "fileName": "Tên mẫu",
  "rows": [
    {
      "sheet": "string",
      "row": 1,
      "code": "MA001",
      "name": "Tên mẫu",
      "action": "ADD",
      "errors": [
        "string"
      ],
      "availability": "AVAILABLE",
      "unavailableReasons": [
        "NOT_ACTIVE"
      ]
    }
  ],
  "added": 1,
  "changed": 1,
  "removed": 1,
  "rejected": 1,
  "version": {
    "id": 1,
    "importType": "LENS",
    "versionNo": 1,
    "fileName": "Tên mẫu",
    "rowCount": 1,
    "rowsChanged": 1,
    "isCurrent": false,
    "importedBy": "Tên mẫu",
    "importedAt": "2026-11-14T09:30:00",
    "blankCount": 1,
    "conversionCount": 1
  },
  "lensesWithoutBlank": [
    {
      "id": 1,
      "daisyCode": "MA001",
      "nameDaisy": "string"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`).

## `GET /api/v1/price-lists`

- Hàm FE: `catalogApi.getPriceLists`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-07

Query (`PriceListFilter`):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "status": "DRAFT"
}
```

Response `data` (mock, vai trò `admin`, `/price-lists`):
```json
{
  "content": [
    {
      "id": 2,
      "versionCode": "BG-2026-12",
      "effectiveFrom": "2026-12-01",
      "status": "DRAFT",
      "applicability": null,
      "itemCount": 29,
      "missingPriceCount": 1,
      "createdBy": "System Admin",
      "createdAt": "2026-11-10T10:00:00",
      "publishedBy": null,
      "publishedAt": null,
      "version": 0
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 2,
  "totalPages": 1,
  "last": true
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`.

## `GET /api/v1/price-lists/{id}`

- Hàm FE: `catalogApi.getPriceList`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-08 (theo resource)

Response `data` (mock, vai trò `admin`, `/price-lists/2`):
```json
{
  "id": 2,
  "versionCode": "BG-2026-12",
  "effectiveFrom": "2026-12-01",
  "status": "DRAFT",
  "applicability": null,
  "itemCount": 29,
  "missingPriceCount": 1,
  "createdBy": "System Admin",
  "createdAt": "2026-11-10T10:00:00",
  "publishedBy": null,
  "publishedAt": null,
  "version": 0,
  "items": [
    {
      "lensProductId": 113,
      "additionalServiceId": null,
      "retailPricePair": null,
      "retailPricePiece": null,
      "code": "011165",
      "name": "Tròng kính ZENOPTIC SV P-VIEW 1.50 UVCARE COAT ONE"
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `POST /api/v1/price-lists`

- Hàm FE: `catalogApi.createPriceList`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-07, UC-SA-08 (theo resource)

Request body (`SavePriceListRequest`):
```json
{
  "versionCode": "MA001",
  "effectiveFrom": "2026-11-14",
  "copyFromId": 1,
  "items": [
    {
      "lensProductId": 1,
      "additionalServiceId": 1,
      "retailPricePair": 1,
      "retailPricePiece": 1
    }
  ],
  "version": 1
}
```

Response `data` (`PriceListDetail`, mẫu sinh từ type):
```json
{
  "id": 1,
  "versionCode": "MA001",
  "effectiveFrom": "2026-11-14",
  "status": "DRAFT",
  "applicability": "CURRENT",
  "itemCount": 1,
  "missingPriceCount": 1,
  "createdBy": "Tên mẫu",
  "createdAt": "2026-11-14T09:30:00",
  "publishedBy": "Tên mẫu",
  "publishedAt": "2026-11-14T09:30:00",
  "version": 1,
  "items": [
    {
      "lensProductId": 1,
      "additionalServiceId": 1,
      "code": "MA001",
      "name": "Tên mẫu",
      "retailPricePair": 1,
      "retailPricePiece": 1
    }
  ]
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/price-lists/{id}`

- Hàm FE: `catalogApi.updatePriceList`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-08 (theo resource)

Request body (`SavePriceListRequest`):
```json
{
  "versionCode": "MA001",
  "effectiveFrom": "2026-11-14",
  "copyFromId": 1,
  "items": [
    {
      "lensProductId": 1,
      "additionalServiceId": 1,
      "retailPricePair": 1,
      "retailPricePiece": 1
    }
  ],
  "version": 1
}
```

Response `data` (`TechnicalLimitResponse[]`, mẫu sinh từ type):
```json
[
  {
    "lensTypeId": 1,
    "refractiveIndexId": 1,
    "lensDesignId": 1,
    "sphMin": 1,
    "sphMax": 1,
    "cylMin": 1,
    "cylMax": 1,
    "mcomp": 1,
    "mcompMode": "SIGNED_MIN"
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/price-lists/{id}/publish`

- Hàm FE: `catalogApi.publishPriceList`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-08

Request body: xem hàm FE (object nhỏ, vd `{ reason }` / `{ version }`).

Response `data` (`TechnicalLimitResponse[]`, mẫu sinh từ type):
```json
[
  {
    "lensTypeId": 1,
    "refractiveIndexId": 1,
    "lensDesignId": 1,
    "sphMin": 1,
    "sphMax": 1,
    "cylMin": 1,
    "cylMax": 1,
    "mcomp": 1,
    "mcompMode": "SIGNED_MIN"
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `GET /api/v1/catalog/technical-limits`

- Hàm FE: `catalogApi.getTechnicalLimits`
- Trạng thái: BE-MISSING (đã bỏ ở 5a81511, đang hỏi trenpt); bản Admin (filter: admin=true, phân trang, id, isActive, version) BE-MISSING
- Nguồn: GBR-CM-02, UC-SA-09

Query (`TechnicalLimitFilter`, chỉ bản Admin):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "lensTypeId": 1,
  "refractiveIndexId": 1,
  "admin": false
}
```

Response `data` (mock, vai trò `admin`, `/catalog/technical-limits`, không filter = list của form đơn):
```json
[
  {
    "lensTypeId": 7,
    "refractiveIndexId": 2,
    "lensDesignId": null,
    "sphMin": -6,
    "sphMax": 4,
    "cylMin": -2,
    "cylMax": 0,
    "mcomp": 7
  },
  {
    "lensTypeId": 7,
    "refractiveIndexId": 3,
    "lensDesignId": null,
    "sphMin": -8,
    "sphMax": 6,
    "cylMin": -4,
    "cylMax": 0,
    "mcomp": 8
  }
]
```

Response `data` bản Admin (có filter):
```json
{
  "content": [
    {
      "id": 1,
      "lensTypeId": 7,
      "lensTypeName": "Single Vision",
      "refractiveIndexId": 2,
      "refractiveIndex": 1.53,
      "refractiveIndexName": "1.53 Trivex",
      "lensDesignId": null,
      "lensDesignName": null,
      "sphMin": -6,
      "sphMax": 4,
      "cylMin": -2,
      "cylMax": 0,
      "mcomp": 7,
      "isActive": true,
      "version": 0
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 15,
  "totalPages": 8,
  "last": false
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/catalog/technical-limits`

- Hàm FE: `catalogApi.createTechnicalLimit`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-09

Request body (`SaveTechnicalLimitRequest`):
```json
{
  "lensTypeId": 1,
  "refractiveIndexId": 1,
  "lensDesignId": 1,
  "sphMin": 1,
  "sphMax": 1,
  "cylMin": 1,
  "cylMax": 1,
  "mcomp": 1,
  "version": 1
}
```

Response `data` (`TechnicalLimitAdminResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "lensTypeId": 1,
  "lensTypeName": "Tên mẫu",
  "refractiveIndexId": 1,
  "refractiveIndex": 1,
  "refractiveIndexName": "Tên mẫu",
  "lensDesignId": 1,
  "lensDesignName": "Tên mẫu",
  "sphMin": 1,
  "sphMax": 1,
  "cylMin": 1,
  "cylMax": 1,
  "mcomp": 1,
  "isActive": false,
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/catalog/technical-limits/{id}`

- Hàm FE: `catalogApi.updateTechnicalLimit`
- Trạng thái: BE-MISSING
- Nguồn: GBR-CM-02, UC-SA-09 (theo resource)

Request body (`SaveTechnicalLimitRequest`):
```json
{
  "lensTypeId": 1,
  "refractiveIndexId": 1,
  "lensDesignId": 1,
  "sphMin": 1,
  "sphMax": 1,
  "cylMin": 1,
  "cylMax": 1,
  "mcomp": 1,
  "version": 1
}
```

Response `data` (`AdditionalServiceResponse[]`, mẫu sinh từ type):
```json
[
  {
    "id": 1,
    "serviceCode": "MA001",
    "serviceName": "Tên mẫu",
    "retailPrice": 1200000,
    "groupName": "Tên mẫu",
    "referenceName": "Tên mẫu",
    "chargeBasis": "string",
    "tinting": false
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `DELETE /api/v1/catalog/technical-limits/{id}`

- Hàm FE: `catalogApi.deleteTechnicalLimit`
- Trạng thái: BE-MISSING
- Nguồn: GBR-CM-02, UC-SA-09 (theo resource)

Query (`AdditionalServiceFilter`, chỉ bản Admin):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "serviceGroupId": 1,
  "status": "ACTIVE",
  "includeInactive": false
}
```

Response `data` (`AdditionalServiceResponse[]`, mẫu sinh từ type):
```json
[
  {
    "id": 1,
    "serviceCode": "MA001",
    "serviceName": "Tên mẫu",
    "retailPrice": 1200000,
    "groupName": "Tên mẫu",
    "referenceName": "Tên mẫu",
    "chargeBasis": "string",
    "tinting": false
  }
]
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## `GET /api/v1/catalog/additional-services`

- Hàm FE: `catalogApi.getServices`
- Trạng thái: LỆCH BE: BE path GET /api/v1/additional-services?lensProductId= (5a81511); BE bỏ mandatoryOverLimit,rules; BE THIẾU FIELD: serviceCode; bản Admin (filter: includeInactive, phân trang, trường quản trị) BE-MISSING
- Nguồn: UC-DE-01, UC-SA-10

Query (`AdditionalServiceFilter`, chỉ bản Admin):
```json
{
  "page": 0,
  "size": 20,
  "sort": "string",
  "keyword": "mau",
  "serviceGroupId": 1,
  "status": "ACTIVE",
  "includeInactive": false
}
```

Response `data` (mock, vai trò `admin`, `/catalog/additional-services`, không filter = list của form đơn):
```json
[
  {
    "id": 201,
    "name": "Nhuộm màu Mono-tone",
    "serviceGroupId": 1,
    "serviceGroupName": "Dịch vụ cộng thêm",
    "retailPrice": 300000,
    "priceUnit": "PAIR",
    "mandatoryOverLimit": false,
    "rules": [],
    "serviceCode": "TINT_SOLID",
    "referenceName": "DV nhuộm màu Mono-tone",
    "chargeBasis": "order",
    "tinting": true
  },
  {
    "id": 202,
    "name": "Nhuộm màu Gradient",
    "serviceGroupId": 1,
    "serviceGroupName": "Dịch vụ cộng thêm",
    "retailPrice": 550000,
    "priceUnit": "PAIR",
    "mandatoryOverLimit": false,
    "rules": [],
    "serviceCode": "TINT_GRADIENT",
    "referenceName": "DV Nhuộm màu Gradient",
    "chargeBasis": "order",
    "tinting": true
  }
]
```

Response `data` bản Admin (có filter):
```json
{
  "content": [
    {
      "id": 201,
      "serviceCode": "TINT_SOLID",
      "serviceName": "Nhuộm màu Mono-tone",
      "serviceGroupId": 1,
      "groupName": "Dịch vụ cộng thêm",
      "retailPrice": 300000,
      "priceUnit": "PAIR",
      "note": null,
      "status": "ACTIVE",
      "isMandatoryOverLimit": false,
      "rules": [],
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

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `POST /api/v1/catalog/additional-services`

- Hàm FE: `catalogApi.createService`
- Trạng thái: BE-MISSING
- Nguồn: UC-SA-10

Request body (`SaveAdditionalServiceRequest`):
```json
{
  "serviceCode": "MA001",
  "serviceName": "Tên mẫu",
  "serviceGroupId": 1,
  "retailPrice": 1200000,
  "priceUnit": "PAIR",
  "note": "Ghi chú mẫu",
  "status": "ACTIVE",
  "rules": [
    {
      "lensTypeId": 1,
      "minIndexValue": 1200000
    }
  ],
  "version": 1
}
```

Response `data` (`AdditionalServiceAdminResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "serviceCode": "MA001",
  "serviceName": "Tên mẫu",
  "serviceGroupId": 1,
  "groupName": "Tên mẫu",
  "retailPrice": 1200000,
  "priceUnit": "PAIR",
  "note": "Ghi chú mẫu",
  "status": "ACTIVE",
  "isMandatoryOverLimit": false,
  "rules": [
    {
      "lensTypeId": 1,
      "minIndexValue": 1200000
    }
  ],
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `PUT /api/v1/catalog/additional-services/{id}`

- Hàm FE: `catalogApi.updateService`
- Trạng thái: BE-MISSING
- Nguồn: GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)

Request body (`SaveAdditionalServiceRequest`):
```json
{
  "serviceCode": "MA001",
  "serviceName": "Tên mẫu",
  "serviceGroupId": 1,
  "retailPrice": 1200000,
  "priceUnit": "PAIR",
  "note": "Ghi chú mẫu",
  "status": "ACTIVE",
  "rules": [
    {
      "lensTypeId": 1,
      "minIndexValue": 1200000
    }
  ],
  "version": 1
}
```

Response `data` (`AdditionalServiceAdminResponse`, mẫu sinh từ type):
```json
{
  "id": 1,
  "serviceCode": "MA001",
  "serviceName": "Tên mẫu",
  "serviceGroupId": 1,
  "groupName": "Tên mẫu",
  "retailPrice": 1200000,
  "priceUnit": "PAIR",
  "note": "Ghi chú mẫu",
  "status": "ACTIVE",
  "isMandatoryOverLimit": false,
  "rules": [
    {
      "lensTypeId": 1,
      "minIndexValue": 1200000
    }
  ],
  "version": 1
}
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu); 400 `VALIDATION_FAILED` (`errors[{field, message}]`); 409 `OPTIMISTIC_LOCK` (body có `version` cũ).

## `DELETE /api/v1/catalog/additional-services/{id}`

- Hàm FE: `catalogApi.deleteService`
- Trạng thái: BE-MISSING
- Nguồn: GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)

Response `data` (`null`, mẫu sinh từ type):
```json
null
```

Mã lỗi: 401 `UNAUTHORIZED` / `INVALID_TOKEN`, 403 `FORBIDDEN`; 404 `RESOURCE_NOT_FOUND` (không có hoặc ngoài phạm vi dữ liệu).

## Mã lỗi nghiệp vụ mock đang trả (chưa có trong `ErrorCode` của BE)

Đề xuất ở `docs/be-missing-for-review.md` § F. Theo dạng `HTTP mã`:

- 409 `PARAMETER_AFFECTS_DEALERS`
