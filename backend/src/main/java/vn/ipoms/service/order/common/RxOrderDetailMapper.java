package vn.ipoms.service.order.common;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.response.order.OrderAdditionalServiceResponse;
import vn.ipoms.dto.response.order.OrderEyeResponse;
import vn.ipoms.dto.response.order.OrderItemResponse;
import vn.ipoms.dto.response.order.OrderPhotoResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RoleCode;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.order.RxOrderAdditionalService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;
import vn.ipoms.security.SecurityUtils;

/**
 * RX order detail response (header, items, eyes, services, photos, recall requests) and the
 * recall request responses. Prices are shown or hidden by the caller's flags.
 */
@Component
@RequiredArgsConstructor
public class RxOrderDetailMapper {

    private final RecallRequestRepository recallRequestRepository;
    private final AttachmentRepository attachmentRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final EmployeeRepository employeeRepository;

    /**
     * @param showRetail retail prices of the order, items and services
     * @param showTotal  discount and total amount
     */
    public RxOrderResponse toDetail(RxOrder order, boolean showRetail, boolean showTotal) {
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
                .status(order.getOrderStatus().getCode())
                .recallRequests(toRecallResponses(recallRequestRepository
                        .findByRxOrderIdOrderByRequestedAtDesc(order.getId())))
                .dealerId(dealer.getId())
                .dealerCode(dealer.getDealerCode())
                .dealerName(dealer.getName())
                .dealerTaxCode(dealer.getTaxCode())
                .branchId(branch != null ? branch.getId() : null)
                .branchName(branch != null ? branch.getName() : null)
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
                .discountInput(showTotal ? order.getDiscountInput() : null)
                .discountPercent(showTotal ? order.getDiscountPct() : null)
                .netAmount(showTotal ? enteredNetAmount(order) : null)
                .total(showTotal ? order.getTotalAmount() : null)
                .submittedAt(order.getSubmittedAt())
                .holdDiscount(order.isHoldDiscount())
                .holdCredit(order.isHoldCredit())
                .build();
    }

    /** Net amount typed for an AMOUNT order: its total without the order-level fees, which are added in full. */
    private static BigDecimal enteredNetAmount(RxOrder order) {
        if (order.getDiscountInput() != DiscountInput.AMOUNT) {
            return null;
        }
        BigDecimal orderFeeTotal = order.getOrderServices().stream()
                .map(RxOrderAdditionalService::getUnitPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return order.getTotalAmount().subtract(orderFeeTotal);
    }

    /** Recall requests with the full names of the requester and the decider (username when no employee). */
    public List<RecallRequestResponse> toRecallResponses(List<RecallRequest> requests) {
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
                                ? null
                                : namesByUserId.getOrDefault(
                                        request.getDecidedBy().getId(),
                                        request.getDecidedBy().getUsername())))
                .toList();
    }

    /**
     * Factory view of an order (GBR-CM-05): no dealer or branch, no Sales, no end customer or address (decision
     * 25/12), no credit hold and no name of who asked for a recall. The order code stays (it carries the dealer code)
     * and so does each recall request with its status, so the Lab Leader still sees that a recall waits.
     */
    public static void hideCommercialParties(RxOrderResponse response) {
        response.setDealerId(null);
        response.setDealerCode(null);
        response.setDealerName(null);
        response.setDealerTaxCode(null);
        response.setBranchId(null);
        response.setBranchName(null);
        response.setSalesName(null);
        response.setCustomerName(null);
        response.setCustomerPhone(null);
        response.setContactAddress(null);
        response.setStoreStaffName(null);
        response.setHoldCredit(false);
        if (response.getRecallRequests() != null) {
            response.getRecallRequests().forEach(recall -> {
                recall.setRequestedByName(null);
                recall.setDecidedByName(null);
            });
        }
    }

    private String latestReturnReason(RxOrder order) {
        String status = order.getOrderStatus().getCode();
        if (!OrderStatusCode.RETURNED.name().equals(status)) {
            return null;
        }
        return orderStatusHistoryRepository.findFirstByRxOrderIdAndToStatusCodeOrderByChangedAtDescIdDesc(
                order.getId(), status).map(OrderStatusHistory::getReason).orElse(null);
    }

    private OrderItemResponse toItemDetail(OrderItem item, boolean showRetail, boolean canViewLwCode) {
        LensProduct lens = item.getLensProduct();
        return OrderItemResponse.builder()
                .id(item.getId())
                .lensId(lens.getId())
                .daisyCode(lens.getDaisyCode())
                .lensName(lens.getNameDaisy())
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

    private OrderPhotoResponse toPhotoResponse(Attachment photo) {
        return OrderPhotoResponse.builder()
                .id(photo.getId())
                .fileName(photo.getFileName())
                .mimeType(photo.getMimeType())
                .fileSize(photo.getFileSize())
                .uploadedAt(photo.getUploadedAt())
                .build();
    }

    private static Double toDouble(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }

}
