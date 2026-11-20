package vn.ipoms.service.finance;

import java.time.LocalDateTime;

/** Freezes first-delivery credit terms and consumes existing dealer prepayment FIFO. */
public interface PrepaymentAllocationService {
    void onFirstDelivery(Long orderId, LocalDateTime deliveredAt);
}
