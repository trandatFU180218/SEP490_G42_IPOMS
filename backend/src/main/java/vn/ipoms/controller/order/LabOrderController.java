package vn.ipoms.controller.order;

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
import vn.ipoms.util.AppConstants;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping(AppConstants.API_V1)
@RequiredArgsConstructor
public class LabOrderController {

    private final LabOrderService labOrderService;

    /**
     * Orders list for Lab Leader (UC-LL-01, UC-LL-02, UC-LL-10).
     * Strictly restricted to Lab production status boundaries (from RECEIVED onwards).
     * Carries no price, discount, or dealer debt.
     */
    @GetMapping("/lab-orders")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'DIRECTOR')")
    public ApiResponse<Page<LabOrderSummaryResponse>> getLabOrders(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String statusCodes,
            @RequestParam(required = false) Boolean onHold,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        List<String> statuses = (statusCodes != null && !statusCodes.isBlank())
                ? Arrays.stream(statusCodes.split(",")).map(String::trim).toList()
                : Collections.emptyList();
        return ApiResponse.ok(labOrderService.getLabOrders(keyword, statuses, onHold, pageable));
    }

    /**
     * Orders list for Worker at Packing station (UC-WK-05).
     * Restricted to IN_PROCESS orders and computes canMarkReady status.
     */
    @GetMapping("/packing-orders")
    @PreAuthorize("hasAnyRole('WORKER', 'LAB_LEADER', 'DIRECTOR')")
    public ApiResponse<Page<PackingOrderResponse>> getPackingOrders(
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(labOrderService.getPackingOrders(keyword, pageable));
    }
}
