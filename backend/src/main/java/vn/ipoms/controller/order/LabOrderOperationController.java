package vn.ipoms.controller.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RxOrderRepository;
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
    private final OrderEyeRepository orderEyeRepository;
    private final RxOrderRepository rxOrderRepository;
    private final ProductionJobRepository productionJobRepository;
    private final ProductionJobService productionJobService;
    private final ObjectMapper objectMapper;

    @GetMapping("/{id}/production-setup")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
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
                    .prismBaseIn(eye.getPrismBaseIn() != null ? eye.getPrismBaseIn().doubleValue() : null)
                    .prismBaseOut(eye.getPrismBaseOut() != null ? eye.getPrismBaseOut().doubleValue() : null)
                    .prismBaseUp(eye.getPrismBaseUp() != null ? eye.getPrismBaseUp().doubleValue() : null)
                    .prismBaseDown(eye.getPrismBaseDown() != null ? eye.getPrismBaseDown().doubleValue() : null)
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

        Object draftObj = null;
        if (o.getSetupDraft() != null && !o.getSetupDraft().isBlank()) {
            try {
                draftObj = objectMapper.readValue(o.getSetupDraft(), Object.class);
            } catch (Exception e) {
                log.warn("Failed to parse setup draft JSON for order {}: {}", id, e.getMessage());
            }
        }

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
                .draft(draftObj)
                .build();
        return ApiResponse.ok(resp);
    }

    @PutMapping("/{id}/production-setup")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<ProductionSetupResponse> saveProductionSetup(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(1L);
        RxOrder o = rxOrderRepository.findById(id)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        if (request.getStageIds() != null && !request.getStageIds().isEmpty()) {
            orderOperationService.setOrderStages(id, request.getStageIds(), userId);
        }

        if (request.getItems() != null) {
            for (ProductionSetupItemDraftRequest itemDraft : request.getItems()) {
                if (itemDraft.getItemId() != null) {
                    List<OrderEye> eyes = orderEyeRepository.findByOrderItemId(itemDraft.getItemId());
                    for (OrderEye eye : eyes) {
                        if (itemDraft.getBase() != null) {
                            eye.setBase(java.math.BigDecimal.valueOf(itemDraft.getBase()));
                        }
                        if (itemDraft.getDia() != null) {
                            eye.setDia(itemDraft.getDia().intValue());
                        }
                        orderEyeRepository.save(eye);
                    }
                }
            }
        }

        try {
            Map<String, Object> draftMap = new java.util.HashMap<>();
            draftMap.put("stageIds", request.getStageIds());
            draftMap.put("items", request.getItems());
            draftMap.put("savedAt", java.time.LocalDateTime.now().toString());
            draftMap.put("savedBy", SecurityUtils.getCurrentUsername().orElse("Lab Leader"));
            o.setSetupDraft(objectMapper.writeValueAsString(draftMap));
            rxOrderRepository.save(o);
        } catch (Exception e) {
            log.warn("Failed to serialize setup draft: {}", e.getMessage());
        }

        return getProductionSetup(id);
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<RxOrderSummaryResponse> releaseToProduction(
            @PathVariable Long id,
            @RequestBody SaveProductionSetupRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        List<Long> orderStageIds = request.getStageIds();
        if (orderStageIds != null && !orderStageIds.isEmpty()) {
            orderOperationService.setOrderStages(id, orderStageIds, userId);
        } else {
            List<RxOrderStage> currentStages = orderOperationService.getOrderStages(id);
            if (!currentStages.isEmpty()) {
                orderStageIds = currentStages.stream().map(s -> s.getStage().getId()).toList();
            } else {
                orderStageIds = List.of(1L, 2L, 3L, 4L, 5L);
            }
        }

        if (request.getItems() != null) {
            for (ProductionSetupItemDraftRequest draft : request.getItems()) {
                if (draft.getItemId() != null) {
                    List<OrderEye> eyes = orderEyeRepository.findByOrderItemId(draft.getItemId());
                    for (OrderEye eye : eyes) {
                        if (draft.getBase() != null) {
                            eye.setBase(java.math.BigDecimal.valueOf(draft.getBase()));
                        }
                        if (draft.getDia() != null) {
                            eye.setDia(draft.getDia().intValue());
                        }
                        orderEyeRepository.save(eye);
                    }
                }

                var activeJob = productionJobRepository.findByOrderItemIdAndJobActiveTrue(draft.getItemId());
                if (activeJob.isEmpty()) {
                    String jobNo = draft.getJobNumber() != null && !draft.getJobNumber().isBlank()
                            ? draft.getJobNumber() : "JOB-" + draft.getItemId();
                    productionJobService.approveAndCreateJob(draft.getItemId(), jobNo, null, orderStageIds, userId);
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
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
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
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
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
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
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
    @PreAuthorize("hasAnyRole('WORKER', 'LAB_LEADER', 'ADMIN')")
    public ApiResponse<RxOrderSummaryResponse> readyToDelivery(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        RxOrder o = orderQueryService.getOrderDetail(id);
        if (o.getOrderStatus() == null || !OrderStatusCode.IN_PROCESS.name().equalsIgnoreCase(o.getOrderStatus().getCode())) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Đơn hàng phải ở trạng thái Đang sản xuất (IN_PROCESS) mới có thể chuyển sang sẵn sàng giao hàng");
        }

        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(id);
        for (OrderItem item : items) {
            var activeJobOpt = productionJobRepository.findByOrderItemIdAndJobActiveTrue(item.getId());
            if (activeJobOpt.isPresent()) {
                ProductionJob job = activeJobOpt.get();
                if (job.getStatus() != ProductionJobStatus.COMPLETED) {
                    throw new AppException(ErrorCode.BAD_REQUEST, "Tất cả JOB của đơn hàng phải hoàn tất trước khi sẵn sàng giao hàng");
                }
            }
        }

        orderStateMachineService.transition(id, OrderStatusCode.READY_TO_DELIVERY, "Packing completed, ready for delivery", userId);

        o = orderQueryService.getOrderDetail(id);
        return ApiResponse.ok(RxOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "READY_TO_DELIVERY")
                .customerName(o.getCustomerName())
                .build());
    }

    @PostMapping("/{id}/stages")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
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
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'ADMIN')")
    public ApiResponse<List<OrderStatusCode>> getValidTransitions(@PathVariable Long id) {
        var order = orderQueryService.getOrderDetail(id);
        OrderStatusCode current = OrderStatusCode.valueOf(order.getOrderStatus().getCode());
        return ApiResponse.ok(orderStateMachineService.getValidTransitions(current));
    }

    @GetMapping("/reason-categories")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'CS', 'ADMIN')")
    public ApiResponse<List<ReasonCategory>> getReasonCategories() {
        return ApiResponse.ok(reasonCategoryRepository.findAllByOrderByIdAsc());
    }

    @PostMapping("/{id}/cannot-produce")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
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
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<List<CannotProduceReportResponse>> getCannotProduceReports(@PathVariable Long id) {
        List<CannotProduceReport> reports = cannotProduceReportRepository.findByRxOrderId(id);
        List<CannotProduceReportResponse> responses = reports.stream()
                .map(CannotProduceReportResponse::from)
                .toList();
        return ApiResponse.ok(responses);
    }

    @PostMapping("/{id}/recall-request")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'CS', 'ADMIN')")
    public ApiResponse<RecallRequestResponse> submitRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody RecallRequestDto request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        RecallRequest recall = orderOperationService.submitRecallRequest(id, request.getReason(), userId);
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/recall-requests/{id}/decide")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'CS', 'ADMIN')")
    public ApiResponse<RecallRequestResponse> decideRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody DecideRecallRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        RecallRequest recall = orderOperationService.decideRecallRequest(id, request.isApproved(), userId);
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
    public ApiResponse<Void> rejectOrder(
            @PathVariable Long id,
            @Valid @RequestBody RejectOrderRequest request) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED, "User not authenticated"));

        orderOperationService.rejectOrder(id, request.getCloseReason(), userId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'WORKER', 'QC', 'CS', 'ADMIN')")
    public ApiResponse<List<OrderStatusHistoryResponse>> getOrderHistory(@PathVariable Long id) {
        List<OrderStatusHistory> history = orderQueryService.getOrderHistory(id);
        List<OrderStatusHistoryResponse> responses = history.stream()
                .map(OrderStatusHistoryResponse::from)
                .collect(Collectors.toList());
        return ApiResponse.ok(responses);
    }
}
