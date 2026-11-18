package vn.ipoms.controller.order;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.core.io.Resource;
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
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.order.RxOrderFilter;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.order.OrderPhotoResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.AppConstants;

/** RX orders (UC-DE-01). Data scope and the rules of each role are applied in RxOrderService. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES')")
public class RxOrderController {

    private final RxOrderService rxOrderService;

    /**
     * Order list for commercial and office roles (UC-DE-04); Lab, QC and Worker use their own
     * endpoints. The data scope and the price columns follow the caller's role (GBR-CM-23,
     * GBR-CM-08). Default view: newest first, 20 rows per page.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS', 'ACCOUNTANT', 'DIRECTOR')")
    public ApiResponse<PageResponse<RxOrderSummaryResponse>> getOrders(
            @Valid RxOrderFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ApiResponse.ok(rxOrderService.searchOrders(filter, pageable));
    }

    /**
     * Order detail for commercial and office roles (UC-DE-02); Lab, QC and Worker use their own
     * endpoints. Out of scope or a draft of someone else is 404 (MSG-CM-24). Deliveries and
     * recall requests come from their own endpoints.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS', 'ACCOUNTANT', 'DIRECTOR')")
    public ApiResponse<RxOrderResponse> getOrder(@PathVariable Long id) {
        return ApiResponse.ok(rxOrderService.getOrder(id));
    }

    /** Saves and submits a new order in one call; 422 when a confirmation is still required. */
    @PostMapping("/submit")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmitRxOrderResponse> submit(@Valid @RequestBody SubmitRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.submit(request));
    }

    /** Saves a new draft; no order code yet (MSG-CM-25). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmitRxOrderResponse> createDraft(@Valid @RequestBody SaveRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.createDraft(request));
    }

    /** Replaces the whole content of a draft. */
    @PutMapping("/{id}")
    public ApiResponse<SubmitRxOrderResponse> updateDraft(@PathVariable Long id,
                                                          @Valid @RequestBody SaveRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.updateDraft(id, request));
    }

    /** Saves the content into the draft and submits it; 422 when a confirmation is still required. */
    @PostMapping("/{id}/submit")
    public ApiResponse<SubmitRxOrderResponse> submitDraft(@PathVariable Long id,
                                                          @Valid @RequestBody SubmitRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.submitDraft(id, request));
    }

    /** Soft-deletes a draft. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDraft(@PathVariable Long id) {
        rxOrderService.deleteDraft(id);
    }

    /** Adds product photos to a draft (multipart, field "photos", images only, 10 MB each). */
    @PostMapping(value = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<List<OrderPhotoResponse>> addPhotos(@PathVariable Long id,
                                                           @RequestPart("photos") List<MultipartFile> photos) {
        return ApiResponse.ok(rxOrderService.addPhotos(id, photos));
    }

    /** Removes one photo of a draft. */
    @DeleteMapping("/{id}/photos/{photoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePhoto(@PathVariable Long id, @PathVariable Long photoId) {
        rxOrderService.deletePhoto(id, photoId);
    }

    /** File of one photo, shown inline; same roles and data scope as the order detail. */
    @GetMapping("/{id}/photos/{photoId}")
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS', 'ACCOUNTANT', 'DIRECTOR')")
    public ResponseEntity<Resource> getPhoto(@PathVariable Long id, @PathVariable Long photoId) {
        OrderPhotoFile photo = rxOrderService.getPhoto(id, photoId);
        MediaType type = photo.mimeType() != null
                ? MediaType.parseMediaType(photo.mimeType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(photo.fileName(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(photo.resource());
    }
}
