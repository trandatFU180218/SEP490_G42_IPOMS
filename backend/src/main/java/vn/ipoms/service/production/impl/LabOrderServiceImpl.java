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
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.SaveProductionSetupRequest;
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
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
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
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.util.DateTimeUtils;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderQueryService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.LabOrderService;
import vn.ipoms.service.production.ProductionJobService;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.warranty.WarrantyJobReusePolicy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LabOrderServiceImpl implements LabOrderService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DIA_SPECIAL_MIN = 40;
    private static final int DIA_MAX_DEFAULT = 70;
    private static final int MAX_REASON_LEN = 255;
    private static final Set<String> REVIEW_STATUSES = Set.of("RECEIVED", "WAITING_BLANK");
    private static final Set<String> CANCELLABLE_STATUSES = Set.of(
            "RECEIVED", "WAITING_BLANK", "READY_FOR_PRODUCTION", "IN_PROCESS");
    private static final Set<Integer> REQUIRED_STAGE_NOS = Set.of(1, 2, 3, 5);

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
    private final LabDispositionRepository labDispositionRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;

    /**
     * Lab production statuses starting from RECEIVED onwards.
     */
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

    @Override
    @Transactional(readOnly = true)
    public Page<LabOrderSummaryResponse> getLabOrders(
            String keyword,
            List<String> statusCodes,
            Boolean onHold,
            Pageable pageable) {

        List<RxOrder> allOrders = rxOrderRepository.findAll();

        // 1. Determine active status filter (enforce LAB_PRODUCTION_STATUSES boundary)
        Set<String> allowedStatusNames = new HashSet<>();
        if (statusCodes != null && !statusCodes.isEmpty()) {
            for (String code : statusCodes) {
                if (code == null || code.isBlank())
                    continue;
                String upper = code.trim().toUpperCase();
                if (LAB_PRODUCTION_STATUSES.contains(upper)) {
                    allowedStatusNames.add(upper);
                }
            }
        } else {
            allowedStatusNames.addAll(LAB_PRODUCTION_STATUSES);
        }

        String searchPattern = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : null;

        Sort.Order cancelSort = pageable.getSort().getOrderFor("cancelledAt");
        Sort.Order dueSort = pageable.getSort().getOrderFor("dueDate");

        List<LabOrderSummaryResponse> mapped = allOrders.stream()
                .filter(o -> !o.isDeleted())
                .filter(o -> o.getOrderStatus() != null && o.getOrderStatus().getCode() != null
                        && allowedStatusNames.contains(o.getOrderStatus().getCode().toUpperCase()))
                .filter(o -> {
                    if (onHold != null) {
                        boolean isHeld = o.isHoldCredit() || o.isHoldDiscount();
                        return onHold.equals(isHeld);
                    }
                    return true;
                })
                .filter(o -> {
                    if (searchPattern != null) {
                        boolean matchCode = o.getOrderCode() != null
                                && o.getOrderCode().toLowerCase().contains(searchPattern);
                        boolean matchCust = o.getCustomerName() != null
                                && o.getCustomerName().toLowerCase().contains(searchPattern);
                        return matchCode || matchCust;
                    }
                    return true;
                })
                .map(this::mapToLabSummary)
                .sorted((a, b) -> {
                    if (cancelSort != null) {
                        LocalDateTime ca = a.getCancellation() != null ? a.getCancellation().getCancelledAt() : null;
                        LocalDateTime cb = b.getCancellation() != null ? b.getCancellation().getCancelledAt() : null;
                        if (ca == null && cb == null)
                            return b.getId().compareTo(a.getId());
                        if (ca == null)
                            return 1;
                        if (cb == null)
                            return -1;
                        int cmp = ca.compareTo(cb);
                        return cancelSort.isDescending() ? -cmp : cmp;
                    }
                    // Default sort: Due date ascending (soonest due first, urgent prioritization)
                    if (a.getDueDate() == null && b.getDueDate() == null)
                        return b.getId().compareTo(a.getId());
                    if (a.getDueDate() == null)
                        return 1;
                    if (b.getDueDate() == null)
                        return -1;
                    int cmp = a.getDueDate().compareTo(b.getDueDate());
                    return (dueSort != null && dueSort.isDescending()) ? -cmp : cmp;
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), mapped.size());
        List<LabOrderSummaryResponse> pagedList = (start <= end && start < mapped.size())
                ? mapped.subList(start, end)
                : Collections.emptyList();

        return new PageImpl<>(pagedList, pageable, mapped.size());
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
        List<RxOrder> allOrders = rxOrderRepository.findAll();
        String searchPattern = (keyword != null && !keyword.isBlank()) ? keyword.trim().toLowerCase() : null;

        List<PackingOrderResponse> mapped = allOrders.stream()
                .filter(o -> !o.isDeleted())
                .filter(o -> o.getOrderStatus() != null && "IN_PROCESS".equalsIgnoreCase(o.getOrderStatus().getCode()))
                .filter(o -> {
                    if (searchPattern == null)
                        return true;
                    boolean matchOrder = o.getOrderCode() != null
                            && o.getOrderCode().toLowerCase().contains(searchPattern);
                    if (matchOrder)
                        return true;
                    List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(o.getId());
                    return jobs.stream()
                            .anyMatch(j -> j.getJobNo() != null && j.getJobNo().toLowerCase().contains(searchPattern));
                })
                .map(this::mapToPackingOrder)
                .sorted((PackingOrderResponse a, PackingOrderResponse b) -> {
                    if (a.getDueDate() == null && b.getDueDate() == null)
                        return b.getId().compareTo(a.getId());
                    if (a.getDueDate() == null)
                        return 1;
                    if (b.getDueDate() == null)
                        return -1;
                    return a.getDueDate().compareTo(b.getDueDate());
                })
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), mapped.size());
        List<PackingOrderResponse> pagedList = (start <= end && start < mapped.size())
                ? mapped.subList(start, end)
                : Collections.emptyList();

        return new PageImpl<>(pagedList, pageable, mapped.size());
    }

    @Override
    @Transactional(readOnly = true)
    public PackingOrderResponse getPackingOrder(Long orderId) {
        RxOrder o = rxOrderRepository.findById(orderId)
                .orElseThrow(
                        () -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đơn hàng: " + orderId));
        return mapToPackingOrder(o);
    }

    private PackingOrderResponse mapToPackingOrder(RxOrder o) {
        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(o.getId());
        List<ProductionJob> activeJobs = jobs.stream()
                .filter(ProductionJob::isJobActive)
                .toList();

        int jobCount = activeJobs.size();
        List<PackingOrderResponse.PendingLensDto> pendingLenses = new ArrayList<>();
        int finishedJobCount = 0;

        List<JobLens> allOrderLenses = new ArrayList<>();
        Map<Long, List<JobLens>> lensesByJobId = new HashMap<>();
        for (ProductionJob job : jobs) {
            List<JobLens> jobLenses = jobLensRepository.findByProductionJobId(job.getId());
            lensesByJobId.put(job.getId(), jobLenses);
            allOrderLenses.addAll(jobLenses);
        }
        List<JobLens> effectiveLenses = StageExecutionPolicy.effectiveLenses(allOrderLenses).stream()
                .filter(l -> l.getLensStatus() != LensStatus.CANCELLED)
                .toList();

        java.util.Set<Long> pendingLensIds = new java.util.HashSet<>();
        for (JobLens l : effectiveLenses) {
            if (l.getLensStatus() != LensStatus.PASS_2
                    && l.getLensStatus() != LensStatus.READY_TO_DELIVERY
                    && l.getLensStatus() != LensStatus.DELIVERED) {
                pendingLensIds.add(l.getId());
                String eye = (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                        ? l.getOrderEye().getSide().name()
                        : null;
                pendingLenses.add(PackingOrderResponse.PendingLensDto.builder()
                        .jobNumber(l.getProductionJob() != null ? l.getProductionJob().getJobNo() : null)
                        .eye(eye)
                        .lensStatus(l.getLensStatus() != null ? l.getLensStatus().name() : null)
                        .build());
            }
        }

        for (ProductionJob job : activeJobs) {
            List<JobLens> actionableLenses = lensesByJobId.getOrDefault(job.getId(), List.of()).stream()
                    .filter(StageExecutionPolicy::isActionableLens)
                    .toList();
            boolean jobLensesPassedQc2 = !actionableLenses.isEmpty() && actionableLenses.stream().allMatch(l ->
                    l.getLensStatus() == LensStatus.PASS_2
                            || l.getLensStatus() == LensStatus.READY_TO_DELIVERY
                            || l.getLensStatus() == LensStatus.DELIVERED);
            if (jobLensesPassedQc2) {
                if (isRouteFinished(job)) {
                    finishedJobCount++;
                } else {
                    // QC2 passed but stage 5 (printing & packing) is still open: the lenses are not ready yet.
                    for (JobLens l : actionableLenses) {
                        if (pendingLensIds.add(l.getId())) {
                            pendingLenses.add(PackingOrderResponse.PendingLensDto.builder()
                                    .jobNumber(job.getJobNo())
                                    .eye(l.getOrderEye() != null && l.getOrderEye().getSide() != null
                                            ? l.getOrderEye().getSide().name() : null)
                                    .lensStatus(l.getLensStatus().name())
                                    .build());
                        }
                    }
                }
            }
        }

        boolean canMarkReady = (o.getOrderStatus() != null
                && "IN_PROCESS".equalsIgnoreCase(o.getOrderStatus().getCode())
                && jobCount > 0
                && pendingLenses.isEmpty());

        LocalDate dueDate = o.getExpectedDate() != null ? o.getExpectedDate() : o.getRequestedDate();

        return PackingOrderResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : null)
                .isUrgent(o.isUrgent())
                .dueDate(dueDate)
                .jobCount(jobCount)
                .finishedJobCount(finishedJobCount)
                .canMarkReady(canMarkReady)
                .pendingLenses(pendingLenses)
                .build();
    }

    /** Every stage of the JOB (latest execution per seq), Printing & Packing included, is finished. */
    private boolean isRouteFinished(ProductionJob job) {
        List<StageExecution> latest = StageExecutionPolicy.latestBySeq(
                stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId()));
        return latest.stream().allMatch(exec -> exec.getStatus() == StageExecutionStatus.FINISHED);
    }

    private LabOrderSummaryResponse mapToLabSummary(RxOrder o) {
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(o.getId());
        int itemCount = (items != null) ? items.size() : 0;
        String statusCode = o.getOrderStatus() != null && o.getOrderStatus().getCode() != null
                ? o.getOrderStatus().getCode()
                : "RECEIVED";
        LocalDate dueDate = o.getExpectedDate() != null ? o.getExpectedDate() : o.getRequestedDate();

        // Cannot produce details
        LabOrderSummaryResponse.CannotProduceInfo cpInfo = null;
        List<CannotProduceReport> cReports = cannotProduceReportRepository.findByRxOrderId(o.getId());
        if (cReports != null && !cReports.isEmpty()) {
            CannotProduceReport cp = cReports.get(cReports.size() - 1);
            cpInfo = LabOrderSummaryResponse.CannotProduceInfo.builder()
                    .reasonCategory(cp.getReasonCategory() != null ? "RC_" + cp.getReasonCategory().getId() : null)
                    .reason(cp.getExplanation())
                    .reportedBy(resolveActorName(cp.getCreatedBy(), "Lab Leader"))
                    .reportedAt(cp.getCreatedAt())
                    .build();
        }

        // Recall request status (PENDING takes priority so UI locks setup accurately)
        List<RecallRequest> recalls = recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(o.getId());
        String recallStatus = null;
        if (recalls != null && !recalls.isEmpty()) {
            boolean hasPending = recalls.stream().anyMatch(r -> r.getStatus() == RecallRequestStatus.PENDING);
            recallStatus = hasPending ? RecallRequestStatus.PENDING.name() : recalls.get(0).getStatus().name();
        }

        // History sorted latest-first (tie-break on id DESC)
        List<OrderStatusHistory> histories = orderStatusHistoryRepository
                .findByRxOrderIdOrderByChangedAtDesc(o.getId());
        List<OrderStatusHistory> sortedHistories = (histories != null)
                ? histories.stream()
                        .sorted(Comparator
                                .comparing(OrderStatusHistory::getChangedAt,
                                        Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(OrderStatusHistory::getId,
                                        Comparator.nullsLast(Comparator.reverseOrder())))
                        .toList()
                : List.of();

        // Waiting blank note from latest WAITING_BLANK transition
        String waitingBlankNote = null;
        if ("WAITING_BLANK".equalsIgnoreCase(statusCode) || o.getExpectedBlankDate() != null) {
            OrderStatusHistory wbHist = sortedHistories.stream()
                    .filter(h -> h.getToStatus() != null && "WAITING_BLANK".equalsIgnoreCase(h.getToStatus().getCode()))
                    .findFirst()
                    .orElse(null);
            if (wbHist != null && wbHist.getReason() != null && !wbHist.getReason().isBlank()) {
                waitingBlankNote = wbHist.getReason();
            }
        }

        // Cancellation details
        LabOrderSummaryResponse.CancellationInfo cancelInfo = null;
        if ("CANCELLED".equalsIgnoreCase(statusCode)) {
            OrderStatusHistory cancelHist = sortedHistories.stream()
                    .filter(h -> h.getToStatus() != null && "CANCELLED".equalsIgnoreCase(h.getToStatus().getCode()))
                    .findFirst()
                    .orElse(null);
            if (cancelHist != null) {
                User actor = cancelHist.getChangedBy();
                String cancelledBy = actor != null ? resolveUserDisplayName(actor, "System") : "System";
                cancelInfo = LabOrderSummaryResponse.CancellationInfo.builder()
                        .previousStatus(
                                cancelHist.getFromStatus() != null && cancelHist.getFromStatus().getCode() != null
                                        ? cancelHist.getFromStatus().getCode()
                                        : "RECEIVED")
                        .reasonCategory(null)
                        .reason(cancelHist.getReason() != null ? cancelHist.getReason()
                                : (o.getCloseReason() != null ? o.getCloseReason() : ""))
                        .cancelledBy(cancelledBy)
                        .cancelledAt(cancelHist.getChangedAt())
                        .restorable(isCancellationRestorable(o.getId()))
                        .build();
            }
        }

        return LabOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(statusCode)
                .customerName(o.getCustomerName() != null ? o.getCustomerName() : "")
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

        List<ProductionSetupItemResponse> setupItems = items.stream().map(item -> {
            List<OrderEye> eyes = (item.getEyes() != null && !item.getEyes().isEmpty())
                    ? item.getEyes()
                    : orderEyeRepository.findByOrderItemId(item.getId());

            List<OrderEyeResponse> eyeResponses = eyes.stream().map(eye -> OrderEyeResponse.builder()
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
                    .build()).toList();

            Double reqBase = extractRequestedBase(eyes);
            LensProduct lp = item.getLensProduct();

            String lensType = (lp != null && lp.getLensType() != null && lp.getLensType().getName() != null)
                    ? lp.getLensType().getName()
                    : "Single Vision";
            String lensDesign = (lp != null && lp.getLensDesign() != null && lp.getLensDesign().getName() != null)
                    ? lp.getLensDesign().getName()
                    : "Spherical";
            String refIndex = (lp != null && lp.getRefractiveIndex() != null
                    && lp.getRefractiveIndex().getIndexValue() != null)
                            ? lp.getRefractiveIndex().getIndexValue().toString()
                            : "1.56";
            String coatingName = (lp != null && lp.getCoating() != null && lp.getCoating().getName() != null)
                    ? lp.getCoating().getName()
                    : "";
            boolean hasArCoat = lp != null && lp.getCoating() != null && lp.getCoating().isHasArCoat();

            boolean ultraThin = item.getServices() != null && item.getServices().stream()
                    .anyMatch(s -> s.getAdditionalService() != null && s.getAdditionalService().isMandatoryOverLimit());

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
                    .requestedBase(reqBase)
                    .technicalLimit(techLimit)
                    .eyes(eyeResponses)
                    .build();
        }).toList();

        Object draftObj = null;
        if (o.getSetupDraft() != null && !o.getSetupDraft().isBlank()) {
            try {
                draftObj = objectMapper.readValue(o.getSetupDraft(), Object.class);
            } catch (Exception e) {
                log.warn("Failed to parse setup draft JSON for order {}: {}", orderId, e.getMessage());
            }
        }

        List<Attachment> attachments = attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(orderId);
        List<OrderPhotoResponse> photos = (attachments != null) ? attachments.stream()
                .map(a -> OrderPhotoResponse.builder()
                        .id(a.getId())
                        .fileName(a.getFileName())
                        .mimeType(a.getMimeType())
                        .fileSize(a.getFileSize())
                        .uploadedAt(a.getUploadedAt())
                        .build())
                .toList() : List.of();

        ProductionSetupResponse.RecallInfoDto recallDto = recallRequestRepository
                .findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING)
                .map(r -> ProductionSetupResponse.RecallInfoDto.builder()
                        .status(r.getStatus().name())
                        .reason(r.getReason())
                        .requestedBy(resolveUserDisplayName(r.getRequestedBy(), "Dealer"))
                        .requestedAt(r.getRequestedAt())
                        .build())
                .orElse(null);

        return ProductionSetupResponse.builder()
                .orderId(o.getId())
                .orderCode(o.getOrderCode())
                .status(summary.getStatus())
                .customerName(o.getCustomerName())
                .dueDate(summary.getDueDate())
                .note(o.getNote())
                .contactAddress(o.getContactAddress())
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
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        ensureSetupEditable(o);

        List<OrderItem> orderItems = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId);
        if (request == null || request.getItems() == null || request.getItems().size() != orderItems.size()) {
            throw new AppException(ErrorCode.SETUP_INCOMPLETE);
        }

        List<ProductionStage> allStages = productionStageRepository.findAllByOrderByStageNoAsc();
        Map<Long, ProductionStage> stageById = allStages.stream()
                .collect(Collectors.toMap(ProductionStage::getId, s -> s));

        List<Long> chosenStageIds = request.getStageIds() != null ? request.getStageIds() : List.of();
        List<ErrorResponse.FieldViolation> errors = new ArrayList<>();

        boolean invalidStageId = chosenStageIds.stream().anyMatch(sId -> !stageById.containsKey(sId));
        Set<Integer> chosenStageNos = chosenStageIds.stream()
                .map(stageById::get)
                .filter(Objects::nonNull)
                .map(ProductionStage::getStageNo)
                .collect(Collectors.toSet());
        if (invalidStageId || !chosenStageNos.containsAll(REQUIRED_STAGE_NOS)) {
            errors.add(new ErrorResponse.FieldViolation("stageIds", "Stages 1, 2, 3 and 5 are required."));
        }

        int diaMax = resolveDiaMax();
        Map<Long, OrderItem> itemById = orderItems.stream()
                .collect(Collectors.toMap(OrderItem::getId, it -> it));
        Set<String> usedJobs = new HashSet<>();
        boolean jobConflict = false;
        WarrantyRequest claim = o.getWarrantyRequest();
        // Finished jobs of the same lens whose number this "-BH" order reuses; closed before the new job is made.
        List<ProductionJob> reusedJobs = new ArrayList<>();
        // File 00 §5 (03/12/2026): the old JOB number is kept only within WarrantyJobReusePolicy.REUSE_DAYS of the
        // original JOB date; after that the Lab Leader enters a new LensWare JOB number.
        List<ProductionJob> lineage = claim == null ? List.of()
                : productionJobRepository.findLineageJobsByOriginalOrderItemId(claim.getOrderItem().getId());
        boolean keepJobAllowed = claim != null && WarrantyJobReusePolicy.canKeepJobNumber(
                WarrantyJobReusePolicy.originalJobDate(lineage, claim.getOrderItem().getId()), DateTimeUtils.today());
        Set<String> lineageJobNos = lineage.stream()
                .map(ProductionJob::getJobNo)
                .filter(Objects::nonNull)
                .map(no -> no.trim().toUpperCase())
                .collect(Collectors.toSet());

        List<ProductionSetupItemDraftRequest> drafts = request.getItems();
        for (int i = 0; i < drafts.size(); i++) {
            ProductionSetupItemDraftRequest draft = drafts.get(i);
            OrderItem item = draft.getItemId() != null ? itemById.get(draft.getItemId()) : null;
            if (item == null) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].itemId", "Unknown lens pair."));
                continue;
            }

            String rawJob = draft.getJobNumber() != null ? draft.getJobNumber().trim() : "";
            String upperJob = rawJob.toUpperCase();
            if (rawJob.isEmpty()) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].jobNumber", "JOB number is required."));
            } else if (rawJob.length() > 20) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].jobNumber",
                        "JOB number must be at most 20 characters."));
            } else if (usedJobs.contains(upperJob)) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].jobNumber",
                        "JOB " + rawJob + " is already open."));
                jobConflict = true;
            } else if (claim != null && !keepJobAllowed && lineageJobNos.contains(upperJob)) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].jobNumber",
                        "More than " + WarrantyJobReusePolicy.REUSE_DAYS
                                + " days since the original JOB: enter a new LensWare JOB number."));
            } else {
                Optional<ProductionJob> openJob = productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(upperJob);
                if (openJob.isPresent()) {
                    if (claim != null && keepJobAllowed && isReusableWarrantyJob(openJob.get(), claim)) {
                        reusedJobs.add(openJob.get());
                    } else {
                        errors.add(new ErrorResponse.FieldViolation("items[" + i + "].jobNumber",
                                "JOB " + rawJob + " is already open."));
                        jobConflict = true;
                    }
                }
            }
            if (!upperJob.isEmpty()) {
                usedJobs.add(upperJob);
            }

            Long lensId = item.getLensProduct() != null ? item.getLensProduct().getId() : null;
            List<Blank> allowedBlanks = resolveSuggestedBlanks(lensId);
            boolean validBlank = draft.getBlankId() != null && allowedBlanks.stream()
                    .anyMatch(b -> b.getId().equals(draft.getBlankId())
                            && b.getBlankCode() != null && !b.getBlankCode().isBlank());
            if (!validBlank) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].blankId",
                        "Select a suggested coded blank."));
            }

            List<OrderEye> eyes = (item.getEyes() != null && !item.getEyes().isEmpty())
                    ? item.getEyes()
                    : orderEyeRepository.findByOrderItemId(item.getId());
            Double reqBase = extractRequestedBase(eyes);
            if (reqBase != null && draft.getBase() != null && Double.compare(draft.getBase(), reqBase) != 0
                    && (draft.getBaseChangeReason() == null || draft.getBaseChangeReason().trim().isEmpty())) {
                errors.add(new ErrorResponse.FieldViolation("items[" + i + "].baseChangeReason",
                        "Base change needs a reason."));
            }

            if (Boolean.TRUE.equals(draft.getDiaSpecial())) {
                Double dia = draft.getDia();
                boolean intDia = dia != null && Double.isFinite(dia) && dia % 1 == 0;
                int diaVal = intDia ? dia.intValue() : -1;
                boolean hasDiaReason = draft.getDiaReason() != null && !draft.getDiaReason().trim().isEmpty();
                if (!intDia || diaVal < DIA_SPECIAL_MIN || diaVal > diaMax || !hasDiaReason) {
                    errors.add(new ErrorResponse.FieldViolation(
                            "items[" + i + "].dia",
                            "Special diameter must be " + DIA_SPECIAL_MIN + "\u2013" + diaMax + " with a reason."));
                }
            }
        }

        if (!errors.isEmpty()) {
            ErrorCode errorCode = jobConflict ? ErrorCode.JOB_NUMBER_IN_USE : ErrorCode.VALIDATION_FAILED;
            throw AppException.withFieldErrors(errorCode, errors, errors.get(0).message());
        }

        List<Long> sortedStageIds = chosenStageIds.stream()
                .distinct()
                .map(stageById::get)
                .sorted(Comparator.comparingInt(ProductionStage::getStageNo))
                .map(ProductionStage::getId)
                .toList();

        orderOperationService.setOrderStages(orderId, sortedStageIds, userId);
        o.setExpectedBlankDate(null);
        saveSetupDraftJson(o, sortedStageIds, drafts, userId);

        // The reused number is freed first: active_job_key allows one open job per number.
        for (ProductionJob reused : reusedJobs) {
            reused.setJobActive(false);
            productionJobRepository.save(reused);
        }
        if (!reusedJobs.isEmpty()) {
            productionJobRepository.flush();
        }
        ProductionJob latestLineageJob = claim == null ? null : productionJobRepository
                .findLineageJobsByOriginalOrderItemId(claim.getOrderItem().getId()).stream()
                .findFirst()
                .orElse(null);

        for (ProductionSetupItemDraftRequest draft : drafts) {
            List<OrderEye> eyes = orderEyeRepository.findByOrderItemId(draft.getItemId());
            for (OrderEye eye : eyes) {
                if (draft.getBase() != null) {
                    eye.setBase(BigDecimal.valueOf(draft.getBase()));
                }
                if (draft.getDia() != null) {
                    eye.setDia(draft.getDia().intValue());
                }
                orderEyeRepository.save(eye);
            }

            String jobNo = draft.getJobNumber().trim().toUpperCase();
            var activeJob = productionJobRepository.findByOrderItemIdAndJobActiveTrue(draft.getItemId());
            if (activeJob.isEmpty()) {
                ProductionJob job = productionJobService.approveAndCreateJob(
                        draft.getItemId(),
                        jobNo,
                        draft.getBlankId(),
                        null,
                        sortedStageIds,
                        userId);
                if (claim != null) {
                    // A "-BH" order produces the warranty rework of the request.
                    job.setAttemptType(AttemptType.WARRANTY_REMAKE);
                    job.setWarrantyRequest(claim);
                    job.setParentJob(latestLineageJob);
                    productionJobRepository.save(job);
                }
            }
        }

        orderStateMachineService.transition(orderId, OrderStatusCode.READY_FOR_PRODUCTION, "Released to production",
                userId);
        if (claim != null) {
            markClaimInProduction(claim.getId(), userId);
        }
        return getLabOrderSummary(orderId);
    }

    /**
     * A warranty rework may keep the JOB number of the lens within WarrantyJobReusePolicy.REUSE_DAYS (file 00 §5,
     * 03/12/2026; the caller checks the window): the open job holding it
     * must belong to the same original order item or an earlier "-BH" order of it, be finished and delivered.
     */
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

    /** A cancelled "-BH" order hands the request back: free → APPROVED_FREE, chargeable → CHARGEABLE. */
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
    public LabOrderSummaryResponse recordWaitingBlank(Long orderId, Map<String, Object> body, Long userId) {
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        ensureInReview(o);

        String expectedDateStr = body != null && body.get("expectedDate") != null
                ? body.get("expectedDate").toString().trim()
                : "";
        LocalDate expectedDate;
        try {
            expectedDate = LocalDate.parse(expectedDateStr);
        } catch (DateTimeParseException ex) {
            throw AppException.withFieldErrors(
                    ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("expectedDate", "Invalid date.")),
                    "Expected date is required and cannot be in the past.");
        }
        if (expectedDate.isBefore(LocalDate.now(VN_ZONE))) {
            throw AppException.withFieldErrors(
                    ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("expectedDate", "Invalid date.")),
                    "Expected date is required and cannot be in the past.");
        }

        String rawNote = body != null && body.get("note") != null ? body.get("note").toString() : "";
        if (rawNote.length() > MAX_REASON_LEN) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Note is limited to " + MAX_REASON_LEN + " characters.");
        }
        String trimmedNote = rawNote.trim().isEmpty() ? null : rawNote.trim();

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
    public LabOrderSummaryResponse cancelOrder(Long orderId, Map<String, Object> body, Long userId) {
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        String currentCode = o.getOrderStatus() != null && o.getOrderStatus().getCode() != null
                ? o.getOrderStatus().getCode().toUpperCase()
                : "";
        if (!CANCELLABLE_STATUSES.contains(currentCode)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        // A "-BH" order (free or chargeable) cannot be cancelled once in production (file 00 §5, 03/12/2026).
        if (o.getWarrantyRequest() != null && OrderStatusCode.IN_PROCESS.name().equals(currentCode)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        if (recallRequestRepository.findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING).isPresent()) {
            throw new AppException(ErrorCode.RECALL_PENDING);
        }

        String rawReason = body != null && body.get("reason") != null ? body.get("reason").toString() : "";
        if (rawReason.trim().isEmpty() || rawReason.length() > MAX_REASON_LEN) {
            throw AppException.withFieldErrors(
                    ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("reason", "Invalid reason.")),
                    "Reason is required (max " + MAX_REASON_LEN + " characters).");
        }
        String trimmedReason = rawReason.trim();

        o.setCloseReason(trimmedReason);
        rxOrderRepository.save(o);

        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(orderId);
        for (ProductionJob job : jobs) {
            if (job.isJobActive() || job.getStatus() == ProductionJobStatus.ACTIVE) {
                List<StageExecution> execs = stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId());
                for (StageExecution exec : execs) {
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
    public LabOrderSummaryResponse restoreOrder(Long orderId, Long userId) {
        RxOrder o = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        String currentCode = o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "";
        if (!"CANCELLED".equalsIgnoreCase(currentCode)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        if (!isCancellationRestorable(orderId)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        WarrantyRequest claim = o.getWarrantyRequest();
        if (claim != null) {
            // Not when the request already has another live "-BH" order or is closed.
            boolean otherLiveOrder = rxOrderRepository.findByWarrantyRequestIdForUpdate(claim.getId()).stream()
                    .anyMatch(other -> !other.getId().equals(orderId)
                            && !OrderStatusCode.CANCELLED.getId().equals(other.getOrderStatus().getId()));
            if (otherLiveOrder
                    || claim.getProcessingStatus() == WarrantyProcessingStatus.CLOSED
                    || claim.getProcessingStatus() == WarrantyProcessingStatus.REJECTED) {
                throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
            }
        }

        List<OrderStatusHistory> histories = orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(orderId);
        OrderStatusHistory cancelHist = (histories != null) ? histories.stream()
                .sorted(Comparator
                        .comparing(OrderStatusHistory::getChangedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(OrderStatusHistory::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .filter(h -> h.getToStatus() != null && "CANCELLED".equalsIgnoreCase(h.getToStatus().getCode()))
                .findFirst()
                .orElse(null) : null;

        if (cancelHist == null || cancelHist.getFromStatus() == null || cancelHist.getFromStatus().getCode() == null) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        String prevCode = cancelHist.getFromStatus().getCode().toUpperCase();
        OrderStatusCode targetStatus;
        if ("IN_PROCESS".equals(prevCode) || "READY_FOR_PRODUCTION".equals(prevCode)) {
            targetStatus = OrderStatusCode.READY_FOR_PRODUCTION;
        } else if ("WAITING_BLANK".equals(prevCode)) {
            targetStatus = OrderStatusCode.WAITING_BLANK;
        } else {
            targetStatus = OrderStatusCode.RECEIVED;
        }

        if (targetStatus == OrderStatusCode.READY_FOR_PRODUCTION) {
            List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId);
            for (OrderItem item : items) {
                List<ProductionJob> itemJobs = productionJobRepository
                        .findByOrderItemIdOrderByAttemptNoAsc(item.getId());
                if (!itemJobs.isEmpty()) {
                    ProductionJob latestJob = itemJobs.get(itemJobs.size() - 1);
                    if (productionJobRepository.existsByJobNoIgnoreCaseAndJobActiveTrue(latestJob.getJobNo())) {
                        throw new AppException(ErrorCode.JOB_NUMBER_IN_USE,
                                "JOB " + latestJob.getJobNo() + " is already open.");
                    }
                    latestJob.setJobActive(true);
                    latestJob.setStatus(ProductionJobStatus.ACTIVE);
                    productionJobRepository.save(latestJob);

                    List<JobLens> lenses = jobLensRepository.findByProductionJobId(latestJob.getId());
                    for (JobLens lens : lenses) {
                        lens.setLensStatus(LensStatus.IN_PRODUCTION);
                        jobLensRepository.save(lens);
                    }

                    List<StageExecution> execs = stageExecutionRepository
                            .findByProductionJobIdOrderBySeqAsc(latestJob.getId());
                    for (StageExecution exec : execs) {
                        exec.setStatus(StageExecutionStatus.NOT_STARTED);
                        exec.setWorker(null);
                        exec.setCoatingBatch(null);
                        exec.setStartedAt(null);
                        exec.setCompletedAt(null);
                        exec.setNgQty(0);
                        exec.setStopReason(null);
                        exec.setFlagged(false);
                        stageExecutionRepository.save(exec);
                    }
                }
            }
        }

        o.setCloseReason(null);
        rxOrderRepository.save(o);

        orderStateMachineService.transition(orderId, targetStatus, "Restored order", userId);
        if (claim != null && targetStatus == OrderStatusCode.READY_FOR_PRODUCTION) {
            markClaimInProduction(claim.getId(), userId);
        }
        return getLabOrderSummary(orderId);
    }

    private boolean isCancellationRestorable(Long orderId) {
        List<CannotProduceReport> cpReports = cannotProduceReportRepository.findByRxOrderId(orderId);
        if (cpReports != null && !cpReports.isEmpty()) {
            return false;
        }
        return !labDispositionRepository.existsByOrderIdAndDecision(orderId, DispositionDecision.CANCELLED);
    }

    @Override
    @Transactional
    public PackingOrderResponse readyToDelivery(Long orderId, Long userId) {
        RxOrder o = orderQueryService.getOrderDetail(orderId);
        if (o.getOrderStatus() == null
                || !OrderStatusCode.IN_PROCESS.name().equalsIgnoreCase(o.getOrderStatus().getCode())) {
            throw new AppException(ErrorCode.BAD_REQUEST,
                    "Đơn hàng phải ở trạng thái Đang sản xuất (IN_PROCESS) mới có thể chuyển sang sẵn sàng giao hàng");
        }

        List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(orderId);
        List<ProductionJob> activeJobs = jobs.stream()
                .filter(ProductionJob::isJobActive)
                .toList();

        if (activeJobs.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Đơn hàng chưa có JOB sản xuất nào");
        }

        // Gate G5: Tất cả tròng kính hiệu lực của đơn hàng (bao gồm tròng tốt ở job cũ khi Remake 1 mắt)
        // phải đạt QC2 PASS (PASS_2 hoặc READY_TO_DELIVERY)
        List<JobLens> allOrderLenses = new ArrayList<>();
        for (ProductionJob job : jobs) {
            allOrderLenses.addAll(jobLensRepository.findByProductionJobId(job.getId()));
        }
        List<JobLens> effectiveLenses = StageExecutionPolicy.effectiveLenses(allOrderLenses).stream()
                .filter(l -> l.getLensStatus() != LensStatus.CANCELLED)
                .toList();
        for (JobLens lens : effectiveLenses) {
            if (lens.getLensStatus() != LensStatus.PASS_2
                    && lens.getLensStatus() != LensStatus.READY_TO_DELIVERY
                    && lens.getLensStatus() != LensStatus.DELIVERED) {
                throw new AppException(ErrorCode.ORDER_NOT_READY,
                        "Đơn hàng chưa đủ điều kiện chuyển sang sẵn sàng giao hàng (các tròng kính phải hoàn thành QC2)");
            }
        }

        if (!activeJobs.stream().allMatch(this::isRouteFinished)) {
            throw new AppException(ErrorCode.ORDER_NOT_READY,
                    "Đơn hàng chưa đủ điều kiện chuyển sang sẵn sàng giao hàng (công đoạn In & Đóng gói chưa hoàn thành)");
        }

        // Cập nhật trạng thái các tròng hiệu lực sang READY_TO_DELIVERY và hoàn thành các active job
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

    private void ensureInReview(RxOrder o) {
        String code = o.getOrderStatus() != null && o.getOrderStatus().getCode() != null
                ? o.getOrderStatus().getCode().toUpperCase()
                : "";
        if (!REVIEW_STATUSES.contains(code) || o.isHoldCredit() || o.isHoldDiscount()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        List<CannotProduceReport> reports = cannotProduceReportRepository.findByRxOrderId(o.getId());
        if (reports != null && !reports.isEmpty()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
    }

    private void ensureSetupEditable(RxOrder o) {
        ensureInReview(o);
        if (recallRequestRepository.findByRxOrderIdAndStatus(o.getId(), RecallRequestStatus.PENDING).isPresent()) {
            throw new AppException(ErrorCode.SETUP_LOCKED);
        }
    }

    private Double extractRequestedBase(List<OrderEye> eyes) {
        if (eyes == null)
            return null;
        return eyes.stream()
                .filter(e -> e.getBase() != null)
                .map(e -> e.getBase().doubleValue())
                .findFirst()
                .orElse(null);
    }

    /**
     * The blanks the current conversion table maps to the lens (GBR-SA-01, GBR-LL-08); empty when it maps none,
     * so release refuses every blank and the Lab Leader records Waiting Blank or Cannot produce instead.
     */
    private List<Blank> resolveSuggestedBlanks(Long lensId) {
        if (lensId == null) {
            return List.of();
        }

        return blankRepository.findCompatibleBlanks(lensId);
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
            draftMap.put("savedBy", resolveActorName(userId, usernameFallback));
            o.setSetupDraft(objectMapper.writeValueAsString(draftMap));
            rxOrderRepository.save(o);
        } catch (Exception e) {
            log.warn("Failed to serialize setup draft for order {}: {}", o.getId(), e.getMessage());
        }
    }

    private String resolveActorName(Long userId, String fallback) {
        if (userId == null)
            return fallback;
        Optional<Employee> emp = employeeRepository.findByUserId(userId);
        if (emp.isPresent() && emp.get().getFullName() != null && !emp.get().getFullName().isBlank()) {
            return emp.get().getFullName();
        }
        return userRepository.findById(userId)
                .map(u -> u.getUsername() != null ? u.getUsername() : fallback)
                .orElse(fallback);
    }

    private String resolveUserDisplayName(User user, String fallback) {
        if (user == null)
            return fallback;
        if (user.getId() != null) {
            Optional<Employee> emp = employeeRepository.findByUserId(user.getId());
            if (emp.isPresent() && emp.get().getFullName() != null && !emp.get().getFullName().isBlank()) {
                return emp.get().getFullName();
            }
        }
        return user.getUsername() != null ? user.getUsername() : fallback;
    }
}
