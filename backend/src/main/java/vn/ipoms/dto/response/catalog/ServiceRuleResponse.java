package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Condition under which an additional service may be picked for a lens. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRuleResponse {

    /** Null = every lens type. */
    private Long lensTypeId;

    /** Null = no minimum; compared with LensProductResponse.refractiveIndexValue. */
    private BigDecimal minIndexValue;

    private boolean photochromicAllowed;

    private boolean tintAllowed;
}
