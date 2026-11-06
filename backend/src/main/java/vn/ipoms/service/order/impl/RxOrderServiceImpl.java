package vn.ipoms.service.order.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.SaveRxOrderRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.PriorityOrderCode;
import vn.ipoms.entity.enums.RequestStatusCode;
import vn.ipoms.entity.enums.RequestTypeCode;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.PriorityOrder;
import vn.ipoms.entity.order.Request;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.order.RxOrderHasAdditionalService;
import vn.ipoms.entity.order.RxOrderHasAdditionalServiceId;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.BusinessRuleException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.mapper.order.RxOrderMapper;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.PriorityOrderRepository;
import vn.ipoms.repository.order.RequestRepository;
import vn.ipoms.repository.order.RequestStatusRepository;
import vn.ipoms.repository.order.RequestTypeRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.account.UserService;
import vn.ipoms.service.catalog.CatalogService;
import vn.ipoms.service.dealer.DealerService;
import vn.ipoms.service.finance.CreditCheckResult;
import vn.ipoms.service.finance.DealerCreditService;
import vn.ipoms.service.order.RxOrderService;
import vn.ipoms.util.DateTimeUtils;

@Service
@RequiredArgsConstructor
public class RxOrderServiceImpl implements RxOrderService {

    private static final String SALES_ROLE = "SALES";
    private static final String ACTIVE = "ACTIVE";
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_AUTO_APPROVED_DISCOUNT = BigDecimal.valueOf(65);
    private static final String OVER_SPEC_SERVICE_CODE = "015027";
    private static final String OVER_LIMIT_NOTE = "Quá giới hạn sản xuất, đề nghị xưởng xem xét để phản hồi";
    private static final int NOTE_MAX_LENGTH = 500;
    private static final String CREDIT_REQUEST_DESCRIPTION = "Order is over the dealer's credit limit";
    private static final DateTimeFormatter CODE_MONTH = DateTimeFormatter.ofPattern("yyMM");

    private final RxOrderRepository rxOrderRepository;
    private final OrderStatusRepository orderStatusRepository;
    private final PriorityOrderRepository priorityOrderRepository;
    private final RequestRepository requestRepository;
    private final RequestTypeRepository requestTypeRepository;
    private final RequestStatusRepository requestStatusRepository;
    private final RxOrderMapper rxOrderMapper;
    private final DealerService dealerService;
    private final CatalogService catalogService;
    private final DealerCreditService dealerCreditService;
    private final UserService userService;

    // TODO: audit log (step 14), notifications (flows 11.2, 12.1, 12.2), service / lens
    //  compatibility and ADD required by lens type (GBR-14, needs catalog mapping data),
    //  frame data, corridor, customer phone, attachments and the "Over production limit" flag.

    // ---------- 1. Endpoints ----------

    @Override
    @Transactional
    public RxOrderResponse createDraft(SaveRxOrderRequest request) {
        RxOrder order = RxOrder.builder()
                .orderStatus(orderStatus(OrderStatusCode.DRAFT))
                .createdBy(currentUserId())
                .build();
        List<String> warnings = applyContent(order, request);
        rxOrderRepository.saveAndFlush(order);
        return toResponse(order, warnings);
    }

    @Override
    @Transactional
    public RxOrderResponse updateDraft(Long orderId, SaveRxOrderRequest request) {
        RxOrder order = getOwnDraft(orderId);
        List<String> warnings = applyContent(order, request);
        rxOrderRepository.saveAndFlush(order);
        return toResponse(order, warnings);
    }

    /** Any exception rolls back the whole transaction, so the order simply stays a draft. */
    @Override
    @Transactional
    public RxOrderResponse submit(Long orderId, SubmitRxOrderRequest request) {
        RxOrder order = getOwnDraft(orderId);
        Dealer dealer = order.getDealer();
        requireOrderableDealer(dealer);
        if (!isDealerAccount()) {
            requireAssignedToCurrentSales(dealer.getId());
        }
        validateForSubmission(order);

        // GBR-07: prices in effect at submission are the ones frozen in the order.
        BigDecimal previousRetail = order.getRetailTotal();
        BigDecimal previousTotal = order.getTotal();
        List<String> warnings = applyTechnicalLimits(order);
        BigDecimal retail = priceLines(order);
        if (isDealerAccount()) {
            applyDiscount(order, retail, defaultDiscount(dealer), null);
        } else {
            // Unchanged prices keep the exact net amount the Sales entered.
            BigDecimal net = retail.compareTo(previousRetail) == 0 ? previousTotal : null;
            applyDiscount(order, retail, order.getDiscountPercent(), net);
        }

        routeAfterDiscountAndCredit(order, request, warnings);
        // The credit row of this dealer is locked by now, so the sequence cannot collide.
        order.setOrderCode(generateOrderCode(order));
        order.setSubmittedAt(DateTimeUtils.now());
        rxOrderRepository.saveAndFlush(order);
        return toResponse(order, warnings);
    }

