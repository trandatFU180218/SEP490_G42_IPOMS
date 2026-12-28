package vn.ipoms.controller.finance;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import vn.ipoms.dto.request.approval.CreateDealerDiscountRequest;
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
import vn.ipoms.dto.request.approval.ApprovalRequestFilter;
import vn.ipoms.dto.request.approval.RejectRequest;
import vn.ipoms.dto.request.approval.ReviewApprovalRequest;
import vn.ipoms.dto.response.approval.ApprovalRequestResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestPageResponse;
import vn.ipoms.service.approval.ApprovalRequestService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Approval Requests", description = "Dealer discount approval requests: creation and review")
@RestController
@RequestMapping(AppConstants.API_V1 + "/approval-requests")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('APPROVAL_REQUEST_REVIEW')")
public class ApprovalRequestController {
    private final ApprovalRequestService service;

    @Operation(summary = "Create a dealer discount request")
    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ApprovalRequestResponse> createDealerDiscountRequest(@Valid @RequestBody CreateDealerDiscountRequest request) {
        return ApiResponse.ok(service.createDealerDiscountRequest(request));
    }

    @Operation(summary = "List approval requests (paged, filterable)")
    @GetMapping
    public ApiResponse<ApprovalRequestPageResponse> list(@Valid ApprovalRequestFilter filter,
            @PageableDefault(sort = "requestedAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(service.getRequests(filter, pageable));
    }

    @Operation(summary = "Get approval request by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('APPROVAL_REQUEST_REVIEW') or hasRole('SALES')")
    public ApiResponse<ApprovalRequestResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getRequest(id));
    }

    @Operation(summary = "Approve an approval request")
    @PostMapping("/{id}/approve")
    public ApiResponse<ApprovalRequestResponse> approve(@PathVariable Long id,
            @Valid @RequestBody ReviewApprovalRequest request) {
        return ApiResponse.ok(service.approve(id, request));
    }

    @Operation(summary = "Reject an approval request")
    @PostMapping("/{id}/reject")
    public ApiResponse<ApprovalRequestResponse> reject(@PathVariable Long id,
            @Valid @RequestBody RejectRequest request) {
        return ApiResponse.ok(service.reject(id, request));
    }
}
