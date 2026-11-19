package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Production limits used by the RX order form. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TechnicalLimitResponse {

    private Long lensTypeId;
    private Long refractiveIndexId;

    /** Null when the limit applies to all designs for the lens type and refractive index. */
    private Long lensDesignId;

    private BigDecimal sphMin;
    private BigDecimal sphMax;
    private BigDecimal cylMin;
    private BigDecimal cylMax;

    /** Maximum allowed sum of the absolute SPH and CYL values. */
    private BigDecimal mcomp;
}
