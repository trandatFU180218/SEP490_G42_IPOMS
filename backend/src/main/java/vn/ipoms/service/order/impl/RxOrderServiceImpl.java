package vn.ipoms.service.order.impl;



import java.math.BigDecimal;

import java.math.RoundingMode;

import java.util.ArrayList;

import java.util.Collection;

import java.util.Arrays;
import java.util.Comparator;

import java.util.EnumMap;

import java.util.LinkedHashMap;
import java.util.List;

import java.util.Map;

import java.util.Objects;

import java.util.Optional;

import java.util.Set;

import java.util.function.Function;

import java.util.stream.Collectors;
import java.util.stream.Stream;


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
import vn.ipoms.dto.request.order.WithdrawRxOrderRequest;

import vn.ipoms.dto.request.order.DecideRecallRequest;
import vn.ipoms.dto.request.order.ResubmitRxOrderRequest;
import vn.ipoms.dto.response.order.OrderAdditionalServiceResponse;

import vn.ipoms.dto.response.order.OrderEyeResponse;

import vn.ipoms.dto.response.order.OrderItemResponse;

import vn.ipoms.dto.response.order.OrderPhotoFile;

import vn.ipoms.dto.response.order.OrderPhotoResponse;

import vn.ipoms.dto.response.delivery.DeliveryResponse;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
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

import vn.ipoms.entity.enums.TintType;
import vn.ipoms.entity.enums.PriceUnit;

import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.enums.RoleCode;

import vn.ipoms.entity.order.OrderEye;

import vn.ipoms.entity.order.OrderItem;

import vn.ipoms.entity.order.OrderItemService;

import vn.ipoms.entity.order.OrderStatus;

import vn.ipoms.entity.order.OrderStatusHistory;

import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrderAdditionalService;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.infrastructure.excel.ExcelExporter;
import vn.ipoms.exception.AppException;

import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.delivery.DeliveryItem;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.ErrorCode;

import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.exception.ResourceNotFoundException;

import vn.ipoms.entity.account.User;

import vn.ipoms.entity.common.Attachment;

import vn.ipoms.repository.account.EmployeeRepository;

import vn.ipoms.repository.account.UserRepository;

import vn.ipoms.repository.approval.ApprovalRequestRepository;

import vn.ipoms.repository.approval.CreditRequestRepository;

import vn.ipoms.repository.catalog.AdditionalServiceRepository;

import vn.ipoms.repository.catalog.LensBlankConversionRepository;

import vn.ipoms.repository.catalog.LensProductRepository;

import vn.ipoms.repository.catalog.TechnicalLimitRepository;

import vn.ipoms.repository.common.AttachmentRepository;

import vn.ipoms.repository.common.SystemParameterRepository;

import vn.ipoms.repository.dealer.BranchRepository;

import vn.ipoms.repository.dealer.DealerRepository;

import vn.ipoms.repository.dealer.SalesAssignmentRepository;

import vn.ipoms.repository.order.OrderStatusHistoryRepository;

import vn.ipoms.repository.order.OrderStatusRepository;

import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.CannotProduceReportRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.repository.order.RxOrderRepository;

import vn.ipoms.repository.order.RxOrderSpecification;

import vn.ipoms.security.SecurityUtils;

import vn.ipoms.service.common.CodeGeneratorService;

import vn.ipoms.infrastructure.storage.FileStorageService;

