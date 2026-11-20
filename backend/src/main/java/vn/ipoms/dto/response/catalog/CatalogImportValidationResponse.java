package vn.ipoms.dto.response.catalog;

import java.util.List;

public record CatalogImportValidationResponse(
        int rowCount,
        int createCount,
        int updateCount,
        int hiddenCount,
        boolean valid,
        List<CatalogImportErrorResponse> errors
) {
}
