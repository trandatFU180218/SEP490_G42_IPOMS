package vn.ipoms.dto.response.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Builder;
import vn.ipoms.dto.response.dealer.CreditStatusResponse;

@Builder
public record PaymentAllocationPreview(
        List<Row> rows,
        BigDecimal prepayment,
        CreditSnapshot before,
        CreditSnapshot after) {

    public record Row(Long orderId, String orderCode, LocalDate deliveredDate, LocalDate dueDate,
                      BigDecimal owedBefore, BigDecimal amount, BigDecimal owedAfter,
                      long overdueDays) { }

    public record CreditSnapshot(BigDecimal currentDebt, BigDecimal creditUsed,
                                 BigDecimal availableCredit, long overdueCount,
                                 CreditStatusResponse.CreditStatus status) { }
}
