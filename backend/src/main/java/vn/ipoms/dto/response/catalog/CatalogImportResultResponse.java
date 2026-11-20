package vn.ipoms.dto.response.catalog;

public record CatalogImportResultResponse(
        Long importId,
        Integer versionNo,
        String fileName,
        Integer rowCount,
        Integer rowsChanged
) {
}
