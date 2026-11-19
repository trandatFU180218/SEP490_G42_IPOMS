package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;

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

    private DealerCodeStatus codeStatus;
    private String contactPerson;
    private String phone;

    /** Number of branches, populated for the dealer list. */
    private Long branchCount;

    /** Configured credit limit in VND. */
    private BigDecimal creditLimit;

    /** Total value of delivered and eligible open orders, populated for the dealer list. */
    private BigDecimal creditUsed;

    private DealerStatus status;

    /** Shown so the user sees early that it is missing; submission requires it (MSG-CM-05). */
    private String taxCode;

    /** Discount the order form proposes for a Sales order. */
    private BigDecimal defaultDiscountPct;

    /**
     * Employee code of the current Sales in charge, filled in GET /dealers/me so the order form can
     * send it back as salesEmployeeCode; null when none is assigned or the Sales is inactive.
     */
    private String salesEmployeeCode;

    private String salesName;
}
