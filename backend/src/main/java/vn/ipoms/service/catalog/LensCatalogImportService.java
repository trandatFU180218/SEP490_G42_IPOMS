package vn.ipoms.service.catalog;

import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.response.catalog.CatalogImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportValidationResponse;
import vn.ipoms.entity.enums.CatalogImportMode;
import vn.ipoms.dto.response.catalog.CatalogImportHistoryResponse;
import java.util.List;

public interface LensCatalogImportService {

    CatalogImportValidationResponse validate(MultipartFile file, CatalogImportMode mode);

    CatalogImportResultResponse importCatalog(MultipartFile file, CatalogImportMode mode, String reason);

    List<CatalogImportHistoryResponse> getHistory();

    byte[] createTemplate();
}
