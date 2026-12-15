package vn.ipoms.controller.finance;

import vn.ipoms.dto.request.finance.CancelPaymentRequest;
import java.math.BigDecimal;
import java.util.List;
import java.time.format.DateTimeFormatter;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.finance.ConfirmPaymentRequest;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.request.finance.RejectPaymentRequest;
import vn.ipoms.dto.response.finance.PaymentAllocationPreview;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;
import vn.ipoms.service.finance.PaymentRequestService;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;

@RestController
@RequestMapping(AppConstants.API_V1 + "/payment-requests")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('PAYMENT_VIEW')")
public class PaymentRequestController {
    private final PaymentRequestService service;

    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PaymentRequestCreatedResponse> createPaymentRequest(
            @Valid @RequestBody CreatePaymentRequest request) {
        return ApiResponse.ok(service.createPaymentRequest(request));
    }

    @PostMapping(value = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<PaymentRequestDetailResponse> submitEvidence(
            @PathVariable("id") Long id,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.ok(service.submitEvidence(id, files));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<PaymentRequestResponse> cancelPaymentRequest(
            @PathVariable Long id, @Valid @RequestBody CancelPaymentRequest request) {
        return ApiResponse.ok(service.cancelPaymentRequest(id, request));
    }

    @GetMapping
    public ApiResponse<PaymentRequestPageResponse> list(@Valid PaymentRequestFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "evidenceSubmittedAt",
                    direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(service.getRequests(filter, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<PaymentRequestResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(service.getRequest(id));
    }

    /** Receipt file (UC-AC-09): streamed after the same scope check as the detail; no public URL. */
    @GetMapping("/{id}/evidence/{fileId}")
    public ResponseEntity<Resource> evidence(@PathVariable Long id, @PathVariable Long fileId) {
        var file = service.loadEvidence(id, fileId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(file.content());
    }

    @GetMapping("/{id}/allocation-preview")
    @PreAuthorize("hasAuthority('PAYMENT_RECONCILE')")
    public ApiResponse<PaymentAllocationPreview> preview(@PathVariable Long id,
            @RequestParam BigDecimal actualAmount) {
        return ApiResponse.ok(service.preview(id, actualAmount));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('PAYMENT_RECONCILE')")
    public ApiResponse<PaymentRequestResponse> confirm(@PathVariable Long id,
            @Valid @RequestBody ConfirmPaymentRequest request) {
        return ApiResponse.ok(service.confirm(id, request));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('PAYMENT_RECONCILE')")
    public ApiResponse<PaymentRequestResponse> reject(@PathVariable Long id,
            @Valid @RequestBody RejectPaymentRequest request) {
        return ApiResponse.ok(service.reject(id, request));
    }

    @GetMapping(value = "/export",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @PreAuthorize("hasAuthority('PAYMENT_EXPORT')")
    public ResponseEntity<byte[]> export(@Valid PaymentRequestFilter filter) {
        String fileName = "IPOMS_Payments_" + DateTimeUtils.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + fileName)
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(service.export(filter));
    }
}
