package vn.ipoms.controller.finance;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.finance.CreatePaymentRequest;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.dto.response.finance.PaymentRequestCreatedResponse;
import vn.ipoms.dto.response.finance.PaymentRequestDetailResponse;
import vn.ipoms.dto.response.finance.PaymentRequestPageResponse;
import vn.ipoms.service.finance.PaymentRequestService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/payment-requests")
@RequiredArgsConstructor
public class PaymentRequestController {

    private final PaymentRequestService paymentRequestService;

    @GetMapping
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<PaymentRequestPageResponse> listForSales(
            @Valid @ModelAttribute PaymentRequestFilter filter,
            @PageableDefault(
                    size = AppConstants.DEFAULT_PAGE_SIZE,
                    sort = {"createdAt", "id"},
                    direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ApiResponse.ok(paymentRequestService.listForSales(filter, pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<PaymentRequestDetailResponse> getDetailForSales(
            @PathVariable("id") Long id) {
        return ApiResponse.ok(paymentRequestService.getDetailForSales(id));
    }

    @PostMapping(value = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('SALES')")
    public ApiResponse<PaymentRequestDetailResponse> submitEvidence(
            @PathVariable("id") Long id,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.ok(paymentRequestService.submitEvidence(id, files));
    }

    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PaymentRequestCreatedResponse> createPaymentRequest(
            @Valid @RequestBody CreatePaymentRequest request) {
        return ApiResponse.ok(paymentRequestService.createPaymentRequest(request));
    }
}
