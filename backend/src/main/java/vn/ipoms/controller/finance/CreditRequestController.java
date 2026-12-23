package vn.ipoms.controller.finance;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

@Tag(name = "Credit Requests", description = "Dealer credit limit requests")
@RestController
@RequestMapping(AppConstants.API_V1 + "/credit-requests")
@RequiredArgsConstructor
public class CreditRequestController {
    private final CreditRequestService service;

    @Operation(summary = "Create a credit limit request")
    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CreditRequestResponse> createCreditLimitRequest(@Valid @RequestBody CreateCreditLimitRequest request) {
        return ApiResponse.ok(service.createCreditLimitRequest(request));
    }

    /** Permission Matrix "Credit request | View" (Sales, Accountant, Director); the service applies the Sales scope. */
    @Operation(summary = "List credit requests (paged, filterable)")
    @GetMapping
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_VIEW')")
    public ApiResponse<CreditRequestPageResponse> list(
            @Valid CreditRequestFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "requestedAt",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(service.getRequests(filter, pageable));
    }

    @Operation(summary = "Get credit request by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_VIEW')")
    public ApiResponse<CreditRequestResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getRequest(id));
    }

    /** Attachment of the request (UC-AC-06): streamed after the same scope check as the detail; no public URL. */
    @Operation(summary = "Get an attachment of a credit request",
            description = "Streams the file inline after the same data-scope check as the detail endpoint.")
    @GetMapping("/{id}/attachments/{fileId}")
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_VIEW')")
    public ResponseEntity<Resource> attachment(@PathVariable Long id, @PathVariable Long fileId) {
        var file = service.loadAttachment(id, fileId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(file.content());
    }

    @Operation(summary = "Approve a credit request")
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_REVIEW')")
    public ApiResponse<CreditRequestResponse> approve(@PathVariable Long id,
            @Valid @RequestBody ApproveCreditRequest request) {
        return ApiResponse.ok(service.approve(id, request));
    }

    @Operation(summary = "Reject a credit request")
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('CREDIT_REQUEST_REVIEW')")
    public ApiResponse<CreditRequestResponse> reject(@PathVariable Long id,
            @Valid @RequestBody RejectRequest request) {
        return ApiResponse.ok(service.reject(id, request));
    }
}
