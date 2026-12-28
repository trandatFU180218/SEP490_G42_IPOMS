package vn.ipoms.controller.warranty;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyTicketRequest;
import vn.ipoms.dto.request.warranty.DeclineChargeableWarrantyRequest;
import vn.ipoms.dto.request.warranty.DeleteWarrantyTicketRequest;
import vn.ipoms.dto.request.warranty.OldLensStatusRequest;
import vn.ipoms.dto.request.warranty.QcInspectClaimRequest;
import vn.ipoms.dto.request.warranty.RejectClaimRequest;
import vn.ipoms.dto.request.warranty.RequestPhysicalLensRequest;
import vn.ipoms.dto.request.warranty.UpdateWarrantyRequest;
import vn.ipoms.dto.request.warranty.WarrantyRequestFilter;
import vn.ipoms.dto.request.warranty.WarrantyTicketFilter;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketDetailResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRowResponse;
import vn.ipoms.service.warranty.WarrantyRequestService;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.util.AppConstants;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Tag(name = "Warranty", description = "Warranty tickets and warranty requests (claims). Most routes are also served under the `/api/v1/warranties` prefix, and several have legacy aliases.")
@RestController
@RequestMapping({AppConstants.API_V1 + "/warranties", AppConstants.API_V1})
@RequiredArgsConstructor
public class WarrantyController {

    private final WarrantyTicketService warrantyTicketService;
    private final WarrantyRequestService warrantyRequestService;

