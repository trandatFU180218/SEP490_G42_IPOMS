package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.service.production.LabOrderService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class LabOrderServiceImpl implements LabOrderService {

    private final RxOrderRepository rxOrderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final RecallRequestRepository recallRequestRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final ProductionJobRepository productionJobRepository;
    private final JobLensRepository jobLensRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;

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
            "CANCELLED"
    );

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
                if (code == null || code.isBlank()) continue;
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
                        boolean matchCode = o.getOrderCode() != null && o.getOrderCode().toLowerCase().contains(searchPattern);
                        boolean matchCust = o.getCustomerName() != null && o.getCustomerName().toLowerCase().contains(searchPattern);
                        return matchCode || matchCust;
                    }
                    return true;
                })
                .map(this::mapToLabSummary)
                .sorted((a, b) -> {
                    if (cancelSort != null) {
                        LocalDateTime ca = a.getCancellation() != null ? a.getCancellation().getCancelledAt() : null;
                        LocalDateTime cb = b.getCancellation() != null ? b.getCancellation().getCancelledAt() : null;
                        if (ca == null && cb == null) return b.getId().compareTo(a.getId());
                        if (ca == null) return 1;
                        if (cb == null) return -1;
                        int cmp = ca.compareTo(cb);
                        return cancelSort.isDescending() ? -cmp : cmp;
                    }
                    // Default sort: Due date ascending (soonest due first, urgent prioritization)
                    if (a.getDueDate() == null && b.getDueDate() == null) return b.getId().compareTo(a.getId());
                    if (a.getDueDate() == null) return 1;
                    if (b.getDueDate() == null) return -1;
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
                    if (searchPattern == null) return true;
                    boolean matchOrder = o.getOrderCode() != null && o.getOrderCode().toLowerCase().contains(searchPattern);
                    if (matchOrder) return true;
                    List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(o.getId());
                    return jobs.stream().anyMatch(j -> j.getJobNo() != null && j.getJobNo().toLowerCase().contains(searchPattern));
                })
                .map(this::mapToPackingOrder)
                .sorted((PackingOrderResponse a, PackingOrderResponse b) -> {
                    if (a.getDueDate() == null && b.getDueDate() == null) return b.getId().compareTo(a.getId());
                    if (a.getDueDate() == null) return 1;
                    if (b.getDueDate() == null) return -1;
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
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đơn hàng: " + orderId));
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

        for (ProductionJob job : activeJobs) {
            List<JobLens> lenses = jobLensRepository.findByProductionJobId(job.getId());
            boolean allPassedQc2 = true;
            for (JobLens l : lenses) {
                if (l.getLensStatus() != LensStatus.PASS_2
                        && l.getLensStatus() != LensStatus.READY_TO_DELIVERY
                        && l.getLensStatus() != LensStatus.DELIVERED) {
                    allPassedQc2 = false;
                    String eye = (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                            ? l.getOrderEye().getSide().name() : null;
                    pendingLenses.add(PackingOrderResponse.PendingLensDto.builder()
                            .jobNumber(job.getJobNo())
                            .eye(eye)
                            .lensStatus(l.getLensStatus() != null ? l.getLensStatus().name() : null)
                            .build());
                }
            }
            if (allPassedQc2 && !lenses.isEmpty()) {
                finishedJobCount++;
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

    private LabOrderSummaryResponse mapToLabSummary(RxOrder o) {
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(o.getId());
        int itemCount = (items != null) ? items.size() : 0;
        String statusCode = o.getOrderStatus() != null && o.getOrderStatus().getCode() != null
                ? o.getOrderStatus().getCode() : "RECEIVED";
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
        List<OrderStatusHistory> histories = orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(o.getId());
        List<OrderStatusHistory> sortedHistories = (histories != null)
                ? histories.stream()
                        .sorted(Comparator.comparing(OrderStatusHistory::getChangedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                                .thenComparing(OrderStatusHistory::getId, Comparator.nullsLast(Comparator.reverseOrder())))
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
                        .previousStatus(cancelHist.getFromStatus() != null && cancelHist.getFromStatus().getCode() != null
                                ? cancelHist.getFromStatus().getCode() : "RECEIVED")
                        .reasonCategory(null)
                        .reason(cancelHist.getReason() != null ? cancelHist.getReason() : (o.getCloseReason() != null ? o.getCloseReason() : ""))
                        .cancelledBy(cancelledBy)
                        .cancelledAt(cancelHist.getChangedAt())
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

    private String resolveActorName(Long userId, String fallback) {
        if (userId == null) return fallback;
        Optional<Employee> emp = employeeRepository.findByUserId(userId);
        if (emp.isPresent() && emp.get().getFullName() != null && !emp.get().getFullName().isBlank()) {
            return emp.get().getFullName();
        }
        return userRepository.findById(userId)
                .map(u -> u.getUsername() != null ? u.getUsername() : fallback)
                .orElse(fallback);
    }

    private String resolveUserDisplayName(User user, String fallback) {
        if (user == null) return fallback;
        if (user.getId() != null) {
            Optional<Employee> emp = employeeRepository.findByUserId(user.getId());
            if (emp.isPresent() && emp.get().getFullName() != null && !emp.get().getFullName().isBlank()) {
                return emp.get().getFullName();
            }
        }
        return user.getUsername() != null ? user.getUsername() : fallback;
    }
}
