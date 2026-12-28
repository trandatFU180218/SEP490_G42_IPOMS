package vn.ipoms.service.order.impl;


import java.math.BigDecimal;


import java.util.ArrayList;


import java.util.List;

import java.util.Map;

import java.util.Objects;

import java.util.Optional;

import java.util.Set;


import java.util.stream.Collectors;


import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Sort;

import org.springframework.data.jpa.domain.Specification;

import org.springframework.stereotype.Service;

import org.springframework.web.multipart.MultipartFile;

import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import vn.ipoms.dto.PageResponse;

import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;


import vn.ipoms.dto.request.order.RxOrderFilter;


import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.request.order.WithdrawRxOrderRequest;

import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;


import vn.ipoms.dto.response.order.OrderPhotoFile;


import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;

import vn.ipoms.dto.response.order.RxOrderSummaryResponse;

import vn.ipoms.dto.response.order.SubmitRxOrderResponse;

import vn.ipoms.entity.account.Employee;


import vn.ipoms.entity.dealer.Branch;

import vn.ipoms.entity.dealer.Dealer;


import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.ApprovalRequestType;


import vn.ipoms.entity.enums.DealerStatus;

import vn.ipoms.entity.enums.DiscountInput;


import vn.ipoms.entity.enums.OrderStatusCode;


import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.RoleCode;


import vn.ipoms.entity.order.OrderItem;


import vn.ipoms.entity.order.OrderStatus;

import vn.ipoms.entity.order.OrderStatusHistory;

import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;

import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.exception.ErrorCode;

import vn.ipoms.exception.ResourceNotFoundException;


import vn.ipoms.entity.common.Attachment;

import vn.ipoms.repository.account.EmployeeRepository;

import vn.ipoms.repository.account.UserRepository;

import vn.ipoms.repository.approval.ApprovalRequestRepository;

import vn.ipoms.repository.approval.CreditRequestRepository;


import vn.ipoms.repository.common.AttachmentRepository;


import vn.ipoms.repository.order.OrderStatusHistoryRepository;

import vn.ipoms.repository.order.OrderStatusRepository;

import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;


import vn.ipoms.security.SecurityUtils;


import vn.ipoms.infrastructure.storage.FileStorageService;

import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.OrderStageProgressService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.service.order.common.RxOrderAccessScope;
import vn.ipoms.service.order.common.RxOrderCodeGenerator;
import vn.ipoms.service.order.common.RxOrderDetailMapper;
import vn.ipoms.service.order.detail.RxOrderProgressLoader;
import vn.ipoms.service.order.query.RxOrderExportWriter;
import vn.ipoms.service.order.query.RxOrderListQueryBuilder;
import vn.ipoms.service.order.query.RxOrderSummaryMapper;
import vn.ipoms.service.order.submit.RxOrderHeaderResolver;
import vn.ipoms.service.order.submit.RxOrderHoldPolicy;
import vn.ipoms.service.order.submit.RxOrderPhotoStorage;
import vn.ipoms.service.order.submit.RxOrderPricingCalculator;
import vn.ipoms.service.order.warranty.FreeWarrantyOrderBuilder;
import vn.ipoms.service.order.warranty.WarrantySubmitRequestBuilder;
import vn.ipoms.service.warranty.WarrantyJobReusePolicy;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;

import vn.ipoms.util.DateTimeUtils;

import vn.ipoms.util.StringUtils;


@Slf4j
@Service

@RequiredArgsConstructor

public class RxOrderServiceImpl implements RxOrderService {


    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Statuses never counted in open orders (GBR-AC-03); Draft has no submittedAt. */

    private static final Set<Long> RECALL_ALLOWED_STATUS_IDS = Set.of(
            OrderStatusCode.PENDING.getId(),
            OrderStatusCode.RECEIVED.getId(),
            OrderStatusCode.WAITING_BLANK.getId(),
            OrderStatusCode.READY_FOR_PRODUCTION.getId());

    private static final Set<Long> RECALL_PRODUCTION_STARTED_STATUS_IDS = Set.of(
            OrderStatusCode.IN_PROCESS.getId(),
            OrderStatusCode.READY_TO_DELIVERY.getId(),
            OrderStatusCode.ON_DELIVERING.getId(),
            OrderStatusCode.SUCCESS_DELIVERY.getId(),
            OrderStatusCode.FAIL_DELIVERY.getId(),
            OrderStatusCode.WARRANTY_IN_PROGRESS.getId());

