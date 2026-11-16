package vn.ipoms.controller.warranty;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.warranty.ApproveWarrantyRemakeRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyTicketRequest;
import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.dto.request.warranty.RejectClaimRequest;
import vn.ipoms.dto.request.warranty.SubmitWarrantyClaimRequest;
import vn.ipoms.dto.response.production.ProductionJobResponse;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketResponse;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.warranty.WarrantyRequestService;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.util.AppConstants;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping({AppConstants.API_V1 + "/warranties", AppConstants.API_V1})
@RequiredArgsConstructor
public class WarrantyController {

    private final WarrantyTicketService warrantyTicketService;
    private final WarrantyRequestService warrantyRequestService;

    @GetMapping({"/tickets", "/warranty-tickets"})
    public ApiResponse<Page<WarrantyTicketResponse>> searchTickets(
            @RequestParam(required = false) WarrantyTicketSource source,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Specification<WarrantyTicket> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (source != null) {
                predicates.add(cb.equal(root.get("source"), source));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("ticketCode")), pattern),
                        cb.like(cb.lower(root.get("rxOrder").get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("rxOrder").get("customerName")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Page<WarrantyTicketResponse> page = warrantyTicketService.searchTickets(spec, pageable)
                .map(WarrantyTicketResponse::from);
        return ApiResponse.ok(page);
    }

    @PostMapping({"/tickets", "/warranty-tickets"})
    public ApiResponse<WarrantyTicketResponse> createTicket(@Valid @RequestBody CreateWarrantyTicketRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        WarrantyTicket ticket = warrantyTicketService.createWarrantyTicket(
                request.getRxOrderId(),
                request.getSource(),
                userId
        );
        return ApiResponse.ok(WarrantyTicketResponse.from(ticket));
    }

    @GetMapping({"/tickets/{id}", "/warranty-tickets/{id}"})
    public ApiResponse<WarrantyTicketResponse> getTicket(@PathVariable Long id) {
        WarrantyTicket ticket = warrantyTicketService.getTicketDetail(id);
        return ApiResponse.ok(WarrantyTicketResponse.from(ticket));
    }

    @PostMapping({"/tickets/{id}/cancel", "/warranty-tickets/{id}/cancel"})
    public ApiResponse<Void> cancelTicket(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        warrantyTicketService.cancelTicket(id, userId);
        return ApiResponse.ok(null);
    }

    @GetMapping({"/requests", "/warranty-requests"})
    public ApiResponse<Page<WarrantyRequestResponse>> searchClaims(
            @RequestParam(required = false) String requestStatus,
            @RequestParam(required = false) String processingStatus,
            @RequestParam(required = false) WarrantyResult warrantyResult,
            @RequestParam(required = false) Boolean released,
            @RequestParam(required = false) Boolean productionReady,
            @RequestParam(required = false) Long orderId,
            @RequestParam(required = false) Long ticketId,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "requestedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Specification<WarrantyRequest> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (requestStatus != null && !requestStatus.isBlank()) {
                List<WarrantyRequestStatus> statusList = Arrays.stream(requestStatus.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(s -> {
                            try {
                                return WarrantyRequestStatus.valueOf(s);
                            } catch (IllegalArgumentException e) {
                                return null;
                            }
                        })
                        .filter(Objects::nonNull)
                        .toList();
                if (!statusList.isEmpty()) {
                    predicates.add(root.get("requestStatus").in(statusList));
                }
            }
            if (processingStatus != null && !processingStatus.isBlank()) {
                List<WarrantyProcessingStatus> procList = Arrays.stream(processingStatus.split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(s -> {
                            try {
                                return WarrantyProcessingStatus.valueOf(s);
                            } catch (IllegalArgumentException e) {
                                return null;
                            }
                        })
                        .filter(Objects::nonNull)
                        .toList();
                if (!procList.isEmpty()) {
                    predicates.add(root.get("processingStatus").in(procList));
                }
            }
            if (warrantyResult != null) {
                predicates.add(cb.equal(root.get("warrantyResult"), warrantyResult));
            }
            if (released != null) {
                if (Boolean.TRUE.equals(released)) {
                    predicates.add(cb.isNotNull(root.get("releasedAt")));
                } else {
                    predicates.add(cb.isNull(root.get("releasedAt")));
                }
            }
            if (Boolean.TRUE.equals(productionReady)) {
                predicates.add(cb.isNull(root.get("releasedAt")));
            }
            if (orderId != null) {
                predicates.add(cb.equal(root.get("orderItem").get("rxOrder").get("id"), orderId));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("requestCode")), pattern),
                        cb.like(cb.lower(root.get("orderItem").get("rxOrder").get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("orderItem").get("rxOrder").get("customerName")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Page<WarrantyRequestResponse> page = warrantyRequestService.searchRequests(spec, pageable)
                .map(WarrantyRequestResponse::from);
        return ApiResponse.ok(page);
    }

    @PostMapping({"/requests", "/warranty-requests"})
    public ApiResponse<WarrantyRequestResponse> submitClaim(@Valid @RequestBody SubmitWarrantyClaimRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        WarrantyRequest claim = warrantyRequestService.submitClaim(
                request.getOrderItemId(),
                request.getEye(),
                request.getDefectGroupId(),
                request.getDescription(),
                userId
        );
        return ApiResponse.ok(WarrantyRequestResponse.from(claim));
    }

    @PostMapping({"/requests/{id}/cs-accept", "/warranty-requests/{id}/accept"})
    public ApiResponse<WarrantyRequestResponse> csAcceptClaim(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        WarrantyRequest claim = warrantyRequestService.csAcceptClaim(id, userId);
        return ApiResponse.ok(WarrantyRequestResponse.from(claim));
    }

    @PostMapping({"/requests/{id}/cs-reject", "/warranty-requests/{id}/reject"})
    public ApiResponse<WarrantyRequestResponse> csRejectClaim(
            @PathVariable Long id,
            @Valid @RequestBody RejectClaimRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        WarrantyRequest claim = warrantyRequestService.csRejectClaim(id, request.getRejectReason(), userId);
        return ApiResponse.ok(WarrantyRequestResponse.from(claim));
    }

    @PostMapping({"/requests/{id}/qc-inspect", "/warranty-requests/{id}/qc-verification", "/warranty-requests/{id}/qc-verify"})
    public ApiResponse<WarrantyRequestResponse> qcInspectClaim(
            @PathVariable Long id,
            @Valid @RequestBody QcInspectClaimRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        Long qcEmployeeId = request.getQcEmployeeId() != null ? request.getQcEmployeeId() : userId;
        WarrantyRequest claim = warrantyRequestService.qcInspectClaim(
                id,
                request.getQcConclusion(),
                request.getFaultAttribution(),
                request.isAgreedWithLabLeader(),
                request.getResult(),
                qcEmployeeId
        );
        return ApiResponse.ok(WarrantyRequestResponse.from(claim));
    }

    @PostMapping({"/requests/{id}/approve-remake", "/warranty-requests/{id}/release"})
    public ApiResponse<WarrantyRequestResponse> approveRemake(
            @PathVariable Long id,
            @Valid @RequestBody ApproveWarrantyRemakeRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        String jobNo = request.getEffectiveJobNo();
        warrantyRequestService.approveWarrantyRemake(id, jobNo, userId);
        WarrantyRequest claim = warrantyRequestService.getRequestDetail(id);
        return ApiResponse.ok(WarrantyRequestResponse.from(claim));
    }

    @GetMapping({"/requests/{id}", "/warranty-requests/{id}"})
    public ApiResponse<WarrantyRequestResponse> getRequestDetail(@PathVariable Long id) {
        WarrantyRequest claim = warrantyRequestService.getRequestDetail(id);
        return ApiResponse.ok(WarrantyRequestResponse.from(claim));
    }
}
