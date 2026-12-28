package vn.ipoms.controller.catalog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.catalog.CatalogAttributesResponse;
import vn.ipoms.dto.response.catalog.ReasonCategoryResponse;
import vn.ipoms.dto.response.production.ProductionRouteResponse;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.repository.catalog.CoatingRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.service.catalog.CatalogAttributeService;
import vn.ipoms.util.AppConstants;

import java.util.ArrayList;
import java.util.List;

@Tag(name = "Catalog Master Data", description = "Read-only lookup values for the catalog and order forms")
@RestController
@RequestMapping(AppConstants.API_V1)
@RequiredArgsConstructor
public class CatalogMasterController {

    private final CoatingRepository coatingRepository;
    private final ReasonCategoryRepository reasonCategoryRepository;
    private final CatalogAttributeService catalogAttributeService;

    @Operation(summary = "List production routes",
            description = "Returns the two built-in routes (HC + AR, and Coat One without AR) with their stage IDs and matching coatings.")
    @GetMapping("/production-routes")
    public ApiResponse<List<ProductionRouteResponse>> getProductionRoutes() {
        List<Coating> allCoatings = coatingRepository.findAll();
        List<ProductionRouteResponse.CoatingRef> arCoatings = allCoatings.stream()
                .filter(Coating::isHasArCoat)
                .map(c -> new ProductionRouteResponse.CoatingRef(c.getId(), c.getName()))
                .toList();

        List<ProductionRouteResponse.CoatingRef> nonArCoatings = allCoatings.stream()
                .filter(c -> !c.isHasArCoat())
                .map(c -> new ProductionRouteResponse.CoatingRef(c.getId(), c.getName()))
                .toList();

        List<ProductionRouteResponse> routes = new ArrayList<>();
        routes.add(ProductionRouteResponse.builder()
                .id(1L)
                .code("HC_AR")
                .name("Stages 1-8 (HC + AR)")
                .stageIds(List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L))
                .coatings(arCoatings)
                .active(true)
                .version(0)
                .build());

        routes.add(ProductionRouteResponse.builder()
                .id(2L)
                .code("COAT_ONE")
                .name("Stages 1-4, 6-8 (Coat One, no AR)")
                .stageIds(List.of(1L, 2L, 3L, 4L, 6L, 7L, 8L))
                .coatings(nonArCoatings)
                .active(true)
                .version(0)
                .build());

        return ApiResponse.ok(routes);
    }

    /** Lookup values of the lens catalog for the product form and lookup filters (UC-SA-11 step 4 / 6.1, UC-DR-09). */
    @Operation(summary = "Get lens catalog attributes",
            description = "Lookup values for the lens product form and the catalog filters.")
    @GetMapping("/catalog/attributes")
    public ApiResponse<CatalogAttributesResponse> getAttributes() {
        return ApiResponse.ok(catalogAttributeService.getAttributes());
    }

    @Operation(summary = "List reason categories",
            description = "`group` may be omitted or set to `CANNOT_PRODUCE`; any other value returns an empty list.")
    @GetMapping("/catalog/reason-categories")
    public ApiResponse<List<ReasonCategoryResponse>> getReasonCategories(
            @RequestParam(required = false) String group) {
        if (group != null && !group.isBlank() && !"CANNOT_PRODUCE".equalsIgnoreCase(group.trim())) {
            return ApiResponse.ok(List.of());
        }
        List<ReasonCategory> list = reasonCategoryRepository.findAllByOrderByIdAsc();
        List<ReasonCategoryResponse> resp = list.stream()
                .map(ReasonCategoryResponse::from)
                .toList();
        return ApiResponse.ok(resp);
    }

}
