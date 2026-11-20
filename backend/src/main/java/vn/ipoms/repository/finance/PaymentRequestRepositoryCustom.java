package vn.ipoms.repository.finance;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;

public interface PaymentRequestRepositoryCustom {

    List<StatusTotals> summarize(Specification<PaymentRequest> specification);

    record StatusTotals(
            PaymentRequestStatus status,
            long count,
            BigDecimal amount) {
    }
}