    // ---------- 2. Discount, then credit (see the decisions of 02/11/2026) ----------

    private void routeAfterDiscountAndCredit(RxOrder order, SubmitRxOrderRequest request, List<String> warnings) {
        Long dealerId = order.getDealer().getId();
        boolean discountHold = !isDealerAccount()
                && order.getDiscountPercent().compareTo(MAX_AUTO_APPROVED_DISCOUNT) > 0;
        if (discountHold) {
            if (isBlank(request.getDiscountApprovalReason())) {
                throw new AppException(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED);
            }
            // Credit is reviewed when the discount is approved; the limit is reserved right now.
            hold(order, RequestTypeCode.DISCOUNT_APPROVAL, request.getDiscountApprovalReason());
        } else {
            CreditCheckResult credit = dealerCreditService.checkCredit(dealerId, order.getTotal());
            if (credit == CreditCheckResult.OVER_LIMIT) {
                if (!request.isCreditApprovalConfirmed()) {
                    throw new AppException(ErrorCode.CREDIT_APPROVAL_CONFIRMATION_REQUIRED);
                }
                hold(order, RequestTypeCode.CREDIT_APPROVAL, CREDIT_REQUEST_DESCRIPTION);
            } else {
                if (credit == CreditCheckResult.NEAR_LIMIT) {
                    warnings.add("MSG33");
                }
                order.setOrderStatus(orderStatus(OrderStatusCode.PENDING));
            }
        }
        dealerCreditService.deductForOrder(dealerId, order.getTotal(), order.getId(), currentUserId());
    }

    private void hold(RxOrder order, RequestTypeCode type, String description) {
        order.setOrderStatus(orderStatus(OrderStatusCode.WAITING));
        requestRepository.save(Request.builder()
                .description(description)
                .requestType(requestTypeRepository.getReferenceById(type.getId()))
                .requestStatus(requestStatusRepository.getReferenceById(RequestStatusCode.PENDING.getId()))
                .rxOrder(order)
                .requestedBy(userService.getUser(currentUserId()))
                .build());
    }

    /** {DealerCode}[_{BranchCode}][-{SalesCode}]-{YYMM}-{Seq} (GBR-16, Q-21). */
    private String generateOrderCode(RxOrder order) {
        LocalDateTime now = DateTimeUtils.now();
        LocalDateTime monthStart = now.toLocalDate().withDayOfMonth(1).atStartOfDay();
        long sequence = rxOrderRepository.countByDealerIdAndSubmittedAtGreaterThanEqualAndSubmittedAtLessThan(
                order.getDealer().getId(), monthStart, monthStart.plusMonths(1)) + 1;
        StringBuilder code = new StringBuilder(order.getDealer().getDealerCode());
        if (order.getBranch() != null) {
            code.append('_').append(order.getBranch().getBranchCode());
        }
        if (!isDealerAccount() && order.getEmployee() != null && order.getEmployee().getSalesCode() != null) {
            code.append('-').append(order.getEmployee().getSalesCode());
        }
        return code.append('-').append(now.format(CODE_MONTH))
                .append('-').append("%03d".formatted(sequence))
                .toString();
    }

    // ---------- 3. Header, items and services of a draft ----------

