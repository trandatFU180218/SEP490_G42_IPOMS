package vn.ipoms.service.warranty.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.warranty.WarrantyTicketFilter;
import vn.ipoms.dto.response.warranty.WarrantyTicketDetailResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketItemResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRequestRowResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketResponse;
import vn.ipoms.dto.response.warranty.WarrantyTicketRowResponse;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.DeliveryStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository.TicketRequestCounts;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketSpecifications;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.production.CancelledOrderLine;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.warranty.WarrantyTicketService;
import vn.ipoms.util.DateTimeUtils;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class WarrantyTicketServiceImpl implements WarrantyTicketService {

    private final WarrantyTicketRepository warrantyTicketRepository;
    private final RxOrderRepository rxOrderRepository;
    private final CodeGeneratorService codeGeneratorService;
    private final DeliveryItemRepository deliveryItemRepository;
    private final EmployeeRepository employeeRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductionJobRepository productionJobRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;
    private final JobLensRepository jobLensRepository;

    private static final String REMAKE_DELIVERED_REASON = "Warranty remake delivered";

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyTicket createWarrantyTicket(
            Long rxOrderId, WarrantyTicketSource source, Long createdByUserId) {
        if (source == WarrantyTicketSource.MANUAL) {
            return createManualWarrantyTicket(rxOrderId, createdByUserId);
        }

        RxOrder order = lockOrderWithoutTicket(rxOrderId);
        return saveTicket(order, WarrantyTicketSource.AUTO, createdByUserId);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<WarrantyRequest> closeRequestsForDeliveredRemake(Long rxOrderId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(rxOrderId)
                .orElseThrow(ResourceNotFoundException::new);
        // "-BH" order: the request it was created for. Original order: the requests whose remake runs on its items.
        List<WarrantyRequest> linked = order.getWarrantyRequest() != null
                ? List.of(order.getWarrantyRequest())
                : warrantyRequestRepository.findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(rxOrderId).stream()
                        .filter(request -> request.getProcessingStatus() == WarrantyProcessingStatus.IN_PRODUCTION)
                        .toList();
        List<WarrantyRequest> closed = linked.stream()
                .filter(request -> request.getProcessingStatus() != WarrantyProcessingStatus.CLOSED
                        && request.getProcessingStatus() != WarrantyProcessingStatus.REJECTED)
                .toList();
        LocalDateTime now = DateTimeUtils.now();
        for (WarrantyRequest request : closed) {
            // Table 2.12 "Closed": result, closure reason and time kept; the system closes it (no employee).
            request.setProcessingStatus(WarrantyProcessingStatus.CLOSED);
            request.setClosedAt(now);
            request.setCloseReason(REMAKE_DELIVERED_REASON);
        }
        return closed;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyTicketResponse createManualWarrantyTicket(Long orderId) {
        Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

        WarrantyTicket ticket = createManualWarrantyTicket(orderId, userId);
        return WarrantyTicketResponse.from(ticket);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WarrantyTicket createManualWarrantyTicket(Long rxOrderId, Long csUserId) {
        if (csUserId == null) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }

        RxOrder order = lockOrderWithoutTicket(rxOrderId);
        if (!OrderStatusCode.SUCCESS_DELIVERY.name().equals(order.getOrderStatus().getCode())
                || order.getWarrantyRequest() != null) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        if (deliveryItemRepository
                .findLatestSuccessfulDeliveryAt(rxOrderId, DeliveryStatus.SUCCESS)
                .orElse(order.getDeliveredDate()) == null) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        return saveTicket(order, WarrantyTicketSource.MANUAL, csUserId);
    }

    private RxOrder lockOrderWithoutTicket(Long rxOrderId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(rxOrderId)
                .orElseThrow(ResourceNotFoundException::new);

        if (warrantyTicketRepository.existsByRxOrderId(rxOrderId)) {
            throw new AppException(ErrorCode.WARRANTY_TICKET_EXISTS);
        }
        return order;
    }

    private WarrantyTicket saveTicket(
            RxOrder order, WarrantyTicketSource source, Long createdByUserId) {
        return warrantyTicketRepository.save(WarrantyTicket.builder()
                .ticketCode(codeGeneratorService.generateWarrantyTicketCode())
                .rxOrder(order)
                .source(source)
                .createdBy(createdByUserId)
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WarrantyTicketRowResponse> searchTickets(
            WarrantyTicketFilter filter, Pageable pageable) {
        var spec = WarrantyTicketSpecifications.match(
                filter.getSource(),
                filter.getKeyword(),
                filter.getCreatedFrom(),
                filter.getCreatedTo(),
                filter.getValidFrom(),
                filter.getValidTo(),
                filter.isHasNew(),
                filter.isHasOngoing());

        Page<WarrantyTicket> tickets = warrantyTicketRepository.findAll(spec, pageable);
        Map<Long, WarrantyTicketRowResponse> rows = buildTicketRows(tickets.getContent());
        return tickets.map(ticket -> rows.get(ticket.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyTicketDetailResponse getTicketDetail(Long ticketId) {
        WarrantyTicket ticket = warrantyTicketRepository.findWithDetailsById(ticketId)
                .orElseThrow(ResourceNotFoundException::new);
        return toTicketDetail(ticket);
    }

    @Override
    @Transactional(readOnly = true)
    public WarrantyTicketDetailResponse getTicketDetailByOrderId(Long orderId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        WarrantyRequest warrantyRequest = order.getWarrantyRequest();
        Long originalOrderId = warrantyRequest == null
                ? order.getId()
                : warrantyRequest.getOrderItem().getRxOrder().getId();

        WarrantyTicket ticket = warrantyTicketRepository.findByRxOrderId(originalOrderId)
                .orElseThrow(ResourceNotFoundException::new);
        return toTicketDetail(ticket);
    }

    private WarrantyTicketDetailResponse toTicketDetail(WarrantyTicket ticket) {
        Long orderId = ticket.getRxOrder().getId();

        List<WarrantyTicketRequestRowResponse> requests = warrantyRequestRepository
                .findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(orderId)
                .stream()
                .map(this::toRequestRow)
                .toList();

        return new WarrantyTicketDetailResponse(
                buildTicketRows(List.of(ticket)).get(ticket.getId()),
                getCoveredItems(orderId),
                requests);
    }

    private Map<Long, WarrantyTicketRowResponse> buildTicketRows(List<WarrantyTicket> tickets) {
        if (tickets.isEmpty()) {
            return Map.of();
        }

        List<Long> orderIds = tickets.stream()
                .map(ticket -> ticket.getRxOrder().getId())
                .distinct()
                .toList();
        List<Long> creatorIds = tickets.stream()
                .filter(ticket -> ticket.getSource() == WarrantyTicketSource.MANUAL)
                .map(WarrantyTicket::getCreatedBy)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, LocalDateTime> deliveryDates = new HashMap<>();
        for (var row : deliveryItemRepository.findLatestSuccessfulDeliveryDates(
                orderIds, DeliveryStatus.SUCCESS)) {
            deliveryDates.put(row.getOrderId(), row.getDeliveredAt());
        }

        Map<Long, TicketRequestCounts> requestCounts = new HashMap<>();
        for (var row : warrantyRequestRepository.countRequestsByOrderIds(
                orderIds, WarrantyRequestStatus.SUBMITTED, WarrantyRequestStatus.ACCEPTED,
                WarrantyProcessingStatus.CLOSED)) {
            requestCounts.put(row.getOrderId(), row);
        }

        Map<Long, String> employeeCodes = new HashMap<>();
        if (!creatorIds.isEmpty()) {
            for (var employee : employeeRepository.findByUserIdIn(creatorIds)) {
                employeeCodes.put(employee.getUser().getId(), employee.getEmployeeCode());
            }
        }

        Map<Long, WarrantyTicketRowResponse> rows = new HashMap<>();
        for (WarrantyTicket ticket : tickets) {
            RxOrder order = ticket.getRxOrder();
            Long orderId = order.getId();
            LocalDateTime deliveredAt = deliveryDates.get(orderId);
            if (deliveredAt == null) {
                deliveredAt = order.getDeliveredDate();
            }

            TicketRequestCounts counts = requestCounts.get(orderId);
            String createdBy = ticket.getSource() == WarrantyTicketSource.AUTO
                    ? "System"
                    : employeeCodes.get(ticket.getCreatedBy());

            rows.put(ticket.getId(), new WarrantyTicketRowResponse(
                    ticket.getId(),
                    ticket.getTicketCode(),
                    orderId,
                    order.getOrderCode(),
                    order.getDealer().getName(),
                    order.getBranch() == null ? null : order.getBranch().getName(),
                    deliveredAt,
                    deliveredAt == null ? null : deliveredAt.plusMonths(12),
                    counts == null ? 0L : counts.getNewRequestCount(),
                    counts != null && counts.getOngoingRequestCount() > 0,
                    createdBy,
                    ticket.getCreatedAt()));
        }
        return rows;
    }

    private List<WarrantyTicketItemResponse> getCoveredItems(Long orderId) {
        Map<Long, String> originalJobNumbers = new HashMap<>();
        productionJobRepository.findByRxOrderId(orderId).stream()
                .filter(job -> job.getAttemptType() == AttemptType.ORIGINAL)
                .sorted(Comparator.comparing(ProductionJob::getAttemptNo)
                        .thenComparing(ProductionJob::getId))
                .forEach(job -> originalJobNumbers.putIfAbsent(
                        job.getOrderItem().getId(), job.getJobNo()));

        // Lines cancelled by the Lab Leader (UC-LL-08) were never delivered and are not covered.
        return orderItemRepository.findByRxOrderIdOrderByLineNoAsc(orderId).stream()
                .filter(item -> !CancelledOrderLine.isCancelled(
                        jobLensRepository.findByProductionJobOrderItemId(item.getId())))
                .map(item -> new WarrantyTicketItemResponse(
                        item.getId(),
                        item.getLensProduct() == null ? null : item.getLensProduct().getNameDaisy(),
                        item.getEyes().stream().map(OrderEye::getSide).distinct().sorted().toList(),
                        originalJobNumbers.get(item.getId())))
                .toList();
    }

    private WarrantyTicketRequestRowResponse toRequestRow(WarrantyRequest request) {
        var item = request.getOrderItem();
        return new WarrantyTicketRequestRowResponse(
                request.getId(),
                request.getRequestCode(),
                request.getRequestedAt(),
                request.getRequestedBy().getUsername(),
                item.getId(),
                item.getLensProduct() == null ? null : item.getLensProduct().getNameDaisy(),
                request.getEye(),
                request.getDefectGroup().getName(),
                request.getRequestStatus(),
                request.getProcessingStatus(),
                request.getOldLensStatus(),
                request.getWarrantyResult(),
                request.getCloseReason());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteTicket(Long ticketId, String reason) {
        Long csUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        deleteTicket(ticketId, csUserId, reason);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteTicket(Long ticketId, Long csUserId, String reason) {
        if (csUserId == null) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }
        if (reason == null || reason.isBlank() || reason.length() > 255) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        Long orderId = warrantyTicketRepository.findById(ticketId)
                .map(ticket -> ticket.getRxOrder().getId())
                .orElseThrow(ResourceNotFoundException::new);

        rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        WarrantyTicket ticket = warrantyTicketRepository.findByRxOrderId(orderId)
                .filter(activeTicket -> activeTicket.getId().equals(ticketId))
                .orElseThrow(ResourceNotFoundException::new);

        if (warrantyRequestRepository.existsByOrderItemRxOrderId(orderId)) {
            throw new AppException(ErrorCode.WARRANTY_TICKET_HAS_REQUESTS);
        }

        ticket.setDeletedAt(DateTimeUtils.now());
        ticket.setDeletedBy(csUserId);
        ticket.setDeleteReason(reason.strip());
    }
}
