package vn.ipoms.controller.catalog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.PriceListFilter;
import vn.ipoms.dto.request.catalog.PublishPriceListRequest;
import vn.ipoms.dto.request.catalog.SavePriceListRequest;
import vn.ipoms.dto.response.catalog.PriceListResponse;
import vn.ipoms.service.catalog.PriceListService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Price Lists", description = "Price list management")
@RestController
@RequestMapping(AppConstants.API_V1 + "/price-lists")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('CATALOG_MANAGE')")
public class PriceListController {
    private final PriceListService service;

    @Operation(summary = "List price lists (paged, filterable)")
    @GetMapping
    public ApiResponse<PageResponse<PriceListResponse>> list(@Valid PriceListFilter filter,
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.getPriceLists(filter, pageable));
    }

    @Operation(summary = "Get price list by ID")
    @GetMapping("/{id}")
    public ApiResponse<PriceListResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getPriceList(id));
    }

    @Operation(summary = "Create a price list")
    @PostMapping
    public ApiResponse<PriceListResponse> create(@Valid @RequestBody SavePriceListRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @Operation(summary = "Update a price list")
    @PutMapping("/{id}")
    public ApiResponse<PriceListResponse> update(@PathVariable Long id,
            @Valid @RequestBody SavePriceListRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @Operation(summary = "Publish a price list")
    @PostMapping("/{id}/publish")
    public ApiResponse<PriceListResponse> publish(@PathVariable Long id,
            @Valid @RequestBody PublishPriceListRequest request) {
        return ApiResponse.ok(service.publish(id, request));
    }
}