    private List<String> applyContent(RxOrder order, SaveRxOrderRequest request) {
        Dealer dealer = resolveDealer(request);
        requireOrderableDealer(dealer);
        order.setDealer(dealer);
        order.setBranch(resolveBranch(dealer, request));
        order.setEmployee(dealerService.findSalesInCharge(dealer.getId()).orElse(null));
        order.setPriorityOrder(resolvePriority(request.getPriorityId()));
        order.setCustomerName(request.getCustomerName());
        order.setStoreStaffName(request.getStoreStaffName());
        order.setExpectedDate(request.getExpectedDate());
        order.setNote(request.getNote());

        order.getItems().clear();
        if (request.getItems() != null) {
            request.getItems().forEach(item -> order.addItem(toItem(item)));
        }
        List<Long> serviceIds = request.getAdditionalServiceIds() != null
                ? request.getAdditionalServiceIds() : List.of();
        syncServices(order, catalogService.getActiveServices(serviceIds));

        List<String> warnings = applyTechnicalLimits(order);
        BigDecimal retail = priceLines(order);
        if (isDealerAccount()) {
            applyDiscount(order, retail, defaultDiscount(dealer), null);
        } else {
            BigDecimal percent = request.getDiscountPercent() != null
                    ? request.getDiscountPercent() : defaultDiscount(dealer);
            applyDiscount(order, retail, percent, request.getNetAmount());
        }
        return warnings;
    }

    private OrderItem toItem(OrderItemRequest request) {
        OrderItem item = OrderItem.builder().lens(catalogService.getLens(request.getLensId())).build();
        Set<String> sides = new HashSet<>();
        for (OrderEyeRequest eye : request.getEyes()) {
            if (!sides.add(eye.getSide())) {
                throw invalid("MSG03: Eye " + eye.getSide() + " is entered more than once.");
            }
            item.addEye(rxOrderMapper.toEye(eye));
        }
        return item;
    }

    /** Keeps rows still selected: re-inserting the same primary key in one flush would fail. */
    private void syncServices(RxOrder order, List<AdditionalService> services) {
        Set<Long> wanted = services.stream().map(AdditionalService::getId).collect(Collectors.toSet());
        order.getAdditionalServices().removeIf(line -> !wanted.contains(line.getAdditionalService().getId()));
        services.forEach(service -> addServiceIfMissing(order, service));
    }

    private void addServiceIfMissing(RxOrder order, AdditionalService service) {
        boolean present = order.getAdditionalServices().stream()
                .anyMatch(line -> line.getAdditionalService().getId().equals(service.getId()));
        if (!present) {
            order.getAdditionalServices().add(RxOrderHasAdditionalService.builder()
                    .id(new RxOrderHasAdditionalServiceId(order.getId(), service.getId()))
                    .rxOrder(order)
                    .additionalService(service)
                    .build());
        }
    }

    // ---------- 4. Prices (GBR-15, DR-15: whole VND) ----------

    /** Freezes the current catalog prices on the lines and returns the retail total. */
    private BigDecimal priceLines(RxOrder order) {
        BigDecimal retail = BigDecimal.ZERO;
        for (OrderItem item : order.getItems()) {
            item.setUnitPrice(lineAmount(item));
            retail = retail.add(item.getUnitPrice());
        }
        for (RxOrderHasAdditionalService line : order.getAdditionalServices()) {
            line.setUnitPrice(line.getAdditionalService().getRetailPrice());
            retail = retail.add(line.getUnitPrice());
        }
        return retail.setScale(0, RoundingMode.HALF_UP);
    }

    /** Pairs at the pair price, the remaining lenses at the single price. */
    private BigDecimal lineAmount(OrderItem item) {
        int right = quantityOf(item, "R");
        int left = quantityOf(item, "L");
        int pairs = Math.min(right, left);
        int singles = Math.abs(right - left);
        BigDecimal amount = BigDecimal.ZERO;
        if (pairs > 0) {
            amount = amount.add(requirePrice(item.getLens().getUnitPricePair()).multiply(BigDecimal.valueOf(pairs)));
        }
        if (singles > 0) {
            amount = amount.add(requirePrice(item.getLens().getUnitPriceSingle()).multiply(BigDecimal.valueOf(singles)));
        }
        return amount;
    }

    private int quantityOf(OrderItem item, String side) {
        return item.getEyes().stream()
                .filter(eye -> side.equals(eye.getSide()))
                .mapToInt(OrderEye::getQuantity)
                .sum();
    }

    private BigDecimal requirePrice(BigDecimal price) {
        if (price == null) {
            throw invalid("MSG21: The selected lens has no active price.");
        }
        return price;
    }

