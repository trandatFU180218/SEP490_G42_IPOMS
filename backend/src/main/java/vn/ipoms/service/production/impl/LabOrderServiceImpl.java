package vn.ipoms.service.production.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.production.CancelOrderRequest;
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
import vn.ipoms.dto.request.production.WaitingBlankRequest;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupItemResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.ReasonCategory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderEyeRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.ReasonCategoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.production.mapper.LabOrderResponseMapper;
import vn.ipoms.service.production.validator.LabOrderValidator;
import vn.ipoms.service.warranty.WarrantyJobReusePolicy;
import vn.ipoms.util.DateTimeUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class LabOrderServiceImpl implements LabOrderService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DIA_MAX_DEFAULT = 70;

    private static final Set<String> LAB_PRODUCTION_STATUSES = Set.of(
            "RECEIVED",
            "WAITING_BLANK",
            "READY_FOR_PRODUCTION",
            "IN_PROCESS",
            "READY_TO_DELIVERY",
            "ON_DELIVERING",
            "SUCCESS_DELIVERY",
            "FAIL_DELIVERY",
            "WARRANTY_IN_PROGRESS",
            "CANCELLED");

    private final RxOrderRepository rxOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderEyeRepository orderEyeRepository;
    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final RecallRequestRepository recallRequestRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final ReasonCategoryRepository reasonCategoryRepository;
    private final ProductionJobRepository productionJobRepository;
    private final ProductionStageRepository productionStageRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final JobLensRepository jobLensRepository;
    private final BlankRepository blankRepository;
    private final TechnicalLimitRepository technicalLimitRepository;
    private final AttachmentRepository attachmentRepository;
    private final SystemParameterRepository systemParameterRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final OrderStateMachineService orderStateMachineService;
    private final OrderOperationService orderOperationService;
    private final OrderQueryService orderQueryService;
    private final ProductionJobService productionJobService;
    private final ObjectMapper objectMapper;
    @SuppressWarnings("unused") // Giữ lại trong constructor để tương thích ngược với các unit test hiện có.
    private final LabDispositionRepository labDispositionRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<LabOrderSummaryResponse> getLabOrders(
            String keyword,
            List<String> statusCodes,
            Boolean onHold,
            Pageable pageable) {

        Pageable normalizedPage = ProductionPageHelper.normalize(pageable);
        Set<String> allowedStatuses = resolveAllowedLabStatuses(statusCodes);
        if (allowedStatuses.isEmpty()) {
            return Page.empty(normalizedPage);
        }

        String keywordPattern = ProductionPageHelper.toLikePattern(keyword);
        Pageable queryPage = ProductionPageHelper.unsorted(normalizedPage);
        Sort.Order cancelSort = normalizedPage.getSort().getOrderFor("cancelledAt");
        Sort.Order dueSort = normalizedPage.getSort().getOrderFor("dueDate");

        Page<RxOrder> page;
        if (cancelSort != null) {
            page = cancelSort.isDescending()
                    ? productionJobRepository.searchLabOrdersCancelledDesc(allowedStatuses, onHold, keywordPattern, queryPage)
                    : productionJobRepository.searchLabOrdersCancelledAsc(allowedStatuses, onHold, keywordPattern, queryPage);
        } else if (dueSort != null && dueSort.isDescending()) {
            page = productionJobRepository.searchLabOrdersDueDesc(allowedStatuses, onHold, keywordPattern, queryPage);
        } else {
            page = productionJobRepository.searchLabOrdersDueAsc(allowedStatuses, onHold, keywordPattern, queryPage);
        }

        return new PageImpl<>(batchMapLabSummaries(page.getContent()), normalizedPage, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public LabOrderSummaryResponse getLabOrderSummary(Long orderId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);
        return mapToLabSummary(order);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PackingOrderResponse> getPackingOrders(String keyword, Pageable pageable) {
        Pageable normalizedPage = ProductionPageHelper.normalize(pageable);
        Page<RxOrder> page = productionJobRepository.searchPackingOrders(
                ProductionPageHelper.toLikePattern(keyword), ProductionPageHelper.unsorted(normalizedPage));
        return new PageImpl<>(batchMapPackingOrders(page.getContent()), normalizedPage, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public PackingOrderResponse getPackingOrder(Long orderId) {
        RxOrder order = rxOrderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đơn hàng: " + orderId));
        return batchMapPackingOrders(List.of(order)).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductionSetupResponse getProductionSetup(Long orderId) {
        RxOrder order = orderQueryService.getOrderDetail(orderId);
        LabOrderSummaryResponse summary = getLabOrderSummary(orderId);
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId);

        List<ProductionSetupItemResponse> setupItems = items.stream()
                .map(this::mapSetupItem)
                .toList();

        Object draftObj = parseSetupDraft(order, orderId);

        ProductionSetupResponse.RecallInfoDto recallDto = recallRequestRepository
                .findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING)
                .map(r -> ProductionSetupResponse.RecallInfoDto.builder()
                        .status(r.getStatus().name())
                        .reason(r.getReason())
                        .requestedAt(r.getRequestedAt())
                        .build())
                .orElse(null);

        return ProductionSetupResponse.builder()
                .orderId(order.getId())
                .orderCode(order.getOrderCode())
                .status(summary.getStatus())
                .dueDate(summary.getDueDate())
                .note(order.getNote())
                .photos(LabOrderResponseMapper.toOrderPhotoResponses(
                        attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(orderId)))
                .expectedBlankDate(summary.getExpectedBlankDate())
                .waitingBlankNote(summary.getWaitingBlankNote())
                .cannotProduce(summary.getCannotProduce())
                .recall(recallDto)
                .changeRequest(null)
                .items(setupItems)
                .draft(draftObj)
                .build();
    }

    @Override
    @Transactional
    public ProductionSetupResponse saveProductionSetup(Long orderId, SaveProductionSetupRequest request, Long userId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        ensureSetupEditable(order);

        List<Long> stageIds = (request != null && request.getStageIds() != null) ? request.getStageIds() : List.of();
        List<ProductionSetupItemDraftRequest> items = (request != null && request.getItems() != null)
                ? request.getItems() : List.of();

        if (!stageIds.isEmpty()) {
            orderOperationService.setOrderStages(orderId, stageIds, userId);
        }

        saveSetupDraftJson(order, stageIds, items, userId);

        return getProductionSetup(orderId);
    }

    @Override
    @Transactional
    public LabOrderSummaryResponse releaseToProduction(Long orderId, SaveProductionSetupRequest request, Long userId) {
        // 1. Kiểm tra trạng thái đơn, công đoạn, số JOB, phôi, độ cong base và đường kính dia
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));
        ensureSetupEditable(order);

        List<OrderItem> orderItems = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId);
        List<ProductionSetupItemDraftRequest> drafts = request != null ? request.getItems() : null;
        LabOrderValidator.requireMatchingDraftCount(drafts, orderItems);

        Map<Long, ProductionStage> stageById = new HashMap<>();
        for (ProductionStage stage : productionStageRepository.findAllByOrderByStageNoAsc()) {
            stageById.put(stage.getId(), stage);
        }

        List<Long> chosenStageIds = request.getStageIds() != null ? request.getStageIds() : List.of();
        List<ErrorResponse.FieldViolation> errors = new ArrayList<>();
        LabOrderValidator.validateStagesForRelease(chosenStageIds, stageById, errors);

        int diaMax = resolveDiaMax();
        Map<Long, OrderItem> itemById = new HashMap<>();
        for (OrderItem item : orderItems) {
            itemById.put(item.getId(), item);
        }

        WarrantyRequest claim = order.getWarrantyRequest();
        List<ProductionJob> lineage = claim == null ? List.of()
                : productionJobRepository.findLineageJobsByOriginalOrderItemId(claim.getOrderItem().getId());
        boolean keepJobAllowed = claim != null && WarrantyJobReusePolicy.canKeepJobNumber(
                WarrantyJobReusePolicy.originalJobDate(lineage, claim.getOrderItem().getId()), DateTimeUtils.today());
        Set<String> lineageJobNos = new HashSet<>();
        for (ProductionJob lj : lineage) {
            if (lj.getJobNo() != null) {
                lineageJobNos.add(lj.getJobNo().trim().toUpperCase());
            }
        }

        List<ProductionJob> reusedJobs = new ArrayList<>();
        Set<String> usedJobs = new HashSet<>();
        boolean jobConflict = false;

        for (int i = 0; i < drafts.size(); i++) {
            ProductionSetupItemDraftRequest draft = drafts.get(i);
            OrderItem item = draft.getItemId() != null ? itemById.get(draft.getItemId()) : null;
            if (item == null) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].itemId", "Unknown lens pair."));
                continue;
            }

            if (validateDraftJobNumber(i, draft.getJobNumber(), usedJobs, claim, keepJobAllowed, lineageJobNos, reusedJobs, errors)) {
                jobConflict = true;
            }

            Long lensId = item.getLensProduct() != null ? item.getLensProduct().getId() : null;
            List<Blank> allowedBlanks = lensId != null ? blankRepository.findCompatibleBlanks(lensId) : List.of();
            List<OrderEye> eyes = (item.getEyes() != null && !item.getEyes().isEmpty())
                    ? item.getEyes() : orderEyeRepository.findByOrderItemId(item.getId());
            LabOrderValidator.validateItemBlankBaseAndDia(
                    i, draft, allowedBlanks, LabOrderResponseMapper.extractRequestedBase(eyes), diaMax, errors);
        }

        if (!errors.isEmpty()) {
            ErrorCode errorCode = jobConflict ? ErrorCode.JOB_NUMBER_IN_USE : ErrorCode.VALIDATION_FAILED;
            throw AppException.withFieldErrors(errorCode, errors, errors.get(0).message());
        }

        // 2. Thực thi: lưu tuyến công đoạn/bản nháp, giải phóng JOB bảo hành tái sử dụng, cập nhật mắt kính, tạo JOB, chuyển trạng thái đơn
        List<Long> sortedStageIds = chosenStageIds.stream()
                .distinct()
                .map(stageById::get)
                .sorted(Comparator.comparingInt(ProductionStage::getStageNo))
                .map(ProductionStage::getId)
                .toList();

        orderOperationService.setOrderStages(orderId, sortedStageIds, userId);
        order.setExpectedBlankDate(null);
        saveSetupDraftJson(order, sortedStageIds, drafts, userId);

        for (ProductionJob reused : reusedJobs) {
            reused.setJobActive(false);
            productionJobRepository.save(reused);
        }
        if (!reusedJobs.isEmpty()) {
            productionJobRepository.flush();
        }

        ProductionJob latestLineageJob = lineage.isEmpty() ? null : lineage.get(0);
        for (ProductionSetupItemDraftRequest draft : drafts) {
            for (OrderEye eye : orderEyeRepository.findByOrderItemId(draft.getItemId())) {
                if (draft.getBase() != null) {
                    eye.setBase(BigDecimal.valueOf(draft.getBase()));
                }
                if (draft.getDia() != null) {
                    eye.setDia(draft.getDia().intValue());
                }
                orderEyeRepository.save(eye);
            }

            String jobNo = draft.getJobNumber().trim().toUpperCase();
            if (productionJobRepository.findByOrderItemIdAndJobActiveTrue(draft.getItemId()).isEmpty()) {
                ProductionJob job = productionJobService.approveAndCreateJob(
                        draft.getItemId(), jobNo, draft.getBlankId(), null, sortedStageIds, userId);
                if (claim != null) {
                    job.setAttemptType(AttemptType.WARRANTY_REMAKE);
                    job.setWarrantyRequest(claim);
                    job.setParentJob(latestLineageJob);
                    productionJobRepository.save(job);
                }
            }
        }

        orderStateMachineService.transition(orderId, OrderStatusCode.READY_FOR_PRODUCTION, "Released to production", userId);
        if (claim != null) {
            markClaimInProduction(claim.getId(), userId);
        }
        return getLabOrderSummary(orderId);
    }

    @Override
    @Transactional
    public LabOrderSummaryResponse recordWaitingBlank(Long orderId, WaitingBlankRequest request, Long userId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));
        ensureInReview(order);
        LocalDate expectedDate = LabOrderValidator.requireFutureOrTodayDate(request, VN_ZONE);
        String trimmedNote = LabOrderValidator.validateOptionalNote(request);

        order.setExpectedBlankDate(expectedDate);
        rxOrderRepository.save(order);

        String currentCode = order.getOrderStatus() != null ? order.getOrderStatus().getCode() : null;
        if ("WAITING_BLANK".equalsIgnoreCase(currentCode)) {
            OrderStatus wbStatus = order.getOrderStatus();
            User actor = userRepository.findById(userId).orElse(null);
            orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                    .rxOrder(order)
                    .fromStatus(wbStatus)
                    .toStatus(wbStatus)
                    .reason(trimmedNote)
                    .changedBy(actor)
                    .build());
        } else {
            orderStateMachineService.transition(orderId, OrderStatusCode.WAITING_BLANK, trimmedNote, userId);
        }
        return getLabOrderSummary(orderId);
    }

    @Override
    @Transactional
    public LabOrderSummaryResponse cancelOrder(Long orderId, CancelOrderRequest request, Long userId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));
        boolean hasPendingRecall = recallRequestRepository
                .findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING).isPresent();
        String trimmedReason = LabOrderValidator.requireCancelOrderValid(order, hasPendingRecall, request);

        order.setCloseReason(trimmedReason);
        rxOrderRepository.save(order);

        for (ProductionJob job : productionJobRepository.findByRxOrderId(orderId)) {
            if (job.isJobActive() || job.getStatus() == ProductionJobStatus.ACTIVE) {
                for (StageExecution exec : stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId())) {
                    if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                        exec.setStatus(StageExecutionStatus.STOPPED);
                        exec.setStopReason("ORDER_CANCELLED");
                        exec.setCompletedAt(LocalDateTime.now());
                        stageExecutionRepository.save(exec);
                    }
                }
                job.setJobActive(false);
                job.setStatus(ProductionJobStatus.STOPPED);
                productionJobRepository.save(job);
            }
        }

        orderStateMachineService.transition(orderId, OrderStatusCode.CANCELLED, trimmedReason, userId);
        if (order.getWarrantyRequest() != null) {
            releaseClaimOfCancelledOrder(order.getWarrantyRequest().getId());
        }
        return getLabOrderSummary(orderId);
    }

    @Override
    @Transactional
    public PackingOrderResponse readyToDelivery(Long orderId, Long userId) {
        RxOrder order = orderQueryService.getOrderDetail(orderId);
        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(orderId);
        List<ProductionJob> activeJobs = new ArrayList<>();
        List<JobLens> allOrderLenses = new ArrayList<>();
        for (ProductionJob job : jobs) {
            if (job.isJobActive()) {
                activeJobs.add(job);
            }
            allOrderLenses.addAll(jobLensRepository.findByProductionJobId(job.getId()));
        }

        List<JobLens> effectiveLenses = StageExecutionPolicy.effectiveLenses(allOrderLenses).stream()
                .filter(lens -> lens.getLensStatus() != LensStatus.CANCELLED)
                .toList();

        boolean allRoutesFinished = activeJobs.stream().allMatch(job ->
                LabOrderResponseMapper.isRouteFinished(
                        stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId())));
        LabOrderValidator.validateReadyToDelivery(order, activeJobs, effectiveLenses, allRoutesFinished);

        for (JobLens lens : effectiveLenses) {
            if (lens.getLensStatus() != LensStatus.DELIVERED) {
                lens.setLensStatus(LensStatus.READY_TO_DELIVERY);
                jobLensRepository.save(lens);
            }
        }
        for (ProductionJob job : activeJobs) {
            if (job.getStatus() != ProductionJobStatus.COMPLETED) {
                job.setStatus(ProductionJobStatus.COMPLETED);
                productionJobRepository.save(job);
            }
        }

        orderStateMachineService.transition(orderId, OrderStatusCode.READY_TO_DELIVERY,
                "Packing completed, ready for delivery", userId);
        return getPackingOrder(orderId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReasonCategory> getReasonCategories() {
        return reasonCategoryRepository.findAllByOrderByIdAsc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CannotProduceReportResponse> getCannotProduceReports(Long orderId) {
        return cannotProduceReportRepository.findByRxOrderId(orderId).stream()
                .map(CannotProduceReportResponse::from)
                .toList();
    }

    private Set<String> resolveAllowedLabStatuses(List<String> statusCodes) {
        if (statusCodes == null || statusCodes.isEmpty()) {
            return LAB_PRODUCTION_STATUSES;
        }
        Set<String> allowed = new HashSet<>();
        for (String code : statusCodes) {
            if (code != null && !code.isBlank()) {
                String upper = code.trim().toUpperCase();
                if (LAB_PRODUCTION_STATUSES.contains(upper)) {
                    allowed.add(upper);
                }
            }
        }
        return allowed;
    }

    private List<LabOrderSummaryResponse> batchMapLabSummaries(List<RxOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(RxOrder::getId).toList();

        Map<Long, Integer> itemCountByOrder = new HashMap<>();
        for (Object[] row : productionJobRepository.countOrderItemsByRxOrderIdIn(orderIds)) {
            itemCountByOrder.put((Long) row[0], ((Number) row[1]).intValue());
        }

        Map<Long, CannotProduceReport> latestCpByOrder = new HashMap<>();
        Set<Long> actorUserIds = new LinkedHashSet<>();
        for (CannotProduceReport cp : productionJobRepository.findCannotProduceByRxOrderIdIn(orderIds)) {
            latestCpByOrder.put(cp.getRxOrder().getId(), cp);
            if (cp.getCreatedBy() != null) {
                actorUserIds.add(cp.getCreatedBy());
            }
        }

        Map<Long, String> recallStatusByOrder = new HashMap<>();
        for (RecallRequest recall : productionJobRepository.findRecallsByRxOrderIdIn(orderIds)) {
            Long oid = recall.getRxOrder().getId();
            if (recall.getStatus() == RecallRequestStatus.PENDING) {
                recallStatusByOrder.put(oid, RecallRequestStatus.PENDING.name());
            } else {
                recallStatusByOrder.putIfAbsent(oid, recall.getStatus().name());
            }
        }

        Map<Long, List<OrderStatusHistory>> historiesByOrder = new HashMap<>();
        for (OrderStatusHistory h : productionJobRepository.findStatusHistoriesByRxOrderIdIn(orderIds)) {
            historiesByOrder.computeIfAbsent(h.getRxOrder().getId(), k -> new ArrayList<>()).add(h);
            if (h.getChangedBy() != null && h.getChangedBy().getId() != null) {
                actorUserIds.add(h.getChangedBy().getId());
            }
        }

        Map<Long, String> actorNameByUserId = loadActorDisplayNames(actorUserIds);

        return orders.stream()
                .map(o -> LabOrderResponseMapper.toLabSummary(
                        o,
                        itemCountByOrder.getOrDefault(o.getId(), 0),
                        latestCpByOrder.get(o.getId()),
                        recallStatusByOrder.get(o.getId()),
                        historiesByOrder.getOrDefault(o.getId(), List.of()),
                        uid -> resolveCachedOrDirectActorName(uid, "Lab Leader", actorNameByUserId),
                        u -> resolveCachedOrDirectUserName(u, "System", actorNameByUserId)))
                .toList();
    }

    private List<PackingOrderResponse> batchMapPackingOrders(List<RxOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(RxOrder::getId).toList();

        Map<Long, List<ProductionJob>> jobsByOrder = new HashMap<>();
        List<Long> allJobIds = new ArrayList<>();
        List<Long> activeJobIds = new ArrayList<>();
        for (ProductionJob job : productionJobRepository.findByRxOrderIdIn(orderIds)) {
            jobsByOrder.computeIfAbsent(job.getOrderItem().getRxOrder().getId(), k -> new ArrayList<>()).add(job);
            allJobIds.add(job.getId());
            if (job.isJobActive()) {
                activeJobIds.add(job.getId());
            }
        }

        Map<Long, List<JobLens>> lensesByJob = new HashMap<>();
        if (!allJobIds.isEmpty()) {
            for (JobLens lens : jobLensRepository.findByProductionJobIdIn(allJobIds)) {
                lensesByJob.computeIfAbsent(lens.getProductionJob().getId(), k -> new ArrayList<>()).add(lens);
            }
        }

        Map<Long, List<StageExecution>> execsByJob = new HashMap<>();
        if (!activeJobIds.isEmpty()) {
            for (StageExecution exec : stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(activeJobIds)) {
                execsByJob.computeIfAbsent(exec.getProductionJob().getId(), k -> new ArrayList<>()).add(exec);
            }
        }

        return orders.stream()
                .map(o -> LabOrderResponseMapper.toPackingOrderResponse(
                        o, jobsByOrder.getOrDefault(o.getId(), List.of()), lensesByJob, execsByJob))
                .toList();
    }

    private LabOrderSummaryResponse mapToLabSummary(RxOrder order) {
        int itemCount = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(order.getId()).size();

        List<CannotProduceReport> cReports = cannotProduceReportRepository.findByRxOrderId(order.getId());
        CannotProduceReport latestCp = cReports.isEmpty() ? null : cReports.get(cReports.size() - 1);

        List<RecallRequest> recalls = recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(order.getId());
        String recallStatus = recalls.isEmpty()
                ? null
                : recalls.stream().anyMatch(r -> r.getStatus() == RecallRequestStatus.PENDING)
                        ? RecallRequestStatus.PENDING.name()
                        : recalls.get(0).getStatus().name();

        List<OrderStatusHistory> sortedHistories = new ArrayList<>(
                orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(order.getId()));
        sortedHistories.sort(Comparator
                .comparing(OrderStatusHistory::getChangedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(OrderStatusHistory::getId, Comparator.nullsLast(Comparator.reverseOrder())));

        return LabOrderResponseMapper.toLabSummary(
                order,
                itemCount,
                latestCp,
                recallStatus,
                sortedHistories,
                uid -> resolveCachedOrDirectActorName(uid, "Lab Leader", null),
                u -> resolveCachedOrDirectUserName(u, "System", null));
    }

    private ProductionSetupItemResponse mapSetupItem(OrderItem item) {
        List<OrderEye> eyes = (item.getEyes() != null && !item.getEyes().isEmpty())
                ? item.getEyes()
                : orderEyeRepository.findByOrderItemId(item.getId());

        Double techLimit = null;
        LensProduct lp = item.getLensProduct();
        if (lp != null && lp.getLensType() != null && lp.getRefractiveIndex() != null) {
            Long designId = lp.getLensDesign() != null ? lp.getLensDesign().getId() : null;
            List<TechnicalLimit> limits = technicalLimitRepository.findApplicable(
                    lp.getLensType().getId(), lp.getRefractiveIndex().getId(), designId);
            if (!limits.isEmpty() && limits.get(0).getMcomp() != null) {
                techLimit = limits.get(0).getMcomp().doubleValue();
            }
        }

        return LabOrderResponseMapper.toSetupItemResponse(item, eyes, techLimit);
    }

    private Object parseSetupDraft(RxOrder order, Long orderId) {
        if (order.getSetupDraft() == null || order.getSetupDraft().isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(order.getSetupDraft(), Object.class);
        } catch (Exception e) {
            log.warn("Failed to parse setup draft JSON for order {}: {}", orderId, e.getMessage());
            return null;
        }
    }

    private boolean validateDraftJobNumber(
            int index,
            String rawJobInput,
            Set<String> usedJobs,
            WarrantyRequest claim,
            boolean keepJobAllowed,
            Set<String> lineageJobNos,
            List<ProductionJob> reusedJobs,
            List<ErrorResponse.FieldViolation> errors) {

        String rawJob = rawJobInput != null ? rawJobInput.trim() : "";
        if (rawJob.isEmpty()) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].jobNumber", "JOB number is required."));
            return false;
        }
        String upperJob = rawJob.toUpperCase();
        boolean conflict = false;

        if (rawJob.length() > 20) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].jobNumber",
                    "JOB number must be at most 20 characters."));
        } else if (usedJobs.contains(upperJob)) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].jobNumber",
                    "JOB " + rawJob + " is already open."));
            conflict = true;
        } else if (claim != null && !keepJobAllowed && lineageJobNos.contains(upperJob)) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].jobNumber",
                    "More than " + WarrantyJobReusePolicy.REUSE_DAYS
                            + " days since the original JOB: enter a new LensWare JOB number."));
        } else {
            Optional<ProductionJob> openJob = productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(upperJob);
            if (openJob.isPresent()) {
                if (claim != null && keepJobAllowed && isReusableWarrantyJob(openJob.get(), claim)) {
                    reusedJobs.add(openJob.get());
                } else {
                    errors.add(new ErrorResponse.FieldViolation("items[" + index + "].jobNumber",
                            "JOB " + rawJob + " is already open."));
                    conflict = true;
                }
            }
        }
        usedJobs.add(upperJob);
        return conflict;
    }

    private boolean isReusableWarrantyJob(ProductionJob job, WarrantyRequest claim) {
        Long originalItemId = claim.getOrderItem().getId();
        RxOrder jobOrder = job.getOrderItem().getRxOrder();
        boolean sameLens = job.getOrderItem().getId().equals(originalItemId)
                || (jobOrder.getWarrantyRequest() != null
                        && jobOrder.getWarrantyRequest().getOrderItem().getId().equals(originalItemId));
        return sameLens
                && job.getStatus() == ProductionJobStatus.COMPLETED
                && OrderStatusCode.SUCCESS_DELIVERY.getId().equals(jobOrder.getOrderStatus().getId());
    }

    private void markClaimInProduction(Long claimId, Long userId) {
        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(claimId)
                .orElseThrow(ResourceNotFoundException::new);
        if (claim.getProcessingStatus() != WarrantyProcessingStatus.APPROVED_FREE
                && claim.getProcessingStatus() != WarrantyProcessingStatus.CHARGEABLE
                && claim.getProcessingStatus() != WarrantyProcessingStatus.IN_PRODUCTION) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        claim.setProcessingStatus(WarrantyProcessingStatus.IN_PRODUCTION);
        claim.setReleasedBy(userRepository.getReferenceById(userId));
        claim.setReleasedAt(DateTimeUtils.now());
        warrantyRequestRepository.save(claim);
    }

    private void releaseClaimOfCancelledOrder(Long claimId) {
        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(claimId)
                .orElseThrow(ResourceNotFoundException::new);
        if (claim.getProcessingStatus() == WarrantyProcessingStatus.CLOSED
                || claim.getProcessingStatus() == WarrantyProcessingStatus.REJECTED) {
            return;
        }
        claim.setProcessingStatus(claim.getWarrantyResult() == WarrantyResult.FREE
                ? WarrantyProcessingStatus.APPROVED_FREE
                : WarrantyProcessingStatus.CHARGEABLE);
        claim.setReleasedBy(null);
        claim.setReleasedAt(null);
        warrantyRequestRepository.save(claim);
    }

    private void ensureInReview(RxOrder order) {
        boolean hasCannotProduce = !cannotProduceReportRepository.findByRxOrderId(order.getId()).isEmpty();
        LabOrderValidator.requireInReview(order, hasCannotProduce);
    }

    private void ensureSetupEditable(RxOrder order) {
        boolean hasCannotProduce = !cannotProduceReportRepository.findByRxOrderId(order.getId()).isEmpty();
        boolean hasPendingRecall = recallRequestRepository
                .findByRxOrderIdAndStatus(order.getId(), RecallRequestStatus.PENDING).isPresent();
        LabOrderValidator.requireSetupEditable(order, hasCannotProduce, hasPendingRecall);
    }

    private int resolveDiaMax() {
        return systemParameterRepository.findByParamKey("DIA_MAX")
                .map(p -> {
                    try {
                        return Integer.parseInt(p.getParamValue().trim());
                    } catch (NumberFormatException e) {
                        return DIA_MAX_DEFAULT;
                    }
                })
                .orElse(DIA_MAX_DEFAULT);
    }

    private void saveSetupDraftJson(
            RxOrder order,
            List<Long> stageIds,
            List<ProductionSetupItemDraftRequest> items,
            Long userId) {
        try {
            Map<String, Object> draftMap = new HashMap<>();
            draftMap.put("stageIds", stageIds);
            draftMap.put("items", items);
            draftMap.put("savedAt", LocalDateTime.now(VN_ZONE).withNano(0).toString());
            String usernameFallback = SecurityUtils.getCurrentUsername().orElse("Lab Leader");
            draftMap.put("savedBy", resolveCachedOrDirectActorName(userId, usernameFallback, null));
            order.setSetupDraft(objectMapper.writeValueAsString(draftMap));
            rxOrderRepository.save(order);
        } catch (Exception e) {
            log.warn("Failed to serialize setup draft for order {}: {}", order.getId(), e.getMessage());
        }
    }

    private Map<Long, String> loadActorDisplayNames(Set<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        if (userIds.isEmpty()) {
            return names;
        }
        for (Employee emp : productionJobRepository.findEmployeesByUserIdIn(userIds)) {
            if (emp.getUser() != null && emp.getFullName() != null && !emp.getFullName().isBlank()) {
                names.put(emp.getUser().getId(), emp.getFullName());
            }
        }
        Set<Long> missing = new LinkedHashSet<>();
        for (Long uid : userIds) {
            if (!names.containsKey(uid)) {
                missing.add(uid);
            }
        }
        if (!missing.isEmpty()) {
            for (User u : productionJobRepository.findUsersByIdIn(missing)) {
                if (u.getUsername() != null) {
                    names.put(u.getId(), u.getUsername());
                }
            }
        }
        return names;
    }

    private String resolveCachedOrDirectActorName(Long userId, String fallback, Map<Long, String> cache) {
        if (userId == null) {
            return fallback;
        }
        if (cache != null) {
            return cache.getOrDefault(userId, fallback);
        }
        return findEmployeeFullName(userId)
                .or(() -> userRepository.findById(userId).map(User::getUsername))
                .orElse(fallback);
    }

    private String resolveCachedOrDirectUserName(User user, String fallback, Map<Long, String> cache) {
        if (user == null) {
            return fallback;
        }
        String defaultName = user.getUsername() != null ? user.getUsername() : fallback;
        if (user.getId() == null) {
            return defaultName;
        }
        return cache != null
                ? cache.getOrDefault(user.getId(), defaultName)
                : findEmployeeFullName(user.getId()).orElse(defaultName);
    }

    private Optional<String> findEmployeeFullName(Long userId) {
        return employeeRepository.findByUserId(userId)
                .map(Employee::getFullName)
                .filter(name -> !name.isBlank());
    }
}
