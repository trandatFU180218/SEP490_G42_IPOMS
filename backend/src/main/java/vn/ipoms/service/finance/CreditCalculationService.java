package vn.ipoms.service.finance;

import java.util.Collection;
import java.util.Map;

import vn.ipoms.dto.response.dealer.CreditStatusResponse;

public interface CreditCalculationService {

    CreditStatusResponse calculate(Long dealerId, boolean includeBreakdown);

    /**
     * Calculates credit summaries for dealers whose data scope the caller has verified.
     * The result is keyed by dealer ID and omits the per-order and per-payment breakdown.
     */
    Map<Long, CreditStatusResponse> calculateSummaries(Collection<Long> dealerIds);
}
