package vn.ipoms.dto.response.catalog;

import java.time.LocalDateTime;

public record CatalogImportHistoryResponse(
        Long id,
        Integer versionNo,
        String fileName,
        Integer rowCount,
        Integer rowsChanged,
        boolean current,
        Long importedById,
        String importedByUsername,
        LocalDateTime importedAt
) {
}
