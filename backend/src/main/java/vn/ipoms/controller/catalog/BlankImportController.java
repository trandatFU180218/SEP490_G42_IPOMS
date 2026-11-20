package vn.ipoms.controller.catalog;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.catalog.BlankImportDetailResponse;
import vn.ipoms.dto.response.catalog.BlankImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportVersionResponse;
import vn.ipoms.service.catalog.BlankImportService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1+"/catalog/blank-imports")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('CATALOG_MANAGE')")
public class BlankImportController {
    private final BlankImportService service;
    @GetMapping public ApiResponse<List<CatalogImportVersionResponse>> history(){return ApiResponse.ok(service.getHistory());}
    @GetMapping("/{id}") public ApiResponse<BlankImportDetailResponse> detail(@PathVariable Long id){return ApiResponse.ok(service.getDetail(id));}

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<BlankImportResultResponse> process(@RequestParam("files") MultipartFile file,
            @RequestParam(defaultValue = "true") boolean dryRun) {
        return ApiResponse.ok(service.process(file, dryRun));
    }
}
