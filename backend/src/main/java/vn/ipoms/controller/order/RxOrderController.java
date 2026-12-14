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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.order.RxOrderFilter;
import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.RecallRequestDto;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;
import vn.ipoms.dto.request.order.ReturnRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.request.order.WithdrawRxOrderRequest;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;
import java.time.format.DateTimeFormatter;

/** RX orders (UC-DE-01). Data scope and the rules of each role are applied in RxOrderService. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES')")
public class RxOrderController {

    private final RxOrderService rxOrderService;

    @GetMapping
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS', 'ACCOUNTANT', 'DIRECTOR')")
    public ApiResponse<PageResponse<RxOrderSummaryResponse>> getOrders(
            @Valid RxOrderFilter filter,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "submittedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ApiResponse.ok(rxOrderService.searchOrders(filter, pageable));
    }

    @GetMapping(value = "/export",
            produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    @PreAuthorize("hasAnyRole('CS', 'SALES')")
    public ResponseEntity<byte[]> exportOrders(@Valid RxOrderFilter filter, Sort sort) {
        byte[] file = rxOrderService.exportOrders(filter, sort);
        String fileName = "IPOMS_Orders_"
                + DateTimeUtils.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
                + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(file);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS', 'ACCOUNTANT', 'DIRECTOR', 'LAB_LEADER', 'QC')")
    public ApiResponse<RxOrderResponse> getOrder(@PathVariable Long id) {
        return ApiResponse.ok(rxOrderService.getOrder(id));
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<RxOrderResponse> receiveOrder(@PathVariable("id") Long id) {
        return ApiResponse.ok(rxOrderService.receiveOrder(id));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<RxOrderResponse> returnOrder(
            @PathVariable("id") Long id,
            @Valid @RequestBody ReturnRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.returnOrder(id, request.reason()));
    }

    @PostMapping("/{id}/recall-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RecallRequestResponse> requestRecall(
            @PathVariable Long id,
            @Valid @RequestBody RecallRequestDto request) {
        return ApiResponse.ok(rxOrderService.requestRecall(id, request.getReason()));
    }

    @PostMapping("/recall-requests/{id}/decide")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<RecallRequestResponse> decideRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody DecideRecallRequest request) {
        return ApiResponse.ok(rxOrderService.decideRecallRequest(id, request));
    }

    @PostMapping(value = "/{id}/resubmit", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<RxOrderResponse> resubmitReturnedOrder(
            @PathVariable Long id,
            @Valid @RequestBody ResubmitRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.resubmitReturnedOrder(id, request));
    }

    /** UC-DE-13 step 3.2: Dealer, Branch or Sales withdraws a returned order instead of resubmitting it. */
    @PostMapping("/{id}/withdraw")
    public ApiResponse<RxOrderResponse> withdrawReturnedOrder(
            @PathVariable Long id,
            @Valid @RequestBody WithdrawRxOrderRequest request) {
        return ApiResponse.ok(rxOrderService.withdrawReturnedOrder(id, request));
    }

    @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmitRxOrderResponse> submit(
            @Valid @RequestPart("order") SubmitRxOrderRequest request,
            @RequestPart(value = "photos", required = false) List<MultipartFile> photos) {
        return ApiResponse.ok(rxOrderService.submit(request, photos));
    }

    /** File of one photo, shown inline; same roles and data scope as the order detail. */
    @GetMapping("/{id}/photos/{photoId}")
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS', 'ACCOUNTANT', 'DIRECTOR', 'LAB_LEADER', 'QC', 'ADMIN')")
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

    @GetMapping("/{id}/deliveries/{deliveryId}/photos/{photoId}")
    @PreAuthorize("hasAnyRole('DEALER', 'BRANCH', 'SALES', 'CS')")
    public ResponseEntity<Resource> getDeliveryProofPhoto(
            @PathVariable Long id,
            @PathVariable Long deliveryId,
            @PathVariable Long photoId) {
        OrderPhotoFile photo = rxOrderService.getDeliveryProofPhoto(id, deliveryId, photoId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.mimeType()))
                .body(photo.resource());
    }
}
