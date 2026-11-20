package vn.ipoms.controller.catalog;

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

@RestController
@RequestMapping(AppConstants.API_V1 + "/price-lists")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('CATALOG_MANAGE')")
public class PriceListController {
    private final PriceListService service;

    @GetMapping
    public ApiResponse<PageResponse<PriceListResponse>> list(@Valid PriceListFilter filter,
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.getPriceLists(filter, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<PriceListResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getPriceList(id));
    }

    @PostMapping
    public ApiResponse<PriceListResponse> create(@Valid @RequestBody SavePriceListRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<PriceListResponse> update(@PathVariable Long id,
            @Valid @RequestBody SavePriceListRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<PriceListResponse> publish(@PathVariable Long id,
            @Valid @RequestBody PublishPriceListRequest request) {
        return ApiResponse.ok(service.publish(id, request));
    }
}
