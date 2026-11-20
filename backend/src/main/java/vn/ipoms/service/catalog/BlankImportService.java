package vn.ipoms.service.catalog;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.response.catalog.BlankImportResultResponse;
import vn.ipoms.dto.response.catalog.BlankImportDetailResponse;
import vn.ipoms.dto.response.catalog.CatalogImportVersionResponse;

public interface BlankImportService {
    List<CatalogImportVersionResponse> getHistory();
    BlankImportDetailResponse getDetail(Long id);
    BlankImportResultResponse process(MultipartFile file, boolean dryRun);
}
