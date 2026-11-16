package vn.ipoms.controller.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.order.OrderEyeResponse;
import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.dto.response.order.OrderStatusHistoryResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.dto.response.production.ProductionSetupItemResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.util.AppConstants;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping(AppConstants.API_V1 + "/rx-orders")
@RequiredArgsConstructor
public class LabOrderOperationController {

    private final OrderStateMachineService orderStateMachineService;
    private final OrderOperationService orderOperationService;
    private final OrderQueryService orderQueryService;
    private final ReasonCategoryRepository reasonCategoryRepository;
    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductionJobRepository productionJobRepository;
    private final ProductionJobService productionJobService;

    @GetMapping("/{id}/production-setup")
    public ApiResponse<ProductionSetupResponse> getProductionSetup(@PathVariable Long id) {
        RxOrder o = orderQueryService.getOrderDetail(id);
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(id);
        List<ProductionSetupItemResponse> setupItems = items.stream().map(item -> {
            List<OrderEyeResponse> eyeResponses = item.getEyes() != null ? item.getEyes().stream().map(eye -> OrderEyeResponse.builder()
                    .id(eye.getId())
                    .side(eye.getSide() != null ? eye.getSide().name() : null)
                    .sph(eye.getSph() != null ? eye.getSph().doubleValue() : null)
                    .cyl(eye.getCyl() != null ? eye.getCyl().doubleValue() : null)
                    .axis(eye.getAxis() != null ? eye.getAxis().doubleValue() : null)
                    .addPower(eye.getAddPower() != null ? eye.getAddPower().doubleValue() : null)
                    .pdFar(eye.getPdFar() != null ? eye.getPdFar().doubleValue() : null)
                    .pdNear(eye.getPdNear() != null ? eye.getPdNear().doubleValue() : null)
                    .decentration(eye.getDecentration() != null ? eye.getDecentration().doubleValue() : null)
                    .base(eye.getBase() != null ? eye.getBase().doubleValue() : null)
                    .dia(eye.getDia() != null ? eye.getDia().doubleValue() : null)
                    .prism(eye.getPrism() != null ? eye.getPrism().doubleValue() : null)
                    .quantity(item.getQuantity())
                    .build()).toList() : List.<OrderEyeResponse>of();

            Double reqBase = item.getEyes() != null && !item.getEyes().isEmpty() && item.getEyes().get(0).getBase() != null
                    ? item.getEyes().get(0).getBase().doubleValue() : 4.0;

            String refIndex = item.getLensProduct() != null && item.getLensProduct().getRefractiveIndex() != null &&
                    item.getLensProduct().getRefractiveIndex().getIndexValue() != null
                    ? item.getLensProduct().getRefractiveIndex().getIndexValue().toString() : "1.56";

            String coatingName = item.getLensProduct() != null && item.getLensProduct().getCoating() != null
                    ? item.getLensProduct().getCoating().getName() : null;

            boolean skipAr = item.getLensProduct() != null && item.getLensProduct().getCoating() != null &&
                    !item.getLensProduct().getCoating().isHasArCoat();

            return ProductionSetupItemResponse.builder()
                    .itemId(item.getId())
                    .lensId(item.getLensProduct() != null ? item.getLensProduct().getId() : 1L)
                    .lensName(item.getLensProduct() != null ? item.getLensProduct().getNameDaisy() : "Standard RX Lens")
                    .lensType("Single Vision")
                    .lensDesign("Spherical")
                    .refractiveIndex(refIndex)
                    .coatingName(coatingName)
                    .skipArCoat(skipAr)
                    .ultraThin(false)
                    .frameSize(null)
                    .requestedBase(reqBase)
                    .technicalLimit(8.0)
                    .eyes(eyeResponses)
                    .build();
        }).toList();

        ProductionSetupResponse resp = ProductionSetupResponse.builder()
                .orderId(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "RECEIVED")
                .customerName(o.getCustomerName())
                .dueDate(o.getExpectedDate())
                .note(o.getNote())
                .expectedBlankDate(null)
                .waitingBlankNote(null)
                .cannotProduce(null)
                .changeRequest(null)
                .items(setupItems)
                .draft(null)
                .build();
        return ApiResponse.ok(resp);
    }

    @PutMapping("/{id}/production-setup")
    public ApiResponse<ProductionSetupResponse> saveProductionSetup(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        return getProductionSetup(id);
    }

