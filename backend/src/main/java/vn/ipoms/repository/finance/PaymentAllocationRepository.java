package vn.ipoms.repository.finance;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.ipoms.entity.finance.PaymentAllocation;

public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, Long> {

    @Query("""
            select coalesce(sum(a.amount), 0) from PaymentAllocation a
            where a.rxOrder.id = :orderId
              and a.paymentRequest.status = vn.ipoms.entity.enums.PaymentRequestStatus.CONFIRMED
            """)
    BigDecimal sumByOrderId(@Param("orderId") Long orderId);

    @EntityGraph(attributePaths = {"rxOrder", "paymentRequest"})
    List<PaymentAllocation> findByPaymentRequestIdOrderByIdAsc(Long paymentRequestId);

    @Query("""
            select coalesce(sum(a.amount), 0) from PaymentAllocation a
            where a.paymentRequest.id = :paymentRequestId
            """)
    BigDecimal sumByPaymentRequestId(@Param("paymentRequestId") Long paymentRequestId);
}
