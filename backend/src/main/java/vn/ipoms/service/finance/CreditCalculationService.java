package vn.ipoms.service.finance;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import vn.ipoms.dto.response.dealer.CreditStatusResponse;
import vn.ipoms.entity.order.RxOrder;

public interface CreditCalculationService {

    CreditStatusResponse calculate(Long dealerId, boolean includeBreakdown);

    /**
     * Calculates credit summaries for dealers whose data scope the caller has verified.
     * The result is keyed by dealer ID and omits the per-order and per-payment breakdown.
     */
    Map<Long, CreditStatusResponse> calculateSummaries(Collection<Long> dealerIds);

    /**
     * GBR-AC-16: releases On Hold - Credit orders, oldest submission first, while the dealer stays
     * strictly below its credit limit; stops at the first order that does not fit. Runs in the
     * caller's transaction after the debt or the limit has changed (payment confirmed, limit raised).
     * The order status is unchanged; the pending RELEASE_HELD_ORDER request of each released order
     * is closed by the system. Returns the released orders.
     */
    List<RxOrder> releaseHeldOrders(Long dealerId);
}
