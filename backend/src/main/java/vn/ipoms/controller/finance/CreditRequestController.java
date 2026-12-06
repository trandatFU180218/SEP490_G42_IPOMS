package vn.ipoms.controller.finance;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import vn.ipoms.dto.request.approval.CreateCreditLimitRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.approval.ApproveCreditRequest;
import vn.ipoms.dto.request.approval.CreditRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.response.approval.CreditRequestResponse;
import vn.ipoms.dto.response.approval.CreditRequestPageResponse;
import vn.ipoms.service.approval.CreditRequestService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/credit-requests")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('CREDIT_REQUEST_REVIEW','DEALER_COMMERCIAL_VIEW')")
public class CreditRequestController {
    private final CreditRequestService service;

    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreditRequestResponse> createCreditLimitRequest(@Valid @RequestBody CreateCreditLimitRequest request) {
        return ApiResponse.ok(service.createCreditLimitRequest(request));
    }

    @GetMapping
    public ApiResponse<CreditRequestPageResponse> list(
            @Valid CreditRequestFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "requestedAt",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(service.getRequests(filter, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<CreditRequestResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getRequest(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_REVIEW')")
    public ApiResponse<CreditRequestResponse> approve(@PathVariable Long id,
            @Valid @RequestBody ApproveCreditRequest request) {
        return ApiResponse.ok(service.approve(id, request));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_REVIEW')")
    public ApiResponse<CreditRequestResponse> reject(@PathVariable Long id,
            @Valid @RequestBody RejectRequest request) {
        return ApiResponse.ok(service.reject(id, request));
    }
}