    @PostMapping("/{id}/release")
    public ApiResponse<RxOrderSummaryResponse> releaseToProduction(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        if (request.getItems() != null) {
            for (ProductionSetupItemDraftRequest draft : request.getItems()) {
                var activeJob = productionJobRepository.findByOrderItemIdAndJobActiveTrue(draft.getItemId());
                if (activeJob.isEmpty()) {
                    String jobNo = draft.getJobNumber() != null && !draft.getJobNumber().isBlank()
                            ? draft.getJobNumber() : "JOB-" + draft.getItemId();
                    List<Long> stageIds = draft.getStageIds() != null && !draft.getStageIds().isEmpty()
                            ? draft.getStageIds() : List.of(1L, 2L, 3L, 4L, 5L);
                    productionJobService.approveAndCreateJob(draft.getItemId(), jobNo, null, stageIds, userId);
                }
            }
        }
        orderStateMachineService.transition(id, OrderStatusCode.IN_PROCESS, "Released to production", userId);

        RxOrder o = orderQueryService.getOrderDetail(id);
        return ApiResponse.ok(RxOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "IN_PROCESS")
                .customerName(o.getCustomerName())
                .build());
    }

    @PostMapping("/{id}/waiting-blank")
    public ApiResponse<RxOrderSummaryResponse> recordWaitingBlank(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        String note = body != null && body.get("note") != null ? body.get("note").toString() : "Waiting for blank";
        orderStateMachineService.transition(id, OrderStatusCode.WAITING_BLANK, note, userId);

        RxOrder o = orderQueryService.getOrderDetail(id);
        return ApiResponse.ok(RxOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "WAITING_BLANK")
                .customerName(o.getCustomerName())
                .build());
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<RxOrderSummaryResponse> cancelOrder(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        String reason = body != null && body.get("reason") != null ? body.get("reason").toString() : "Cancelled by lab";
        orderStateMachineService.transition(id, OrderStatusCode.CANCELLED, reason, userId);

        RxOrder o = orderQueryService.getOrderDetail(id);
        return ApiResponse.ok(RxOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "CANCELLED")
                .customerName(o.getCustomerName())
                .build());
    }

    @PostMapping("/{id}/restore")
    public ApiResponse<RxOrderSummaryResponse> restoreOrder(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        orderStateMachineService.transition(id, OrderStatusCode.RECEIVED, "Restored order", userId);

        RxOrder o = orderQueryService.getOrderDetail(id);
        return ApiResponse.ok(RxOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "RECEIVED")
                .customerName(o.getCustomerName())
                .build());
    }

    @PostMapping("/{id}/ready-to-delivery")
    public ApiResponse<RxOrderSummaryResponse> readyToDelivery(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        orderStateMachineService.transition(id, OrderStatusCode.READY_TO_DELIVERY, "Packing completed, ready for delivery", userId);

        RxOrder o = orderQueryService.getOrderDetail(id);
        return ApiResponse.ok(RxOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "READY_TO_DELIVERY")
                .customerName(o.getCustomerName())
                .build());
    }

    @PostMapping("/{id}/stages")
    public ApiResponse<List<OrderStageResponse>> setOrderStages(
            @PathVariable Long id,
            @Valid @RequestBody SetOrderStagesRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        List<RxOrderStage> stages = orderOperationService.setOrderStages(id, request.getStageIds(), userId);
        List<OrderStageResponse> responses = stages.stream().map(OrderStageResponse::from).toList();
        return ApiResponse.ok(responses);
    }

    @GetMapping("/{id}/stages")
    public ApiResponse<List<OrderStageResponse>> getOrderStages(@PathVariable Long id) {
        List<RxOrderStage> stages = orderOperationService.getOrderStages(id);
        if (stages.isEmpty()) {
            List<ProductionStage> suggested = orderOperationService.getSuggestedStages(id);
            return ApiResponse.ok(suggested.stream().map(OrderStageResponse::from).toList());
        }
        return ApiResponse.ok(stages.stream().map(OrderStageResponse::from).toList());
    }

    @PostMapping("/{id}/transition")
    public ApiResponse<OrderStatusHistoryResponse> transitionStatus(
            @PathVariable Long id,
            @Valid @RequestBody TransitionStatusRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        OrderStatusHistory history = orderStateMachineService.transition(
                id,
                request.getTargetStatus(),
                request.getReason(),
                userId
        );
        return ApiResponse.ok(OrderStatusHistoryResponse.from(history));
    }

    @GetMapping("/{id}/valid-transitions")
    public ApiResponse<List<OrderStatusCode>> getValidTransitions(@PathVariable Long id) {
        var order = orderQueryService.getOrderDetail(id);
        OrderStatusCode current = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
        return ApiResponse.ok(orderStateMachineService.getValidTransitions(current));
    }

    @GetMapping("/reason-categories")
    public ApiResponse<List<ReasonCategory>> getReasonCategories() {
        return ApiResponse.ok(reasonCategoryRepository.findAllByOrderByIdAsc());
    }

    @PostMapping("/{id}/cannot-produce")
    public ApiResponse<CannotProduceReportResponse> reportCannotProduce(
            @PathVariable Long id,
            @Valid @RequestBody CannotProduceRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        CannotProduceReport report = orderOperationService.reportCannotProduce(
                id,
                request.getOrderItemId(),
                request.getReasonCategoryId(),
                request.getExplanation(),
                request.getSuggestion(),
                userId
        );
        return ApiResponse.ok(CannotProduceReportResponse.from(report));
    }

    @GetMapping("/{id}/cannot-produce")
    public ApiResponse<List<CannotProduceReportResponse>> getCannotProduceReports(@PathVariable Long id) {
        List<CannotProduceReport> reports = cannotProduceReportRepository.findByRxOrderId(id);
        List<CannotProduceReportResponse> responses = reports.stream()
                .map(CannotProduceReportResponse::from)
                .toList();
        return ApiResponse.ok(responses);
    }

    @PostMapping("/{id}/recall-request")
    public ApiResponse<RecallRequestResponse> submitRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody RecallRequestDto request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        RecallRequest recall = orderOperationService.submitRecallRequest(id, request.getReason(), userId);
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/recall-requests/{id}/decide")
    public ApiResponse<RecallRequestResponse> decideRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody DecideRecallRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        RecallRequest recall = orderOperationService.decideRecallRequest(id, request.isApproved(), userId);
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<Void> rejectOrder(
            @PathVariable Long id,
            @Valid @RequestBody RejectOrderRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        orderOperationService.rejectOrder(id, request.getCloseReason(), userId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/history")
    public ApiResponse<List<OrderStatusHistoryResponse>> getOrderHistory(@PathVariable Long id) {
        List<OrderStatusHistory> history = orderQueryService.getOrderHistory(id);
        List<OrderStatusHistoryResponse> responses = history.stream()
                .map(OrderStatusHistoryResponse::from)
                .collect(Collectors.toList());
        return ApiResponse.ok(responses);
    }
}
