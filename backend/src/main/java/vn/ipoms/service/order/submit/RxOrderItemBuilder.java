package vn.ipoms.service.order.submit;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.util.StringUtils;

/** Turns one prescription line of the request into order items and eyes (no price, no lens). */
@Component
public class RxOrderItemBuilder {

    /**
     * Splits one prescription line: min(R, L) as a PAIR item, the rest of the bigger side as a
     * SINGLE item. Production works per pair and per single lens, so they stay separate items.
     */
    public List<OrderItem> buildItems(OrderItemRequest line, Set<EyeSide> overLimitSides) {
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
}
