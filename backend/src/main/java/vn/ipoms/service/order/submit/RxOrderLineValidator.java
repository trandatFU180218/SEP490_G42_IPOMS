package vn.ipoms.service.order.submit;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.PriceUnit;
import vn.ipoms.entity.enums.TintType;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.util.StringUtils;

/** Checks the prescription lines of an RX order: ADD power, tint, line services and mirror color. */
@Component
public class RxOrderLineValidator {

    /** lens_type.code of bifocal and progressive lenses. */
    private static final Set<String> ADD_REQUIRED_LENS_TYPES = Set.of("BF", "PAL");

    /** Bifocal and progressive lenses need ADD > 0 on every ordered eye (RX form, Report 3). */
    public void validateAddPower(List<OrderItemRequest> lines, LensProduct lens) {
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
