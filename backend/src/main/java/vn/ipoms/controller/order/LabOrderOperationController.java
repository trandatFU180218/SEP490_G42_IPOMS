package vn.ipoms.controller.order;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.order.CannotProduceRequest;
import vn.ipoms.dto.request.order.RejectOrderRequest;
import vn.ipoms.dto.request.order.SetOrderStagesRequest;
import vn.ipoms.dto.request.order.TransitionStatusRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.dto.response.order.OrderStatusHistoryResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.util.AppConstants;

import java.util.List;
import java.util.Map;

@Tag(name = "Lab Order Operations", description = "Lab-side actions on RX orders: setup, release, stages, status changes")
@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
public class LabOrderOperationController {

    private final OrderStateMachineService orderStateMachineService;
    private final OrderOperationService orderOperationService;
    private final OrderQueryService orderQueryService;
    private final LabOrderService labOrderService;

    @Operation(summary = "Get the production setup of an order")
    @GetMapping("/{id}/production-setup")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionSetupResponse> getProductionSetup(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.getProductionSetup(id));
    }

    @Operation(summary = "Save the production setup of an order")
    @PutMapping("/{id}/production-setup")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionSetupResponse> saveProductionSetup(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        return ApiResponse.ok(labOrderService.saveProductionSetup(id, request, userId));
    }

    @Operation(summary = "Release an order to production")
    @PostMapping("/{id}/release")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> releaseToProduction(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        return ApiResponse.ok(labOrderService.releaseToProduction(id, request, currentUserId()));
    }

    @Operation(summary = "Mark an order as waiting for a blank")
    @PostMapping("/{id}/waiting-blank")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> recordWaitingBlank(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(labOrderService.recordWaitingBlank(id, body, currentUserId()));
    }

    @Operation(summary = "Cancel an order")
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> cancelOrder(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(labOrderService.cancelOrder(id, body, currentUserId()));
    }

    @Operation(summary = "Restore a cancelled order")
    @PostMapping("/{id}/restore")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> restoreOrder(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.restoreOrder(id, currentUserId()));
    }

    @Operation(summary = "Mark an order as ready for delivery")
    @PostMapping("/{id}/ready-to-delivery")
    @PreAuthorize("hasAnyRole('WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<PackingOrderResponse> readyToDelivery(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.readyToDelivery(id, currentUserId()));
    }

    @Operation(summary = "Set the production stages of an order")
    @PostMapping("/{id}/stages")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<OrderStageResponse>> setOrderStages(
            @PathVariable Long id,
            @Valid @RequestBody SetOrderStagesRequest request) {
        List<RxOrderStage> stages = orderOperationService.setOrderStages(id, request.getStageIds(), currentUserId());
        return ApiResponse.ok(stages.stream().map(OrderStageResponse::from).toList());
    }

    @Operation(summary = "Get the production stages of an order",
            description = "If no stages have been set yet, returns the suggested stages.")
    @GetMapping("/{id}/stages")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'ADMIN')")
    public ApiResponse<List<OrderStageResponse>> getOrderStages(@PathVariable Long id) {
        List<RxOrderStage> stages = orderOperationService.getOrderStages(id);
        if (stages.isEmpty()) {
            List<ProductionStage> suggested = orderOperationService.getSuggestedStages(id);
            return ApiResponse.ok(suggested.stream().map(OrderStageResponse::from).toList());
        }
        return ApiResponse.ok(stages.stream().map(OrderStageResponse::from).toList());
    }

    @Operation(summary = "Transition an order to another status")
    @PostMapping("/{id}/transition")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<OrderStatusHistoryResponse> transitionStatus(
            @PathVariable Long id,
            @Valid @RequestBody TransitionStatusRequest request) {
        OrderStatusHistory history = orderStateMachineService.transition(
                id,
                request.getTargetStatus(),
                request.getReason(),
                currentUserId()
        );
        return ApiResponse.ok(OrderStatusHistoryResponse.from(history));
    }

    @Operation(summary = "List valid next statuses of an order")
    @GetMapping("/{id}/valid-transitions")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'ADMIN')")
    public ApiResponse<List<OrderStatusCode>> getValidTransitions(@PathVariable Long id) {
        var order = orderQueryService.getOrderDetail(id);
        OrderStatusCode current = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
        return ApiResponse.ok(orderStateMachineService.getValidTransitions(current));
    }

    @Operation(summary = "List reason categories")
    @GetMapping("/reason-categories")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'CS', 'ADMIN')")
    public ApiResponse<List<ReasonCategory>> getReasonCategories() {
        return ApiResponse.ok(labOrderService.getReasonCategories());
    }

    @Operation(summary = "Report that an order cannot be produced")
    @PostMapping("/{id}/cannot-produce")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<CannotProduceReportResponse> reportCannotProduce(
            @PathVariable Long id,
            @Valid @RequestBody CannotProduceRequest request) {
        CannotProduceReport report = orderOperationService.reportCannotProduce(
                id,
                request.getOrderItemId(),
                request.getReasonCategoryId(),
                request.getExplanation(),
                request.getSuggestion(),
                currentUserId()
        );
        return ApiResponse.ok(CannotProduceReportResponse.from(report));
    }

    @Operation(summary = "List cannot-produce reports of an order")
    @GetMapping("/{id}/cannot-produce")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<CannotProduceReportResponse>> getCannotProduceReports(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.getCannotProduceReports(id));
    }

    @Operation(summary = "Reject an order")
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('CS', 'ADMIN')")
    public ApiResponse<Void> rejectOrder(
            @PathVariable Long id,
            @Valid @RequestBody RejectOrderRequest request) {
        orderOperationService.rejectOrder(id, request.getCloseReason(), currentUserId());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "Get the status history of an order")
    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'CS', 'ADMIN')")
    public ApiResponse<List<OrderStatusHistoryResponse>> getOrderHistory(@PathVariable Long id) {
        return ApiResponse.ok(orderQueryService.getOrderHistory(id));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));
    }
}
