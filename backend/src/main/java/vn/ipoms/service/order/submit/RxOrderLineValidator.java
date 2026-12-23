package vn.ipoms.service.order.submit;

import java.util.List;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.enums.TintType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.util.StringUtils;

/** Checks one prescription line of an RX order: tint, line services and mirror color. */
@Component
public class RxOrderLineValidator {

    /** Solid and gradient tints need a density. */
    public void validateTintDensity(OrderItemRequest line, int itemIndex) {
        TintType tintType = line.getTintType();
        if ((tintType == TintType.SOLID || tintType == TintType.GRADIENT)
                && line.getTintDensity() == null) {
            throw AppException.withFieldErrors(
                    ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation(
                            "items[" + itemIndex + "].tintDensity",
                            "Tint density is required for solid or gradient tint.")));
        }
    }

    /**
     * Checks the services of the line and returns its mirror color (null when no mirror coating).
     *
     * @param orderMirrorColor mirror color sent at order level, used when the line has none
     */
    public String validateServices(OrderItemRequest line, List<AdditionalService> lineServices,
                                   int itemIndex, String orderMirrorColor) {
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
        String mirrorColor = hasMirror
                ? (line.getMirrorColor() != null
                        ? StringUtils.trimToNull(line.getMirrorColor())
                        : StringUtils.trimToNull(orderMirrorColor))
                : null;
        if (hasMirror && mirrorColor == null) {
            throw new AppException(ErrorCode.MIRROR_COLOR_REQUIRED, itemIndex + 1);
        }
        return mirrorColor;
    }

    /** A tint service fixes the tint type of the line; solid and gradient tints also need a color. */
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
}
