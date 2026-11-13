package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

/**
 * RX data of one eye. Only what a draft needs is checked here; the full RX rules (GBR-13)
 * run on the server at submission.
 */
@Getter
@Setter
public class OrderEyeRequest {

    /** R or L (GBR-01). */
    @NotBlank
    @Pattern(regexp = "[RL]", message = "Eye side must be R or L.")
    private String side;

    private Double sph;
    private Double cyl;
    private Double axis;
    private Double addPower;

    private Double pdFar;
    private Double pdNear;
    private Double decentration;
    private Double base;
    private Double dia;

    private Double prism;
    private Double prismBaseIn;
    private Double prismBaseOut;
    private Double prismBaseUp;
    private Double prismBaseDown;

    /** Defaults to 1 when empty. */
    @PositiveOrZero
    private Integer quantity;
}
