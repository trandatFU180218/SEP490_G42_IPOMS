package vn.ipoms.service.production.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.service.production.LabOrderService;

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
                    // Default sort: Due date ascending (soonest due first, urgent prioritization)
                    if (a.getDueDate() == null && b.getDueDate() == null) return b.getId().compareTo(a.getId());
                    if (a.getDueDate() == null) return 1;
                    if (b.getDueDate() == null) return -1;
                    return a.getDueDate().compareTo(b.getDueDate());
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
                .map(o -> {
                    List<ProductionJob> jobs = productionJobRepository.findByRxOrderId(o.getId());
                    List<ProductionJob> activeJobs = jobs.stream()
                            .filter(ProductionJob::isJobActive)
                            .toList();

                    int jobCount = activeJobs.size();
                    int finishedJobCount = (int) activeJobs.stream()
                            .filter(j -> j.getStatus() == ProductionJobStatus.COMPLETED)
                            .count();

                    boolean canMarkReady = ("IN_PROCESS".equalsIgnoreCase(o.getOrderStatus().getCode())
                            && jobCount > 0
                            && finishedJobCount == jobCount);

                    return PackingOrderResponse.builder()
                            .id(o.getId())
                            .orderCode(o.getOrderCode())
                            .status(o.getOrderStatus().getCode())
                            .isUrgent(o.isUrgent())
                            .dueDate(o.getExpectedDate())
                            .jobCount(jobCount)
                            .finishedJobCount(finishedJobCount)
                            .canMarkReady(canMarkReady)
                            .build();
                })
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

    private LabOrderSummaryResponse mapToLabSummary(RxOrder o) {
        List<OrderItem> items = orderItemRepository.findByRxOrderIdOrderByLineNoAsc(o.getId());
        int itemCount = (items != null) ? items.size() : 0;

        // Cannot produce details
        LabOrderSummaryResponse.CannotProduceInfo cpInfo = null;
        List<CannotProduceReport> cReports = cannotProduceReportRepository.findByRxOrderId(o.getId());
        if (cReports != null && !cReports.isEmpty()) {
            CannotProduceReport cp = cReports.get(cReports.size() - 1);
            cpInfo = LabOrderSummaryResponse.CannotProduceInfo.builder()
                    .reasonCategory(cp.getReasonCategory() != null ? cp.getReasonCategory().getName() : null)
                    .reason(cp.getExplanation())
                    .reportedBy(cp.getCreatedBy() != null ? "EMP" + cp.getCreatedBy() : "Lab Leader")
                    .reportedAt(cp.getCreatedAt())
                    .build();
        }

        // Recall request status
        List<RecallRequest> recalls = recallRequestRepository.findByRxOrderIdOrderByRequestedAtDesc(o.getId());
        String recallStatus = (recalls != null && !recalls.isEmpty()) ? recalls.get(0).getStatus().name() : null;

        // Cancellation details
        LabOrderSummaryResponse.CancellationInfo cancelInfo = null;
        if (o.getOrderStatus() != null && "CANCELLED".equalsIgnoreCase(o.getOrderStatus().getCode())) {
            List<OrderStatusHistory> histories = orderStatusHistoryRepository.findByRxOrderIdOrderByChangedAtDesc(o.getId());
            OrderStatusHistory cancelHist = (histories != null) ? histories.stream()
                    .filter(h -> h.getToStatus() != null && "CANCELLED".equalsIgnoreCase(h.getToStatus().getCode()))
                    .findFirst()
                    .orElse(null) : null;
            if (cancelHist != null) {
                cancelInfo = LabOrderSummaryResponse.CancellationInfo.builder()
                        .previousStatus(cancelHist.getFromStatus() != null && cancelHist.getFromStatus().getCode() != null
                                ? cancelHist.getFromStatus().getCode() : null)
                        .reasonCategory(null) // BE thiếu field reasonCategory trong order_status_history
                        .reason(cancelHist.getReason() != null ? cancelHist.getReason() : "")
                        .cancelledBy(cancelHist.getChangedBy() != null ? cancelHist.getChangedBy().getUsername() : "System")
                        .cancelledAt(cancelHist.getChangedAt())
                        .build();
            }
        }

        return LabOrderSummaryResponse.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .status(o.getOrderStatus() != null ? o.getOrderStatus().getCode() : "RECEIVED")
                .customerName(o.getCustomerName() != null ? o.getCustomerName() : "")
                .isUrgent(o.isUrgent())
                .dueDate(o.getExpectedDate())
                .itemCount(itemCount)
                .onHold(o.isHoldCredit() || o.isHoldDiscount())
                .expectedBlankDate(o.getExpectedBlankDate())
                .waitingBlankNote(null) // BE THIEU FIELD waiting_blank_note
                .cannotProduce(cpInfo)
                .recallStatus(recallStatus)
                .cancellation(cancelInfo)
                .build();
    }
}
