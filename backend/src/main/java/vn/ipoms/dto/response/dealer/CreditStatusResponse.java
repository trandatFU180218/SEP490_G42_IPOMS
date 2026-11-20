package vn.ipoms.dto.response.dealer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Builder;
import vn.ipoms.entity.enums.PaymentRequestStatus;

@Builder
public record CreditStatusResponse(
        Long dealerId,
        BigDecimal creditLimit,
        Integer paymentTermDays,
        BigDecimal currentDebt,
        BigDecimal openOrders,
        BigDecimal creditUsed,
        BigDecimal availableCredit,
        BigDecimal prepayment,
        BigDecimal pendingPayments,
        long overdueCount,
        BigDecimal overdueAmount,
        CreditStatus status,
        Breakdown breakdown) {

    public enum CreditStatus { NORMAL, NEAR_LIMIT, OVER_LIMIT, OVERDUE }

    public record Breakdown(List<DeliveredOrder> orders,
                            List<OpenOrder> openOrders,
                            List<Payment> payments) { }

    public record DeliveredOrder(Long orderId, String orderCode, String branchName,
                                 LocalDate deliveredDate, LocalDate dueDate,
                                 BigDecimal total, BigDecimal allocated, BigDecimal remaining,
                                 long overdueDays) { }

    public record OpenOrder(Long orderId, String orderCode, String branchName,
                            String status, BigDecimal total) { }

    public record Payment(Long requestId, String requestCode, LocalDate receivedDate,
                          BigDecimal amount, BigDecimal allocated, BigDecimal unallocated,
                          PaymentRequestStatus status) { }
}
