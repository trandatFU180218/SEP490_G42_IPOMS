package vn.ipoms.controller.dealer;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.dealer.CreateDealerRequest;
import vn.ipoms.dto.request.dealer.DealerFilter;
import vn.ipoms.dto.response.dealer.BranchResponse;
import vn.ipoms.dto.response.dealer.CreatedAccountResponse;
import vn.ipoms.dto.response.dealer.DealerCreatedResponse;
import vn.ipoms.dto.response.dealer.DealerCreationDefaultsResponse;
import vn.ipoms.dto.response.dealer.DealerResponse;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.util.AppConstants;

/** Any signed-in user; the data scope is applied in DealerService. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/dealers")
@RequiredArgsConstructor
public class DealerController {

    private final DealerService dealerService;

    @GetMapping
    public ApiResponse<PageResponse<DealerResponse>> getDealers(
            @Valid DealerFilter filter,
            @PageableDefault(
                    size = AppConstants.DEFAULT_PAGE_SIZE,
                    sort = "dealerCode",
                    direction = Sort.Direction.ASC)
            Pageable pageable) {
        return ApiResponse.ok(dealerService.getDealers(filter, pageable));
    }

    @GetMapping("/creation-defaults")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<DealerCreationDefaultsResponse> getCreationDefaults() {
        return ApiResponse.ok(dealerService.getCreationDefaults());
    }

    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreatedAccountResponse<DealerCreatedResponse>> createDealer(
            @Valid @RequestBody CreateDealerRequest request) {
        return ApiResponse.ok(dealerService.createDealer(request));
    }

    @GetMapping("/me")
    public ApiResponse<DealerResponse> getMyDealer() {
        return ApiResponse.ok(dealerService.getMyDealer());
    }

    @GetMapping("/{id}/branches")
    public ApiResponse<List<BranchResponse>> getBranches(@PathVariable Long id) {
        return ApiResponse.ok(dealerService.getBranches(id));
    }
}
