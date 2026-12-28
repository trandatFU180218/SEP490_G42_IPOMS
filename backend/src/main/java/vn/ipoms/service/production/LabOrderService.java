package vn.ipoms.service.production;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.production.CancelOrderRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.request.production.WaitingBlankRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.order.ReasonCategory;

import java.util.List;
import java.util.Map;

public interface LabOrderService {

    /**
     * List orders for Lab Leader dashboard and review queue (UC-LL-01, UC-LL-02, UC-LL-10).
     * Automatically restricted to Lab production statuses (from RECEIVED onwards).
     */
    Page<LabOrderSummaryResponse> getLabOrders(
            String keyword,
            List<String> statusCodes,
            Boolean onHold,
            Pageable pageable);

    /**
     * Single Lab view summary of an RX order (used after Release, Waiting Blank, Cancel, Restore).
     */
    LabOrderSummaryResponse getLabOrderSummary(Long orderId);

    /**
     * List in-process orders for Worker Packing station (UC-WK-05).
     * Enforces IN_PROCESS status and computes canMarkReady based on active jobs completion.
     */
    Page<PackingOrderResponse> getPackingOrders(
            String keyword,
            Pageable pageable);

    /**
     * Get single packing order detail for Worker Packing station (UC-WK-05).
     */
    PackingOrderResponse getPackingOrder(Long orderId);

    ProductionSetupResponse getProductionSetup(Long orderId);

    ProductionSetupResponse saveProductionSetup(Long orderId, SaveProductionSetupRequest request, Long userId);

    LabOrderSummaryResponse releaseToProduction(Long orderId, SaveProductionSetupRequest request, Long userId);

    LabOrderSummaryResponse recordWaitingBlank(Long orderId, WaitingBlankRequest request, Long userId);

    LabOrderSummaryResponse cancelOrder(Long orderId, CancelOrderRequest request, Long userId);

    /** Backward-compatible overload for callers in other modules (e.g. warranty) passing a raw map. */
    default LabOrderSummaryResponse cancelOrder(Long orderId, Map<String, Object> body, Long userId) {
        String reason = body != null && body.get("reason") != null ? body.get("reason").toString() : null;
        String category = body != null && body.get("reasonCategory") != null ? body.get("reasonCategory").toString() : null;
        return cancelOrder(orderId, CancelOrderRequest.builder().reason(reason).reasonCategory(category).build(), userId);
    }

    PackingOrderResponse readyToDelivery(Long orderId, Long userId);

    List<ReasonCategory> getReasonCategories();

    List<CannotProduceReportResponse> getCannotProduceReports(Long orderId);
}
