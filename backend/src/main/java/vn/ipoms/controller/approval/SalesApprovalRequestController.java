package vn.ipoms.controller.approval;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.response.approval.ApprovalRequestListItemResponse;
import vn.ipoms.service.approval.ApprovalRequestQueryService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Sales Approval Requests", description = "Approval requests as seen by Sales")
@RestController
@RequestMapping(AppConstants.API_V1 + "/sales/approval-requests")
@RequiredArgsConstructor
public class SalesApprovalRequestController {

    private final ApprovalRequestQueryService approvalRequestQueryService;

    @Operation(summary = "List discount requests of an assigned dealer, newest first (UC-SL-02 Requests tab)")
    @GetMapping
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<PageResponse<ApprovalRequestListItemResponse>> getDealerDiscountRequests(
            @RequestParam("dealerId") Long dealerId,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(
                approvalRequestQueryService.getDealerDiscountRequests(dealerId, pageable));
    }
}
