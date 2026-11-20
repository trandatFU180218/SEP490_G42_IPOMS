package vn.ipoms.service.finance;

import vn.ipoms.dto.response.dealer.CreditStatusResponse;

public interface CreditCalculationService {
    CreditStatusResponse calculate(Long dealerId, boolean includeBreakdown);
}
