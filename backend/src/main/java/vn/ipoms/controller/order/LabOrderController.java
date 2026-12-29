package vn.ipoms.controller.order;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.util.AppConstants;

import java.util.List;

@Tag(name = "Lab Order Queues", description = "Order queues for the lab and for packing")
@RestController
@RequestMapping(AppConstants.API_V1)
@RequiredArgsConstructor
public class LabOrderController {

    private final LabOrderService labOrderService;

    @Operation(summary = "List lab orders (paged)",
            description = "`statusCodes` is a comma-separated list of order status codes.")
    @GetMapping("/lab-orders")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'DIRECTOR')")
    public ApiResponse<Page<LabOrderSummaryResponse>> getLabOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) List<String> statusCodes,
            @RequestParam(required = false) Boolean onHold,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(labOrderService.getLabOrders(
                keyword, statusCodes, onHold, ProductionPageHelper.clamp(pageable)));
    }

    @Operation(summary = "List orders in the packing queue (paged)")
    @GetMapping("/packing-orders")
    @PreAuthorize("hasAnyRole('WORKER', 'LAB_LEADER', 'DIRECTOR')")
    public ApiResponse<Page<PackingOrderResponse>> getPackingOrders(
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(labOrderService.getPackingOrders(keyword, ProductionPageHelper.clamp(pageable)));
    }
}