    @Operation(summary = "Search warranty tickets (paged)")
    @GetMapping({"/tickets", "/warranty-tickets"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<Page<WarrantyTicketRowResponse>> searchTickets(
            @Valid WarrantyTicketFilter filter,
            @PageableDefault(
                    size = AppConstants.DEFAULT_PAGE_SIZE,
                    sort = {"createdAt", "id"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(warrantyTicketService.searchTickets(filter, pageable));
    }

    @Operation(summary = "Create a warranty ticket for an order (by path)")
    @PostMapping("/rx-orders/{orderId}/warranty-tickets")
    @PreAuthorize("hasRole('CS')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<WarrantyTicketResponse> createManualTicket(@PathVariable Long orderId) {
        return ApiResponse.ok(warrantyTicketService.createManualWarrantyTicket(orderId));
    }

    @Operation(summary = "Create a warranty ticket (order ID in body)")
    @PostMapping({"/tickets", "/warranty-tickets"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyTicketResponse> createTicket(
            @Valid @RequestBody CreateWarrantyTicketRequest request) {
        return ApiResponse.ok(
                warrantyTicketService.createManualWarrantyTicket(request.getRxOrderId()));
    }

    @Operation(summary = "Get warranty ticket by ID")
    @GetMapping({"/tickets/{id}", "/warranty-tickets/{id}"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyTicketDetailResponse> getTicket(@PathVariable Long id) {
        return ApiResponse.ok(warrantyTicketService.getTicketDetail(id));
    }

    @Operation(summary = "Get the warranty ticket of an order")
    @GetMapping("/rx-orders/{orderId}/warranty-tickets")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyTicketDetailResponse> getTicketByOrder(@PathVariable Long orderId) {
        return ApiResponse.ok(warrantyTicketService.getTicketDetailByOrderId(orderId));
    }

    @Operation(summary = "Delete a warranty ticket")
    @DeleteMapping("/warranty-tickets/{id}")
    @PreAuthorize("hasRole('CS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTicket(
            @PathVariable Long id,
            @Valid @RequestBody DeleteWarrantyTicketRequest request) {
        warrantyTicketService.deleteTicket(id, request.reason());
    }

    @Operation(summary = "Search warranty requests (paged)")
    @GetMapping({"/requests", "/warranty-requests"})
    public ApiResponse<Page<WarrantyRequestResponse>> searchClaims(
            @Valid WarrantyRequestFilter filter,
            @PageableDefault(
                    size = AppConstants.DEFAULT_PAGE_SIZE,
                    sort = "requestedAt",
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(warrantyRequestService.searchRequests(filter, pageable));
    }

    @Operation(summary = "Submit a warranty request",
            description = "Multipart: JSON part `request` and file part `files`.")
    @PostMapping(
            value = {"/requests", "/warranty-requests"},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SALES', 'DEALER', 'BRANCH')")
    public ApiResponse<WarrantyRequestResponse> submitClaim(
            @Valid @RequestPart("request") CreateWarrantyRequest request,
            @RequestPart("files") List<MultipartFile> files) {
        return ApiResponse.ok(warrantyRequestService.submitClaim(request, files));
    }

    @Operation(summary = "Update a warranty request",
            description = "Multipart: JSON part `request` and optional file part `files`.")
    @PutMapping(
            value = "/warranty-requests/{id}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('CS', 'SALES', 'DEALER', 'BRANCH')")
    public ApiResponse<WarrantyRequestResponse> updateRequest(
            @PathVariable Long id,
            @Valid @RequestPart("request") UpdateWarrantyRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.ok(warrantyRequestService.updateRequest(
                id, request, files == null ? List.of() : files));
    }

    @Operation(summary = "Decline a chargeable warranty")
    @PostMapping("/warranty-requests/{id}/decline-chargeable")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> declineChargeableWarranty(
            @PathVariable Long id,
            @Valid @RequestBody DeclineChargeableWarrantyRequest request) {
        return ApiResponse.ok(warrantyRequestService.declineChargeableWarranty(id, request));
    }

    @Operation(summary = "Create the warranty order for a request")
    @PostMapping("/warranty-requests/{id}/warranty-order")
    @PreAuthorize("hasRole('CS')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmitRxOrderResponse> createWarrantyOrder(
            @PathVariable Long id,
            @Valid @RequestBody CreateWarrantyOrderRequest request) {
        return ApiResponse.ok(warrantyRequestService.createWarrantyOrder(id, request));
    }

    @Operation(summary = "Mark the old lens as sent back")
    @PostMapping("/warranty-requests/{id}/old-lens/sent-back")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> markOldLensSentBack(
            @PathVariable Long id,
            @RequestBody(required = false) OldLensStatusRequest request) {
        return ApiResponse.ok(warrantyRequestService.markOldLensSentBack(
                id, request == null ? null : request.version()));
    }

    @Operation(summary = "Mark the old lens as received")
    @PostMapping("/warranty-requests/{id}/old-lens/received")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> markOldLensReceived(
            @PathVariable Long id,
            @RequestBody(required = false) OldLensStatusRequest request) {
        return ApiResponse.ok(warrantyRequestService.markOldLensReceived(
                id, request == null ? null : request.version()));
    }

    @Operation(summary = "Request the physical lens for inspection")
    @PostMapping("/warranty-requests/{id}/request-physical-lens")
    @PreAuthorize("hasRole('QC')")
    public ApiResponse<WarrantyRequestResponse> requestPhysicalLens(
            @PathVariable Long id,
            @Valid @RequestBody RequestPhysicalLensRequest request) {
        return ApiResponse.ok(warrantyRequestService.requestPhysicalLens(id, request.getReason()));
    }

    @Operation(summary = "Accept a warranty request (CS)")
    @PostMapping({"/requests/{id}/cs-accept", "/warranty-requests/{id}/accept"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> csAcceptClaim(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.acceptClaim(id));
    }

    @Operation(summary = "Reject a warranty request (CS)")
    @PostMapping({"/requests/{id}/cs-reject", "/warranty-requests/{id}/reject"})
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<WarrantyRequestResponse> csRejectClaim(
            @PathVariable Long id,
            @Valid @RequestBody RejectClaimRequest request) {
        return ApiResponse.ok(warrantyRequestService.rejectClaim(id, request.getRejectReason()));
    }

    @Operation(summary = "Record the QC verification of a warranty request")
    @PostMapping({"/requests/{id}/qc-inspect",
            "/warranty-requests/{id}/qc-verification",
            "/warranty-requests/{id}/qc-verify"})
    @PreAuthorize("hasRole('QC')")
    public ApiResponse<WarrantyRequestResponse> qcInspectClaim(
            @PathVariable Long id,
            @Valid @RequestBody QcInspectClaimRequest request) {
        return ApiResponse.ok(warrantyRequestService.qcInspectClaim(id, request));
    }

    /**
     * UC-LL-12 (unified flow 03/12/2026): makes the free "-BH" order of an APPROVED_FREE request that has
     * no live one; the JOB, blank and stages are set on that order's Lab Setup. No body. Calling it again
     * returns the order already made.
     */
    @Operation(summary = "Create the free warranty order",
            description = "UC-LL-12. Creates the free `-BH` order for an `APPROVED_FREE` request that has no live one. No body. Calling it again returns the order already made.")
    @PostMapping("/warranty-requests/{id}/release")
    @PreAuthorize("hasRole('LAB_LEADER')")
    public ApiResponse<WarrantyRequestResponse> releaseFreeWarrantyOrder(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.createFreeWarrantyOrder(id));
    }

    @Operation(summary = "Cancel own warranty request")
    @PostMapping({"/requests/{id}/cancel", "/warranty-requests/{id}/cancel"})
    @PreAuthorize("hasAnyRole('SALES', 'DEALER', 'BRANCH')")
    public ApiResponse<WarrantyRequestResponse> cancelRequest(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.cancelOwnRequest(id));
    }

    @Operation(summary = "Get an evidence file of a warranty request")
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

    @Operation(summary = "Get warranty request by ID")
    @GetMapping({"/requests/{id}", "/warranty-requests/{id}"})
    public ApiResponse<WarrantyRequestResponse> getRequestDetail(@PathVariable Long id) {
        return ApiResponse.ok(warrantyRequestService.viewRequest(id));
    }
}
