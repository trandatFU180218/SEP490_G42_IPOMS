package vn.ipoms.dto.response.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.PrismBase;

/** RX data of one eye of an order item. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderEyeResponse {

    private Long id;

    /** R or L. */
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
    /** Prism base direction: BI / BO / BU / BD (stored with the prism amount). */
    private PrismBase prismBase;
    /** Fitting height (FH), mm. */
    private Double fittingHeight;
    // Legacy four-component form; not stored by the order (entity keeps prism + prismBase).
    private Double prismBaseIn;
    private Double prismBaseOut;
    private Double prismBaseUp;
    private Double prismBaseDown;

    private Integer quantity;

    @JsonProperty("eye")
    public String getEye() {
        return side;
    }

    @JsonProperty("add")
    public Double getAdd() {
        return addPower;
    }

    @JsonProperty("pd")
    public Double getPd() {
        return pdFar != null ? pdFar : pdNear;
    }
}
