package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Active technical limit, cached by the client. For a lens, take the row with the same
 * lensTypeId, refractiveIndexId and lensDesignId; if none, the row with lensDesignId null.
 * The server checks again when the order is saved.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TechnicalLimitResponse {

    private Long lensTypeId;

    private Long refractiveIndexId;

    /** Null = applies to every design. */
    private Long lensDesignId;

    private BigDecimal sphMin;

    private BigDecimal sphMax;

    private BigDecimal cylMin;

    private BigDecimal cylMax;

    /** |SPH| + |CYL| must not exceed this value. */
    private BigDecimal mcomp;
}
