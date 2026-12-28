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
import vn.ipoms.dto.response.order.OrderEyeResponse;
import vn.ipoms.dto.response.order.OrderPhotoResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupItemResponse;
import vn.ipoms.dto.response.production.ProductionSetupResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.common.Attachment;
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

    /** Lab production statuses starting from RECEIVED onwards. */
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
    @SuppressWarnings("unused") // Kept in constructor for backward compatibility with existing unit tests.
    private final LabDispositionRepository labDispositionRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<LabOrderSummaryResponse> getLabOrders(
            String keyword,
            List<String> statusCodes,
            Boolean onHold,
            Pageable pageable) {

        Pageable clamped = ProductionPageHelper.clamp(pageable);
        Set<String> allowedStatuses = resolveAllowedLabStatuses(statusCodes);
        if (allowedStatuses.isEmpty()) {
            return Page.empty(clamped);
        }

        String keywordPattern = ProductionPageHelper.toLikePattern(keyword);
        Pageable queryPage = ProductionPageHelper.unsorted(clamped);
        Sort.Order cancelSort = clamped.getSort().getOrderFor("cancelledAt");
        Sort.Order dueSort = clamped.getSort().getOrderFor("dueDate");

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

        List<LabOrderSummaryResponse> content = batchMapLabSummaries(page.getContent());
        return new PageImpl<>(content, clamped, page.getTotalElements());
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
        Pageable clamped = ProductionPageHelper.clamp(pageable);
        String keywordPattern = ProductionPageHelper.toLikePattern(keyword);

        Page<RxOrder> page = productionJobRepository.searchPackingOrders(
                keywordPattern, ProductionPageHelper.unsorted(clamped));

        List<PackingOrderResponse> content = batchMapPackingOrders(page.getContent());
        return new PageImpl<>(content, clamped, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public PackingOrderResponse getPackingOrder(Long orderId) {
        RxOrder order = rxOrderRepository.findById(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đơn hàng: " + orderId));
        return batchMapPackingOrders(List.of(order)).get(0);
    }

    private Set<String> resolveAllowedLabStatuses(List<String> statusCodes) {
        if (statusCodes == null || statusCodes.isEmpty()) {
            return LAB_PRODUCTION_STATUSES;
        }
        Set<String> allowed = new HashSet<>();
        for (String code : statusCodes) {
            if (code == null || code.isBlank()) {
                continue;
            }
            String upper = code.trim().toUpperCase();
            if (LAB_PRODUCTION_STATUSES.contains(upper)) {
                allowed.add(upper);
            }
        }
        return allowed;
    }

    /** Batch-maps one page of lab orders using fixed batch queries instead of N+1 per order. */
    private List<LabOrderSummaryResponse> batchMapLabSummaries(List<RxOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = new ArrayList<>(orders.size());
        for (RxOrder o : orders) {
            orderIds.add(o.getId());
        }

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

        List<LabOrderSummaryResponse> results = new ArrayList<>(orders.size());
        for (RxOrder o : orders) {
            results.add(buildLabSummary(
                    o,
                    itemCountByOrder.getOrDefault(o.getId(), 0),
                    latestCpByOrder.get(o.getId()),
                    recallStatusByOrder.get(o.getId()),
                    historiesByOrder.getOrDefault(o.getId(), List.of()),
                    actorNameByUserId));
        }
        return results;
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

    /** Batch-maps one page of packing orders using 3 fixed batch queries instead of nested N+1. */
    private List<PackingOrderResponse> batchMapPackingOrders(List<RxOrder> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = new ArrayList<>(orders.size());
        for (RxOrder o : orders) {
            orderIds.add(o.getId());
        }

        Map<Long, List<ProductionJob>> jobsByOrder = new HashMap<>();
        List<Long> allJobIds = new ArrayList<>();
        List<Long> activeJobIds = new ArrayList<>();
        for (ProductionJob job : productionJobRepository.findByRxOrderIdIn(orderIds)) {
            Long oid = job.getOrderItem().getRxOrder().getId();
            jobsByOrder.computeIfAbsent(oid, k -> new ArrayList<>()).add(job);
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

        List<PackingOrderResponse> results = new ArrayList<>(orders.size());
        for (RxOrder o : orders) {
            results.add(buildPackingOrderResponse(o, jobsByOrder.getOrDefault(o.getId(), List.of()), lensesByJob, execsByJob));
        }
        return results;
    }

    private PackingOrderResponse buildPackingOrderResponse(
            RxOrder o,
            List<ProductionJob> jobs,
            Map<Long, List<JobLens>> lensesByJob,
            Map<Long, List<StageExecution>> execsByJob) {

        List<ProductionJob> activeJobs = new ArrayList<>();
        List<JobLens> allOrderLenses = new ArrayList<>();
        for (ProductionJob job : jobs) {
            if (job.isJobActive()) {
                activeJobs.add(job);
            }
            allOrderLenses.addAll(lensesByJob.getOrDefault(job.getId(), List.of()));
        }

        List<PackingOrderResponse.PendingLensDto> pendingLenses = new ArrayList<>();
        Set<Long> pendingLensIds = new HashSet<>();
        for (JobLens lens : StageExecutionPolicy.effectiveLenses(allOrderLenses)) {
            if (lens.getLensStatus() == LensStatus.CANCELLED) {
                continue;
            }
            if (!LabOrderValidator.isPassedQc2OrBeyond(lens.getLensStatus())) {
                pendingLensIds.add(lens.getId());
                pendingLenses.add(toPendingLensDto(
                        lens.getProductionJob() != null ? lens.getProductionJob().getJobNo() : null, lens));
            }
        }

        int finishedJobCount = 0;
        for (ProductionJob job : activeJobs) {
            List<JobLens> actionableLenses = new ArrayList<>();
            boolean allPassedQc2 = true;
            for (JobLens lens : lensesByJob.getOrDefault(job.getId(), List.of())) {
                if (!StageExecutionPolicy.isActionableLens(lens)) {
                    continue;
                }
                actionableLenses.add(lens);
                if (!LabOrderValidator.isPassedQc2OrBeyond(lens.getLensStatus())) {
                    allPassedQc2 = false;
                }
            }
            if (!actionableLenses.isEmpty() && allPassedQc2) {
                if (isRouteFinished(execsByJob.getOrDefault(job.getId(), List.of()))) {
                    finishedJobCount++;
                } else {
                    // QC2 passed but stage 5 (printing & packing) is still open: the lenses are not ready yet.
                    for (JobLens lens : actionableLenses) {
                        if (pendingLensIds.add(lens.getId())) {
                            pendingLenses.add(toPendingLensDto(job.getJobNo(), lens));
                        }
                    }
                }
            }
        }

        boolean canMarkReady = o.getOrderStatus() != null
                && "IN_PROCESS".equalsIgnoreCase(o.getOrderStatus().getCode())
                && !activeJobs.isEmpty()
                && pendingLenses.isEmpty();

        LocalDate dueDate = o.getExpectedDate() != null ? o.getExpectedDate() : o.getRequestedDate();
        return PackingOrderResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : null)
                .isUrgent(o.isUrgent())
                .dueDate(dueDate)
                .jobCount(activeJobs.size())
                .finishedJobCount(finishedJobCount)
                .canMarkReady(canMarkReady)
                .pendingLenses(pendingLenses)
                .build();
    }

    private PackingOrderResponse.PendingLensDto toPendingLensDto(String jobNo, JobLens lens) {
        String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : null;
        return PackingOrderResponse.PendingLensDto.builder()
                .jobNumber(jobNo)
                .eye(eye)
                .lensStatus(lens.getLensStatus() != null ? lens.getLensStatus().name() : null)
                .build();
    }

    /** Every stage of the JOB (latest execution per seq), Printing & Packing included, is finished. */
    private boolean isRouteFinished(List<StageExecution> executions) {
        List<StageExecution> latest = StageExecutionPolicy.latestBySeq(executions);
        for (StageExecution exec : latest) {
            if (exec.getStatus() != StageExecutionStatus.FINISHED) {
                return false;
            }
        }
        return true;
    }

    private LabOrderSummaryResponse mapToLabSummary(RxOrder o) {
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(o.getId());
        int itemCount = items != null ? items.size() : 0;

        List<CannotProduceReport> cReports = cannotProduceReportRepository.findByRxOrderId(o.getId());
        CannotProduceReport latestCp = (cReports != null && !cReports.isEmpty())
                ? cReports.get(cReports.size() - 1) : null;

        List<RecallRequest> recalls = recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(o.getId());
        String recallStatus = null;
        if (recalls != null && !recalls.isEmpty()) {
            recallStatus = recalls.get(0).getStatus().name();
            for (RecallRequest r : recalls) {
                if (r.getStatus() == RecallRequestStatus.PENDING) {
                    recallStatus = RecallRequestStatus.PENDING.name();
                    break;
                }
            }
        }

        List<OrderStatusHistory> histories = orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(o.getId());
        List<OrderStatusHistory> sortedHistories = new ArrayList<>(histories != null ? histories : List.of());
        sortedHistories.sort(Comparator
                .comparing(OrderStatusHistory::getChangedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(OrderStatusHistory::getId, Comparator.nullsLast(Comparator.reverseOrder())));

        return buildLabSummary(o, itemCount, latestCp, recallStatus, sortedHistories, null);
    }

    private LabOrderSummaryResponse buildLabSummary(
            RxOrder o,
            int itemCount,
            CannotProduceReport latestCp,
            String recallStatus,
            List<OrderStatusHistory> sortedHistories,
            Map<Long, String> actorNameCache) {

        String statusCode = (o.getOrderStatus() != null && o.getOrderStatus().getCode() != null)
                ? o.getOrderStatus().getCode() : "RECEIVED";
        LocalDate dueDate = o.getExpectedDate() != null ? o.getExpectedDate() : o.getRequestedDate();

        LabOrderSummaryResponse.CannotProduceInfo cpInfo = null;
        if (latestCp != null) {
            String reporterName = resolveCachedOrDirectActorName(latestCp.getCreatedBy(), "Lab Leader", actorNameCache);
            cpInfo = LabOrderSummaryResponse.CannotProduceInfo.builder()
                    .reasonCategory(latestCp.getReasonCategory() != null ? "RC_" + latestCp.getReasonCategory().getId() : null)
                    .reason(latestCp.getExplanation())
                    .reportedBy(reporterName)
                    .reportedAt(latestCp.getCreatedAt())
                    .build();
        }

        String waitingBlankNote = null;
        if ("WAITING_BLANK".equalsIgnoreCase(statusCode) || o.getExpectedBlankDate() != null) {
            for (OrderStatusHistory h : sortedHistories) {
                if (h.getToStatus() != null && "WAITING_BLANK".equalsIgnoreCase(h.getToStatus().getCode())) {
                    if (h.getReason() != null && !h.getReason().isBlank()) {
                        waitingBlankNote = h.getReason();
                    }
                    break;
                }
            }
        }

        LabOrderSummaryResponse.CancellationInfo cancelInfo = null;
        if ("CANCELLED".equalsIgnoreCase(statusCode)) {
            for (OrderStatusHistory h : sortedHistories) {
                if (h.getToStatus() != null && "CANCELLED".equalsIgnoreCase(h.getToStatus().getCode())) {
                    User actor = h.getChangedBy();
                    String cancelledBy = actor != null
                            ? resolveCachedOrDirectUserName(actor, "System", actorNameCache) : "System";
                    String prevStatus = (h.getFromStatus() != null && h.getFromStatus().getCode() != null)
                            ? h.getFromStatus().getCode() : "RECEIVED";
                    String reason = h.getReason() != null ? h.getReason()
                            : (o.getCloseReason() != null ? o.getCloseReason() : "");
                    cancelInfo = LabOrderSummaryResponse.CancellationInfo.builder()
                            .previousStatus(prevStatus)
                            .reasonCategory(null)
                            .reason(reason)
                            .cancelledBy(cancelledBy)
                            .cancelledAt(h.getChangedAt())
                            .build();
                    break;
                }
            }
        }

        return LabOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(statusCode)
                .isUrgent(o.isUrgent())
                .dueDate(dueDate)
                .itemCount(itemCount)
                .onHold(o.isHoldCredit() || o.isHoldDiscount())
                .expectedBlankDate(o.getExpectedBlankDate())
                .waitingBlankNote(waitingBlankNote)
                .cannotProduce(cpInfo)
                .recallStatus(recallStatus)
                .cancellation(cancelInfo)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductionSetupResponse getProductionSetup(Long orderId) {
        RxOrder o = orderQueryService.getOrderDetail(orderId);
        LabOrderSummaryResponse summary = getLabOrderSummary(orderId);
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId);

        List<ProductionSetupItemResponse> setupItems = new ArrayList<>(items.size());
        for (OrderItem item : items) {
            setupItems.add(buildSetupItemResponse(item));
        }

        Object draftObj = null;
        if (o.getSetupDraft() != null && !o.getSetupDraft().isBlank()) {
            try {
                draftObj = objectMapper.readValue(o.getSetupDraft(), Object.class);
            } catch (Exception e) {
                log.warn("Failed to parse setup draft JSON for order {}: {}", orderId, e.getMessage());
            }
        }

        List<Attachment> attachments = attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(orderId);
        List<OrderPhotoResponse> photos = new ArrayList<>();
        if (attachments != null) {
            for (Attachment a : attachments) {
                photos.add(OrderPhotoResponse.builder()
                        .id(a.getId())
                        .fileName(a.getFileName())
                        .mimeType(a.getMimeType())
                        .fileSize(a.getFileSize())
                        .uploadedAt(a.getUploadedAt())
                        .build());
            }
        }

        ProductionSetupResponse.RecallInfoDto recallDto = recallRequestRepository
                .findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING)
                .map(r -> ProductionSetupResponse.RecallInfoDto.builder()
                        .status(r.getStatus().name())
                        .reason(r.getReason())
                        .requestedAt(r.getRequestedAt())
                        .build())
                .orElse(null);

        return ProductionSetupResponse.builder()
                .orderId(o.getId())
                .orderCode(o.getOrderCode())
                .status(summary.getStatus())
                .dueDate(summary.getDueDate())
                .note(o.getNote())
                .photos(photos)
                .expectedBlankDate(summary.getExpectedBlankDate())
                .waitingBlankNote(summary.getWaitingBlankNote())
                .cannotProduce(summary.getCannotProduce())
                .recall(recallDto)
                .changeRequest(null)
                .items(setupItems)
                .draft(draftObj)
                .build();
    }

    private ProductionSetupItemResponse buildSetupItemResponse(OrderItem item) {
        List<OrderEye> eyes = (item.getEyes() != null && !item.getEyes().isEmpty())
                ? item.getEyes()
                : orderEyeRepository.findByOrderItemId(item.getId());

        List<OrderEyeResponse> eyeResponses = new ArrayList<>(eyes.size());
        for (OrderEye eye : eyes) {
            eyeResponses.add(OrderEyeResponse.builder()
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
                    .build());
        }

        LensProduct lp = item.getLensProduct();
        String lensType = (lp != null && lp.getLensType() != null && lp.getLensType().getName() != null)
                ? lp.getLensType().getName() : "Single Vision";
        String lensDesign = (lp != null && lp.getLensDesign() != null && lp.getLensDesign().getName() != null)
                ? lp.getLensDesign().getName() : "Spherical";
        String refIndex = (lp != null && lp.getRefractiveIndex() != null && lp.getRefractiveIndex().getIndexValue() != null)
                ? lp.getRefractiveIndex().getIndexValue().toString() : "1.56";
        String coatingName = (lp != null && lp.getCoating() != null && lp.getCoating().getName() != null)
                ? lp.getCoating().getName() : "";
        boolean hasArCoat = lp != null && lp.getCoating() != null && lp.getCoating().isHasArCoat();

        boolean ultraThin = false;
        if (item.getServices() != null) {
            for (var svc : item.getServices()) {
                if (svc.getAdditionalService() != null && svc.getAdditionalService().isMandatoryOverLimit()) {
                    ultraThin = true;
                    break;
                }
            }
        }

        ProductionSetupItemResponse.FrameSizeDto frameSize = null;
        if (item.getFrameA() != null && item.getFrameB() != null) {
            frameSize = ProductionSetupItemResponse.FrameSizeDto.builder()
                    .a(item.getFrameA().doubleValue())
                    .b(item.getFrameB().doubleValue())
                    .dbl(item.getFrameC() != null ? item.getFrameC().doubleValue() : 0.0)
                    .build();
        }

        Double techLimit = null;
        if (lp != null && lp.getLensType() != null && lp.getRefractiveIndex() != null) {
            Long designId = lp.getLensDesign() != null ? lp.getLensDesign().getId() : null;
            List<TechnicalLimit> limits = technicalLimitRepository.findApplicable(
                    lp.getLensType().getId(), lp.getRefractiveIndex().getId(), designId);
            if (limits != null && !limits.isEmpty() && limits.get(0).getMcomp() != null) {
                techLimit = limits.get(0).getMcomp().doubleValue();
            }
        }

        return ProductionSetupItemResponse.builder()
                .itemId(item.getId())
                .lensId(lp != null ? lp.getId() : 1L)
                .lensName(lp != null ? lp.getNameDaisy() : "Standard RX Lens")
                .lwCode(lp != null ? lp.getLwCode() : null)
                .lensType(lensType)
                .lensDesign(lensDesign)
                .refractiveIndex(refIndex)
                .coatingName(coatingName)
                .hasArCoat(hasArCoat)
                .skipArCoat(!hasArCoat)
                .ultraThin(ultraThin)
                .mirrorColor(item.getMirrorColor())
                .frameSize(frameSize)
                .requestedBase(extractRequestedBase(eyes))
                .technicalLimit(techLimit)
                .eyes(eyeResponses)
                .build();
    }

    @Override
    @Transactional
    public ProductionSetupResponse saveProductionSetup(Long orderId, SaveProductionSetupRequest request, Long userId) {
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        ensureSetupEditable(o);

        if (request != null && request.getStageIds() != null && !request.getStageIds().isEmpty()) {
            orderOperationService.setOrderStages(orderId, request.getStageIds(), userId);
        }

        saveSetupDraftJson(
                o,
                request != null && request.getStageIds() != null ? request.getStageIds() : List.of(),
                request != null && request.getItems() != null ? request.getItems() : List.of(),
                userId);

        return getProductionSetup(orderId);
    }

    @Override
    @Transactional
    public LabOrderSummaryResponse releaseToProduction(Long orderId, SaveProductionSetupRequest request, Long userId) {
        // 1. Validate order state, stages, job numbers, blanks, base and diameter
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));
        ensureSetupEditable(o);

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

        WarrantyRequest claim = o.getWarrantyRequest();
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
            LabOrderValidator.validateItemBlankBaseAndDia(i, draft, allowedBlanks, extractRequestedBase(eyes), diaMax, errors);
        }

        if (!errors.isEmpty()) {
            ErrorCode errorCode = jobConflict ? ErrorCode.JOB_NUMBER_IN_USE : ErrorCode.VALIDATION_FAILED;
            throw AppException.withFieldErrors(errorCode, errors, errors.get(0).message());
        }

        // 2. Execute: persist stages/draft, free reused warranty jobs, update eyes, create jobs, transition order
        List<ProductionStage> sortedStages = new ArrayList<>();
        Set<Long> seenStageIds = new HashSet<>();
        for (Long sId : chosenStageIds) {
            if (seenStageIds.add(sId)) {
                sortedStages.add(stageById.get(sId));
            }
        }
        sortedStages.sort(Comparator.comparingInt(ProductionStage::getStageNo));
        List<Long> sortedStageIds = new ArrayList<>(sortedStages.size());
        for (ProductionStage st : sortedStages) {
            sortedStageIds.add(st.getId());
        }

        orderOperationService.setOrderStages(orderId, sortedStageIds, userId);
        o.setExpectedBlankDate(null);
        saveSetupDraftJson(o, sortedStageIds, drafts, userId);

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

    /** Returns true when a JOB_NUMBER_IN_USE conflict was recorded for this draft line. */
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
        String upperJob = rawJob.toUpperCase();
        boolean conflict = false;

        if (rawJob.isEmpty()) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].jobNumber", "JOB number is required."));
        } else if (rawJob.length() > 20) {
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
        if (!upperJob.isEmpty()) {
            usedJobs.add(upperJob);
        }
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

    @Override
    @Transactional
    public LabOrderSummaryResponse recordWaitingBlank(Long orderId, WaitingBlankRequest request, Long userId) {
        // 1. Validate
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));
        ensureInReview(o);
        LocalDate expectedDate = LabOrderValidator.requireFutureOrTodayDate(request, VN_ZONE);
        String trimmedNote = LabOrderValidator.validateOptionalNote(request);

        // 2. Execute
        o.setExpectedBlankDate(expectedDate);
        rxOrderRepository.save(o);

        String currentCode = o.getOrderStatus() != null ? o.getOrderStatus().getCode() : null;
        if ("WAITING_BLANK".equalsIgnoreCase(currentCode)) {
            OrderStatus wbStatus = o.getOrderStatus();
            User actor = userRepository.findById(userId).orElse(null);
            orderStatusHistoryRepository.save(OrderStatusHistory.builder()
                    .rxOrder(o)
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
        // 1. Validate
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));
        boolean hasPendingRecall = recallRequestRepository
                .findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING).isPresent();
        String trimmedReason = LabOrderValidator.requireCancelOrderValid(o, hasPendingRecall, request);

        // 2. Execute
        o.setCloseReason(trimmedReason);
        rxOrderRepository.save(o);

        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(orderId);
        for (ProductionJob job : jobs) {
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
        if (o.getWarrantyRequest() != null) {
            releaseClaimOfCancelledOrder(o.getWarrantyRequest().getId());
        }
        return getLabOrderSummary(orderId);
    }

    @Override
    @Transactional
    public PackingOrderResponse readyToDelivery(Long orderId, Long userId) {
        // 1. Load & validate
        RxOrder o = orderQueryService.getOrderDetail(orderId);
        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(orderId);
        List<ProductionJob> activeJobs = new ArrayList<>();
        List<JobLens> allOrderLenses = new ArrayList<>();
        for (ProductionJob job : jobs) {
            if (job.isJobActive()) {
                activeJobs.add(job);
            }
            allOrderLenses.addAll(jobLensRepository.findByProductionJobId(job.getId()));
        }

        List<JobLens> effectiveLenses = new ArrayList<>();
        for (JobLens lens : StageExecutionPolicy.effectiveLenses(allOrderLenses)) {
            if (lens.getLensStatus() != LensStatus.CANCELLED) {
                effectiveLenses.add(lens);
            }
        }

        boolean allRoutesFinished = true;
        for (ProductionJob job : activeJobs) {
            if (!isRouteFinished(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()))) {
                allRoutesFinished = false;
                break;
            }
        }
        LabOrderValidator.validateReadyToDelivery(o, activeJobs, effectiveLenses, allRoutesFinished);

        // 2. Execute: mark effective lenses READY_TO_DELIVERY and close active jobs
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
        List<CannotProduceReport> reports = cannotProduceReportRepository.findByRxOrderId(orderId);
        List<CannotProduceReportResponse> responses = new ArrayList<>(reports.size());
        for (CannotProduceReport r : reports) {
            responses.add(CannotProduceReportResponse.from(r));
        }
        return responses;
    }

    private void ensureInReview(RxOrder o) {
        List<CannotProduceReport> reports = cannotProduceReportRepository.findByRxOrderId(o.getId());
        LabOrderValidator.requireInReview(o, reports != null && !reports.isEmpty());
    }

    private void ensureSetupEditable(RxOrder o) {
        List<CannotProduceReport> reports = cannotProduceReportRepository.findByRxOrderId(o.getId());
        boolean hasPendingRecall = recallRequestRepository
                .findByRxOrderIdAndStatus(o.getId(), RecallRequestStatus.PENDING).isPresent();
        LabOrderValidator.requireSetupEditable(o, reports != null && !reports.isEmpty(), hasPendingRecall);
    }

    private Double extractRequestedBase(List<OrderEye> eyes) {
        if (eyes == null) {
            return null;
        }
        for (OrderEye eye : eyes) {
            if (eye.getBase() != null) {
                return eye.getBase().doubleValue();
            }
        }
        return null;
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
            RxOrder o,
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
            o.setSetupDraft(objectMapper.writeValueAsString(draftMap));
            rxOrderRepository.save(o);
        } catch (Exception e) {
            log.warn("Failed to serialize setup draft for order {}: {}", o.getId(), e.getMessage());
        }
    }

    private String resolveCachedOrDirectActorName(Long userId, String fallback, Map<Long, String> cache) {
        if (userId == null) {
            return fallback;
        }
        if (cache != null) {
            return cache.getOrDefault(userId, fallback);
        }
        Optional<Employee> emp = employeeRepository.findByUserId(userId);
        if (emp.isPresent() && emp.get().getFullName() != null && !emp.get().getFullName().isBlank()) {
            return emp.get().getFullName();
        }
        return userRepository.findById(userId)
                .map(u -> u.getUsername() != null ? u.getUsername() : fallback)
                .orElse(fallback);
    }

    private String resolveCachedOrDirectUserName(User user, String fallback, Map<Long, String> cache) {
        if (user == null) {
            return fallback;
        }
        if (cache != null && user.getId() != null) {
            return cache.getOrDefault(user.getId(), user.getUsername() != null ? user.getUsername() : fallback);
        }
        if (user.getId() != null) {
            Optional<Employee> emp = employeeRepository.findByUserId(user.getId());
            if (emp.isPresent() && emp.get().getFullName() != null && !emp.get().getFullName().isBlank()) {
                return emp.get().getFullName();
            }
        }
        return user.getUsername() != null ? user.getUsername() : fallback;
    }
}
