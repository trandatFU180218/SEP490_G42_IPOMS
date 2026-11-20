package vn.ipoms.controller.catalog;

import java.util.List;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.catalog.BlankFilter;
import vn.ipoms.dto.response.catalog.BlankSuggestionResponse;
import vn.ipoms.service.catalog.BlankLookupService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1+"/blanks")
@RequiredArgsConstructor
public class BlankLookupController {
    private final BlankLookupService service;
    @GetMapping(params="lensId")
    @PreAuthorize("hasAnyAuthority('CATALOG_VIEW_INTERNAL','PRODUCTION_CONFIG_MANAGE')")
    public ApiResponse<List<BlankSuggestionResponse>> suggestions(@RequestParam Long lensId){return ApiResponse.ok(service.suggestions(lensId));}
    @GetMapping(params="page")
    @PreAuthorize("hasAuthority('CATALOG_VIEW_INTERNAL')")
    public ApiResponse<PageResponse<BlankSuggestionResponse>> search(@Valid BlankFilter filter,@PageableDefault(sort="blankCode",direction=Sort.Direction.ASC) Pageable pageable){return ApiResponse.ok(service.search(filter,pageable));}
}