import vn.ipoms.service.finance.CreditCalculationService;
import vn.ipoms.service.order.OrderOperationService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.OrderStageProgressService;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.service.warranty.WarrantyJobReusePolicy;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.production.ProductionJob;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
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

    /** lens_type.code of bifocal and progressive lenses. */
    private static final Set<String> ADD_REQUIRED_LENS_TYPES = Set.of("BF", "PAL");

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

    private static final int MAX_ORDER_EXPORT_ROWS = 10_000;
    private static final Map<String, String> ORDER_SORT_FIELDS = Map.of(

            "createdAt", "submittedAt",
            "submittedAt", "submittedAt",
            "orderCode", "orderCode",

            "customerName", "customerName",

            "dealerName", "dealer.name",

            "branchName", "branch.name",

            "retailTotal", "retailTotal",

            "status", "orderStatus.id",

            "salesName", "salesEmployee.fullName");



    private final RxOrderRepository rxOrderRepository;

    private final CannotProduceReportRepository cannotProduceReportRepository;
    private final OrderItemRepository orderItemRepository;
    private final DeliveryItemRepository deliveryItemRepository;
    private final WarrantyRequestRepository warrantyRequestRepository;
    private final WarrantyTicketRepository warrantyTicketRepository;
    private final ProductionJobRepository productionJobRepository;
    private final StageExecutionRepository stageExecutionRepository;
    private final ExcelExporter excelExporter;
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

    private final LensBlankConversionRepository lensBlankConversionRepository;

    private final AdditionalServiceRepository additionalServiceRepository;

    private final TechnicalLimitRepository technicalLimitRepository;

    private final ApprovalRequestRepository approvalRequestRepository;

    private final CreditRequestRepository creditRequestRepository;

    private final SystemParameterRepository systemParameterRepository;

    private final AttachmentRepository attachmentRepository;

    private final FileStorageService fileStorageService;

    private final CodeGeneratorService codeGeneratorService;

    private final CreditCalculationService creditCalculationService;
    private final OrderStageProgressService orderStageProgressService;
    private final RxOrderStageRepository rxOrderStageRepository;
    private final JobLensRepository jobLensRepository;
    private final ObjectMapper objectMapper;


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

        fillHeader(order, request, userId);
        SubmitRxOrderResponse response = submitOrder(order, request, userId, null);

        if (!files.isEmpty()) {
            saveSubmittedOrderPhotos(order, userId, files);
        }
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

        Dealer dealer = findDealer(originalOrder.getDealer().getId(), true)
                .orElseThrow(ResourceNotFoundException::new);
        if (dealer.getStatus() != DealerStatus.ACTIVE) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        // One live "-BH" order per request: a second one only after the first was cancelled.
        if (hasLiveWarrantyOrder(claim.getId())) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }

        SubmitRxOrderRequest submitRequest = buildWarrantySubmitRequest(claim, request);
        RxOrder order = RxOrder.builder()
                .createdBy(userId)
                .dealer(dealer)
                .branch(originalOrder.getBranch())
                .salesEmployee(originalOrder.getSalesEmployee())
                .orderSource(originalOrder.getOrderSource())
                .warrantyRequest(claim)
                .orderCode(generateWarrantyOrderCode(originalOrder))
                .discountInput(request.discountInput())
                .build();

        fillEditableFields(order, submitRequest);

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
                .orderCode(generateWarrantyOrderCode(originalOrder))
                .submittedAt(DateTimeUtils.now())
                .orderStatus(findStatus(OrderStatusCode.RECEIVED))
                .build();

        OrderItem item = copyWarrantyItem(originalItem, claim.getEye());
        item.setLineNo(1);
        order.addItem(item);
        rxOrderRepository.saveAndFlush(order);
        saveHistory(order, null, order.getOrderStatus(), actorUserId);

        List<ProductionJob> lineage = productionJobRepository
                .findLineageJobsByOriginalOrderItemId(originalItem.getId());
        List<Long> stageIds = originalStageIds(originalOrder.getId(), lineage);
        if (!stageIds.isEmpty()) {
            orderOperationService.setOrderStages(order.getId(), stageIds, actorUserId);
        }
        // File 00 §5 (03/12/2026): within WarrantyJobReusePolicy.REUSE_DAYS of the original JOB the old JOB number is
        // kept; after that it is left empty for the Lab Leader to enter a new one. The specs are copied either way.
        boolean keepJobNumber = WarrantyJobReusePolicy.canKeepJobNumber(
                WarrantyJobReusePolicy.originalJobDate(lineage, originalItem.getId()), DateTimeUtils.today());
        order.setSetupDraft(prefilledSetupDraft(item, stageIds, lineage, keepJobNumber, actorUserId));
        rxOrderRepository.save(order);
        return order.getId();
    }

    private boolean hasLiveWarrantyOrder(Long warrantyRequestId) {
        return rxOrderRepository.findByWarrantyRequestIdForUpdate(warrantyRequestId).stream()
                .anyMatch(order -> !OrderStatusCode.CANCELLED.getId().equals(order.getOrderStatus().getId()));
    }

    /** The original line with only the eyes of the request (R/L → SINGLE, BOTH → PAIR), every price 0. */
    private OrderItem copyWarrantyItem(OrderItem original, WarrantyEye claimEye) {
        List<OrderEye> eyes = original.getEyes().stream()
                .filter(eye -> claimEye == WarrantyEye.BOTH
                        || (claimEye == WarrantyEye.R && eye.getSide() == EyeSide.R)
                        || (claimEye == WarrantyEye.L && eye.getSide() == EyeSide.L))
                .toList();
        if (eyes.size() != (claimEye == WarrantyEye.BOTH ? 2 : 1)) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        OrderItem item = OrderItem.builder()
                .lensProduct(original.getLensProduct())
                .pairType(claimEye == WarrantyEye.BOTH ? PairType.PAIR : PairType.SINGLE)
                .quantity(original.getQuantity())
                .unitPrice(BigDecimal.ZERO)
                .lineTotal(BigDecimal.ZERO)
                .corridorMm(original.getCorridorMm())
                .tintType(original.getTintType())
                .tintColor(original.getTintColor())
                .tintDensity(original.getTintDensity())
                .mirrorColor(original.getMirrorColor())
                .frameType(original.getFrameType())
                .frameShape(original.getFrameShape())
                .frameA(original.getFrameA())
                .frameB(original.getFrameB())
                .frameC(original.getFrameC())
                .frameD(original.getFrameD())
                .bvd(original.getBvd())
                .pantoscopicTilt(original.getPantoscopicTilt())
                .zTilt(original.getZTilt())
                .note(original.getNote())
                .build();
        for (OrderEye eye : eyes) {
            item.addEye(OrderEye.builder()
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
                    .overLimit(eye.isOverLimit())
                    .build());
        }
        for (OrderItemService service : original.getServices()) {
            item.addService(OrderItemService.builder()
                    .additionalService(service.getAdditionalService())
                    .quantity(service.getQuantity())
                    .unitPrice(BigDecimal.ZERO)
                    .build());
        }
        return item;
    }

    /** Stages of the original order; when it has none, the route of the newest job of the lens. */
    private List<Long> originalStageIds(Long originalOrderId, List<ProductionJob> lineage) {
        List<Long> stageIds = rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(originalOrderId)
                .stream()
                .map(stage -> stage.getStage().getId())
                .toList();
        if (!stageIds.isEmpty() || lineage.isEmpty()) {
            return stageIds;
        }
        return stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(lineage.get(0).getId()).stream()
                .map(execution -> execution.getStage().getId())
                .distinct()
                .toList();
    }

    /**
     * Setup draft as the Lab Setup screen saves it: the JOB number and blank of the newest job of the
     * same lens (the Lab Leader may keep the number or type a new one), base and diameter of the order.
     */
    private String prefilledSetupDraft(
            OrderItem item, List<Long> stageIds, List<ProductionJob> lineage, boolean keepJobNumber, Long actorUserId) {
        ProductionJob latest = lineage.stream()
                .filter(job -> job.getStatus() == ProductionJobStatus.COMPLETED)
                .findFirst()
                .orElse(lineage.isEmpty() ? null : lineage.get(0));
        Long blankId = latest == null ? null : jobLensRepository.findByProductionJobId(latest.getId()).stream()
                .filter(lens -> lens.getBlank() != null)
                .map(lens -> lens.getBlank().getId())
                .findFirst()
                .orElse(null);
        OrderEye eye = item.getEyes().get(0);

        Map<String, Object> draftItem = new LinkedHashMap<>();
        draftItem.put("itemId", item.getId());
        draftItem.put("jobNumber", latest == null || !keepJobNumber ? "" : latest.getJobNo());
        draftItem.put("blankId", blankId);
        draftItem.put("base", eye.getBase() == null ? null : eye.getBase().doubleValue());
        draftItem.put("baseChangeReason", "");
        draftItem.put("dia", eye.getDia() == null ? null : eye.getDia().doubleValue());
        draftItem.put("diaSpecial", false);
        draftItem.put("diaReason", "");

        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("stageIds", stageIds);
        draft.put("items", List.of(draftItem));
        draft.put("savedAt", DateTimeUtils.now().withNano(0).toString());
        draft.put("savedBy", userRepository.findById(actorUserId).map(User::getUsername).orElse("QC"));
        try {
            return objectMapper.writeValueAsString(draft);
        } catch (JsonProcessingException exception) {
            throw new AppException(ErrorCode.INTERNAL_ERROR);
        }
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
    public RxOrderResponse withdrawReturnedOrder(Long id, WithdrawRxOrderRequest request) {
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
        // UC-DE-13 step 6.1: an order outside the branch, dealer or assigned dealers is refused with MSG-CM-23.
        try {
            findVisibleOrder(id, userId);
        } catch (ResourceNotFoundException exception) {
            throw new AppException(ErrorCode.FORBIDDEN);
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

        orderOperationService.withdrawOrder(order, reason, userId);
        rxOrderRepository.flush();
        return toDetail(order, true, sales && !branch && !dealerAccount);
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



    private void requireReleasedOrderForCs(RxOrder order) {
        if (order.getSubmittedAt() == null || order.isHoldDiscount() || order.isHoldCredit()) {
            throw new ResourceNotFoundException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPhotoFile getDeliveryProofPhoto(Long orderId, Long deliveryId, Long photoId) {
        RxOrder order = findVisibleOrder(orderId, currentUserId());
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

        boolean csView = SecurityUtils.hasRole(RoleCode.CS.name());
        Specification<RxOrder> spec = buildOrderListSpec(filter, userId, csView);

        boolean dealerView = SecurityUtils.getCurrentDealerScope().isPresent();

        boolean showRetail = !csView;
        boolean showTotal = showRetail && !dealerView;

        var orders = rxOrderRepository.findAll(spec, toOrderPageable(pageable));
        if (!csView || orders.isEmpty()) {
            return PageResponse.from(orders,
                    order -> toSummary(order, order.getItems(), showRetail, showTotal));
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
            RxOrderSummaryResponse row = toSummary(order, items, showRetail, showTotal);
            row.setDueDate(DateTimeUtils.formatDate(
                    order.getExpectedDate() != null ? order.getExpectedDate() : order.getRequestedDate()));
            row.setItemCount(items.size());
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
                buildOrderListSpec(filter, userId, csView),
                PageRequest.of(0, MAX_ORDER_EXPORT_ROWS + 1, toOrderSort(requestedSort)));

        if (orders.isEmpty()) {
            throw new AppException(ErrorCode.EXPORT_NO_DATA);
        }
        if (orders.getTotalElements() > MAX_ORDER_EXPORT_ROWS) {
            throw new AppException(ErrorCode.EXPORT_LIMIT_EXCEEDED);
        }

        List<Long> orderIds = orders.getContent().stream().map(RxOrder::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderItemRepository.findByRxOrderIdIn(orderIds)
                .stream()
                .collect(Collectors.groupingBy(item -> item.getRxOrder().getId()));
        Set<Long> pendingRecallIds = Set.copyOf(
                recallRequestRepository.findOrderIdsByStatus(orderIds, RecallRequestStatus.PENDING));
        Set<Long> cannotProduceIds = Set.copyOf(
                cannotProduceReportRepository.findReportedOrderIds(orderIds));

        List<String> headers = new ArrayList<>(List.of(
                "Order code", "Dealer", "Branch", "Order date", "Due date",
                "Lens products", "Item count", "Status", "Labels"));
        if (!csView) {
            headers.add("Order total");
        }

        List<List<Object>> rows = new ArrayList<>();
        for (RxOrder order : orders) {
            List<OrderItem> items = itemsByOrder.getOrDefault(order.getId(), List.of());
            String lensNames = items.stream()
                    .map(item -> item.getLensProduct().getNameDaisy())
                    .distinct()
                    .collect(Collectors.joining(", "));

            List<String> labels = new ArrayList<>();
            if (pendingRecallIds.contains(order.getId())) {
                labels.add("Recall requested");
            }
            if ((OrderStatusCode.RECEIVED.name().equals(order.getOrderStatus().getCode())
                    || OrderStatusCode.WAITING_BLANK.name().equals(order.getOrderStatus().getCode()))
                    && cannotProduceIds.contains(order.getId())) {
                labels.add("Cannot produce");
            }

            List<Object> row = new ArrayList<>(Arrays.asList(
                    order.getOrderCode(),
                    order.getDealer().getName(),
                    order.getBranch() == null ? null : order.getBranch().getName(),
                    order.getSubmittedAt() == null ? null : order.getSubmittedAt().toLocalDate(),
                    order.getExpectedDate() != null ? order.getExpectedDate() : order.getRequestedDate(),
                    lensNames,
                    items.size(),
                    order.getOrderStatus().getName(),
                    String.join(", ", labels)));
            if (!csView) {
                row.add(order.getTotalAmount());
            }
            rows.add(row);
        }

        try {
            return excelExporter.export("Orders", headers, rows);
        } catch (RuntimeException exception) {
            throw new AppException(ErrorCode.EXPORT_FILE_CREATION_FAILED, exception);
        }
    }

    private Specification<RxOrder> buildOrderListSpec(
            RxOrderFilter filter, Long userId, boolean csView) {
        return Specification.where(RxOrderSpecification.notDeleted())
                .and(csView
                        ? RxOrderSpecification.csKeyword(filter.getKeyword())
                        : RxOrderSpecification.keyword(filter.getKeyword()))
                .and(RxOrderSpecification.statusIn(filter.getStatusCodes()))
                .and(RxOrderSpecification.submittedFrom(filter.getFromDate()))
                .and(RxOrderSpecification.submittedTo(filter.getToDate()))
                .and(RxOrderSpecification.dealer(filter.getDealerId()))
                .and(RxOrderSpecification.branch(filter.getBranchId()))
                .and(RxOrderSpecification.recallPending(filter.getRecallPending()))
                .and(csView
                        ? RxOrderSpecification.submittedAndReleasedForCs()
                        : RxOrderSpecification.draftVisibleTo(userId))
                .and(listScope(filter, userId));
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
        return PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), AppConstants.MAX_PAGE_SIZE),
                toOrderSort(pageable.getSort()));
    }

    private Sort toOrderSort(Sort sort) {
        List<Sort.Order> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            String property = ORDER_SORT_FIELDS.get(order.getProperty());
            if (property == null) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            orders.add(order.withProperty(property));
        }
        orders.add(Sort.Order.desc("id"));
        return Sort.by(orders);
    }

    private RxOrderSummaryResponse toSummary(
            RxOrder order, List<OrderItem> items, boolean showRetail, boolean showTotal) {
        Dealer dealer = order.getDealer();

        Branch branch = order.getBranch();

        Employee sales = order.getSalesEmployee();

        return RxOrderSummaryResponse.builder()

                .id(order.getId())

                .orderCode(order.getOrderCode())

                .submittedAt(order.getSubmittedAt())

                .dealerId(dealer.getId())

                .dealerCode(dealer.getDealerCode())

                .dealerName(dealer.getName())

                .branchId(branch != null ? branch.getId() : null)

                .branchName(branch != null ? branch.getName() : null)

                .customerName(order.getCustomerName())

                .lensNames(items.stream()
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
        return toRecallResponses(List.of(recallRequest)).getFirst();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RecallRequestResponse decideRecallRequest(
            Long recallRequestId, DecideRecallRequest request) {
        Long userId = currentUserId();

        var recallRequest = orderOperationService.decideRecallRequest(
                recallRequestId, request.getApproved(), request.getNote(), userId);
        return toRecallResponses(List.of(recallRequest)).getFirst();
    }

    private List<RecallRequestResponse> toRecallResponses(List<RecallRequest> requests) {
        var userIds = requests.stream()
                .flatMap(request -> Stream.of(request.getRequestedBy(), request.getDecidedBy()))
                .filter(Objects::nonNull)
                .map(User::getId)
                .collect(Collectors.toSet());

        if (userIds.isEmpty()) {
            return requests.stream()
                    .map(request -> RecallRequestResponse.from(request, null, null))
                    .toList();
        }

        var namesByUserId = employeeRepository.findByUserIdIn(userIds).stream()
                .filter(employee -> employee.getFullName() != null)
                .collect(Collectors.toMap(
                        employee -> employee.getUser().getId(),
                        Employee::getFullName));

        return requests.stream()
                .map(request -> RecallRequestResponse.from(
                        request,
                        request.getRequestedBy() == null
                                ? null
                                : namesByUserId.getOrDefault(
                                        request.getRequestedBy().getId(),
                                        request.getRequestedBy().getUsername()),
                        request.getDecidedBy() == null
                                ? null : namesByUserId.get(request.getDecidedBy().getId())))
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RxOrderResponse receiveOrder(Long orderId) {
        Long actorId = currentUserId();
        RxOrder order = requireOrderForCs(orderId, Set.of(OrderStatusCode.PENDING.getId()));

        orderStateMachineService.transition(
                orderId, OrderStatusCode.RECEIVED, null, actorId);

        return toDetail(order, false, false);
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

        return toDetail(order, false, false);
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
        RxOrder order = findVisibleOrder(id, currentUserId());
        boolean csView = SecurityUtils.hasRole(RoleCode.CS.name());

        if (csView) {
            requireReleasedOrderForCs(order);
        }

        // Lab Leader (UC-LL-02) and QC (user 29/11): no price, discount, dealer, Sales or customer contact (GBR-05, file 00 s.2).
        boolean factoryView = SecurityUtils.hasRole(RoleCode.LAB_LEADER.name()) || SecurityUtils.hasRole(RoleCode.QC.name());
        boolean showRetail = !csView && !factoryView;
        RxOrderResponse response = toDetail(order, showRetail, showRetail);
        // FE-03 (user 30/11): the Dealer / Branch follows each lens pair by stage name and status only.
        if (SecurityUtils.hasRole(RoleCode.DEALER.name()) || SecurityUtils.hasRole(RoleCode.BRANCH.name())) {
            response.setStages(CustomerStageView.of(orderStageProgressService.getStageProgress(id)));
        }
        if (factoryView) {
            hideCommercialParties(response);
            response.setStages(orderStageProgressService.getStageProgress(id));
        }
        if (csView
                || SecurityUtils.hasRole(RoleCode.DEALER.name())
                || SecurityUtils.hasRole(RoleCode.BRANCH.name())
                || SecurityUtils.hasRole(RoleCode.SALES.name())) {
            response.setDeliveries(loadOrderDeliveries(id));
        }

        if (csView || SecurityUtils.hasRole(RoleCode.SALES.name())) {
            populateItemProgress(id, response.getItems());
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

    private void populateItemProgress(Long orderId, List<OrderItemResponse> items) {
        Comparator<ProductionJob> jobPriority = Comparator
                .comparing(ProductionJob::isJobActive)
                .thenComparing(ProductionJob::getAttemptNo)
                .thenComparing(ProductionJob::getId);

        Map<Long, ProductionJob> jobsByItem = productionJobRepository.findByRxOrderId(orderId)
                .stream()
                .collect(Collectors.toMap(
                        job -> job.getOrderItem().getId(),
                        Function.identity(),
                        (first, second) -> jobPriority.compare(first, second) >= 0 ? first : second));

        List<Long> jobIds = jobsByItem.values().stream()
                .map(ProductionJob::getId)
                .toList();

        Map<Long, List<StageExecution>> executionsByJob = jobIds.isEmpty()
                ? Map.of()
                : stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(jobIds)
                        .stream()
                        .collect(Collectors.groupingBy(execution -> execution.getProductionJob().getId()));

        for (OrderItemResponse item : items) {
            ProductionJob job = jobsByItem.get(item.getId());
            if (job != null) {
                item.setJobId(job.getId());
                item.setJobNo(job.getJobNo());
                item.setJobStatus(job.getStatus().name());
                StageExecution stage = selectDisplayedStage(
                        job, executionsByJob.getOrDefault(job.getId(), List.of()));
                if (stage != null) {
                    item.setStageName(stage.getStage().getName());
                    item.setStageStatus(stage.getStatus());
                }
            }
        }
    }

    private StageExecution selectDisplayedStage(
            ProductionJob job, List<StageExecution> executions) {
        List<StageExecution> latest = StageExecutionPolicy.latestBySeq(executions);
        return latest.stream()
                .filter(execution -> execution.getStatus() == StageExecutionStatus.IN_PROCESS)
                .findFirst()
                .or(() -> job.getStatus() == ProductionJobStatus.STOPPED
                        ? latest.stream()
                                .filter(execution -> execution.getStatus() == StageExecutionStatus.STOPPED)
                                .findFirst()
                        : Optional.empty())
                .or(() -> latest.stream()
                        .filter(execution -> execution.getStatus() == StageExecutionStatus.NOT_STARTED)
                        .findFirst())
                .orElse(latest.isEmpty() ? null : latest.getLast());
    }

    private List<DeliveryResponse> loadOrderDeliveries(Long orderId) {
        List<DeliveryItem> lines = deliveryItemRepository.findByOrderItemRxOrderId(orderId);
        if (lines.isEmpty()) {
            return List.of();
        }

        Map<Long, List<DeliveryItem>> linesByDelivery = lines.stream()
                .collect(Collectors.groupingBy(line -> line.getId().getDeliveryId()));

        List<Delivery> deliveries = linesByDelivery.values().stream()
                .map(group -> group.getFirst().getDelivery())
                .sorted(Comparator.comparing(Delivery::getShippedAt)
                        .thenComparing(Delivery::getId).reversed())
                .toList();

        List<Long> employeeUserIds = deliveries.stream()
                .flatMap(delivery -> Stream.of(
                        delivery.getCreatedBy(),
                        Optional.ofNullable(delivery.getConfirmedBy())
                                .map(User::getId)
                                .orElse(null)))
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, String> employeeNames = employeeRepository.findByUserIdIn(employeeUserIds).stream()
                .filter(employee -> employee.getFullName() != null)
                .collect(Collectors.toMap(
                        employee -> employee.getUser().getId(),
                        Employee::getFullName));

        Map<Long, List<DeliveryResponse.ProofPhoto>> photosByDelivery =
                attachmentRepository.findByDeliveryIdInOrderByIdAsc(
                                deliveries.stream().map(Delivery::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(
                                photo -> photo.getDelivery().getId(),
                                Collectors.mapping(
                                        photo -> new DeliveryResponse.ProofPhoto(
                                                photo.getId(), photo.getFileName()),
                                        Collectors.toList())));

        return deliveries.stream().map(delivery -> {
            DeliveryResponse response = DeliveryResponse.from(delivery);
            response.setDispatchedByName(employeeNames.get(delivery.getCreatedBy()));
            response.setRecordedByName(employeeNames.get(response.getConfirmedById()));
            response.setItems(linesByDelivery.get(delivery.getId()).stream()
                    .map(line -> new DeliveryResponse.Item(
                            line.getId().getOrderItemId(), line.getPairQty()))
                    .toList());
            response.setProofPhotos(photosByDelivery.getOrDefault(delivery.getId(), List.of()));
            return response;
        }).toList();
    }

    private String latestReturnReason(RxOrder order) {
        String status = order.getOrderStatus().getCode();
        if (!OrderStatusCode.RETURNED.name().equals(status)) return null;
        return orderStatusHistoryRepository.findFirstByRxOrderIdAndToStatusCodeOrderByChangedAtDescIdDesc(
                order.getId(), status).map(OrderStatusHistory::getReason).orElse(null);
    }

    /**
     * Factory view of an order: drops the dealer, the Sales and the end customer (GBR-05). The customer name stays
     * hidden while the Lab policy SHOW_CUSTOMER_NAME is pending; the order code still carries the dealer code.
     */
    private static void hideCommercialParties(RxOrderResponse response) {
        response.setDealerName(null);
        response.setDealerTaxCode(null);
        response.setSalesId(null);
        response.setSalesName(null);
        response.setCustomerName(null);
        response.setCustomerPhone(null);
        response.setStoreStaffName(null);
    }

    private RxOrderResponse toDetail(RxOrder order, boolean showRetail, boolean showTotal) {

        boolean canViewLwCode = SecurityUtils.hasRole(RoleCode.CS.name())
                || SecurityUtils.hasRole(RoleCode.LAB_LEADER.name());
        Dealer dealer = order.getDealer();

        Branch branch = order.getBranch();

        Employee sales = order.getSalesEmployee();

        return RxOrderResponse.builder().returnReason(latestReturnReason(order))
                .closeReason(order.getCloseReason())
                .id(order.getId())

                .version(order.getVersion())
                .orderCode(order.getOrderCode())

                .statusId(order.getOrderStatus().getId())

                .statusName(order.getOrderStatus().getName())

                .status(order.getOrderStatus().getCode())

                .recallRequests(toRecallResponses(recallRequestRepository
                        .findByRxOrderIdOrderByRequestedAtDesc(order.getId())))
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

                        .map(item -> toItemDetail(item, showRetail, canViewLwCode))
                        .toList())

                .additionalServices(order.getOrderServices().stream()
                        .map(service -> OrderAdditionalServiceResponse.builder()
                                .additionalServiceId(service.getAdditionalService().getId())
                                .serviceCode(service.getAdditionalService().getServiceCode())
                                .serviceName(service.getAdditionalService().getName())
                                .unitPrice(showRetail ? service.getUnitPrice() : null)
                                .build())
                        .toList())
                .photos(attachmentRepository.findByRxOrderIdOrderByUploadedAtAsc(order.getId()).stream()

                        .map(this::toPhotoResponse)

                        .toList())

                .retailTotal(showRetail ? order.getRetailTotal() : null)

                .discountPercent(showTotal ? order.getDiscountPct() : null)

                .discountAmount(showTotal ? order.getDiscountAmount() : null)

                .total(showTotal ? order.getTotalAmount() : null)

                .submittedAt(order.getSubmittedAt())

                .holdDiscount(order.isHoldDiscount())

                .holdCredit(order.isHoldCredit())

                .build();

    }



    private OrderItemResponse toItemDetail(OrderItem item, boolean showRetail, boolean canViewLwCode) {
        LensProduct lens = item.getLensProduct();

        return OrderItemResponse.builder()

                .id(item.getId())

                .lensId(lens.getId())

                .daisyCode(lens.getDaisyCode())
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

                .lwCode(canViewLwCode ? lens.getLwCode() : null)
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



        calculateTotal(order, request, warningCodes, warrantyDiscountAmount);
        BigDecimal permittedDiscount = checkDiscount(order, request);

        CreditFigures creditFigures = checkCredit(order, request, warningCodes);



        OrderStatus pending = findStatus(OrderStatusCode.PENDING);

        boolean resubmission = fromStatus != null
                && OrderStatusCode.RETURNED.getId().equals(fromStatus.getId());

        if (!resubmission) {
            if (StringUtils.isBlank(order.getOrderCode())) {
                order.setOrderCode(generateOrderCode(order));
            }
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

     * from the account. At submission the dealer row is locked so two submissions of
     * the same dealer check credit one after the other (DR-24).
     */

    private void fillHeader(RxOrder order, SaveRxOrderRequest request, Long userId) {
        fillEditableFields(order, request);


        if (SecurityUtils.hasRole(RoleCode.SALES.name())) {

            Long dealerId = Optional.ofNullable(request.getDealerId())

                    .orElseThrow(() -> new AppException(ErrorCode.BAD_REQUEST));

            if (!salesAssignmentRepository.existsByDealerIdAndSalesEmployeeUserIdAndEndAtIsNull(dealerId, userId)) {

                throw new ResourceNotFoundException();

            }

            order.setDealer(findDealer(dealerId, true).orElseThrow(ResourceNotFoundException::new));
            order.setBranch(findBranch(request.getBranchId(), dealerId));

            order.setOrderSource(OrderSource.SALES);

            order.setSalesEmployee(employeeRepository.findByUserId(userId)

                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN)));

            order.setDiscountInput(Objects.requireNonNullElse(request.getDiscountInput(), DiscountInput.PERCENT));

            order.setDiscountPct(Objects.requireNonNullElse(request.getDiscountPct(), BigDecimal.ZERO));

        } else {

            Long dealerId = SecurityUtils.getCurrentDealerScope()

                    .orElseThrow(() -> new AppException(ErrorCode.FORBIDDEN));

            order.setDealer(findDealer(dealerId, true)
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

            if (branchRepository.existsByDealerIdAndStatus(dealerId, ActiveStatus.ACTIVE)) {
                throw AppException.withFieldErrors(
                        ErrorCode.VALIDATION_FAILED,
                        List.of(new ErrorResponse.FieldViolation(
                                "branchId", "Please select a receiving branch.")));
            }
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



    /**
     * GBR-SA-01: a finished lens without a blank in the current conversion table is "This item is not available" and
     * cannot be submitted. Same count as the NO_BLANK reason the order form reads from GET /lens-products.
     */
    private void requireConversionBlank(LensProduct lens) {
        if (lensBlankConversionRepository.countCurrentByLensId(lens.getId()) == 0) {
            throw new AppException(ErrorCode.LENS_NOT_AVAILABLE);
        }
    }

    private void calculateTotal(RxOrder order, SubmitRxOrderRequest request,
                                List<String> warningCodes, BigDecimal warrantyDiscountAmount) {
        List<OrderItemRequest> lines = Objects.requireNonNullElse(request.getItems(), List.of());

        order.setOverLimitFlag(false);

        int totalQuantity = lines.stream()

                .flatMap(line -> line.getEyes().stream())

                .mapToInt(OrderEyeRequest::getQuantity)

                .sum();

        if (totalQuantity == 0) {
            throw new AppException(ErrorCode.ORDER_QUANTITY_REQUIRED);

        }



        // One lens type per order: every line must use the same lens.

        Long lensProductId = lines.get(0).getLensProductId();

        if (lines.stream().anyMatch(line -> !lensProductId.equals(line.getLensProductId()))) {

            throw new AppException(ErrorCode.BAD_REQUEST);

        }

        LensProduct lens = lensProductRepository.findByIdAndStatus(lensProductId, LensProductStatus.ACTIVE)

                .orElseThrow(ResourceNotFoundException::new);



        // A "-BH" order copies the lens and the prescription of the original order, which may predate these rules.
        if (order.getWarrantyRequest() == null) {
            requireConversionBlank(lens);
            validateAddPower(lines, lens);
        }

        boolean photochromic = lens.getColorFeature() != null
                && lens.getColorFeature().isPhotochromic();

        Map<Long, AdditionalService> selectableServices = additionalServiceRepository
                .findSelectableForLens(
                        ActiveStatus.ACTIVE,
                        lens.getLensType().getId(),
                        lens.getRefractiveIndex().getIndexValue(),
                        photochromic)
                .stream()
                .collect(Collectors.toMap(AdditionalService::getId, Function.identity()));

        Map<Long, AdditionalService> orderServices = new LinkedHashMap<>();
        for (Long serviceId : Objects.requireNonNullElse(request.getOrderServiceIds(), List.<Long>of())) {
            AdditionalService service = Optional.ofNullable(selectableServices.get(serviceId))
                    .orElseThrow(ResourceNotFoundException::new);
            if (service.getPriceUnit() != PriceUnit.ORDER) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            orderServices.putIfAbsent(serviceId, service);
        }

        // The technical limit is only checked at submission.

        TechnicalLimit limit = technicalLimitRepository.findApplicable(lens.getLensType().getId(),
                        lens.getRefractiveIndex().getId(),

                        lens.getLensDesign() == null ? null : lens.getLensDesign().getId())

                .stream()

                .findFirst()

                .orElse(null);

        if (limit == null) {
            warningCodes.add(WARNING_NO_TECHNICAL_LIMIT);

        }



        AdditionalService overLimitService = null;

        int lineNo = 0;

        for (int itemIndex = 0; itemIndex < lines.size(); itemIndex++) {
            OrderItemRequest line = lines.get(itemIndex);
            TintType tintType = line.getTintType();

            if ((tintType == TintType.SOLID || tintType == TintType.GRADIENT)
                    && line.getTintDensity() == null) {
                throw AppException.withFieldErrors(
                        ErrorCode.VALIDATION_FAILED,
                        List.of(new ErrorResponse.FieldViolation(
                                "items[" + itemIndex + "].tintDensity",
                                "Tint density is required for solid or gradient tint.")));
            }
            List<AdditionalService> lineServices = Objects.requireNonNullElse(line.getServiceIds(), List.<Long>of())

                    .stream()

                    .distinct()

                    .map(id -> Optional.ofNullable(selectableServices.get(id))

                            .orElseThrow(ResourceNotFoundException::new))

                    .toList();


            //Nếu FE sửa thì không cần validate này???
            boolean hasOrderService = lineServices.stream()
                    .anyMatch(service -> service.getPriceUnit() == PriceUnit.ORDER);
            if (hasOrderService) {
                throw AppException.withFieldErrors(
                        ErrorCode.VALIDATION_FAILED,
                        List.of(new ErrorResponse.FieldViolation(
                                "items[" + itemIndex + "].serviceIds",
                                "Order-level services must be sent in orderServiceIds.")));
            }

            validateTintServices(line, lineServices, itemIndex);

            boolean hasMirror = lineServices.stream().anyMatch(AdditionalService::isMirrorCoating);

            //FE đang gửi màu theo 2 hướng item và order nhưng cứ để như vậy để sau này có mở rộng lên 1 đơn có chi tiết các dịch vụ cụ thể
            String mirrorColor = hasMirror ? (line.getMirrorColor() != null ? StringUtils.trimToNull(line.getMirrorColor()) : StringUtils.trimToNull(request.getMirrorColor())) : null;

            if (hasMirror && mirrorColor == null) {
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

                if (!request.isOverLimitConfirmed()) {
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

        syncOrderServices(order, orderServices);
        BigDecimal orderFeeTotal = order.getOrderServices().stream()
                .map(RxOrderAdditionalService::getUnitPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal grossTotal = retailTotal.add(orderFeeTotal);
        BigDecimal discountedSubtotal;
        BigDecimal totalAmount;
        if (order.getDiscountInput() == DiscountInput.AMOUNT) {
            discountedSubtotal = warrantyDiscountAmount == null
                    ? request.getTotalAmount()
                    : retailTotal.subtract(warrantyDiscountAmount);
            if (discountedSubtotal == null || discountedSubtotal.signum() < 0 || discountedSubtotal.compareTo(retailTotal) > 0) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            order.setDiscountPct(retailTotal.signum() == 0 ? BigDecimal.ZERO
                    : retailTotal.subtract(discountedSubtotal).multiply(HUNDRED).divide(retailTotal, 2, RoundingMode.HALF_UP));
            totalAmount = discountedSubtotal.add(orderFeeTotal);
        } else {
            totalAmount = grossTotal.multiply(HUNDRED.subtract(order.getDiscountPct()))
                    .divide(HUNDRED, 0, RoundingMode.HALF_UP);
            discountedSubtotal = totalAmount;
        }

        order.setRetailTotal(grossTotal);
        order.setDiscountAmount(grossTotal.subtract(totalAmount));
        order.setTotalAmount(totalAmount);
    }

    private void syncOrderServices(
            RxOrder order, Map<Long, AdditionalService> selectedServices) {
        Map<Long, AdditionalService> servicesToAdd = new LinkedHashMap<>(selectedServices);

        order.getOrderServices().removeIf(saved -> {
            AdditionalService selected = servicesToAdd.remove(saved.getAdditionalService().getId());
            if (selected == null) {
                return true;
            }
            saved.setUnitPrice(selected.getRetailPrice());
            return false;
        });

        for (AdditionalService service : servicesToAdd.values()) {
            order.addOrderService(RxOrderAdditionalService.builder()
                    .additionalService(service)
                    .unitPrice(service.getRetailPrice())
                    .build());
        }
    }

    private void validateTintServices(
            OrderItemRequest line, List<AdditionalService> lineServices, int itemIndex) {
        String field = "items[" + itemIndex + "]";

        for (AdditionalService service : lineServices) {
            TintType requiredType = service.getTintType();
            if (requiredType == null) {
                continue;
            }

            if (line.getTintType() != requiredType) {
                throw AppException.withFieldErrors(
                        ErrorCode.VALIDATION_FAILED,
                        List.of(new ErrorResponse.FieldViolation(
                                field + ".tintType",
                                "The tint type must match the selected tint service.")));
            }

            if ((requiredType == TintType.SOLID || requiredType == TintType.GRADIENT)
                    && StringUtils.isBlank(line.getTintColor())) {
                throw AppException.withFieldErrors(
                        ErrorCode.VALIDATION_FAILED,
                        List.of(new ErrorResponse.FieldViolation(
                                field + ".tintColor", "Tint color is required.")));
            }
        }
    }

    /** Bifocal and progressive lenses need ADD > 0 on every ordered eye (RX form, Report 3). */
    private void validateAddPower(List<OrderItemRequest> lines, LensProduct lens) {
        if (!ADD_REQUIRED_LENS_TYPES.contains(lens.getLensType().getCode())) {
            return;
        }
        List<ErrorResponse.FieldViolation> errors = new ArrayList<>();
        for (int line = 0; line < lines.size(); line++) {
            List<OrderEyeRequest> eyes = lines.get(line).getEyes();
            for (int index = 0; index < eyes.size(); index++) {
                OrderEyeRequest eye = eyes.get(index);
                if (eye.getQuantity() > 0 && (eye.getAddPower() == null || eye.getAddPower().signum() <= 0)) {
                    errors.add(new ErrorResponse.FieldViolation("items[" + line + "].eyes[" + index + "].addPower",
                            "ADD is required for bifocal and progressive lenses."));
                }
            }
        }
        if (!errors.isEmpty()) {
            throw AppException.withFieldErrors(ErrorCode.VALIDATION_FAILED, errors);
        }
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



    private SubmitRxOrderRequest buildWarrantySubmitRequest(
            WarrantyRequest claim, CreateWarrantyOrderRequest request) {
        OrderItem originalItem = claim.getOrderItem();
        List<OrderEyeRequest> eyes = originalItem.getEyes().stream()
                .filter(eye -> switch (claim.getEye()) {
                    case R -> eye.getSide() == EyeSide.R;
                    case L -> eye.getSide() == EyeSide.L;
                    case BOTH -> true;
                })
                .map(eye -> toWarrantyEyeRequest(eye, originalItem.getQuantity()))
                .toList();

        int expectedEyeCount = claim.getEye() == WarrantyEye.BOTH ? 2 : 1;
        if (eyes.size() != expectedEyeCount) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }

        OrderItemRequest line = toWarrantyItemRequest(originalItem);
        line.setEyes(eyes);

        SubmitRxOrderRequest submitRequest = new SubmitRxOrderRequest();
        submitRequest.setItems(List.of(line));
        submitRequest.setNote(request.note());
        submitRequest.setOverLimitConfirmed(request.overLimitConfirmed());
        submitRequest.setDiscountApprovalReason(request.discountApprovalReason());
        submitRequest.setCreditApprovalConfirmed(request.creditApprovalConfirmed());
        return submitRequest;
    }

    private OrderItemRequest toWarrantyItemRequest(OrderItem originalItem) {
        OrderItemRequest line = new OrderItemRequest();
        line.setLensProductId(originalItem.getLensProduct().getId());
        line.setServiceIds(originalItem.getServices().stream()
                .map(OrderItemService::getAdditionalService)
                .filter(service -> !service.isMandatoryOverLimit())
                .map(AdditionalService::getId)
                .distinct()
                .toList());
        line.setCorridorMm(originalItem.getCorridorMm());
        line.setTintType(originalItem.getTintType());
        line.setTintColor(originalItem.getTintColor());
        line.setTintDensity(originalItem.getTintDensity());
        line.setMirrorColor(originalItem.getMirrorColor());
        line.setFrameType(originalItem.getFrameType());
        line.setFrameShape(originalItem.getFrameShape());
        line.setFrameA(originalItem.getFrameA());
        line.setFrameB(originalItem.getFrameB());
        line.setFrameC(originalItem.getFrameC());
        line.setFrameD(originalItem.getFrameD());
        line.setBvd(originalItem.getBvd());
        line.setPantoscopicTilt(originalItem.getPantoscopicTilt());
        line.setZTilt(originalItem.getZTilt());
        line.setNote(originalItem.getNote());
        return line;
    }

    private OrderEyeRequest toWarrantyEyeRequest(OrderEye originalEye, int quantity) {
        OrderEyeRequest eye = new OrderEyeRequest();
        eye.setSide(originalEye.getSide());
        eye.setQuantity(quantity);
        eye.setSph(originalEye.getSph());
        eye.setCyl(originalEye.getCyl());
        eye.setAxis(originalEye.getAxis());
        eye.setAddPower(originalEye.getAddPower());
        eye.setPdFar(originalEye.getPdFar());
        eye.setPdNear(originalEye.getPdNear());
        eye.setDecentration(originalEye.getDecentration());
        eye.setFittingHeight(originalEye.getFittingHeight());
        eye.setPrism(originalEye.getPrism());
        eye.setPrismBaseIn(originalEye.getPrismBaseIn());
        eye.setPrismBaseOut(originalEye.getPrismBaseOut());
        eye.setPrismBaseUp(originalEye.getPrismBaseUp());
        eye.setPrismBaseDown(originalEye.getPrismBaseDown());
        eye.setBase(originalEye.getBase());
        eye.setDia(originalEye.getDia());
        return eye;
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

        return new CreditFigures(currentDebt, openOrders, usedAfter,
                credit.overdueCount(), credit.overdueAmount());
    }



    // ------------------------------------------------------------------ code, requests, response



    /** {DealerCode}[_{BranchCode}][-{EmployeeCode}]-{YYMM}-{Seq}; employee code only when a Sales placed it. */

    private String generateWarrantyOrderCode(RxOrder originalOrder) {
        String prefix = originalOrder.getOrderCode() + "-BH";
        long highestNumber = 0;

        for (String code : rxOrderRepository
                .findWarrantyOrderCodesByOriginalOrderId(originalOrder.getId())) {
            if (prefix.equals(code)) {
                highestNumber = Math.max(highestNumber, 1);
            } else if (code != null && code.startsWith(prefix)) {
                String suffix = code.substring(prefix.length());
                if (suffix.matches("[1-9][0-9]*")) {
                    highestNumber = Math.max(highestNumber, Long.parseLong(suffix));
                }
            }
        }

        return highestNumber == 0 ? prefix : prefix + (highestNumber + 1);
    }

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



    /**

     * Removes the old lines before the new ones are added. Flushed at once because Hibernate

     * runs inserts before deletes, and (rx_order_id, line_no) is unique.

     */

    private void clearItems(RxOrder order) {

        order.getItems().clear();

        rxOrderRepository.flush();

    }



    private SubmitRxOrderResponse toResponse(RxOrder order, String discountRequestCode,

                                             String creditRequestCode, List<String> warningCodes) {

        return SubmitRxOrderResponse.builder()

                .id(order.getId())

                .orderCode(order.getOrderCode())

                .statusId(order.getOrderStatus().getId())

                .statusName(order.getOrderStatus().getName())

                .retailTotal(order.getRetailTotal())

                .discountPct(order.getDiscountPct())
                .discountAmount(order.getDiscountAmount())
                .totalAmount(order.getTotalAmount())
                .submittedAt(order.getSubmittedAt())

                .holdDiscount(order.isHoldDiscount())

                .holdCredit(order.isHoldCredit())

                .discountRequestCode(discountRequestCode)

                .creditRequestCode(creditRequestCode)

                .warningCodes(warningCodes)

                .build();

    }

}

