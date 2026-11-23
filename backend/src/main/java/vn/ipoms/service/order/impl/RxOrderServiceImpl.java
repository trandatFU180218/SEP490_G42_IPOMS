package vn.ipoms.service.order.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.response.dealer.BranchOrderSummaryResponse;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.RxOrderFilter;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;
import vn.ipoms.dto.response.order.OrderAdditionalServiceResponse;
import vn.ipoms.dto.response.order.OrderEyeResponse;
import vn.ipoms.dto.response.order.OrderItemResponse;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.order.OrderPhotoResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.dto.response.order.RxOrderSummaryResponse;
import vn.ipoms.dto.response.order.SubmitRxOrderResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.approval.ApprovalRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.Brand;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.ColorFeature;
import vn.ipoms.entity.catalog.LensColor;
import vn.ipoms.entity.catalog.LensDesign;
import vn.ipoms.entity.catalog.LensMaterial;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.LensType;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.ApprovalStatus;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.CodeType;
import vn.ipoms.entity.enums.CreditRequestType;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.approval.ApprovalRequestRepository;
import vn.ipoms.repository.approval.CreditRequestRepository;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.repository.dealer.BranchRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.order.RxOrderSpecification;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;
import vn.ipoms.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class RxOrderServiceImpl implements RxOrderService {

    private static final String CREDIT_WARNING_PERCENT = "CREDIT_WARNING_PERCENT";
    private static final String WARNING_NO_TECHNICAL_LIMIT = "MSG-CM-29";
    private static final String WARNING_CREDIT_NEAR_LIMIT = "MSG-CM-33";
    /** Sub-folder of app.storage.upload-dir; one folder per order. */
    private static final String PHOTO_DIR = "orders/";
    private static final int FILE_NAME_MAX = 255;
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

    /** Sortable columns of the order list: FE name -> entity path; anything else is 400. */
    private static final Map<String, String> ORDER_SORT_FIELDS = Map.of(
            "createdAt", "createdAt",
            "orderCode", "orderCode",
            "customerName", "customerName",
            "dealerName", "dealer.name",
            "branchName", "branch.name",
            "retailTotal", "retailTotal",
            "status", "orderStatus.id",
            "salesName", "salesEmployee.fullName");

    private final RxOrderRepository rxOrderRepository;
    private final RecallRequestRepository recallRequestRepository;
    private final OrderStateMachineService orderStateMachineService;
    private final OrderOperationService orderOperationService;
    private final OrderStatusRepository orderStatusRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final DealerRepository dealerRepository;
    private final BranchRepository branchRepository;
    private final SalesAssignmentRepository salesAssignmentRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final LensProductRepository lensProductRepository;
    private final AdditionalServiceRepository additionalServiceRepository;
    private final TechnicalLimitRepository technicalLimitRepository;
    private final ApprovalRequestRepository approvalRequestRepository;
    private final CreditRequestRepository creditRequestRepository;
    private final SystemParameterRepository systemParameterRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final CodeGeneratorService codeGeneratorService;
    private final CreditCalculationService creditCalculationService;

    /** Snapshot figures used by GBR-CM-17; creditUsed includes the order being submitted. */
    private record CreditFigures(BigDecimal currentDebt, BigDecimal openOrders,
                                 BigDecimal creditUsed, long overdueCount,
                                 BigDecimal overdueAmount) {
    }

    @Override
    @Transactional
    public SubmitRxOrderResponse submit(
            SubmitRxOrderRequest request, List<MultipartFile> photos) {
        List<MultipartFile> files = Objects.requireNonNullElse(photos, List.of());
        if (files.stream().anyMatch(file -> file == null || file.isEmpty() || !isImage(file))) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        Long userId = currentUserId();
        RxOrder order = RxOrder.builder().createdBy(userId).build();
        fillHeader(order, request, userId, true);
        SubmitRxOrderResponse response = submitOrder(order, request, userId, null);

        if (!files.isEmpty()) {
            saveSubmittedOrderPhotos(order, userId, files);
        }
        return response;
    }

    private void saveSubmittedOrderPhotos(
            RxOrder order, Long userId, List<MultipartFile> photos) {
        List<String> storedPaths = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK) {
                    return;
                }

                for (String path : storedPaths) {
                    try {
                        fileStorageService.delete(path);
                    } catch (AppException exception) {
                        log.warn("Could not remove rolled-back order photo: {}", path, exception);
                    }
                }
            }
        });

        User uploader = userRepository.getReferenceById(userId);
        for (MultipartFile photo : photos) {
            String path = fileStorageService.store(photo, PHOTO_DIR + order.getId());
            storedPaths.add(path);
            attachmentRepository.save(Attachment.builder()
                    .fileUrl(path)
                    .fileName(photoName(photo))
                    .mimeType(photo.getContentType())
                    .fileSize((int) photo.getSize())
                    .rxOrder(order)
                    .uploadedBy(uploader)
                    .build());
        }
    }

    @Override
    @Transactional
    public SubmitRxOrderResponse createDraft(SaveRxOrderRequest request) {
        Long userId = currentUserId();
        RxOrder order = RxOrder.builder().createdBy(userId).build();
        fillHeader(order, request, userId, false);
        calculateTotal(order, request, new ArrayList<>(), true);

        OrderStatus draft = findStatus(OrderStatusCode.DRAFT);
        order.setOrderStatus(draft);
        rxOrderRepository.save(order);
        saveHistory(order, null, draft, userId);
        return toResponse(order, null, null, List.of());
    }

    @Override
    @Transactional
    public SubmitRxOrderResponse updateDraft(Long id, SaveRxOrderRequest request) {
        Long userId = currentUserId();
        RxOrder order = findOwnDraft(id, userId);
        clearItems(order);
        fillHeader(order, request, userId, false);
        calculateTotal(order, request, new ArrayList<>(), true);
        return toResponse(order, null, null, List.of());
    }

    @Override
    @Transactional
    public SubmitRxOrderResponse submitDraft(Long id, SubmitRxOrderRequest request) {
        Long userId = currentUserId();
        RxOrder order = findOwnDraft(id, userId);
        OrderStatus fromStatus = order.getOrderStatus();
        clearItems(order);
        fillHeader(order, request, userId, true);
        return submitOrder(order, request, userId, fromStatus);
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
            findVisibleOrder(id, userId);
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        if (!Objects.equals(request.getVersion(), order.getVersion())) {
            throw new AppException(ErrorCode.STALE_DATA);
        }

        OrderStatus fromStatus = order.getOrderStatus();
        if (!OrderStatusCode.RETURNED.getId().equals(fromStatus.getId())) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        Dealer dealer = findDealer(order.getDealer().getId(), true)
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
        fillEditableFields(order, request);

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
        return toDetail(order, true, canEditDiscount);
    }

    @Override
    @Transactional
    public void deleteDraft(Long id) {
        RxOrder order = findOwnDraft(id, currentUserId());
        order.setDeleted(true);
    }

    @Override
    @Transactional
    public List<OrderPhotoResponse> addPhotos(Long id, List<MultipartFile> files) {
        Long userId = currentUserId();
        RxOrder order = findOwnDraft(id, userId);
        List<MultipartFile> photos = Objects.requireNonNullElse(files, List.<MultipartFile>of()).stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
        // Images only; the size limit is enforced by spring.servlet.multipart (10 MB per file).
        if (photos.isEmpty() || photos.stream().anyMatch(file -> !isImage(file))) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        User uploader = userRepository.getReferenceById(userId);
        return photos.stream()
                .map(file -> attachmentRepository.save(Attachment.builder()
                        .fileUrl(fileStorageService.store(file, PHOTO_DIR + order.getId()))
                        .fileName(photoName(file))
                        .mimeType(file.getContentType())
                        .fileSize((int) file.getSize())
                        .rxOrder(order)
                        .uploadedBy(uploader)
                        .build()))
                .map(this::toPhotoResponse)
                .toList();
    }

    @Override
    @Transactional
    public void deletePhoto(Long id, Long photoId) {
        RxOrder order = findOwnDraft(id, currentUserId());
        Attachment photo = attachmentRepository.findByIdAndRxOrderId(photoId, order.getId())
                .orElseThrow(ResourceNotFoundException::new);
        attachmentRepository.delete(photo);
        // Row first: if the delete fails, the file is still there for the remaining row.
        attachmentRepository.flush();
        fileStorageService.delete(photo.getFileUrl());
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPhotoFile getPhoto(Long id, Long photoId) {
        RxOrder order = findVisibleOrder(id, currentUserId());
        Attachment photo = attachmentRepository.findByIdAndRxOrderId(photoId, order.getId())
                .orElseThrow(ResourceNotFoundException::new);
        return new OrderPhotoFile(fileStorageService.load(photo.getFileUrl()),
                photo.getFileName(), photo.getMimeType());
    }

    private static boolean isImage(MultipartFile file) {
        return file.getContentType() != null && file.getContentType().startsWith("image/");
    }

    private static String photoName(MultipartFile file) {
        String name = Objects.requireNonNullElse(StringUtils.trimToNull(file.getOriginalFilename()), "photo");
        return name.length() > FILE_NAME_MAX ? name.substring(name.length() - FILE_NAME_MAX) : name;
    }

    private OrderPhotoResponse toPhotoResponse(Attachment photo) {
        return OrderPhotoResponse.builder()
                .id(photo.getId())
                .fileName(photo.getFileName())
                .mimeType(photo.getMimeType())
                .fileSize(photo.getFileSize())
                .uploadedAt(photo.getUploadedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> getDealerCreditUsedByIds(Collection<Long> dealerIds) {
        if (dealerIds.isEmpty()) {
            return Map.of();
        }

        return rxOrderRepository
                .sumCreditOrderTotalsByDealerIds(dealerIds, OPEN_ORDER_EXCLUDED_STATUS_IDS)
                .stream()
                .collect(Collectors.toMap(
                        RxOrderRepository.DealerCreditOrderTotal::getDealerId,
                        RxOrderRepository.DealerCreditOrderTotal::getOrderTotal));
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
        Specification<RxOrder> spec = Specification.where(RxOrderSpecification.notDeleted())
                .and(RxOrderSpecification.keyword(filter.getKeyword()))
                .and(RxOrderSpecification.statusIn(filter.getStatusCodes()))
                .and(RxOrderSpecification.createdFrom(filter.getFromDate()))
                .and(RxOrderSpecification.createdTo(filter.getToDate()))
                .and(RxOrderSpecification.dealer(filter.getDealerId()))
                .and(RxOrderSpecification.branch(filter.getBranchId()))
                .and(RxOrderSpecification.recallPending(filter.getRecallPending()))
                .and(RxOrderSpecification.draftVisibleTo(userId))
                .and(listScope(filter, userId));

        boolean dealerView = SecurityUtils.getCurrentDealerScope().isPresent();
        // CS never sees prices (UC-CS-09); dealer accounts only see retail prices (GBR-CM-08).
        boolean showRetail = !SecurityUtils.hasRole(RoleCode.CS.name());
        boolean showTotal = showRetail && !dealerView;
        return PageResponse.from(rxOrderRepository.findAll(spec, toOrderPageable(pageable)),
                order -> toSummary(order, showRetail, showTotal));
    }

    /**
     * Data scope of the order list (GBR-CM-23). A dealerId / branchId outside the scope is
     * rejected with MSG-CM-23 instead of silently returning an empty page (UC-DE-04 2.2).
     */
    private Specification<RxOrder> listScope(RxOrderFilter filter, Long userId) {
        Optional<Long> dealerScope = SecurityUtils.getCurrentDealerScope();
        if (dealerScope.isPresent()) {
            Long dealerId = dealerScope.get();
            if (filter.getDealerId() != null && !filter.getDealerId().equals(dealerId)) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            Optional<Long> branchScope = SecurityUtils.getCurrentBranchScope();
            if (branchScope.isPresent()) {
                if (filter.getBranchId() != null && !filter.getBranchId().equals(branchScope.get())) {
                    throw new AppException(ErrorCode.FORBIDDEN);
                }
                return RxOrderSpecification.branch(branchScope.get());
            }
            if (filter.getBranchId() != null
                    && branchRepository.findByIdAndDealerId(filter.getBranchId(), dealerId).isEmpty()) {
                throw new AppException(ErrorCode.FORBIDDEN);
            }
            return RxOrderSpecification.dealer(dealerId);
        }
        if (SecurityUtils.hasRole(RoleCode.SALES.name())) {
            if (filter.getDealerId() != null) {
                checkSalesDealer(filter.getDealerId(), userId);
            }
            if (filter.getBranchId() != null) {
                Long branchDealerId = branchRepository.findById(filter.getBranchId())
                        .map(branch -> branch.getDealer().getId())
                        .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
                checkSalesDealer(branchDealerId, userId);
            }
            return RxOrderSpecification.salesUser(userId);
        }
        return null; // CS, Accountant, Director: every dealer
    }

    private void checkSalesDealer(Long dealerId, Long userId) {
        if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(dealerId, userId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    /** Maps FE sort names to entity paths, adds id as tie-breaker and caps the page size. */
    private Pageable toOrderPageable(Pageable pageable) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : pageable.getSort()) {
            String property = ORDER_SORT_FIELDS.get(order.getProperty());
            if (property == null) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            orders.add(order.withProperty(property));
        }
        orders.add(Sort.Order.desc("id"));
        return PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), AppConstants.MAX_PAGE_SIZE), Sort.by(orders));
    }

    private RxOrderSummaryResponse toSummary(RxOrder order, boolean showRetail, boolean showTotal) {
        Dealer dealer = order.getDealer();
        Branch branch = order.getBranch();
        Employee sales = order.getSalesEmployee();
        return RxOrderSummaryResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .createdAt(order.getCreatedAt())
                .submittedAt(order.getSubmittedAt())
                .dealerId(dealer.getId())
                .dealerCode(dealer.getDealerCode())
                .dealerName(dealer.getName())
                .branchId(branch != null ? branch.getId() : null)
                .branchName(branch != null ? branch.getName() : null)
                .customerName(order.getCustomerName())
                .lensNames(order.getItems().stream()
                        .map(item -> item.getLensProduct().getNameDaisy())
                        .distinct()
                        .toList())
                .retailTotal(showRetail ? order.getRetailTotal() : null)
                .total(showTotal ? order.getTotalAmount() : null)
                .statusId(order.getOrderStatus().getId())
                .statusName(order.getOrderStatus().getName())
                .status(order.getOrderStatus().getCode())
                .salesId(sales != null ? sales.getId() : null)
                .salesName(sales != null ? sales.getFullName() : null)
                .onHold(order.isHoldCredit() || order.isHoldDiscount())
                .holdDiscount(order.isHoldDiscount())
                .holdCredit(order.isHoldCredit())
                .deliveredDate(order.getDeliveredDate())
                .build();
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
            findVisibleOrder(orderId, userId);
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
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

        return RecallRequestResponse.from(
                orderOperationService.submitRecallRequest(orderId, reason.strip(), userId));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RecallRequestResponse decideRecallRequest(
            Long recallRequestId, DecideRecallRequest request) {
        Long userId = currentUserId();

        return RecallRequestResponse.from(
                orderOperationService.decideRecallRequest(
                        recallRequestId, request.getApproved(), request.getNote(), userId));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RxOrderResponse receiveOrder(Long orderId) {
        Long actorId = currentUserId();
        RxOrder order = requirePendingOrderForCs(orderId);

        orderStateMachineService.transition(
                orderId, OrderStatusCode.RECEIVED, null, actorId);

        return toDetail(order, false, false);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RxOrderResponse returnOrder(Long orderId, String reason) {
        Long actorId = currentUserId();
        RxOrder order = requirePendingOrderForCs(orderId);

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

        return toDetail(order, false, false);
    }

    private RxOrder requirePendingOrderForCs(Long orderId) {
        if (!SecurityUtils.hasRole(RoleCode.CS.name())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        RxOrder order = rxOrderRepository.findByIdAndDeletedFalseForUpdate(orderId)
                .orElseThrow(ResourceNotFoundException::new);

        if (!OrderStatusCode.PENDING.getId().equals(order.getOrderStatus().getId())
                || order.isHoldCredit() || order.isHoldDiscount()) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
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
        RxOrder order = findVisibleOrder(id, currentUserId());

        boolean dealerView = SecurityUtils.getCurrentDealerScope().isPresent();
        // CS never sees prices (UC-CS-09); dealer accounts only see retail prices (GBR-CM-08).
        boolean showRetail = !SecurityUtils.hasRole(RoleCode.CS.name());
        boolean showTotal = showRetail && !dealerView;
        return toDetail(order, showRetail, showTotal);
    }

    private String latestReturnReason(RxOrder order) {
        String status = order.getOrderStatus().getCode();
        if (!OrderStatusCode.RETURNED.name().equals(status)) return null;
        return orderStatusHistoryRepository.findFirstByRxOrderIdAndToStatusCodeOrderByChangedAtDescIdDesc(
                order.getId(), status).map(OrderStatusHistory::getReason).orElse(null);
    }

    private RxOrderResponse toDetail(RxOrder order, boolean showRetail, boolean showTotal) {
        Dealer dealer = order.getDealer();
        Branch branch = order.getBranch();
        Employee sales = order.getSalesEmployee();
        return RxOrderResponse.builder().returnReason(latestReturnReason(order))
                .id(order.getId())
                .version(order.getVersion())
                .orderCode(order.getOrderCode())
                .statusId(order.getOrderStatus().getId())
                .statusName(order.getOrderStatus().getName())
                .status(order.getOrderStatus().getCode())
                .recallRequests(recallRequestRepository
                        .findByRxOrderIdOrderByRequestedAtDesc(order.getId())
                        .stream()
                        .map(RecallRequestResponse::from)
                        .toList())
                .dealerId(dealer.getId())
                .dealerCode(dealer.getDealerCode())
                .dealerName(dealer.getName())
                .dealerTaxCode(dealer.getTaxCode())
                .branchId(branch != null ? branch.getId() : null)
                .branchName(branch != null ? branch.getName() : null)
                .salesId(sales != null ? sales.getId() : null)
                .salesName(sales != null ? sales.getFullName() : null)
                .customerName(order.getCustomerName())
                .customerPhone(order.getCustomerPhone())
                .contactAddress(order.getContactAddress())
                .storeStaffName(order.getStoreStaffName())
                .urgent(order.isUrgent())
                .requestedDate(order.getRequestedDate())
                .expectedDate(order.getExpectedDate())
                .note(order.getNote())
                .items(order.getItems().stream()
                        .sorted(Comparator.comparing(OrderItem::getLineNo))
                        .map(item -> toItemDetail(item, showRetail))
                        .toList())
                .photos(attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(order.getId()).stream()
                        .map(this::toPhotoResponse)
                        .toList())
                .retailTotal(showRetail ? order.getRetailTotal() : null)
                .discountPercent(showTotal ? order.getDiscountPct() : null)
                .discountAmount(showTotal ? order.getDiscountAmount() : null)
                .total(showTotal ? order.getTotalAmount() : null)
                .createdAt(order.getCreatedAt())
                .submittedAt(order.getSubmittedAt())
                .holdDiscount(order.isHoldDiscount())
                .holdCredit(order.isHoldCredit())
                .build();
    }

    private OrderItemResponse toItemDetail(OrderItem item, boolean showRetail) {
        LensProduct lens = item.getLensProduct();
        return OrderItemResponse.builder()
                .id(item.getId())
                .lensId(lens.getId())
                .lensName(lens.getNameDaisy())
                .brandName(nameOf(lens.getBrand(), Brand::getName))
                .lensTypeName(nameOf(lens.getLensType(), LensType::getName))
                .lensDesignName(nameOf(lens.getLensDesign(), LensDesign::getName))
                .refractiveIndexName(nameOf(lens.getRefractiveIndex(), RefractiveIndex::getName))
                .materialName(nameOf(lens.getLensMaterial(), LensMaterial::getName))
                .colorName(nameOf(lens.getLensColor(), LensColor::getName))
                .colorFeatureName(nameOf(lens.getColorFeature(), ColorFeature::getName))
                .coatingName(nameOf(lens.getCoating(), Coating::getName))
                .hasArCoat(lens.getCoating() != null && lens.getCoating().isHasArCoat())
                .lwCode(lens.getLwCode())
                .corridorMm(item.getCorridorMm())
                .tintType(item.getTintType())
                .tintColor(item.getTintColor())
                .tintDensity(item.getTintDensity())
                .mirrorColor(item.getMirrorColor())
                .frameType(item.getFrameType())
                .frameShape(item.getFrameShape())
                .frameA(item.getFrameA())
                .frameB(item.getFrameB())
                .frameC(item.getFrameC())
                .frameD(item.getFrameD())
                .bvd(item.getBvd())
                .pantoscopicTilt(item.getPantoscopicTilt())
                .zTilt(item.getZTilt())
                .note(item.getNote())
                .pairType(item.getPairType().name())
                .quantity(item.getQuantity())
                .unitPrice(showRetail ? item.getUnitPrice() : null)
                .lineTotal(showRetail ? item.getLineTotal() : null)
                .eyes(item.getEyes().stream()
                        .sorted(Comparator.comparing(OrderEye::getSide))
                        .map(eye -> toEyeDetail(eye, item.getQuantity()))
                        .toList())
                .services(item.getServices().stream()
                        .map(service -> OrderAdditionalServiceResponse.builder()
                                .additionalServiceId(service.getAdditionalService().getId())
                                .serviceCode(service.getAdditionalService().getServiceCode())
                                .serviceName(service.getAdditionalService().getName())
                                .unitPrice(showRetail ? service.getUnitPrice() : null)
                                .build())
                        .toList())
                .build();
    }

    /** RX data of one eye, labelled R / L (GBR-CM-01). */
    private OrderEyeResponse toEyeDetail(OrderEye eye, Integer quantity) {
        return OrderEyeResponse.builder()
                .id(eye.getId())
                .side(eye.getSide().name())
                .sph(toDouble(eye.getSph()))
                .cyl(toDouble(eye.getCyl()))
                .axis(eye.getAxis() != null ? eye.getAxis().doubleValue() : null)
                .addPower(toDouble(eye.getAddPower()))
                .pdFar(toDouble(eye.getPdFar()))
                .pdNear(toDouble(eye.getPdNear()))
                .decentration(toDouble(eye.getDecentration()))
                .base(toDouble(eye.getBase()))
                .dia(eye.getDia() != null ? eye.getDia().doubleValue() : null)
                .prism(toDouble(eye.getPrism()))
                .prismBaseIn(toDouble(eye.getPrismBaseIn()))
                .prismBaseOut(toDouble(eye.getPrismBaseOut()))
                .prismBaseUp(toDouble(eye.getPrismBaseUp()))
                .prismBaseDown(toDouble(eye.getPrismBaseDown()))
                .fittingHeight(toDouble(eye.getFittingHeight()))
                .quantity(quantity)
                .build();
    }

    private static Double toDouble(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }

    private static <T> String nameOf(T entity, Function<T, String> getter) {
        return entity != null ? getter.apply(entity) : null;
    }

    /**
     * Common submission steps for a new order and for a draft. Every check that may answer 422
     * runs before the status changes; the transaction rolls back on 422, so nothing is kept.
     */
    private SubmitRxOrderResponse submitOrder(RxOrder order, SubmitRxOrderRequest request,
                                              Long userId, OrderStatus fromStatus) {
        List<String> warningCodes = new ArrayList<>();
        if (StringUtils.isBlank(order.getDealer().getTaxCode())) {
            throw new AppException(ErrorCode.DEALER_TAX_CODE_REQUIRED);
        }

        calculateTotal(order, request, warningCodes, false);
        BigDecimal permittedDiscount = checkDiscount(order, request);
        CreditFigures creditFigures = checkCredit(order, request, warningCodes);

        OrderStatus pending = findStatus(OrderStatusCode.PENDING);
        boolean resubmission = fromStatus != null
                && OrderStatusCode.RETURNED.getId().equals(fromStatus.getId());

        if (!resubmission) {
            order.setOrderCode(generateOrderCode(order));
            order.setSubmittedAt(DateTimeUtils.now());
        }

        order.setOrderStatus(pending);
        rxOrderRepository.save(order);
        saveHistory(order, fromStatus, pending, userId);

        String discountRequestCode = order.isHoldDiscount()
                ? createDiscountRequest(order, permittedDiscount, userId) : null;
        String creditRequestCode = order.isHoldCredit()
                ? createCreditRequest(order, creditFigures) : null;

        return toResponse(order, discountRequestCode, creditRequestCode, warningCodes);
    }

    // ------------------------------------------------------------------ who places the order

    /**
     * Who places the order and the header fields: dealer, branch, source, Sales and discount come
     * from the account. lockDealer: at submission the dealer row is locked so two submissions of
     * the same dealer check credit one after the other (DR-24); a draft does not touch credit.
     */
    private void fillHeader(RxOrder order, SaveRxOrderRequest request, Long userId, boolean lockDealer) {
        fillEditableFields(order, request);

        if (SecurityUtils.hasRole(RoleCode.SALES.name())) {
            Long dealerId = Optional.ofNullable(request.getDealerId())
                    .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));
            if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(dealerId, userId)) {
                throw new ResourceNotFoundException();
            }
            order.setDealer(findDealer(dealerId, lockDealer).orElseThrow(ResourceNotFoundException::new));
            order.setBranch(findBranch(request.getBranchId(), dealerId));
            order.setOrderSource(OrderSource.SALES);
            order.setSalesEmployee(employeeRepository.findByUserId(userId)
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN)));
            order.setDiscountInput(Objects.requireNonNullElse(request.getDiscountInput(), DiscountInput.PERCENT));
            order.setDiscountPct(Objects.requireNonNullElse(request.getDiscountPct(), BigDecimal.ZERO));
        } else {
            Long dealerId = SecurityUtils.getCurrentDealerScope()
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));
            order.setDealer(findDealer(dealerId, lockDealer)
                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN)));
            Optional<Long> branchScope = SecurityUtils.getCurrentBranchScope();
            if (branchScope.isPresent()) {
                order.setBranch(findBranch(branchScope.get(), dealerId));
                order.setOrderSource(OrderSource.BRANCH);
            } else {
                order.setBranch(findBranch(request.getBranchId(), dealerId));
                order.setOrderSource(OrderSource.DEALER);
            }
            order.setSalesEmployee(findSalesByCode(request.getSalesEmployeeCode()));
            order.setDiscountInput(DiscountInput.PERCENT);
            order.setDiscountPct(order.getDealer().getDefaultDiscountPct());
        }

        if (order.getDealer().getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    private void fillEditableFields(RxOrder order, SaveRxOrderRequest request) {
        order.setStoreStaffName(StringUtils.trimToNull(request.getStoreStaffName()));
        order.setCustomerName(StringUtils.trimToNull(request.getCustomerName()));
        order.setCustomerPhone(StringUtils.trimToNull(request.getCustomerPhone()));
        order.setContactAddress(StringUtils.trimToNull(request.getContactAddress()));
        order.setUrgent(request.isUrgent());
        order.setRequestedDate(request.getRequestedDate());
        order.setNote(StringUtils.trimToNull(request.getNote()));
    }

    private Optional<Dealer> findDealer(Long dealerId, boolean lock) {
        return lock ? dealerRepository.findByIdForUpdate(dealerId) : dealerRepository.findById(dealerId);
    }

    private Branch findBranch(Long branchId, Long dealerId) {
        if (branchId == null) {
            return null;
        }
        return branchRepository.findByIdAndDealerId(branchId, dealerId)
                .filter(branch -> branch.getStatus() == ActiveStatus.ACTIVE)
                .orElseThrow(ResourceNotFoundException::new);
    }

    /** Sales attached by a dealer or branch account: must be an active employee with the SALES role. */
    private Employee findSalesByCode(String employeeCode) {
        String code = StringUtils.trimToNull(employeeCode);
        if (code == null) {
            return null;
        }
        return employeeRepository.findByEmployeeCode(code)
                .filter(employee -> employee.getStatus() == ActiveStatus.ACTIVE)
                .filter(employee -> employee.getUser() != null && employee.getUser().getUserRoles().stream()
                        .anyMatch(userRole -> RoleCode.SALES.name().equals(userRole.getRole().getCode())))
                .orElseThrow(ResourceNotFoundException::new);
    }

    // ------------------------------------------------------------------ items and total

    private void calculateTotal(RxOrder order, SaveRxOrderRequest request,
                                List<String> warningCodes, boolean draft) {
        List<OrderItemRequest> lines = Objects.requireNonNullElse(request.getItems(), List.of());
        order.setOverLimitFlag(false);
        // A draft may have no line yet.
        if (draft && lines.isEmpty()) {
            order.setRetailTotal(BigDecimal.ZERO);
            order.setTotalAmount(BigDecimal.ZERO);
            order.setDiscountAmount(BigDecimal.ZERO);
            return;
        }
        int totalQuantity = lines.stream()
                .flatMap(line -> line.getEyes().stream())
                .mapToInt(OrderEyeRequest::getQuantity)
                .sum();
        if (!draft && totalQuantity == 0) {
            throw new AppException(ErrorCode.ORDER_QUANTITY_REQUIRED);
        }

        // One lens type per order: every line must use the same lens.
        Long lensProductId = lines.get(0).getLensProductId();
        if (lines.stream().anyMatch(line -> !lensProductId.equals(line.getLensProductId()))) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        LensProduct lens = lensProductRepository.findByIdAndStatus(lensProductId, LensProductStatus.ACTIVE)
                .orElseThrow(ResourceNotFoundException::new);

        Map<Long, AdditionalService> selectableServices = additionalServiceRepository
                .findSelectableForLens(ActiveStatus.ACTIVE, lens.getLensType().getId(),
                        lens.getRefractiveIndex().getIndexValue())
                .stream()
                .collect(Collectors.toMap(AdditionalService::getId, Function.identity()));

        // The technical limit is only checked at submission.
        TechnicalLimit limit = draft ? null : technicalLimitRepository.findApplicable(lens.getLensType().getId(),
                        lens.getRefractiveIndex().getId(),
                        lens.getLensDesign() == null ? null : lens.getLensDesign().getId())
                .stream()
                .findFirst()
                .orElse(null);
        if (!draft && limit == null) {
            warningCodes.add(WARNING_NO_TECHNICAL_LIMIT);
        }

        AdditionalService overLimitService = null;
        int lineNo = 0;
        for (OrderItemRequest line : lines) {
            List<AdditionalService> lineServices = Objects.requireNonNullElse(line.getServiceIds(), List.<Long>of())
                    .stream()
                    .distinct()
                    .map(id -> Optional.ofNullable(selectableServices.get(id))
                            .orElseThrow(ResourceNotFoundException::new))
                    .toList();

            boolean hasMirror = lineServices.stream().anyMatch(AdditionalService::isMirrorCoating);
            String mirrorColor = hasMirror ? (line.getMirrorColor() != null ? StringUtils.trimToNull(line.getMirrorColor()) : StringUtils.trimToNull(request.getMirrorColor())) : null;
            // A draft may be incomplete; the colour is required at submission only.
            if (!draft && hasMirror && mirrorColor == null) {
                throw new AppException(ErrorCode.MIRROR_COLOR_REQUIRED, lines.indexOf(line) + 1);
            }

            Set<EyeSide> overLimitSides = limit == null ? Set.of() : line.getEyes().stream()
                    .filter(eye -> eye.getQuantity() > 0 && isOverLimit(eye, limit))
                    .map(OrderEyeRequest::getSide)
                    .collect(Collectors.toSet());
            if (!overLimitSides.isEmpty()) {
                if (overLimitService == null) {
                    overLimitService = additionalServiceRepository
                            .findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE)
                            .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR));
                }
                // Only reached at submission (limit is null for a draft).
                if (!((SubmitRxOrderRequest) request).isOverLimitConfirmed()) {
                    OrderEyeRequest eye = line.getEyes().stream()
                            .filter(e -> overLimitSides.contains(e.getSide()))
                            .findFirst()
                            .orElseThrow();
                    throw new AppException(ErrorCode.OVER_LIMIT_CONFIRMATION_REQUIRED,
                            eye.getSide().name(), eye.getSph().abs().add(eye.getCyl().abs()), limit.getMcomp(),
                            lens.getLensType().getName(), lens.getRefractiveIndex().getName(),
                            overLimitService.getName());
                }
            }

            for (OrderItem item : buildItems(line, overLimitSides)) {
                item.setLineNo(++lineNo);
                item.setLensProduct(lens);
                item.setMirrorColor(mirrorColor);
                priceItem(item, lens, lineServices, overLimitService);
                order.addItem(item);
            }
            if (!overLimitSides.isEmpty()) {
                order.setOverLimitFlag(true);
            }
        }

        BigDecimal retailTotal = order.getItems().stream()
                .map(item -> item.getLineTotal().add(item.getServices().stream()
                        .map(s -> s.getUnitPrice().multiply(BigDecimal.valueOf(s.getQuantity())))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setRetailTotal(retailTotal);

        BigDecimal total;
        if (order.getDiscountInput() == DiscountInput.AMOUNT) {
            total = request.getTotalAmount();
            if (total == null && draft) {
                total = retailTotal;
            }
            if (total == null || total.compareTo(retailTotal) > 0) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            order.setDiscountPct(retailTotal.signum() == 0 ? BigDecimal.ZERO
                    : retailTotal.subtract(total).multiply(HUNDRED).divide(retailTotal, 2, RoundingMode.HALF_UP));
        } else {
            total = retailTotal.multiply(HUNDRED.subtract(order.getDiscountPct()))
                    .divide(HUNDRED, 0, RoundingMode.HALF_UP);
        }
        order.setTotalAmount(total);
        order.setDiscountAmount(retailTotal.subtract(total));
    }

    /** Outside the SPH / CYL range of the limit, or |SPH| + |CYL| above mcomp. */
    private boolean isOverLimit(OrderEyeRequest eye, TechnicalLimit limit) {
        BigDecimal sph = eye.getSph();
        BigDecimal cyl = eye.getCyl();
        return sph.compareTo(limit.getSphMin()) < 0 || sph.compareTo(limit.getSphMax()) > 0
                || cyl.compareTo(limit.getCylMin()) < 0 || cyl.compareTo(limit.getCylMax()) > 0
                || sph.abs().add(cyl.abs()).compareTo(limit.getMcomp()) > 0;
    }

    /**
     * Splits one prescription line: min(R, L) as a PAIR item, the rest of the bigger side as a
     * SINGLE item. Production works per pair and per single lens, so they stay separate items.
     */
    private List<OrderItem> buildItems(OrderItemRequest line, Set<EyeSide> overLimitSides) {
        Map<EyeSide, OrderEyeRequest> eyes = new EnumMap<>(EyeSide.class);
        line.getEyes().forEach(eye -> eyes.put(eye.getSide(), eye));
        int right = eyes.containsKey(EyeSide.R) ? eyes.get(EyeSide.R).getQuantity() : 0;
        int left = eyes.containsKey(EyeSide.L) ? eyes.get(EyeSide.L).getQuantity() : 0;
        int pairs = Math.min(right, left);

        List<OrderItem> items = new ArrayList<>();
        if (pairs > 0) {
            OrderItem pair = newItem(line, PairType.PAIR, pairs);
            pair.addEye(toEye(eyes.get(EyeSide.R), overLimitSides));
            pair.addEye(toEye(eyes.get(EyeSide.L), overLimitSides));
            items.add(pair);
        }
        if (right > pairs) {
            OrderItem single = newItem(line, PairType.SINGLE, right - pairs);
            single.addEye(toEye(eyes.get(EyeSide.R), overLimitSides));
            items.add(single);
        }
        if (left > pairs) {
            OrderItem single = newItem(line, PairType.SINGLE, left - pairs);
            single.addEye(toEye(eyes.get(EyeSide.L), overLimitSides));
            items.add(single);
        }
        return items;
    }

    private OrderItem newItem(OrderItemRequest line, PairType pairType, int quantity) {
        return OrderItem.builder()
                .pairType(pairType)
                .quantity(quantity)
                .corridorMm(line.getCorridorMm())
                .tintType(line.getTintType())
                .tintColor(StringUtils.trimToNull(line.getTintColor()))
                .tintDensity(line.getTintDensity())
                .mirrorColor(StringUtils.trimToNull(line.getMirrorColor()))
                .frameType(line.getFrameType())
                .frameShape(StringUtils.trimToNull(line.getFrameShape()))
                .frameA(line.getFrameA())
                .frameB(line.getFrameB())
                .frameC(line.getFrameC())
                .frameD(line.getFrameD())
                .bvd(line.getBvd())
                .pantoscopicTilt(line.getPantoscopicTilt())
                .zTilt(line.getZTilt())
                .note(StringUtils.trimToNull(line.getNote()))
                .build();
    }

    private OrderEye toEye(OrderEyeRequest eye, Set<EyeSide> overLimitSides) {
        return OrderEye.builder()
                .side(eye.getSide())
                .sph(eye.getSph())
                .cyl(eye.getCyl())
                .axis(eye.getAxis())
                .addPower(eye.getAddPower())
                .pdFar(eye.getPdFar())
                .pdNear(eye.getPdNear())
                .decentration(eye.getDecentration())
                .fittingHeight(eye.getFittingHeight())
                .prism(eye.getPrism())
                .prismBaseIn(eye.getPrismBaseIn())
                .prismBaseOut(eye.getPrismBaseOut())
                .prismBaseUp(eye.getPrismBaseUp())
                .prismBaseDown(eye.getPrismBaseDown())
                .base(eye.getBase())
                .dia(eye.getDia())
                .overLimit(overLimitSides.contains(eye.getSide()))
                .build();
    }

    /**
     * Price snapshot (DR-06): the lens at its pair or piece price; a PAIR-priced service once per
     * item quantity, a PIECE-priced service once per lens. The over-limit service is always
     * charged per lens above the limit.
     */
    private void priceItem(OrderItem item, LensProduct lens, List<AdditionalService> services,
                           AdditionalService overLimitService) {
        BigDecimal unitPrice = item.getPairType() == PairType.PAIR
                ? lens.getRetailPricePair() : lens.getRetailPricePiece();
        if (unitPrice == null) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }
        item.setUnitPrice(unitPrice);
        item.setLineTotal(unitPrice.multiply(BigDecimal.valueOf(item.getQuantity())));

        for (AdditionalService service : services) {
            int quantity = service.getPriceUnit() == PriceUnit.PIECE
                    ? item.getQuantity() * item.getEyes().size()
                    : item.getQuantity();
            addService(item, service, quantity);
        }
        long overLimitEyes = item.getEyes().stream().filter(OrderEye::isOverLimit).count();
        if (overLimitEyes > 0) {
            addService(item, overLimitService, item.getQuantity() * (int) overLimitEyes);
        }
    }

    private void addService(OrderItem item, AdditionalService service, int quantity) {
        item.addService(OrderItemService.builder()
                .additionalService(service)
                .quantity(quantity)
                .unitPrice(service.getRetailPrice())
                .build());
    }

    // ------------------------------------------------------------------ discount and credit

    /**
     * A discount above the dealer's own default discount waits for the Director (GBR-CM-19).
     * Returns the permitted value, i.e. the dealer's default discount.
     */
    private BigDecimal checkDiscount(RxOrder order, SubmitRxOrderRequest request) {
        BigDecimal permitted = order.getDealer().getDefaultDiscountPct();
        if (order.getDiscountPct().compareTo(permitted) > 0) {
            String reason = StringUtils.trimToNull(request.getDiscountApprovalReason());
            if (reason == null) {
                throw new AppException(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED, permitted);
            }
            order.setHoldDiscount(true);
            order.setHoldReason(reason);
        }
        return permitted;
    }

    /**
     * GBR-CM-17, GBR-AC-03: credit used = current debt + open orders, calculated (never stored,
     * DR-22). When credit used including this order reaches the limit, the order is held for the
     * Accountant or the Director; a held order is not counted in open orders until released.
     * Returns the figures before this order for the credit request snapshot.
     */
    private CreditFigures checkCredit(RxOrder order, SubmitRxOrderRequest request, List<String> warningCodes) {
        Dealer dealer = order.getDealer();
        var credit = creditCalculationService.calculate(dealer.getId(), false);
        BigDecimal currentDebt = credit.currentDebt();
        BigDecimal openOrders = credit.openOrders();
        BigDecimal usedAfter = currentDebt.add(openOrders).add(order.getTotalAmount())
                .subtract(credit.prepayment()).max(BigDecimal.ZERO);

        if (usedAfter.compareTo(dealer.getCreditLimit()) >= 0) {
            if (!request.isCreditApprovalConfirmed()) {
                throw new AppException(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
            }
            order.setHoldCredit(true);
        } else if (usedAfter.multiply(HUNDRED)
                .compareTo(dealer.getCreditLimit().multiply(decimalParameter(CREDIT_WARNING_PERCENT))) >= 0) {
            warningCodes.add(WARNING_CREDIT_NEAR_LIMIT);
        }
        return new CreditFigures(currentDebt, openOrders, usedAfter,                credit.overdueCount(), credit.overdueAmount());
    }

    // ------------------------------------------------------------------ code, requests, response

    /** {DealerCode}[_{BranchCode}][-{EmployeeCode}]-{YYMM}-{Seq}; employee code only when a Sales placed it. */
    private String generateOrderCode(RxOrder order) {
        StringBuilder code = new StringBuilder(order.getDealer().getDealerCode());
        if (order.getBranch() != null) {
            code.append('_').append(order.getBranch().getBranchCode());
        }
        if (order.getOrderSource() == OrderSource.SALES) {
            code.append('-').append(order.getSalesEmployee().getEmployeeCode());
        }
        return code.append('-').append(codeGeneratorService.nextPeriodSeq(CodeType.ORDER)).toString();
    }

    private String createDiscountRequest(RxOrder order, BigDecimal permittedDiscount, Long userId) {
        ApprovalRequest saved = approvalRequestRepository.save(ApprovalRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.AP))
                .requestType(ApprovalRequestType.ORDER_DISCOUNT)
                .rxOrder(order)
                .requestedValue(order.getDiscountPct())
                .permittedValue(permittedDiscount)
                .reason(order.getHoldReason())
                .requestedBy(userRepository.getReferenceById(userId))
                .build());
        return saved.getRequestCode();
    }

    /** Created by the system (requested_by NULL) with the credit figures before this order (DR-21). */
    private String createCreditRequest(RxOrder order, CreditFigures figures) {
        CreditRequest saved = creditRequestRepository.save(CreditRequest.builder()
                .requestCode(codeGeneratorService.nextCode(CodeType.CR))
                .dealer(order.getDealer())
                .rxOrder(order)
                .requestType(CreditRequestType.RELEASE_HELD_ORDER)
                .snapCreditLimit(order.getDealer().getCreditLimit())
                .snapCurrentDebt(figures.currentDebt())
                .snapOpenOrders(figures.openOrders())
                .snapCreditUsed(figures.creditUsed())
                .snapOverdueCount(figures.overdueCount())
                .snapOverdueAmount(figures.overdueAmount())
                .build());
        return saved.getRequestCode();
    }

    private BigDecimal decimalParameter(String key) {
        return systemParameterRepository.findByParamKey(key)
                .map(parameter -> new BigDecimal(parameter.getParamValue().trim()))
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR));
    }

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

    /** An order visible to the caller (scope, own drafts only, not deleted); 404 otherwise (MSG-CM-24). */
    private RxOrder findVisibleOrder(Long id, Long userId) {
        Specification<RxOrder> spec = Specification
                .<RxOrder>where((root, query, cb) -> cb.equal(root.get("id"), id))
                .and(RxOrderSpecification.notDeleted())
                .and(RxOrderSpecification.draftVisibleTo(userId))
                .and(listScope(new RxOrderFilter(), userId));
        return rxOrderRepository.findOne(spec).orElseThrow(ResourceNotFoundException::new);
    }

    /** A not-deleted draft created by the caller; another user's order answers 404. */
    private RxOrder findOwnDraft(Long id, Long userId) {
        RxOrder order = rxOrderRepository.findByIdAndDeletedFalse(id)
                .filter(o -> o.getCreatedBy().equals(userId))
                .orElseThrow(ResourceNotFoundException::new);
        if (!OrderStatusCode.DRAFT.getId().equals(order.getOrderStatus().getId())) {
            throw new AppException(ErrorCode.ORDER_STATUS_CHANGE_NOT_ALLOWED, order.getOrderStatus().getName());
        }
        return order;
    }

    /**
     * Removes the old lines before the new ones are added. Flushed at once because Hibernate
     * runs inserts before deletes, and (rx_order_id, line_no) is unique.
     */
    private void clearItems(RxOrder order) {
        order.getItems().clear();
        rxOrderRepository.flush();
    }

    /** Wholesale amounts are hidden from dealer and branch accounts (GBR-08). */
    private SubmitRxOrderResponse toResponse(RxOrder order, String discountRequestCode,
                                             String creditRequestCode, List<String> warningCodes) {
        boolean showWholesale = SecurityUtils.getCurrentDealerScope().isEmpty();
        return SubmitRxOrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .statusId(order.getOrderStatus().getId())
                .statusName(order.getOrderStatus().getName())
                .retailTotal(order.getRetailTotal())
                .discountPct(showWholesale ? order.getDiscountPct() : null)
                .discountAmount(showWholesale ? order.getDiscountAmount() : null)
                .totalAmount(showWholesale ? order.getTotalAmount() : null)
                .submittedAt(order.getSubmittedAt())
                .holdDiscount(order.isHoldDiscount())
                .holdCredit(order.isHoldCredit())
                .discountRequestCode(discountRequestCode)
                .creditRequestCode(creditRequestCode)
                .warningCodes(warningCodes)
                .build();
    }
}
