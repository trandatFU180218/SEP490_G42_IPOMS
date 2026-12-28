package vn.ipoms.controller.dealer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.BranchFilter;
import vn.ipoms.dto.request.dealer.CreateBranchRequest;
import vn.ipoms.dto.response.dealer.BranchListItemResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Branches", description = "Dealer branches and their accounts")
@RestController
@RequestMapping(AppConstants.API_V1 + "/branches")
@RequiredArgsConstructor
public class BranchController {

    private final DealerService dealerService;

    @Operation(summary = "List branches (paged, filterable)")
    @GetMapping
    @PreAuthorize("hasAnyRole('DEALER', 'SALES', 'ACCOUNTANT', 'DIRECTOR')")
    public ApiResponse<PageResponse<BranchListItemResponse>> getBranches(
            @Valid BranchFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "branchCode")
            Pageable pageable) {
        return ApiResponse.ok(dealerService.getBranchPage(filter, pageable));
    }

    @Operation(summary = "Create a branch with its account")
    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreatedAccountResponse<BranchListItemResponse>> createBranch(
            @Valid @RequestBody CreateBranchRequest request) {
        return ApiResponse.ok(dealerService.createBranch(request));
    }

    @Operation(summary = "Issue a temporary password for a branch account")
    @PostMapping("/{id}/temporary-password")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<CreatedAccountResponse<BranchListItemResponse>> issueBranchTemporaryPassword(
            @PathVariable("id") Long branchId) {
        return ApiResponse.ok(dealerService.issueBranchTemporaryPassword(branchId));
    }

    @Operation(summary = "Get branch by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('DEALER')")
    public ApiResponse<BranchListItemResponse> getBranchDetail(@PathVariable("id") Long branchId) {
        return ApiResponse.ok(dealerService.getBranchDetail(branchId));
    }

    @Operation(summary = "Get the order summary of a branch")
    @GetMapping("/{id}/order-summary")
    @PreAuthorize("hasRole('DEALER')")
    public ApiResponse<BranchOrderSummaryResponse> getBranchOrderSummary(
            @PathVariable("id") Long branchId) {
        return ApiResponse.ok(dealerService.getBranchOrderSummary(branchId));
    }
}
