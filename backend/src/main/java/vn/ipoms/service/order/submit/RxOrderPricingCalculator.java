package vn.ipoms.service.order.submit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensProductStatus;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.order.RxOrderAdditionalService;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.LensBlankConversionRepository;
import vn.ipoms.repository.catalog.LensProductRepository;
import vn.ipoms.util.StringUtils;

/**
 * Items and total of an RX order at submission: validates the lens and services, splits the
 * lines into items, snapshots prices (DR-06) and sets retail total, discount and total amount.
 */
@Component
@RequiredArgsConstructor
public class RxOrderPricingCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** Automatic lab notes (UC-DE-01 flows 5.1 and 5.3), stored in rx_order.note. */
    private static final String OVER_LIMIT_NOTE = "Quá giới hạn sản xuất, đề nghị xưởng xem xét để phản hồi";
    // PENDING: the SRS gives no wording for flow 5.3.
    private static final String NO_LIMIT_NOTE = "Chưa cấu hình giới hạn kỹ thuật, đề nghị xưởng xem xét để phản hồi";
    private static final int NOTE_MAX_LENGTH = 500;

    private final LensProductRepository lensProductRepository;
    private final LensBlankConversionRepository lensBlankConversionRepository;
    private final AdditionalServiceRepository additionalServiceRepository;
    private final RxOrderLineValidator lineValidator;
    private final TechnicalLimitChecker technicalLimitChecker;
    private final RxOrderItemBuilder itemBuilder;

    /**
     * Builds and prices the items of the order from the request.
     *
     * @param warrantyDiscountAmount discount amount of a warranty order (AMOUNT input), null otherwise
     */
    public void calculateTotal(RxOrder order, SubmitRxOrderRequest request,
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
                .orElseThrow(() -> new AppException(ErrorCode.LENS_COMBINATION_NOT_AVAILABLE));
        // A "-BH" order copies the lens and the prescription of the original order, which may predate these rules.
        if (order.getWarrantyRequest() == null) {
            requireConversionBlank(lens);
            lineValidator.validateAddPower(lines, lens);
        }
        Map<Long, AdditionalService> selectableServices = findSelectableServices(lens);
        Map<Long, AdditionalService> orderServices = resolveOrderServices(request, selectableServices);

        // The technical limit is only checked at submission.
        TechnicalLimit limit = technicalLimitChecker.findApplicable(lens, warningCodes);
        AdditionalService overLimitService = null;
        int lineNo = 0;
        for (int itemIndex = 0; itemIndex < lines.size(); itemIndex++) {
            OrderItemRequest line = lines.get(itemIndex);
            lineValidator.validateTintDensity(line, itemIndex);
            List<AdditionalService> lineServices = resolveLineServices(line, selectableServices);
            String mirrorColor = lineValidator.validateServices(
                    line, lineServices, itemIndex, request.getMirrorColor());

            Set<EyeSide> overLimitSides = technicalLimitChecker.overLimitSides(line, limit);
            if (!overLimitSides.isEmpty()) {
                if (overLimitService == null) {
                    overLimitService = technicalLimitChecker.findOverLimitService();
                }
                technicalLimitChecker.requireConfirmation(itemIndex, line, overLimitSides, limit, lens,
                        overLimitService, request.isOverLimitConfirmed());
            }

            for (OrderItem item : itemBuilder.buildItems(line, overLimitSides)) {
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

        syncReviewNote(order, limit == null);
        syncOrderServices(order, orderServices);
        applyTotals(order, request, warrantyDiscountAmount);
    }

    /**
     * GBR-SA-01: a finished lens without a blank in the current conversion table is "This item is not available" and
     * cannot be submitted. Same count as the NO_BLANK reason the order form reads from GET /lens-products.
     */
    private void requireConversionBlank(LensProduct lens) {
        if (lensBlankConversionRepository.countCurrentByLensId(lens.getId()) == 0) {
            throw new AppException(ErrorCode.LENS_NOT_AVAILABLE);
        }
    }

    /**
     * Asks the lab for a feasibility review in the order note. The previous automatic note is removed first, so an
     * order sent again never keeps an outdated or repeated one. A note that no longer fits is skipped: the user's text
     * is never cut.
     */
    private void syncReviewNote(RxOrder order, boolean limitMissing) {
        String userNote = Objects.requireNonNullElse(order.getNote(), "")
                .replace(OVER_LIMIT_NOTE, "")
                .replace(NO_LIMIT_NOTE, "")
                .strip();

        String reviewNote = "";
        if (order.isOverLimitFlag()) {
            reviewNote = OVER_LIMIT_NOTE;
        } else if (limitMissing) {
            reviewNote = NO_LIMIT_NOTE;
        }

        String fullNote = (userNote + "\n" + reviewNote).strip();
        order.setNote(StringUtils.trimToNull(fullNote.length() <= NOTE_MAX_LENGTH ? fullNote : userNote));
    }

    /** Active services that may be chosen for the lens (type, index, photochromic). */
    private Map<Long, AdditionalService> findSelectableServices(LensProduct lens) {
        boolean photochromic = lens.getColorFeature() != null
                && lens.getColorFeature().isPhotochromic();
        return additionalServiceRepository
                .findSelectableForLens(
                        ActiveStatus.ACTIVE,
                        lens.getLensType().getId(),
                        lens.getRefractiveIndex().getIndexValue(),
                        photochromic)
                .stream()
                .collect(Collectors.toMap(AdditionalService::getId, Function.identity()));
    }

    /** Order-level services: selectable and priced per ORDER; duplicates are ignored. */
    private Map<Long, AdditionalService> resolveOrderServices(
            SubmitRxOrderRequest request, Map<Long, AdditionalService> selectableServices) {
        Map<Long, AdditionalService> orderServices = new LinkedHashMap<>();
        for (Long serviceId : Objects.requireNonNullElse(request.getOrderServiceIds(), List.<Long>of())) {
            AdditionalService service = Optional.ofNullable(selectableServices.get(serviceId))
                    .orElseThrow(ResourceNotFoundException::new);
            if (service.getPriceUnit() != PriceUnit.ORDER) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            orderServices.putIfAbsent(serviceId, service);
        }
        return orderServices;
    }

    /** Services of one line; a service not selectable for the lens is 404. */
    private List<AdditionalService> resolveLineServices(
            OrderItemRequest line, Map<Long, AdditionalService> selectableServices) {
        return Objects.requireNonNullElse(line.getServiceIds(), List.<Long>of())
                .stream()
                .distinct()
                .map(id -> Optional.ofNullable(selectableServices.get(id))
                        .orElseThrow(ResourceNotFoundException::new))
                .toList();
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
            throw new AppException(ErrorCode.LENS_COMBINATION_NOT_AVAILABLE);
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

    /** Keeps the saved order-level services still selected (price refreshed), drops the others, adds the new ones. */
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

    /**
     * Retail total = items + their services + order-level fees. AMOUNT input: the discounted
     * subtotal comes from the request (or the warranty discount) and the percent is derived;
     * PERCENT input: the percent applies to the gross total.
     */
    private void applyTotals(RxOrder order, SubmitRxOrderRequest request, BigDecimal warrantyDiscountAmount) {
        BigDecimal retailTotal = order.getItems().stream()
                .map(item -> item.getLineTotal().add(item.getServices().stream()
                        .map(s -> s.getUnitPrice().multiply(BigDecimal.valueOf(s.getQuantity())))
                        .reduce(BigDecimal.ZERO, BigDecimal::add)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal orderFeeTotal = order.getOrderServices().stream()
                .map(RxOrderAdditionalService::getUnitPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal grossTotal = retailTotal.add(orderFeeTotal);
        BigDecimal totalAmount;
        if (order.getDiscountInput() == DiscountInput.AMOUNT) {
            BigDecimal discountedSubtotal = warrantyDiscountAmount == null
                    ? request.getTotalAmount()
                    : retailTotal.subtract(warrantyDiscountAmount);
            if (discountedSubtotal == null || discountedSubtotal.signum() < 0
                    || discountedSubtotal.compareTo(retailTotal) > 0) {
                throw new AppException(ErrorCode.BAD_REQUEST);
            }
            order.setDiscountPct(retailTotal.signum() == 0 ? BigDecimal.ZERO
                    : retailTotal.subtract(discountedSubtotal).multiply(HUNDRED)
                            .divide(retailTotal, 2, RoundingMode.HALF_UP));
            totalAmount = discountedSubtotal.add(orderFeeTotal);
        } else {
            totalAmount = grossTotal.multiply(HUNDRED.subtract(order.getDiscountPct()))
                    .divide(HUNDRED, 0, RoundingMode.HALF_UP);
        }
        order.setRetailTotal(grossTotal);
        order.setDiscountAmount(grossTotal.subtract(totalAmount));
        order.setTotalAmount(totalAmount);
    }
}
