package vn.ipoms.controller.catalog;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.SaveLensProductRequest;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.dto.response.catalog.CatalogImportResultResponse;
import vn.ipoms.dto.response.catalog.CatalogImportValidationResponse;
import vn.ipoms.dto.response.catalog.CatalogImportHistoryResponse;
import vn.ipoms.entity.enums.CatalogImportMode;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.service.catalog.LensProductService;
import vn.ipoms.service.catalog.LensCatalogImportService;
import vn.ipoms.util.AppConstants;
import vn.ipoms.dto.request.catalog.LensProductFilter;

/** Any signed-in user; the whole list is returned without paging so the client can cache it. */
@RestController
@RequestMapping({AppConstants.API_V1 + "/lens-products",
        AppConstants.API_V1 + "/catalog/lenses",
        AppConstants.API_V1 + "/catalog/lens-products"})
@RequiredArgsConstructor
@Validated
public class LensProductController {

    private final LensProductService lensProductService;
    private final LensCatalogImportService lensCatalogImportService;

    @GetMapping
    public ApiResponse<List<LensProductResponse>> getLensProducts() {
        return ApiResponse.ok(lensProductService.getLensProducts());
    }

    @GetMapping("/admin")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<PageResponse<LensProductResponse>> getAdminLensProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) LensProductStatus status,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "nameDaisy",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(lensProductService.getAdminLensProducts(keyword, status, pageable));
    }

    @GetMapping(params = "page")
    @PreAuthorize("hasAnyAuthority('CATALOG_VIEW_INTERNAL','CATALOG_MANAGE')")
    public ApiResponse<PageResponse<LensProductResponse>> search(
            @Valid LensProductFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "nameDaisy",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(lensProductService.search(filter, pageable));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<LensProductResponse> create(
            @Valid @RequestBody SaveLensProductRequest request) {
        return ApiResponse.ok(lensProductService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<LensProductResponse> update(
            @PathVariable Long id, @Valid @RequestBody SaveLensProductRequest request) {
        return ApiResponse.ok(lensProductService.update(id, request));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<LensProductResponse> activate(
            @PathVariable Long id,
            @RequestParam @NotNull Integer version,
            @RequestParam @NotBlank @Size(max = 500) String reason) {
        return ApiResponse.ok(lensProductService.activate(id, version, reason));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<LensProductResponse> deactivate(
            @PathVariable Long id,
            @RequestParam @NotNull Integer version,
            @RequestParam @NotBlank @Size(max = 500) String reason) {
        return ApiResponse.ok(lensProductService.deactivate(id, version, reason));
    }

    @PostMapping(value = "/import/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<CatalogImportValidationResponse> validateImport(
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "CREATE_UPDATE") CatalogImportMode mode) {
        return ApiResponse.ok(lensCatalogImportService.validate(file, mode));
    }

    @GetMapping("/imports")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<List<CatalogImportHistoryResponse>> getImportHistory() {
        return ApiResponse.ok(lensCatalogImportService.getHistory());
    }

    @GetMapping(value = "/import/template",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=ipoms-lens-catalog-template.xlsx")
                .body(lensCatalogImportService.createTemplate());
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CATALOG_MANAGE')")
    public ApiResponse<CatalogImportResultResponse> importCatalog(
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "CREATE_UPDATE") CatalogImportMode mode,
            @RequestParam @NotBlank @Size(max = 500) String reason) {
        return ApiResponse.ok(lensCatalogImportService.importCatalog(file, mode, reason));
    }
}