    /** Wholesale total = retail x (1 - discount %), or the net amount entered by Sales. */
    private void applyDiscount(RxOrder order, BigDecimal retail, BigDecimal percent, BigDecimal net) {
        BigDecimal total;
        BigDecimal appliedPercent;
        if (net != null) {
            if (net.compareTo(retail) > 0) {
                throw invalid("MSG04: The net amount cannot be greater than the retail total.");
            }
            total = net.setScale(0, RoundingMode.HALF_UP);
            // Rounded up so a net amount just past the 65% threshold is not approved automatically.
            appliedPercent = retail.signum() == 0 ? BigDecimal.ZERO
                    : retail.subtract(total).multiply(ONE_HUNDRED).divide(retail, 2, RoundingMode.UP);
        } else {
            total = retail.multiply(ONE_HUNDRED.subtract(percent))
                    .divide(ONE_HUNDRED, 0, RoundingMode.HALF_UP);
            appliedPercent = percent;
        }
        order.setRetailTotal(retail);
        order.setTotal(total);
        order.setDiscountPercent(appliedPercent);
        order.setDiscountAmount(retail.subtract(total));
    }

    private BigDecimal defaultDiscount(Dealer dealer) {
        return dealer.getDiscountPercent() != null ? dealer.getDiscountPercent() : BigDecimal.ZERO;
    }

    // ---------- 5. Technical limits: warn, never block (GBR-02) ----------

    private List<String> applyTechnicalLimits(RxOrder order) {
        List<String> warnings = new ArrayList<>();
        boolean overLimit = false;
        for (OrderItem item : order.getItems()) {
            var limit = catalogService.findTechnicalLimit(item.getLens());
            if (limit.isEmpty()) {
                if (!warnings.contains("MSG29")) {
                    warnings.add("MSG29");
                }
            } else if (item.getEyes().stream().anyMatch(eye -> isOverLimit(eye, limit.get()))) {
                overLimit = true;
            }
        }
        if (overLimit) {
            warnings.add("MSG06");
            addServiceIfMissing(order, catalogService.getActiveServiceByCode(OVER_SPEC_SERVICE_CODE));
            addOverLimitNote(order);
        }
        return warnings;
    }

    private boolean isOverLimit(OrderEye eye, TechnicalLimit limit) {
        if (eye.getQuantity() <= 0) {
            return false;
        }
        double sph = eye.getSph();
        double cyl = eye.getCyl() != null ? eye.getCyl() : 0;
        return sph < limit.getSphMin().doubleValue() || sph > limit.getSphMax().doubleValue()
                || cyl < limit.getCylMin().doubleValue() || cyl > limit.getCylMax().doubleValue()
                || Math.abs(sph) + Math.abs(cyl) > limit.getMcomp().abs().doubleValue();
    }

    private void addOverLimitNote(RxOrder order) {
        String note = order.getNote();
        if (note == null || note.isBlank()) {
            order.setNote(OVER_LIMIT_NOTE);
        } else if (!note.contains(OVER_LIMIT_NOTE)) {
            String combined = OVER_LIMIT_NOTE + "\n" + note;
            order.setNote(combined.substring(0, Math.min(combined.length(), NOTE_MAX_LENGTH)));
        }
    }

    // ---------- 6. Full validation at submission (GBR-13, MSG02 / 03 / 04 / 07 / 38) ----------

    private void validateForSubmission(RxOrder order) {
        if (isBlank(order.getCustomerName())) {
            throw invalid("MSG02: The customer name field is required.");
        }
        if (isBlank(order.getStoreStaffName())) {
            throw invalid("MSG02: The store staff field is required.");
        }
        if (order.getBranch() == null && !order.getDealer().getBranches().isEmpty()) {
            throw invalid("MSG02: The branch field is required.");
        }
        if (order.getItems().isEmpty()) {
            throw invalid("MSG02: The order must have at least one lens.");
        }
        for (OrderItem item : order.getItems()) {
            if (item.getEyes().stream().mapToInt(OrderEye::getQuantity).sum() == 0) {
                throw invalid("MSG38: The quantity of both eyes cannot be 0.");
            }
            item.getEyes().stream().filter(eye -> eye.getQuantity() > 0).forEach(this::validateEye);
        }
    }