    private static final Set<Long> OPEN_ORDER_EXCLUDED_STATUS_IDS = Set.of(

            OrderStatusCode.RETURNED.getId(), OrderStatusCode.CANCELLED.getId());


    private static final int MAX_ORDER_EXPORT_ROWS = 10_000;


    private final RxOrderRepository rxOrderRepository;

    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final OrderItemRepository orderItemRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;
    private final WarrantyTicketRepository warrantyTicketRepository;
    private final ProductionJobRepository productionJobRepository;
    private final RecallRequestRepository recallRequestRepository;
    private final OrderStateMachineService orderStateMachineService;
    private final OrderOperationService orderOperationService;
    private final OrderStatusRepository orderStatusRepository;

    private final OrderStatusHistoryRepository orderStatusHistoryRepository;


    private final EmployeeRepository employeeRepository;

    private final UserRepository userRepository;


    private final ApprovalRequestRepository approvalRequestRepository;

    private final CreditRequestRepository creditRequestRepository;


    private final AttachmentRepository attachmentRepository;

    private final FileStorageService fileStorageService;


    private final OrderStageProgressService orderStageProgressService;
    private final RxOrderHeaderResolver headerResolver;
    private final RxOrderPricingCalculator pricingCalculator;
    private final RxOrderHoldPolicy holdPolicy;
    private final RxOrderCodeGenerator orderCodeGenerator;
    private final RxOrderPhotoStorage photoStorage;
    private final RxOrderAccessScope accessScope;
    private final RxOrderDetailMapper detailMapper;
    private final RxOrderProgressLoader progressLoader;
    private final RxOrderListQueryBuilder listQueryBuilder;
    private final RxOrderSummaryMapper summaryMapper;
    private final RxOrderExportWriter exportWriter;
    private final WarrantySubmitRequestBuilder warrantySubmitRequestBuilder;
    private final FreeWarrantyOrderBuilder freeWarrantyOrderBuilder;


    @Override

    @Transactional

