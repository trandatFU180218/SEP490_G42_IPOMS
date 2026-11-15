package vn.ipoms.controller.order;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.order.CannotProduceRequest;
import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.RecallRequestDto;
import vn.ipoms.dto.request.order.RejectOrderRequest;
import vn.ipoms.dto.request.order.SetOrderStagesRequest;
import vn.ipoms.dto.request.order.TransitionStatusRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.order.OrderEyeResponse;
import vn.ipoms.dto.response.order.OrderItemResponse;
import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.dto.response.order.OrderStatusHistoryResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.util.AppConstants;

import java.util.List;
import java.util.stream.Collectors;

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

    @GetMapping
    public ApiResponse<Page<RxOrderSummaryResponse>> getOrders(
            @RequestParam(required = false) String statusCode,
            @RequestParam(required = false) String keyword,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Specification<RxOrder> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            predicates.add(cb.isFalse(root.get("deleted")));
            if (statusCode != null && !statusCode.isBlank()) {
                predicates.add(cb.equal(root.get("orderStatus").get("code"), statusCode));
            }
            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("customerName")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };

        Page<RxOrderSummaryResponse> page = orderQueryService.searchOrders(spec, pageable)
                .map(o -> RxOrderSummaryResponse.builder()
                        .id(o.getId())
                        .orderCode(o.getOrderCode())
                        .createdAt(o.getCreatedAt())
                        .submittedAt(o.getSubmittedAt())
                        .dealerId(o.getDealer() != null ? o.getDealer().getId() : null)
                        .dealerCode(o.getDealer() != null ? o.getDealer().getDealerCode() : null)
                        .dealerName(o.getDealer() != null ? o.getDealer().getName() : null)
                        .branchId(o.getBranch() != null ? o.getBranch().getId() : null)
                        .branchName(o.getBranch() != null ? o.getBranch().getName() : null)
                        .customerName(o.getCustomerName())
                        .lwCode(o.getLwCode())
                        .retailTotal(o.getRetailTotal())
                        .total(o.getTotalAmount())
                        .build());
        return ApiResponse.ok(page);
    }

    @GetMapping("/{id}")
    public ApiResponse<RxOrderResponse> getOrderDetail(@PathVariable Long id) {
        RxOrder o = orderQueryService.getOrderDetail(id);
        List<RxOrderStage> orderStages = orderOperationService.getOrderStages(id);
        List<OrderStageResponse> stageResponses;
        if (orderStages.isEmpty()) {
            stageResponses = orderOperationService.getSuggestedStages(id).stream()
                    .map(OrderStageResponse::from)
                    .toList();
        } else {
            stageResponses = orderStages.stream()
                    .map(OrderStageResponse::from)
                    .toList();
        }

        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(id);
        List<OrderItemResponse> itemResponses = items.stream().map(item -> {
            var activeJob = productionJobRepository.findByOrderItemIdAndJobActiveTrue(item.getId());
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

            return OrderItemResponse.builder()
                    .id(item.getId())
                    .lensId(item.getLensProduct() != null ? item.getLensProduct().getId() : null)
                    .lensName(item.getLensProduct() != null ? item.getLensProduct().getNameDaisy() : null)
                    .unitPrice(item.getUnitPrice())
                    .lineTotal(item.getLineTotal())
                    .pairType(item.getPairType() != null ? item.getPairType().name() : null)
                    .quantity(item.getQuantity())
                    .coatingName(item.getLensProduct() != null && item.getLensProduct().getCoating() != null ? item.getLensProduct().getCoating().getName() : null)
                    .hasArCoat(item.getLensProduct() != null && item.getLensProduct().getCoating() != null && item.getLensProduct().getCoating().isHasArCoat())
                    .jobNo(activeJob.map(ProductionJob::getJobNo).orElse(null))
                    .jobId(activeJob.map(ProductionJob::getId).orElse(null))
                    .jobStatus(activeJob.map(j -> j.getStatus() != null ? j.getStatus().name() : null).orElse(null))
                    .eyes(eyeResponses)
                    .build();
        }).toList();

        RxOrderResponse resp = RxOrderResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .lwCode(o.getLwCode())
                .statusId(o.getOrderStatus() != null ? o.getOrderStatus().getId() : null)
                .statusName(o.getOrderStatus() != null ? o.getOrderStatus().getName() : null)
                .dealerId(o.getDealer() != null ? o.getDealer().getId() : null)
                .dealerCode(o.getDealer() != null ? o.getDealer().getDealerCode() : null)
                .dealerName(o.getDealer() != null ? o.getDealer().getName() : null)
                .dealerTaxCode(o.getDealer() != null ? o.getDealer().getTaxCode() : null)
                .branchId(o.getBranch() != null ? o.getBranch().getId() : null)
                .branchName(o.getBranch() != null ? o.getBranch().getName() : null)
                .salesId(o.getSalesEmployee() != null ? o.getSalesEmployee().getId() : null)
                .salesName(o.getSalesEmployee() != null ? o.getSalesEmployee().getFullName() : null)
                .customerName(o.getCustomerName())
                .storeStaffName(o.getStoreStaffName())
                .expectedDate(o.getExpectedDate())
                .note(o.getNote())
                .items(itemResponses)
                .stages(stageResponses)
                .retailTotal(o.getRetailTotal())
                .discountPercent(o.getDiscountPct())
                .discountAmount(o.getDiscountAmount())
                .total(o.getTotalAmount())
                .build();
        return ApiResponse.ok(resp);
    }

    @PostMapping("/{id}/stages")
    public ApiResponse<List<OrderStageResponse>> setOrderStages(
            @PathVariable Long id,
            @Valid @RequestBody SetOrderStagesRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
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
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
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
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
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
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        RecallRequest recall = orderOperationService.submitRecallRequest(id, request.getReason(), userId);
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/recall-requests/{id}/decide")
    public ApiResponse<RecallRequestResponse> decideRecallRequest(
            @PathVariable Long id,
            @Valid @RequestBody DecideRecallRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        RecallRequest recall = orderOperationService.decideRecallRequest(id, request.isApproved(), userId);
        return ApiResponse.ok(RecallRequestResponse.from(recall));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<Void> rejectOrder(
            @PathVariable Long id,
            @Valid @RequestBody RejectOrderRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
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
