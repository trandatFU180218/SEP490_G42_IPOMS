package vn.ipoms.controller.order;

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
import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.RecallRequestDto;
import vn.ipoms.dto.request.order.RejectOrderRequest;
import vn.ipoms.dto.request.order.SetOrderStagesRequest;
import vn.ipoms.dto.request.order.TransitionStatusRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.dto.response.order.OrderStatusHistoryResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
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
import java.util.stream.Collectors;

@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
public class LabOrderOperationController {

    private final OrderStateMachineService orderStateMachineService;
    private final OrderOperationService orderOperationService;
    private final OrderQueryService orderQueryService;
    private final LabOrderService labOrderService;

    @GetMapping("/{id}/production-setup")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionSetupResponse> getProductionSetup(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.getProductionSetup(id));
    }

    @PutMapping("/{id}/production-setup")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionSetupResponse> saveProductionSetup(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        return ApiResponse.ok(labOrderService.saveProductionSetup(id, request, userId));
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> releaseToProduction(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        return ApiResponse.ok(labOrderService.releaseToProduction(id, request, currentUserId()));
    }

    @PostMapping("/{id}/waiting-blank")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> recordWaitingBlank(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(labOrderService.recordWaitingBlank(id, body, currentUserId()));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> cancelOrder(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(labOrderService.cancelOrder(id, body, currentUserId()));
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<LabOrderSummaryResponse> restoreOrder(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.restoreOrder(id, currentUserId()));
    }

    @PostMapping("/{id}/ready-to-delivery")
    @PreAuthorize("hasAnyRole('WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<PackingOrderResponse> readyToDelivery(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.readyToDelivery(id, currentUserId()));
    }

    @PostMapping("/{id}/stages")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<OrderStageResponse>> setOrderStages(
            @PathVariable Long id,
            @Valid @RequestBody SetOrderStagesRequest request) {
        List<RxOrderStage> stages = orderOperationService.setOrderStages(id, request.getStageIds(), currentUserId());
        return ApiResponse.ok(stages.stream().map(OrderStageResponse::from).toList());
    }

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

    @GetMapping("/{id}/valid-transitions")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'ADMIN')")
    public ApiResponse<List<OrderStatusCode>> getValidTransitions(@PathVariable Long id) {
        var order = orderQueryService.getOrderDetail(id);
        OrderStatusCode current = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
        return ApiResponse.ok(orderStateMachineService.getValidTransitions(current));
    }

    @GetMapping("/reason-categories")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'CS', 'ADMIN')")
    public ApiResponse<List<ReasonCategory>> getReasonCategories() {
        return ApiResponse.ok(labOrderService.getReasonCategories());
    }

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

    @GetMapping("/{id}/cannot-produce")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<CannotProduceReportResponse>> getCannotProduceReports(@PathVariable Long id) {
        return ApiResponse.ok(labOrderService.getCannotProduceReports(id));
    }

    @PostMapping("/{id}/recall-request")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'CS', 'ADMIN')")
    public ApiResponse<RecallRequestResponse> submitRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody RecallRequestDto request) {
        RecallRequest recall = orderOperationService.submitRecallRequest(id, request.getReason(), currentUserId());
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/recall-requests/{id}/decide")
    @PreAuthorize("hasRole('CS')")
    public ApiResponse<RecallRequestResponse> decideRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody DecideRecallRequest request) {
        RecallRequest recall = orderOperationService.decideRecallRequest(
                id, request.getApproved(), request.getNote(), currentUserId());
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('CS', 'ADMIN')")
    public ApiResponse<Void> rejectOrder(
            @PathVariable Long id,
            @Valid @RequestBody RejectOrderRequest request) {
        orderOperationService.rejectOrder(id, request.getCloseReason(), currentUserId());
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'CS', 'ADMIN')")
    public ApiResponse<List<OrderStatusHistoryResponse>> getOrderHistory(@PathVariable Long id) {
        List<OrderStatusHistory> history = orderQueryService.getOrderHistory(id);
        return ApiResponse.ok(history.stream().map(OrderStatusHistoryResponse::from).collect(Collectors.toList()));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));
    }
}