    private void validateEye(OrderEye eye) {
        String prefix = "Eye " + eye.getSide() + ": ";
        requireQuarterStep(eye.getSph(), prefix + "SPH");
        requireQuarterStep(eye.getCyl(), prefix + "CYL");
        requireQuarterStep(eye.getAddPower(), prefix + "ADD");
        if (eye.getAddPower() != null && eye.getAddPower() < 0) {
            throw invalid("MSG03: " + prefix + "ADD cannot be negative.");
        }
        boolean hasCyl = eye.getCyl() != null && eye.getCyl() != 0;
        if (hasCyl && eye.getAxis() == null) {
            throw invalid("MSG07: " + prefix + "AXIS is required when CYL is not 0.");
        }
        if (eye.getAxis() != null) {
            boolean isInteger = eye.getAxis() == Math.rint(eye.getAxis());
            if (!isInteger || eye.getAxis() < 0 || eye.getAxis() > 180) {
                throw invalid("MSG04: " + prefix + "AXIS must be an integer between 0 and 180.");
            }
        }
        if (eye.getPdFar() == null) {
            throw invalid("MSG02: " + prefix + "The PD far field is required.");
        }
        boolean hasPrism = eye.getPrism() != null && eye.getPrism() != 0;
        boolean hasBase = eye.getPrismBaseIn() != null || eye.getPrismBaseOut() != null
                || eye.getPrismBaseUp() != null || eye.getPrismBaseDown() != null;
        if (hasPrism && !hasBase) {
            throw invalid("MSG02: " + prefix + "The base direction is required when a prism is entered.");
        }
    }

    private void requireQuarterStep(Double value, String field) {
        if (value != null && Math.abs(value * 4 - Math.rint(value * 4)) > 1e-9) {
            throw invalid("MSG03: " + field + " must be in 0.25 steps.");
        }
    }

    // ---------- 7. Data scope and lookups (GBR-03, GBR-11, GBR-18) ----------

    private RxOrder getOwnDraft(Long orderId) {
        RxOrder order = rxOrderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("RxOrder", orderId));
        if (!currentUserId().equals(order.getCreatedBy())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if (!OrderStatusCode.DRAFT.getId().equals(order.getOrderStatus().getId())) {
            throw new BusinessRuleException("Only a draft order can be changed or submitted.");
        }
        return order;
    }

    private Dealer resolveDealer(SaveRxOrderRequest request) {
        var dealerScope = SecurityUtils.getCurrentDealerScope();
        if (dealerScope.isPresent()) {
            return dealerService.getDealer(dealerScope.get());
        }
        if (!SecurityUtils.hasRole(SALES_ROLE)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
        if (request.getDealerId() == null) {
            throw invalid("MSG02: The dealer field is required.");
        }
        requireAssignedToCurrentSales(request.getDealerId());
        return dealerService.getDealer(request.getDealerId());
    }

    private void requireAssignedToCurrentSales(Long dealerId) {
        if (!dealerService.isAssignedToSales(currentUserId(), dealerId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    /** A branch account is fixed to its branch; head office and Sales pick one of the dealer. */
    private Branch resolveBranch(Dealer dealer, SaveRxOrderRequest request) {
        var branchScope = SecurityUtils.getCurrentBranchScope();
        Long branchId = branchScope.orElse(request.getBranchId());
        return branchId != null ? dealerService.getBranchOfDealer(branchId, dealer.getId()) : null;
    }

    private void requireOrderableDealer(Dealer dealer) {
        if (!ACTIVE.equals(dealer.getStatus())) {
            throw new BusinessRuleException("The dealer is not active.");
        }
        if (isBlank(dealer.getCodeTax())) {
            throw new AppException(ErrorCode.DEALER_TAX_CODE_REQUIRED);
        }
    }

    private PriorityOrder resolvePriority(Long priorityId) {
        Long id = priorityId != null ? priorityId : PriorityOrderCode.NORMAL.getId();
        return priorityOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("PriorityOrder", id));
    }

    private OrderStatus orderStatus(OrderStatusCode code) {
        return orderStatusRepository.getReferenceById(code.getId());
    }

    private boolean isDealerAccount() {
        return SecurityUtils.getCurrentDealerScope().isPresent();
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private AppException invalid(String message) {
        return new AppException(ErrorCode.INVALID_RX_DATA, message);
    }

    /** Dealer and branch accounts never see the discount or the wholesale total (GBR-08). */
    private RxOrderResponse toResponse(RxOrder order, List<String> warnings) {
        RxOrderResponse response = rxOrderMapper.toResponse(order);
        response.setWarningCodes(warnings);
        if (isDealerAccount()) {
            response.setDiscountPercent(null);
            response.setDiscountAmount(null);
            response.setTotal(null);
        }
        return response;
    }
}
