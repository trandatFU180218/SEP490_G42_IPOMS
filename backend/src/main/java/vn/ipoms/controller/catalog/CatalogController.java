package vn.ipoms.controller.catalog;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.catalog.AdditionalServiceResponse;
import vn.ipoms.dto.response.catalog.LensProductResponse;
import vn.ipoms.dto.response.catalog.TechnicalLimitResponse;
import vn.ipoms.service.catalog.CatalogService;
import vn.ipoms.util.AppConstants;

/**
 * Lookup data shared by every catalog table (one controller, not one per table). Any signed-in
 * user; lists are returned whole, without paging, so the client can cache them.
 */
@RestController
@RequestMapping(AppConstants.API_V1 + "/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @GetMapping("/lens-products")
    public ApiResponse<List<LensProductResponse>> getLensProducts() {
        return ApiResponse.ok(catalogService.getLensProducts());
    }

    @GetMapping("/technical-limits")
    public ApiResponse<List<TechnicalLimitResponse>> getTechnicalLimits() {
        return ApiResponse.ok(catalogService.getTechnicalLimits());
    }

    @GetMapping("/additional-services")
    public ApiResponse<List<AdditionalServiceResponse>> getAdditionalServices() {
        return ApiResponse.ok(catalogService.getAdditionalServices());
    }
}
