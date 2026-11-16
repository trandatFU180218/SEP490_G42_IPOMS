package vn.ipoms.dto.request.order;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.PrismBase;

/**
 * Prescription of one eye (R or L, never OD/OS: DR-04, DR-05). The same rules as the CHECK
 * constraints of order_eye; the technical limit is checked by the server at submission.
 */
@Getter
@Setter
public class OrderEyeRequest {

    @NotNull
    private EyeSide side;

    /** Lenses of this eye; the server pairs R with L and puts the rest in a SINGLE item. */
    @NotNull
    @Min(0)
    private Integer quantity;

    /** Step 0.25 D. */
    @NotNull
    private BigDecimal sph;

    /** Step 0.25 D; 0 when the eye has no astigmatism. */
    @NotNull
    private BigDecimal cyl;

    /** Required when CYL is not 0, empty when CYL is 0 (MSG-CM-07). */
    @Min(0)
    @Max(180)
    private Integer axis;

    /** Step 0.25 D. */
    @DecimalMin("0")
    private BigDecimal addPower;

    /** Step 0.5 mm. */
    private BigDecimal pdFar;
    private BigDecimal pdNear;

    private BigDecimal decentration;
    private BigDecimal fittingHeight;

    /** Set together with prismBase or independent prism bases (In/Out/Up/Down). */
    private BigDecimal prism;
    private PrismBase prismBase;
    private BigDecimal prismBaseIn;
    private BigDecimal prismBaseOut;
    private BigDecimal prismBaseUp;
    private BigDecimal prismBaseDown;

    private BigDecimal base;
    private Integer dia;

    @AssertTrue(message = "SPH, CYL and ADD must be in steps of 0.25.")
    public boolean isPowerStepValid() {
        return isStep(sph, "0.25") && isStep(cyl, "0.25") && isStep(addPower, "0.25");
    }

    @AssertTrue(message = "AXIS is required when CYL is not 0.")
    public boolean isAxisValid() {
        if (cyl == null) {
            return true;
        }
        return cyl.signum() == 0 ? axis == null : axis != null;
    }

    @AssertTrue(message = "PD must be in steps of 0.5.")
    public boolean isPdStepValid() {
        return isStep(pdFar, "0.5") && isStep(pdNear, "0.5");
    }

    @AssertTrue(message = "Prism and prism base must be entered together.")
    public boolean isPrismValid() {
        boolean hasPrism = prism != null;
        boolean hasBase = prismBase != null || prismBaseIn != null || prismBaseOut != null
                || prismBaseUp != null || prismBaseDown != null;
        if (hasPrism != hasBase) {
            return false;
        }
        if (prismBaseIn != null && prismBaseOut != null) {
            return false;
        }
        if (prismBaseUp != null && prismBaseDown != null) {
            return false;
        }
        return true;
    }

    private static boolean isStep(BigDecimal value, String step) {
        return value == null || value.remainder(new BigDecimal(step)).signum() == 0;
    }
}
