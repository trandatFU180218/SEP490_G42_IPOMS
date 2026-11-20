package vn.ipoms.repository.finance;

import java.math.BigDecimal;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;

@RequiredArgsConstructor
public class PaymentRequestRepositoryCustomImpl implements PaymentRequestRepositoryCustom {

    private final EntityManager entityManager;

    @Override
    public List<StatusTotals> summarize(Specification<PaymentRequest> specification) {
        CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        CriteriaQuery<StatusTotals> query = builder.createQuery(StatusTotals.class);
        Root<PaymentRequest> request = query.from(PaymentRequest.class);
        Path<PaymentRequestStatus> status = request.get("status");
        Path<BigDecimal> requestAmount = request.get("requestAmount");

        query.select(builder.construct(
                        StatusTotals.class,
                        status,
                        builder.count(request),
                        builder.sum(requestAmount)))
                .where(specification.toPredicate(request, query, builder))
                .groupBy(status);

        return entityManager.createQuery(query).getResultList();
    }
}
