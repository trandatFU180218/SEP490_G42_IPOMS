package vn.ipoms.controller.dealer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.CreateDealerRequest;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.dto.response.dealer.DealerCreatedResponse;
import vn.ipoms.dto.response.dealer.DealerCreationDefaultsResponse;
import vn.ipoms.dto.response.dealer.DealerDetailResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.dto.request.dealer.VerifyDealerCodeRequest;
import vn.ipoms.dto.request.dealer.UpdateCreditTermsRequest;
import vn.ipoms.dto.request.dealer.ReassignSalesRequest;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.util.AppConstants;

/** Any signed-in user; the data scope is applied in DealerService. */
@Tag(name = "Dealers", description = "Dealers, their branches, credit terms and Sales assignment")
@RestController
@RequestMapping(AppConstants.API_V1 + "/dealers")
@RequiredArgsConstructor
public class DealerController {

    private final DealerService dealerService;

    @Operation(summary = "List dealers (paged, filterable)")
    @GetMapping
    @PreAuthorize("hasAnyAuthority('DEALER_COMMERCIAL_VIEW','DEALER_FINANCE_VIEW')")
    public ApiResponse<PageResponse<DealerResponse>> getDealers(
            @Valid DealerFilter filter,
            @PageableDefault(
                    size = AppConstants.DEFAULT_PAGE_SIZE,
                    sort = "dealerCode",
                    direction = Sort.Direction.ASC)
            Pageable pageable) {
        return ApiResponse.ok(dealerService.getDealers(filter, pageable));
    }

    @Operation(summary = "Get default values for the new dealer form")
    @GetMapping("/creation-defaults")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<DealerCreationDefaultsResponse> getCreationDefaults() {
        return ApiResponse.ok(dealerService.getCreationDefaults());
    }

    @Operation(summary = "Create a dealer with its account")
    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreatedAccountResponse<DealerCreatedResponse>> createDealer(
            @Valid @RequestBody CreateDealerRequest request) {
        return ApiResponse.ok(dealerService.createDealer(request));
    }

    @Operation(summary = "Issue a temporary password for a dealer account")
    @PostMapping("/{id}/temporary-password")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<CreatedAccountResponse<DealerCreatedResponse>> issueDealerTemporaryPassword(
            @PathVariable Long id) {
        return ApiResponse.ok(dealerService.issueDealerTemporaryPassword(id));
    }

    @Operation(summary = "Get dealer by dealer code")
    @GetMapping("/by-code")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<DealerResponse> getDealerByCode(
            @RequestParam("dealerCode") String dealerCode) {
        return ApiResponse.ok(dealerService.getDealerByCode(dealerCode));
    }

    @Operation(summary = "Get the current user's dealer")
    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('DEALER','BRANCH')")
    public ApiResponse<DealerResponse> getMyDealer() {
        return ApiResponse.ok(dealerService.getMyDealer());
    }

    @Operation(summary = "Get dealer detail for Sales")
    @GetMapping("/{id}/sales-detail")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<DealerDetailResponse> getDealerDetail(@PathVariable Long id) {
        return ApiResponse.ok(dealerService.getDealerDetail(id));
    }

    @Operation(summary = "List branches of a dealer")
    @GetMapping("/{id}/branches")
    @PreAuthorize("hasAnyRole('DEALER','BRANCH','SALES')")
    public ApiResponse<List<BranchResponse>> getBranches(@PathVariable Long id) {
        return ApiResponse.ok(dealerService.getBranches(id));
    }

    @Operation(summary = "Verify a dealer's code")
    @PutMapping("/{id}/verify-code")
    @PreAuthorize("hasAuthority('DEALER_FINANCE_MANAGE')")
    public ApiResponse<DealerResponse> verifyDealerCode(
            @PathVariable Long id, @Valid @RequestBody VerifyDealerCodeRequest request) {
        return ApiResponse.ok(dealerService.verifyDealerCode(id, request));
    }

    @Operation(summary = "Get dealer by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('DEALER_COMMERCIAL_VIEW','DEALER_FINANCE_VIEW')")
    public ApiResponse<DealerResponse> getDealer(@PathVariable Long id) {
        return ApiResponse.ok(dealerService.getDealer(id));
    }

    @Operation(summary = "Get the credit status of a dealer")
    @GetMapping("/{id}/credit-status")
    @PreAuthorize("hasAuthority('DEALER_FINANCE_VIEW')")
    public ApiResponse<CreditStatusResponse> getCreditStatus(@PathVariable Long id) {
        return ApiResponse.ok(dealerService.getCreditStatus(id));
    }

    @Operation(summary = "Update the credit terms of a dealer")
    @PutMapping("/{id}/credit-terms")
    @PreAuthorize("hasAuthority('DEALER_FINANCE_MANAGE')")
    public ApiResponse<DealerResponse> updateCreditTerms(
            @PathVariable Long id, @Valid @RequestBody UpdateCreditTermsRequest request) {
        return ApiResponse.ok(dealerService.updateCreditTerms(id, request));
    }

    @Operation(summary = "Reassign the Sales owner of a dealer")
    @PostMapping("/{id}/sales-assignment")
    @PreAuthorize("hasAuthority('DEALER_FINANCE_MANAGE')")
    public ApiResponse<DealerResponse> reassignSales(
            @PathVariable Long id, @Valid @RequestBody ReassignSalesRequest request) {
        return ApiResponse.ok(dealerService.reassignSales(id, request));
    }
}
