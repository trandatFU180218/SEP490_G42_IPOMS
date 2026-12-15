package vn.ipoms.repository.finance;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.finance.PaymentRequest;

public final class PaymentRequestSpecification {
    private PaymentRequestSpecification() { }

    public static Specification<PaymentRequest> from(PaymentRequestFilter filter, boolean filterByCreationDate) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();
            if (filter.getDealerId() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("dealer").get("id"), filter.getDealerId()));
            }
            if (filter.getSalesEmployeeId() != null) {
                // UC-AC-08: Sales = the Sales who submitted the evidence (the creator while no evidence exists yet),
                // the same person as the Sales column; not the Sales currently assigned to the dealer.
                var sub = query.subquery(Long.class);
                var employee = sub.from(Employee.class);
                sub.select(employee.get("id")).where(
                        cb.equal(employee.get("id"), filter.getSalesEmployeeId()),
                        cb.or(cb.equal(employee.get("user"), root.get("evidenceSubmittedBy")),
                                cb.and(cb.isNull(root.get("evidenceSubmittedBy")),
                                        cb.equal(employee.get("user").get("id"), root.get("createdBy")))));
                predicates = cb.and(predicates, cb.exists(sub));
            }
            if (filter.getStatus() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("status"), filter.getStatus()));
            }
            if (filterByCreationDate) {
                if (filter.getFromDate() != null) {
                    predicates = cb.and(predicates, cb.greaterThanOrEqualTo(
                            root.<LocalDateTime>get("createdAt"), filter.getFromDate().atStartOfDay()));
                }
                if (filter.getToDate() != null) {
                    predicates = cb.and(predicates, cb.lessThan(
                            root.<LocalDateTime>get("createdAt"), filter.getToDate().plusDays(1).atStartOfDay()));
                }
            } else {
                // UC-AC-08 / GBR-AC-10: evidence date from – to (the evidence is only files, GBR-SL-21; transfer_date unused).
                if (filter.getFromDate() != null) {
                    predicates = cb.and(predicates, cb.greaterThanOrEqualTo(
                            root.<LocalDateTime>get("evidenceSubmittedAt"), filter.getFromDate().atStartOfDay()));
                }
                if (filter.getToDate() != null) {
                    predicates = cb.and(predicates, cb.lessThan(
                            root.<LocalDateTime>get("evidenceSubmittedAt"), filter.getToDate().plusDays(1).atStartOfDay()));
                }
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

    public static Specification<PaymentRequest> assignedToSalesUser(Long userId) {
        return (root, query, cb) -> {
            var sub = query.subquery(Long.class);
            var assignment = sub.from(SalesAssignment.class);
            sub.select(assignment.get("id")).where(
                    cb.equal(assignment.get("dealer"), root.get("dealer")),
                    cb.equal(assignment.get("salesEmployee").get("user").get("id"), userId),
                    cb.isNull(assignment.get("endAt")));
            return cb.exists(sub);
        };
    }
}
