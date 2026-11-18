package vn.ipoms.dto.request.order;

import java.math.BigDecimal;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.EyeSide;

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

    /** Prism amount; required when any base column has a value. */
    @DecimalMin("0")
    @DecimalMax("20.00")
    private BigDecimal prism;

    /** Prism base components (B.I, B.O, B.U, B.D); several may be set on one eye. */
    @DecimalMin("0")
    @DecimalMax("20.00")
    private BigDecimal prismBaseIn;

    @DecimalMin("0")
    @DecimalMax("20.00")
    private BigDecimal prismBaseOut;

    @DecimalMin("0")
    @DecimalMax("20.00")
    private BigDecimal prismBaseUp;

    @DecimalMin("0")
    @DecimalMax("20.00")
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

    @AssertTrue(message = "Enter a value in at least one base column when Prism is set.")
    public boolean isPrismBaseEntered() {
        return prism == null || hasPrismBase();
    }

    @AssertTrue(message = "Prism is required when a base column has a value.")
    public boolean isPrismEntered() {
        return prism != null || !hasPrismBase();
    }

    @AssertTrue(message = "Opposing prism base directions (In/Out or Up/Down) cannot be combined.")
    public boolean isOpposingPrismBaseValid() {
        if (prismBaseIn != null && prismBaseOut != null) {
            return false;
        }
        if (prismBaseUp != null && prismBaseDown != null) {
            return false;
        }
        return true;
    }

    private boolean hasPrismBase() {
        return prismBaseIn != null || prismBaseOut != null || prismBaseUp != null || prismBaseDown != null;
    }

    private static boolean isStep(BigDecimal value, String step) {
        return value == null || value.remainder(new BigDecimal(step)).signum() == 0;
    }
}
