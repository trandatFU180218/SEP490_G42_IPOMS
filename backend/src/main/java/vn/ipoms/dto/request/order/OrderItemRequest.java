package vn.ipoms.dto.request.order;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.FrameType;
import vn.ipoms.entity.enums.TintType;
import vn.ipoms.util.AppConstants;

/**
 * One prescription line entered on the form: one lens, one set of options and services, and
 * up to two eyes with their own quantity. Not an order_item: the server splits each line into
 * a PAIR item (min of R and L) and a SINGLE item for the rest, because production works per
 * pair and per single lens. Prices are never sent: the server takes them at submission.
 */
@Getter
@Setter
public class OrderItemRequest {

    /** Every line of an order must use the same lens (one lens type per order). */
    @NotNull
    private Long lensProductId;

    /** One entry per eye: R, L, or both; each side at most once. */
    @NotEmpty
    @Size(max = 2)
    @Valid
    private List<OrderEyeRequest> eyes;

    /** Additional services picked for this line; the over-limit service is added by the server. */
    private List<Long> serviceIds;

    @Min(0)
    @Max(127)
    private Integer corridorMm;

    private TintType tintType;

    @Size(max = 50, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String tintColor;

    /** Percent, 0..100. */
    @Min(0)
    @Max(100)
    private Integer tintDensity;

    /** Mirror coating colour; required when serviceIds has the mirror coating service. */
    @Size(max = 50, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String mirrorColor;

    private FrameType frameType;

    @Size(max = 50, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String frameShape;

    @Digits(integer = 3, fraction = 1)
    private BigDecimal frameA;

    @Digits(integer = 3, fraction = 1)
    private BigDecimal frameB;

    /** Bridge. */
    @Digits(integer = 3, fraction = 1)
    private BigDecimal frameC;

    /** Max diagonal. */
    @Digits(integer = 3, fraction = 1)
    private BigDecimal frameD;

    @Digits(integer = 3, fraction = 1)
    private BigDecimal bvd;

    @Digits(integer = 3, fraction = 1)
    private BigDecimal pantoscopicTilt;

    /** Named explicitly: Jackson would otherwise read Lombok's getZTilt() as "ztilt". */
    @JsonProperty("zTilt")
    @Digits(integer = 3, fraction = 1)
    private BigDecimal zTilt;

    @Size(max = 255, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String note;

    @AssertTrue(message = "Each eye can be entered only once per line.")
    public boolean isEyeSideUnique() {
        return eyes == null
                || eyes.stream().map(OrderEyeRequest::getSide).distinct().count() == eyes.size();
    }
}
