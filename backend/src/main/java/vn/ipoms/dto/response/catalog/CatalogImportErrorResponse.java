package vn.ipoms.dto.response.catalog;

public record CatalogImportErrorResponse(
        int row,
        String column,
        String value,
        String message
) {
}
