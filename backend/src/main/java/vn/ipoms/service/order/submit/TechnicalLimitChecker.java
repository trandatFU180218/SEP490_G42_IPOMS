package vn.ipoms.service.order.submit;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import vn.ipoms.dto.request.order.OrderEyeRequest;
import vn.ipoms.dto.request.order.OrderItemRequest;
import vn.ipoms.entity.catalog.AdditionalService;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.TechnicalLimit;
import vn.ipoms.entity.enums.ActiveStatus;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.catalog.AdditionalServiceRepository;
import vn.ipoms.repository.catalog.TechnicalLimitRepository;

/** Technical limit of a lens, checked only at submission (over-limit fee and confirmation). */
@Component
@RequiredArgsConstructor
public class TechnicalLimitChecker {

    private static final String WARNING_NO_TECHNICAL_LIMIT = "MSG-CM-29";

    private final TechnicalLimitRepository technicalLimitRepository;
    private final AdditionalServiceRepository additionalServiceRepository;

    /** The limit applicable to the lens, or null with the MSG-CM-29 warning when none is set. */
    public TechnicalLimit findApplicable(LensProduct lens, List<String> warningCodes) {
        TechnicalLimit limit = technicalLimitRepository.findApplicable(lens.getLensType().getId(),
                        lens.getRefractiveIndex().getId(),
                        lens.getLensDesign() == null ? null : lens.getLensDesign().getId())
                .stream()
                .findFirst()
                .orElse(null);
        if (limit == null) {
            warningCodes.add(WARNING_NO_TECHNICAL_LIMIT);
        }
        return limit;
    }

    /** Sides of the line with a quantity and outside the limit; empty when there is no limit. */
    public Set<EyeSide> overLimitSides(OrderItemRequest line, TechnicalLimit limit) {
        if (limit == null) {
            return Set.of();
        }
        return line.getEyes().stream()
                .filter(eye -> eye.getQuantity() > 0 && isOverLimit(eye, limit))
                .map(OrderEyeRequest::getSide)
                .collect(Collectors.toSet());
    }

    /** The mandatory service charged per lens above the limit. */
    public AdditionalService findOverLimitService() {
        return additionalServiceRepository
                .findFirstByMandatoryOverLimitTrueAndStatus(ActiveStatus.ACTIVE)
                .orElseThrow(() -> new AppException(ErrorCode.INTERNAL_ERROR));
    }

    /**
     * Without the caller's confirmation an over-limit line is refused with the fee to be charged (422 MSG-CM-06).
     * details: itemIndex, side, sphCylSum, limit, lensTypeName, refractiveIndexName, serviceName, serviceUnitPrice.
     */
    public void requireConfirmation(int itemIndex, OrderItemRequest line, Set<EyeSide> overLimitSides,
                                    TechnicalLimit limit, LensProduct lens, AdditionalService overLimitService,
                                    boolean confirmed) {
        if (confirmed || overLimitSides.isEmpty()) {
            return;
        }
        OrderEyeRequest eye = line.getEyes().stream()
                .filter(e -> overLimitSides.contains(e.getSide()))
                .findFirst()
                .orElseThrow();
        BigDecimal sphCylSum = eye.getSph().abs().add(eye.getCyl().abs());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("itemIndex", itemIndex);
        details.put("side", eye.getSide().name());
        details.put("sphCylSum", sphCylSum);
        details.put("limit", limit.getMcomp());
        details.put("lensTypeName", lens.getLensType().getName());
        details.put("refractiveIndexName", lens.getRefractiveIndex().getName());
        details.put("serviceName", overLimitService.getName());
        details.put("serviceUnitPrice", overLimitService.getRetailPrice());
        throw AppException.withDetails(ErrorCode.OVER_LIMIT_CONFIRMATION_REQUIRED, details,
                eye.getSide().name(), sphCylSum, limit.getMcomp(),
                lens.getLensType().getName(), lens.getRefractiveIndex().getName(),
                overLimitService.getName());
    }

    /** Outside the SPH / CYL range of the limit, or |SPH| + |CYL| above mcomp. */
    private boolean isOverLimit(OrderEyeRequest eye, TechnicalLimit limit) {
        BigDecimal sph = eye.getSph();
        BigDecimal cyl = eye.getCyl();
        return sph.compareTo(limit.getSphMin()) < 0 || sph.compareTo(limit.getSphMax()) > 0
                || cyl.compareTo(limit.getCylMin()) < 0 || cyl.compareTo(limit.getCylMax()) > 0
                || sph.abs().add(cyl.abs()).compareTo(limit.getMcomp()) > 0;
    }
}
