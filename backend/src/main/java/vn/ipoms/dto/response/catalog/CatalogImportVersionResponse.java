package vn.ipoms.dto.response.catalog;

import java.time.LocalDateTime;
import lombok.Builder;
import vn.ipoms.entity.enums.CatalogImportType;

@Builder
public record CatalogImportVersionResponse(Long id, CatalogImportType importType, Integer versionNo,
        String fileName, Integer rowCount, Integer rowsChanged, boolean isCurrent,
        String importedBy, LocalDateTime importedAt, Long blankCount, Long conversionCount) { }
