package vn.ipoms.controller.delivery;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.delivery.CreateShipmentRequest;
import vn.ipoms.dto.request.delivery.DeliveryFailRequest;
import vn.ipoms.dto.request.delivery.DeliveryResultRequest;
import vn.ipoms.dto.request.delivery.DeliverySuccessRequest;
import vn.ipoms.dto.response.delivery.DeliveryResponse;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.delivery.DeliveryService;
import vn.ipoms.util.AppConstants;

import java.util.List;

@Tag(name = "Deliveries", description = "Shipments and delivery results")
@RestController
@RequestMapping(AppConstants.API_V1 + "/deliveries")
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryService deliveryService;

    @Operation(summary = "Search deliveries (paged)",
            description = "`keyword` matches shipment number, shipper name or waybill number (case-insensitive). `deliveryMethod` and `waybillNo` are exact matches.")
    @GetMapping
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<Page<DeliveryResponse>> searchDeliveries(
            @RequestParam(required = false) DeliveryStatus status,
            @RequestParam(required = false) String deliveryMethod,
            @RequestParam(required = false) String waybillNo,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "shippedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Specification<Delivery> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (deliveryMethod != null && !deliveryMethod.isBlank()) {
                predicates.add(cb.equal(root.get("deliveryMethod"), deliveryMethod));
            }
            if (waybillNo != null && !waybillNo.isBlank()) {
                predicates.add(cb.equal(root.get("waybillNo"), waybillNo));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("shipmentNo")), pattern),
                        cb.like(cb.lower(root.get("shipperName")), pattern),
                        cb.like(cb.lower(root.get("waybillNo")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Page<DeliveryResponse> page = deliveryService.searchDeliveries(spec, pageable)
                .map(DeliveryResponse::from);
        return ApiResponse.ok(page);
    }

    @Operation(summary = "Create a shipment")
    @PostMapping
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<DeliveryResponse> createShipment(@Valid @RequestBody CreateShipmentRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        Delivery delivery = deliveryService.createShipment(
                request.lines(),
                request.getDeliveryMethod(),
                request.getShipperName(),
                request.getWaybillNo(),
                userId
        );
        return ApiResponse.ok(DeliveryResponse.from(delivery));
    }

    @Operation(summary = "Record a delivery result",
            description = "Sets success or failure from the JSON body. See also `/success` (with proof files) and `/fail`.")
    @PostMapping("/{id}/result")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<DeliveryResponse> updateResult(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryResultRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        Delivery delivery = deliveryService.updateDeliveryResult(
                id,
                request.isSuccess(),
                request.getFailReason(),
                userId
        );
        return ApiResponse.ok(DeliveryResponse.from(delivery));
    }

    @Operation(summary = "Record a successful delivery with proof files",
            description = "Multipart: JSON part `request` and file part `files`.")
    @PostMapping(value = "/{id}/success", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<DeliveryResponse> recordSuccess(
            @PathVariable Long id,
            @Valid @RequestPart("request") DeliverySuccessRequest request,
            @RequestPart("files") List<MultipartFile> files) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        return ApiResponse.ok(DeliveryResponse.from(
                deliveryService.recordSuccess(id, request.deliveredAt(), files, userId)));
    }

    @Operation(summary = "Record a failed delivery with a reason")
    @PostMapping("/{id}/fail")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<DeliveryResponse> recordFailure(
            @PathVariable Long id,
            @Valid @RequestBody DeliveryFailRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        return ApiResponse.ok(DeliveryResponse.from(
                deliveryService.recordFailure(id, request.reason(), userId)));
    }

    @Operation(summary = "Get delivery by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<DeliveryResponse> getDeliveryDetail(@PathVariable Long id) {
        Delivery delivery = deliveryService.getDeliveryDetail(id);
        return ApiResponse.ok(DeliveryResponse.from(delivery));
    }
}
