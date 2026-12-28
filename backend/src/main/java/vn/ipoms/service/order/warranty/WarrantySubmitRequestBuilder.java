package vn.ipoms.service.order.warranty;

import java.util.List;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.dto.request.order.SubmitRxOrderRequest;
import vn.ipoms.dto.request.warranty.CreateWarrantyOrderRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderItemService;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;

/**
 * Chargeable warranty order: rebuilds a submit request from the original line, with only the eyes of
 * the warranty request, so the order goes through the normal submission (price, discount, credit).
 */
@Component
public class WarrantySubmitRequestBuilder {

    /** The over-limit fee is not copied: it is charged again by the submission when still over the limit. */
    public SubmitRxOrderRequest build(WarrantyRequest claim, CreateWarrantyOrderRequest request) {
        OrderItem originalItem = claim.getOrderItem();
        List<OrderEyeRequest> eyes = originalItem.getEyes().stream()
                .filter(eye -> switch (claim.getEye()) {
                    case R -> eye.getSide() == EyeSide.R;
                    case L -> eye.getSide() == EyeSide.L;
                    case BOTH -> true;
                })
                .map(eye -> toEyeRequest(eye, originalItem.getQuantity()))
                .toList();
        int expectedEyeCount = claim.getEye() == WarrantyEye.BOTH ? 2 : 1;
        if (eyes.size() != expectedEyeCount) {
            throw new AppException(ErrorCode.BAD_REQUEST);
        }
        OrderItemRequest line = toItemRequest(originalItem);
        line.setEyes(eyes);
        SubmitRxOrderRequest submitRequest = new SubmitRxOrderRequest();
        submitRequest.setItems(List.of(line));
        submitRequest.setNote(request.note());
        submitRequest.setOverLimitConfirmed(request.overLimitConfirmed());
        submitRequest.setDiscountApprovalReason(request.discountApprovalReason());
        submitRequest.setCreditApprovalConfirmed(request.creditApprovalConfirmed());
        return submitRequest;
    }

    private OrderItemRequest toItemRequest(OrderItem originalItem) {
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

    private OrderEyeRequest toEyeRequest(OrderEye originalEye, int quantity) {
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
}
