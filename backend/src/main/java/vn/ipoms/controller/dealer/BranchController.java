package vn.ipoms.controller.dealer;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/branches")
@RequiredArgsConstructor
public class BranchController {

    private final DealerService dealerService;

    @GetMapping
    @PreAuthorize("hasAnyRole('DEALER', 'SALES')")
    public ApiResponse<PageResponse<BranchListItemResponse>> getBranches(
            @Valid BranchFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "branchCode")
            Pageable pageable) {
        return ApiResponse.ok(dealerService.getBranchPage(filter, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('DEALER')")
    public ApiResponse<BranchListItemResponse> getBranchDetail(@PathVariable("id") Long branchId) {
        return ApiResponse.ok(dealerService.getBranchDetail(branchId));
    }

    @GetMapping("/{id}/order-summary")
    @PreAuthorize("hasRole('DEALER')")
    public ApiResponse<BranchOrderSummaryResponse> getBranchOrderSummary(
            @PathVariable("id") Long branchId) {
        return ApiResponse.ok(dealerService.getBranchOrderSummary(branchId));
    }
}