    public SubmitRxOrderResponse submit(
            SubmitRxOrderRequest request, List<MultipartFile> photos) {
        List<MultipartFile> files = photoStorage.validatePhotos(photos);

        Long userId = currentUserId();

        RxOrder order = RxOrder.builder().createdBy(userId).build();

        headerResolver.fillHeader(order, request, userId);
        SubmitRxOrderResponse response = submitOrder(order, request, userId, null);

        photoStorage.saveSubmittedPhotos(order, userId, files);
        return response;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SubmitRxOrderResponse submitWarrantyOrder(
            Long warrantyRequestId, CreateWarrantyOrderRequest request) {
        if (!SecurityUtils.hasRole(RoleCode.CS.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        Long userId = currentUserId();

        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(warrantyRequestId)
                .orElseThrow(ResourceNotFoundException::new);
        if (claim.getProcessingStatus() != WarrantyProcessingStatus.CHARGEABLE) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        OrderItem originalItem = claim.getOrderItem();
        RxOrder originalOrder = rxOrderRepository
                .findByIdAndDeletedFalseForUpdate(originalItem.getRxOrder().getId())
                .orElseThrow(ResourceNotFoundException::new);

        Dealer dealer = headerResolver.findDealer(originalOrder.getDealer().getId(), true)
                .orElseThrow(ResourceNotFoundException::new);
        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // One live "-BH" order per request: a second one only after the first was cancelled.
        if (hasLiveWarrantyOrder(claim.getId())) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        SubmitRxOrderRequest submitRequest = warrantySubmitRequestBuilder.build(claim, request);
        RxOrder order = RxOrder.builder()
                .createdBy(userId)
                .dealer(dealer)
                .branch(originalOrder.getBranch())
                .salesEmployee(originalOrder.getSalesEmployee())
                .orderSource(originalOrder.getOrderSource())
                .warrantyRequest(claim)
                .orderCode(orderCodeGenerator.generateWarranty(originalOrder))
                .discountInput(request.discountInput())
                .build();

        headerResolver.fillEditableFields(order, submitRequest);

        BigDecimal warrantyDiscountAmount = null;
        if (request.discountInput() == DiscountInput.PERCENT) {
            if (request.discountValue().compareTo(HUNDRED) > 0) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            order.setDiscountPct(request.discountValue());
        } else {
            warrantyDiscountAmount = request.discountValue();
        }

        return submitOrder(order, submitRequest, userId, null, warrantyDiscountAmount);
    }

    /**
     * Free warranty rework (file 00 §5, update 03/12/2026): a "-BH" order at 0 VND made straight into
     * RECEIVED, with only the eyes of the request, the stages of the original order and a setup draft
     * prefilled from the newest job of the same lens. Called in the QC transaction and by the Lab Leader
     * for a request that has no live order; returns the live order when there already is one.
     */
    @Override
    @Transactional
    public Long createFreeWarrantyOrder(Long warrantyRequestId, Long actorUserId) {
        WarrantyRequest claim = warrantyRequestRepository.findByIdForUpdate(warrantyRequestId)
                .orElseThrow(ResourceNotFoundException::new);
        if (claim.getRequestStatus() != WarrantyRequestStatus.ACCEPTED
                || claim.getProcessingStatus() != WarrantyProcessingStatus.APPROVED_FREE) {
            throw new AppException(ErrorCode.WARRANTY_REQUEST_UPDATE_NOT_ALLOWED);
        }
        Optional<RxOrder> live = rxOrderRepository.findByWarrantyRequestIdForUpdate(claim.getId()).stream()
                .filter(order -> !OrderStatusCode.CANCELLED.getId().equals(order.getOrderStatus().getId()))
                .findFirst();
        if (live.isPresent()) {
            return live.get().getId();
        }

        OrderItem originalItem = claim.getOrderItem();
        RxOrder originalOrder = rxOrderRepository
                .findByIdAndDeletedFalseForUpdate(originalItem.getRxOrder().getId())
                .orElseThrow(ResourceNotFoundException::new);

        RxOrder order = RxOrder.builder()
                .createdBy(actorUserId)
                .dealer(originalOrder.getDealer())
                .branch(originalOrder.getBranch())
                .salesEmployee(originalOrder.getSalesEmployee())
                .orderSource(originalOrder.getOrderSource())
                .storeStaffName(originalOrder.getStoreStaffName())
                .customerName(originalOrder.getCustomerName())
                .customerPhone(originalOrder.getCustomerPhone())
                .contactAddress(originalOrder.getContactAddress())
                .note(originalOrder.getNote())
                .warrantyRequest(claim)
                .orderCode(orderCodeGenerator.generateWarranty(originalOrder))
                .submittedAt(DateTimeUtils.now())
                .orderStatus(findStatus(OrderStatusCode.RECEIVED))
                .build();

        OrderItem item = freeWarrantyOrderBuilder.copyItem(originalItem, claim.getEye());
        item.setLineNo(1);
        order.addItem(item);
        rxOrderRepository.saveAndFlush(order);
        saveHistory(order, null, order.getOrderStatus(), actorUserId);

        List<ProductionJob> lineage = productionJobRepository
                .findLineageJobsByOriginalOrderItemId(originalItem.getId());
        List<Long> stageIds = freeWarrantyOrderBuilder.originalStageIds(originalOrder.getId(), lineage);
        if (!stageIds.isEmpty()) {
            orderOperationService.setOrderStages(order.getId(), stageIds, actorUserId);
        }
        // File 00 §5 (03/12/2026): within WarrantyJobReusePolicy.REUSE_DAYS of the original JOB the old JOB number is
        // kept; after that it is left empty for the Lab Leader to enter a new one. The specs are copied either way.
        boolean keepJobNumber = WarrantyJobReusePolicy.canKeepJobNumber(
                WarrantyJobReusePolicy.originalJobDate(lineage, originalItem.getId()), DateTimeUtils.today());
        order.setSetupDraft(freeWarrantyOrderBuilder.prefilledSetupDraft(item, stageIds, lineage, keepJobNumber, actorUserId));
        rxOrderRepository.save(order);
        return order.getId();
    }

    private boolean hasLiveWarrantyOrder(Long warrantyRequestId) {
        return rxOrderRepository.findByWarrantyRequestIdForUpdate(warrantyRequestId).stream()
                .anyMatch(order -> !OrderStatusCode.CANCELLED.getId().equals(order.getOrderStatus().getId()));
    }


    @Override
    @Transactional
    public RxOrderResponse resubmitReturnedOrder(Long id, ResubmitRxOrderRequest request) {
        Long userId = currentUserId();
        boolean branch = SecurityUtils.hasRole(RoleCode.BRANCH.name());
        boolean dealerAccount = SecurityUtils.hasRole(RoleCode.DEALER.name());
        boolean sales = SecurityUtils.hasRole(RoleCode.SALES.name());

        if ((!branch && !dealerAccount && !sales)
                || (branch && SecurityUtils.getCurrentBranchScope().isEmpty())
                || ((branch || dealerAccount) && SecurityUtils.getCurrentDealerScope().isEmpty())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);

        try {
            accessScope.findVisibleOrder(id, userId);
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        requireNotWarrantyOrder(order);

        if (!Objects.equals(request.getVersion(), order.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }

        OrderStatus fromStatus = order.getOrderStatus();
        if (!OrderStatusCode.RETURNED.getId().equals(fromStatus.getId())) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        Dealer dealer = headerResolver.findDealer(order.getDealer().getId(), true)
                .orElseThrow(ResourceNotFoundException::new);
        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        boolean canEditDiscount = sales && !branch && !dealerAccount;
        if (!canEditDiscount
                && order.getDiscountPct().compareTo(dealer.getDefaultDiscountPct()) > 0) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        clearItems(order);
        headerResolver.fillEditableFields(order, request);

        if (canEditDiscount) {
            order.setDiscountInput(
                    Objects.requireNonNullElse(request.getDiscountInput(), DiscountInput.PERCENT));
            order.setDiscountPct(
                    Objects.requireNonNullElse(request.getDiscountPct(), order.getDiscountPct()));
        } else {
            order.setDiscountInput(DiscountInput.PERCENT);
        }

        order.setHoldCredit(false);
        order.setHoldDiscount(false);
        order.setHoldReason(null);

        submitOrder(order, request, userId, fromStatus);
        rxOrderRepository.flush();
        return detailMapper.toDetail(order, true, canEditDiscount);
    }

    @Override
    @Transactional
    public RxOrderResponse withdrawReturnedOrder(Long id, WithdrawRxOrderRequest request) {
        Long userId = currentUserId();
        boolean branch = SecurityUtils.hasRole(RoleCode.BRANCH.name());
        boolean dealerAccount = SecurityUtils.hasRole(RoleCode.DEALER.name());
        boolean sales = SecurityUtils.hasRole(RoleCode.SALES.name());
        boolean customerService = SecurityUtils.hasRole(RoleCode.CS.name()) && !branch && !dealerAccount && !sales;

        if (!customerService
                && ((!branch && !dealerAccount && !sales)
                || (branch && SecurityUtils.getCurrentBranchScope().isEmpty())
                || ((branch || dealerAccount) && SecurityUtils.getCurrentDealerScope().isEmpty()))) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);
        if (customerService) {
            // UC-CS-14 step 8.1: CS withdraws only a "-BH" warranty order; the entrant withdraws the others.
            if (order.getWarrantyRequest() == null) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
        } else {
            // UC-DE-13 step 6.1: an order outside the branch, dealer or assigned dealers is refused with MSG-CM-23.
            try {
                accessScope.findVisibleOrder(id, userId);
            } catch (ResourceNotFoundException exception) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            requireNotWarrantyOrder(order);
        }
        if (!OrderStatusCode.RETURNED.getId().equals(order.getOrderStatus().getId())) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        if (request.version() != null && !request.version().equals(order.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }

        String reason = request.reason().strip();
        order.setCloseReason(reason);
        order.setHoldCredit(false);
        order.setHoldDiscount(false);
        order.setHoldReason(null);
        // A returned order has no open request any more; closed here too so that a withdrawn order never keeps one.
        approvalRequestRepository.findFirstByRxOrderIdAndRequestTypeAndStatus(
                        id, ApprovalRequestType.ORDER_DISCOUNT, ApprovalStatus.PENDING)
                .ifPresent(approval -> approval.setStatus(ApprovalStatus.CLOSED));
        creditRequestRepository.findFirstByRxOrderIdAndStatus(id, ApprovalStatus.PENDING)
                .ifPresent(credit -> {
                    credit.setStatus(ApprovalStatus.CLOSED);
                    credit.setDecisionNote("The order was withdrawn.");
                });

        if (customerService) {
            // The warranty request stays Chargeable with no live warranty order: CS creates the next "-BH" (step 1.1).
            orderStateMachineService.transition(id, OrderStatusCode.CANCELLED, reason, userId);
        } else {
            orderOperationService.withdrawOrder(order, reason, userId);
        }
        rxOrderRepository.flush();
        return detailMapper.toDetail(order, !customerService, sales && !branch && !dealerAccount);
    }

    /**
     * A "-BH" warranty order is handled by CS (UC-CS-14): Dealer, Branch and Sales neither resubmit nor withdraw it,
     * whoever returned it (Director, Accountant or CS).
     */
    private static void requireNotWarrantyOrder(RxOrder order) {
        if (order.getWarrantyRequest() != null) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }


    @Override

    @Transactional(readOnly = true)

    public OrderPhotoFile getPhoto(Long id, Long photoId) {

        RxOrder order = accessScope.findVisibleOrder(id, currentUserId());

        if (SecurityUtils.hasRole(RoleCode.CS.name())) {
            requireReleasedOrderForCs(order);
        }

        Attachment photo = attachmentRepository.findByIdAndRxOrderId(photoId, order.getId())

                .orElseThrow(ResourceNotFoundException::new);

        return new OrderPhotoFile(fileStorageService.load(photo.getFileUrl()),

                photo.getFileName(), photo.getMimeType());

    }


    private void requireReleasedOrderForCs(RxOrder order) {
        if (order.getSubmittedAt() == null || order.isHoldDiscount() || order.isHoldCredit()) {
            throw new ResourceNotFoundException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPhotoFile getDeliveryProofPhoto(Long orderId, Long deliveryId, Long photoId) {
        RxOrder order = accessScope.findVisibleOrder(orderId, currentUserId());
        if (SecurityUtils.hasRole(RoleCode.CS.name())) {
            requireReleasedOrderForCs(order);
        }

        if (!deliveryItemRepository.findOrderIdsByDeliveryId(deliveryId).contains(orderId)) {
            throw new ResourceNotFoundException();
        }

        Attachment photo = attachmentRepository.findByIdAndDeliveryId(photoId, deliveryId)
                .orElseThrow(ResourceNotFoundException::new);

        if (!isImageMimeType(photo.getMimeType())) {
            throw new ResourceNotFoundException();
        }

        return new OrderPhotoFile(fileStorageService.load(photo.getFileUrl()),
                photo.getFileName(), photo.getMimeType());
    }

    private boolean isImageMimeType(String mimeType) {
        return "image/jpeg".equalsIgnoreCase(mimeType)
                || "image/png".equalsIgnoreCase(mimeType)
                || "image/webp".equalsIgnoreCase(mimeType);
    }


    @Override

    @Transactional(readOnly = true)

    public BranchOrderSummaryResponse getBranchOrderSummary(Long dealerId, Long branchId) {

        var aggregates = rxOrderRepository.summarizeSubmittedBranchOrders(

                dealerId, branchId, OrderStatusCode.RETURNED.getId());


        long totalOrders = 0;

        BigDecimal retailTotal = BigDecimal.ZERO;

        List<BranchOrderSummaryResponse.StatusCount> byStatus = new ArrayList<>();


        for (var aggregate : aggregates) {

            long count = aggregate.getOrderCount();

            totalOrders += count;

            retailTotal = retailTotal.add(aggregate.getRetailTotal());

            byStatus.add(new BranchOrderSummaryResponse.StatusCount(aggregate.getStatus(), count));

        }


        return BranchOrderSummaryResponse.builder()

                .totalOrders(totalOrders)

                .byStatus(byStatus)

                .retailTotal(retailTotal)

                .build();

    }


    @Override

    @Transactional(readOnly = true)

    public PageResponse<RxOrderSummaryResponse> searchOrders(RxOrderFilter filter, Pageable pageable) {

        Long userId = currentUserId();

        boolean csView = SecurityUtils.hasRole(RoleCode.CS.name());
        Specification<RxOrder> spec = listQueryBuilder.buildSpec(filter, userId, csView);

        boolean dealerView = SecurityUtils.getCurrentDealerScope().isPresent();

        boolean showRetail = !csView;
        boolean showTotal = showRetail && !dealerView;

        var orders = rxOrderRepository.findAll(spec, listQueryBuilder.toPageable(pageable));
        if (!csView || orders.isEmpty()) {
            return PageResponse.from(orders,
                    order -> summaryMapper.toSummary(order, order.getItems(), showRetail, showTotal));
        }

        List<Long> orderIds = orders.getContent().stream().map(RxOrder::getId).toList();

        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findByRxOrderIdIn(orderIds)
                .stream()
                .collect(Collectors.groupingBy(item -> item.getRxOrder().getId()));

        Set<Long> pendingRecallIds = Set.copyOf(
                recallRequestRepository.findOrderIdsByStatus(orderIds, RecallRequestStatus.PENDING));
        Set<Long> cannotProduceIds = Set.copyOf(
                cannotProduceReportRepository.findReportedOrderIds(orderIds));

        return PageResponse.from(orders, order -> {
            Long orderId = order.getId();
            List<OrderItem> items = itemsByOrder.getOrDefault(orderId, List.of());
            RxOrderSummaryResponse row = summaryMapper.toSummary(order, items, showRetail, showTotal);
            row.setDueDate(DateTimeUtils.formatDate(
                    order.getExpectedDate() != null ? order.getExpectedDate() : order.getRequestedDate()));
            row.setItemCount(items.size());
            if (OrderStatusCode.WAITING_BLANK.name().equals(order.getOrderStatus().getCode())) {
                row.setExpectedBlankDate(DateTimeUtils.formatDate(order.getExpectedBlankDate()));
            }
            row.setRecallPending(pendingRecallIds.contains(orderId));
            row.setCannotProduceReported(
                    (OrderStatusCode.RECEIVED.name().equals(order.getOrderStatus().getCode())
                            || OrderStatusCode.WAITING_BLANK.name().equals(order.getOrderStatus().getCode()))
                            && cannotProduceIds.contains(orderId));
            return row;
        });
    }


    @Override
    @Transactional(readOnly = true)
    public byte[] exportOrders(RxOrderFilter filter, Sort sort) {
        Long userId = currentUserId();
        boolean csView = SecurityUtils.hasRole(RoleCode.CS.name());

        if (!csView && !SecurityUtils.hasRole(RoleCode.SALES.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        Sort requestedSort = sort.isSorted() ? sort : Sort.by(Sort.Order.desc("submittedAt"));
        var orders = rxOrderRepository.findAll(
                listQueryBuilder.buildSpec(filter, userId, csView),
                PageRequest.of(0, MAX_ORDER_EXPORT_ROWS + 1, listQueryBuilder.toSort(requestedSort)));

        if (orders.isEmpty()) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }
        if (orders.getTotalElements() > MAX_ORDER_EXPORT_ROWS) {
            throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        }
        return exportWriter.write(orders.getContent(), csView);
    }


    @Override

    @Transactional
    public RecallRequestResponse requestRecall(Long orderId, String reason) {
        Long userId = currentUserId();
        boolean branch = SecurityUtils.hasRole(RoleCode.BRANCH.name());
        boolean dealer = SecurityUtils.hasRole(RoleCode.DEALER.name());
        boolean sales = SecurityUtils.hasRole(RoleCode.SALES.name());

        if ((!branch && !dealer && !sales)
                || (branch && SecurityUtils.getCurrentBranchScope().isEmpty())
                || ((branch || dealer) && SecurityUtils.getCurrentDealerScope().isEmpty())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        try {
            accessScope.findVisibleOrder(orderId, userId);
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // A free "-BH" order is made by the system for the factory's own rework: no dealer recall.
        if (isFreeWarrantyOrder(order)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        Long statusId = order.getOrderStatus().getId();
        if (RECALL_PRODUCTION_STARTED_STATUS_IDS.contains(statusId)) {
            throw new AppException(ErrorCode.RECALL_PRODUCTION_STARTED, order.getOrderCode());
        }
        if (order.getSubmittedAt() == null || !RECALL_ALLOWED_STATUS_IDS.contains(statusId)) {
            throw new AppException(
                    ErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED, order.getOrderStatus().getName());
        }
        if (recallRequestRepository
                .findByRxOrderIdAndStatus(orderId, RecallRequestStatus.PENDING).isPresent()) {
            throw new AppException(ErrorCode.RECALL_ALREADY_PENDING, order.getOrderCode());
        }

        var recallRequest = orderOperationService.submitRecallRequest(orderId, reason.strip(), userId);
        return detailMapper.toRecallResponses(List.of(recallRequest)).getFirst();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RecallRequestResponse decideRecallRequest(
            Long recallRequestId, DecideRecallRequest request) {
        Long userId = currentUserId();

        var recallRequest = orderOperationService.decideRecallRequest(
                recallRequestId, request.getApproved(), request.getNote(), userId);
        return detailMapper.toRecallResponses(List.of(recallRequest)).getFirst();
    }


    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RxOrderResponse receiveOrder(Long orderId) {
        Long actorId = currentUserId();
        RxOrder order = requireOrderForCs(orderId, Set.of(OrderStatusCode.PENDING.getId()));

        orderStateMachineService.transition(
                orderId, OrderStatusCode.RECEIVED, null, actorId);

        return detailMapper.toDetail(order, false, false);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RxOrderResponse returnOrder(Long orderId, String reason) {
        Long actorId = currentUserId();
        RxOrder order = requireOrderForCs(orderId,
                Set.of(OrderStatusCode.PENDING.getId(), OrderStatusCode.WAITING_BLANK.getId()));
        // A free "-BH" order has no dealer correction step: the Lab Leader cancels it instead.
        if (isFreeWarrantyOrder(order)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        orderStateMachineService.transition(
                orderId, OrderStatusCode.RETURNED, reason.strip(), actorId);

        approvalRequestRepository.findFirstByRxOrderIdAndRequestTypeAndStatus(
                        orderId, ApprovalRequestType.ORDER_DISCOUNT, ApprovalStatus.PENDING)
                .ifPresent(request -> request.setStatus(ApprovalStatus.CLOSED));

        creditRequestRepository.findFirstByRxOrderIdAndStatus(orderId, ApprovalStatus.PENDING)
                .ifPresent(request -> {
                    request.setStatus(ApprovalStatus.CLOSED);
                    request.setDecisionNote("The order was returned for correction.");
                });

        return detailMapper.toDetail(order, false, false);
    }

    /** Free warranty "-BH" order made by the system (file 00 §5, 03/12/2026). */
    static boolean isFreeWarrantyOrder(RxOrder order) {
        return order.getWarrantyRequest() != null
                && order.getWarrantyRequest().getWarrantyResult() == WarrantyResult.FREE;
    }

    private RxOrder requireOrderForCs(Long orderId, Set<Long> allowedStatusIds) {
        if (!SecurityUtils.hasRole(RoleCode.CS.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        if (!allowedStatusIds.contains(order.getOrderStatus().getId())) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        if (order.isHoldCredit() || order.isHoldDiscount()) {
            throw new AppException(ErrorCode.ORDER_ON_HOLD);
        }

        if (recallRequestRepository.findByRxOrderIdAndStatus(
                orderId, RecallRequestStatus.PENDING).isPresent()) {
            throw new AppException(ErrorCode.RECALL_PENDING);
        }

        return order;
    }

    @Override
    @Transactional(readOnly = true)

    public RxOrderResponse getOrder(Long id) {
        RxOrder order = accessScope.findVisibleOrder(id, currentUserId());
        boolean csView = SecurityUtils.hasRole(RoleCode.CS.name());

        if (csView) {
            requireReleasedOrderForCs(order);
        }

        // Lab Leader (UC-LL-02) and QC (user 29/11): no price, discount, dealer, Sales or customer contact (GBR-05, file 00 s.2).
        boolean factoryView = SecurityUtils.hasRole(RoleCode.LAB_LEADER.name()) || SecurityUtils.hasRole(RoleCode.QC.name());
        boolean showRetail = !csView && !factoryView;
        // GBR-CM-08 / CM-25: a Dealer or Branch account sees the retail prices only, as on the order list.
        boolean showTotal = showRetail && SecurityUtils.getCurrentDealerScope().isEmpty();
        RxOrderResponse response = detailMapper.toDetail(order, showRetail, showTotal);
        // FE-03 (user 30/11): the Dealer / Branch follows each lens pair by stage name and status only.
        if (SecurityUtils.hasRole(RoleCode.DEALER.name()) || SecurityUtils.hasRole(RoleCode.BRANCH.name())) {
            response.setStages(CustomerStageView.of(orderStageProgressService.getStageProgress(id)));
        }
        if (factoryView) {
            RxOrderDetailMapper.hideCommercialParties(response);
            response.setStages(orderStageProgressService.getStageProgress(id));
        }
        if (csView
                || SecurityUtils.hasRole(RoleCode.DEALER.name())
                || SecurityUtils.hasRole(RoleCode.BRANCH.name())
                || SecurityUtils.hasRole(RoleCode.SALES.name())) {
            response.setDeliveries(progressLoader.loadDeliveries(id));
        }

        if (csView || SecurityUtils.hasRole(RoleCode.SALES.name())) {
            progressLoader.populateItemProgress(id, response.getItems());
        }

        if (csView) {
            var warrantyRequest = order.getWarrantyRequest();
            Long originalOrderId = warrantyRequest == null
                    ? order.getId()
                    : warrantyRequest.getOrderItem().getRxOrder().getId();

            warrantyTicketRepository.findByRxOrderId(originalOrderId)
                    .ifPresent(ticket -> response.setWarrantyTicketId(ticket.getId()));

            cannotProduceReportRepository.findFirstByRxOrderIdOrderByCreatedAtDesc(id)
                    .map(report -> {
                        String createdByName = Optional.ofNullable(report.getCreatedBy())
                                .flatMap(employeeRepository::findByUserId)
                                .map(Employee::getFullName)
                                .orElse(null);
                        return CannotProduceReportResponse.from(report, createdByName);
                    })
                    .ifPresent(response::setCannotProduce);

            String status = order.getOrderStatus().getCode();
            if (OrderStatusCode.WAITING_BLANK.name().equals(status)) {
                response.setExpectedBlankDate(order.getExpectedBlankDate());
                orderStatusHistoryRepository
                        .findFirstByRxOrderIdAndToStatusCodeOrderByChangedAtDescIdDesc(id, status)
                        .map(OrderStatusHistory::getReason)
                        .ifPresent(response::setWaitingBlankNote);
            }
        }
        return response;
    }


    /**

     * Common submission steps for a new or returned order. Every check that may answer 422
     * runs before the status changes; the transaction rolls back on 422, so nothing is kept.

     */

    private SubmitRxOrderResponse submitOrder(RxOrder order, SubmitRxOrderRequest request,

                                              Long userId, OrderStatus fromStatus) {
        return submitOrder(order, request, userId, fromStatus, null);
    }

    private SubmitRxOrderResponse submitOrder(RxOrder order, SubmitRxOrderRequest request,
                                              Long userId, OrderStatus fromStatus,
                                              BigDecimal warrantyDiscountAmount) {
        List<String> warningCodes = new ArrayList<>();

        if (StringUtils.isBlank(order.getDealer().getTaxCode())) {

            throw new AppException(ErrorCode.DEALER_TAX_CODE_REQUIRED);

        }


        pricingCalculator.calculateTotal(order, request, warningCodes, warrantyDiscountAmount);
        BigDecimal permittedDiscount = holdPolicy.checkDiscount(order, request);

        RxOrderHoldPolicy.CreditFigures creditFigures = holdPolicy.checkCredit(order, request, warningCodes);


        OrderStatus pending = findStatus(OrderStatusCode.PENDING);

        boolean resubmission = fromStatus != null
                && OrderStatusCode.RETURNED.getId().equals(fromStatus.getId());

        if (!resubmission) {
            if (StringUtils.isBlank(order.getOrderCode())) {
                order.setOrderCode(orderCodeGenerator.generate(order));
            }
            order.setSubmittedAt(DateTimeUtils.now());
        }

        order.setOrderStatus(pending);

        rxOrderRepository.save(order);

        saveHistory(order, fromStatus, pending, userId);


        if (order.isHoldDiscount()) {
            holdPolicy.createDiscountRequest(order, permittedDiscount, userId);
        }
        if (order.isHoldCredit()) {
            holdPolicy.createCreditRequest(order, creditFigures);
        }

        return toResponse(order, warningCodes);

    }


    // ------------------------------------------------------------------ warranty request


    // ------------------------------------------------------------------ helpers


    private Long currentUserId() {

        return SecurityUtils.getCurrentUserId()

                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));

    }


    private OrderStatus findStatus(OrderStatusCode code) {

        return orderStatusRepository.findById(code.getId())

                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR));

    }


    private void saveHistory(RxOrder order, OrderStatus from, OrderStatus to, Long userId) {

        orderStatusHistoryRepository.save(OrderStatusHistory.builder()

                .rxOrder(order)

                .fromStatus(from)

                .toStatus(to)

                .changedBy(userRepository.getReferenceById(userId))

                .build());

    }


    /**

     * Removes the old lines before the new ones are added. Flushed at once because Hibernate

     * runs inserts before deletes, and (rx_order_id, line_no) is unique.

     */

    private void clearItems(RxOrder order) {

        order.getItems().clear();

        rxOrderRepository.flush();

    }


    /** What the form needs after submitting: the code and whether the order waits for an approval (MSG-CM-11 / MSG-CM-37). */
    private SubmitRxOrderResponse toResponse(RxOrder order, List<String> warningCodes) {
        return SubmitRxOrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .holdDiscount(order.isHoldDiscount())
                .holdCredit(order.isHoldCredit())
                .warningCodes(warningCodes)
                .build();
    }

}

