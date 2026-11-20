package vn.ipoms.repository.finance;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.entity.finance.PaymentRequest;

public final class PaymentRequestSpecification {
    private PaymentRequestSpecification() { }

    public static Specification<PaymentRequest> from(PaymentRequestFilter filter) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();
            if (filter.getDealerId() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("dealer").get("id"), filter.getDealerId()));
            }
            if (filter.getSalesEmployeeId() != null) {
                var sub = query.subquery(Long.class);
                var assignment = sub.from(vn.ipoms.entity.dealer.SalesAssignment.class);
                sub.select(assignment.get("id")).where(
                        cb.equal(assignment.get("dealer"), root.get("dealer")),
                        cb.equal(assignment.get("salesEmployee").get("id"), filter.getSalesEmployeeId()),
                        cb.isNull(assignment.get("endAt")));
                predicates = cb.and(predicates, cb.exists(sub));
            }
            if (filter.getStatus() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("status"), filter.getStatus()));
            }
            if (filter.getFromDate() != null) {
                predicates = cb.and(predicates, cb.greaterThanOrEqualTo(
                        root.get("createdAt"), filter.getFromDate().atStartOfDay()));
            }
            if (filter.getToDate() != null) {
                LocalDateTime end = filter.getToDate().plusDays(1).atStartOfDay();
                predicates = cb.and(predicates, cb.lessThan(root.get("createdAt"), end));
            }
            if (StringUtils.hasText(filter.getKeyword())) {
                String pattern = "%" + filter.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                predicates = cb.and(predicates, cb.or(
                        cb.like(cb.lower(root.get("requestCode")), pattern),
                        cb.like(cb.lower(root.get("bankRef")), pattern),
                        cb.like(cb.lower(root.get("transferContent")), pattern),
                        cb.like(cb.lower(root.get("dealer").get("dealerCode")), pattern),
                        cb.like(cb.lower(root.get("dealer").get("name")), pattern)));
            }
            return predicates;
        };
    }
}
