package vn.ipoms.controller.warranty;

import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.warranty.ApproveWarrantyRemakeRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyTicketRequest;
import vn.ipoms.dto.request.warranty.DeleteWarrantyTicketRequest;
import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.dto.request.warranty.RejectClaimRequest;
import vn.ipoms.dto.request.warranty.RequestPhysicalLensRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyRequest;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.dto.request.warranty.UpdateWarrantyRequest;
import vn.ipoms.dto.response.production.ProductionJobResponse;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketDetailResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRowResponse;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.warranty.WarrantyTicketSpecifications;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.warranty.WarrantyRequestService;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.util.AppConstants;

import java.util.Arrays;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping({AppConstants.API_V1 + "/warranties", AppConstants.API_V1})
@RequiredArgsConstructor
public class WarrantyController {

    private final WarrantyTicketService warrantyTicketService;
    private final WarrantyRequestService warrantyRequestService;

    @GetMapping({"/tickets", "/warranty-tickets"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<Page<WarrantyTicketRowResponse>> searchTickets(
            @RequestParam(required = false) WarrantyTicketSource source,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validTo,
            @RequestParam(defaultValue = "false") boolean hasNew,
            @RequestParam(defaultValue = "false") boolean hasOngoing,
            @PageableDefault(
                    size = AppConstants.DEFAULT_PAGE_SIZE,
                    sort = {"createdAt", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        if ((createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo))
                || (validFrom != null && validTo != null && validFrom.isAfter(validTo))) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        var spec = WarrantyTicketSpecifications.match(
                source, keyword, createdFrom, createdTo, validFrom, validTo, hasNew, hasOngoing);
        return ApiResponse.ok(warrantyTicketService.searchTickets(spec, pageable));
    }

    @PostMapping("/rx-orders/{orderId}/warranty-tickets")
    @PreAuthorize("hasRole('CS')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WarrantyTicketResponse> createManualTicket(@PathVariable Long orderId) {
        return ApiResponse.ok(createManualTicketResponse(orderId));
    }

    @PostMapping({"/tickets", "/warranty-tickets"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyTicketResponse> createTicket(
            @Valid @RequestBody CreateWarrantyTicketRequest request) {
        return ApiResponse.ok(createManualTicketResponse(request.getRxOrderId()));
    }

    private WarrantyTicketResponse createManualTicketResponse(Long orderId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        return WarrantyTicketResponse.from(
                warrantyTicketService.createManualWarrantyTicket(orderId, userId));
    }

    @GetMapping({"/tickets/{id}", "/warranty-tickets/{id}"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyTicketDetailResponse> getTicket(@PathVariable Long id) {
        return ApiResponse.ok(warrantyTicketService.getTicketDetail(id));
    }

    @GetMapping("/rx-orders/{orderId}/warranty-tickets")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyTicketDetailResponse> getTicketByOrder(@PathVariable Long orderId) {
        return ApiResponse.ok(warrantyTicketService.getTicketDetailByOrderId(orderId));
    }

    @DeleteMapping("/warranty-tickets/{id}")
    @PreAuthorize("hasRole('CS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTicket(
            @PathVariable Long id,
            @Valid @RequestBody DeleteWarrantyTicketRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        warrantyTicketService.deleteTicket(id, userId, request.reason());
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
        return ApiResponse.ok(warrantyRequestService.searchRequests(spec, pageable));
    }

    @PostMapping(
            value = {"/requests", "/warranty-requests"},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SALES', 'DEALER', 'BRANCH')")
    public ApiResponse<WarrantyRequestResponse> submitClaim(
            @Valid @RequestPart("request") CreateWarrantyRequest request,
            @RequestPart("files") List<MultipartFile> files) {
        return ApiResponse.ok(warrantyRequestService.submitClaim(request, files));
    }

    @PutMapping(
            value = "/warranty-requests/{id}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> updateRequest(
            @PathVariable Long id,
            @Valid @RequestPart("request") UpdateWarrantyRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.ok(warrantyRequestService.updateRequest(
                id, request, files == null ? List.of() : files));
    }

    @PostMapping("/warranty-requests/{id}/warranty-order")
    @PreAuthorize("hasRole('CS')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmitRxOrderResponse> createWarrantyOrder(
            @PathVariable Long id,
            @Valid @RequestBody CreateWarrantyOrderRequest request) {
        return ApiResponse.ok(warrantyRequestService.createWarrantyOrder(id, request));
    }

    @PostMapping("/warranty-requests/{id}/old-lens/sent-back")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> markOldLensSentBack(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.markOldLensSentBack(id));
    }

    @PostMapping("/warranty-requests/{id}/old-lens/received")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> markOldLensReceived(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.markOldLensReceived(id));
    }

    @PostMapping("/warranty-requests/{id}/request-physical-lens")
    @PreAuthorize("hasRole('QC')")
    public ApiResponse<WarrantyRequestResponse> requestPhysicalLens(
            @PathVariable Long id,
            @Valid @RequestBody RequestPhysicalLensRequest request) {
        return ApiResponse.ok(warrantyRequestService.requestPhysicalLens(id, request.getReason()));
    }

    @PostMapping({"/requests/{id}/cs-accept", "/warranty-requests/{id}/accept"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> csAcceptClaim(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        warrantyRequestService.csAcceptClaim(id, userId);
        return ApiResponse.ok(warrantyRequestService.viewRequest(id));
    }

    @PostMapping({"/requests/{id}/cs-reject", "/warranty-requests/{id}/reject"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> csRejectClaim(
            @PathVariable Long id,
            @Valid @RequestBody RejectClaimRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        warrantyRequestService.csRejectClaim(id, request.getRejectReason(), userId);
        return ApiResponse.ok(warrantyRequestService.viewRequest(id));
    }

    @PostMapping({"/requests/{id}/qc-inspect", "/warranty-requests/{id}/qc-verification", "/warranty-requests/{id}/qc-verify"})
    @PreAuthorize("hasRole('QC')")
    public ApiResponse<WarrantyRequestResponse> qcInspectClaim(
            @PathVariable Long id,
            @Valid @RequestBody QcInspectClaimRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        Long qcEmployeeId = request.getQcEmployeeId() != null ? request.getQcEmployeeId() : userId;
        warrantyRequestService.qcInspectClaim(
                id,
                request.getQcConclusion(),
                request.getFaultAttribution(),
                request.isAgreedWithLabLeader(),
                request.getResult(),
                qcEmployeeId,
                request.getRejectReason()
        );
        return ApiResponse.ok(warrantyRequestService.viewRequest(id));
    }

    @PostMapping({"/requests/{id}/approve-remake", "/warranty-requests/{id}/release"})
    @PreAuthorize("hasRole('LAB_LEADER')")
    public ApiResponse<WarrantyRequestResponse> approveRemake(
            @PathVariable Long id,
            @Valid @RequestBody ApproveWarrantyRemakeRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        String jobNo = request.getEffectiveJobNo();
        warrantyRequestService.approveWarrantyRemake(id, jobNo, userId);
        return ApiResponse.ok(warrantyRequestService.viewRequest(id));
    }

    @PostMapping({"/requests/{id}/cancel", "/warranty-requests/{id}/cancel"})
    @PreAuthorize("hasAnyRole('SALES', 'DEALER', 'BRANCH')")
    public ApiResponse<WarrantyRequestResponse> cancelRequest(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.cancelOwnRequest(id));
    }

    @GetMapping("/warranty-requests/{requestId}/media/{attachmentId}")
    public ResponseEntity<Resource> getEvidence(
            @PathVariable Long requestId, @PathVariable Long attachmentId) {
        var file = warrantyRequestService.loadEvidence(requestId, attachmentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }

    @GetMapping({"/requests/{id}", "/warranty-requests/{id}"})
    public ApiResponse<WarrantyRequestResponse> getRequestDetail(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.viewRequest(id));
    }
}
