package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Dealer information shown in the order form (search result of a Sales, or GET /dealers/me). */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DealerResponse {

    private Long id;

    private String dealerCode;

    private String name;

    /** Shown so the user sees early that it is missing; submission requires it (MSG-CM-05). */
    private String taxCode;

    /** Discount the order form proposes for a Sales order. */
    private BigDecimal defaultDiscountPct;
}
