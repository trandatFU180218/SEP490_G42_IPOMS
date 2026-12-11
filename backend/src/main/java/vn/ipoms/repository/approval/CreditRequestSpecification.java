package vn.ipoms.repository.approval;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.approval.CreditRequestFilter;
import jakarta.persistence.criteria.JoinType;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.enums.CreditRequestType;

public final class CreditRequestSpecification {
    private CreditRequestSpecification() { }

    public static Specification<CreditRequest> from(CreditRequestFilter filter) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();
            if (filter.getDealerId() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("dealer").get("id"), filter.getDealerId()));
            }
            if (filter.getStatus() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("status"), filter.getStatus()));
            }
            if (filter.getType() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("requestType"), filter.getType()));
            }
            // RAISE_LIMIT requests have no order: an outer join keeps them in the keyword and Sales filters.
            var order = root.join("rxOrder", JoinType.LEFT);
            if (filter.getSalesEmployeeId() != null) {
                // UC-AC-05: Sales of the held order (RELEASE_HELD_ORDER) or the Sales who requested it (RAISE_LIMIT),
                // the same value as the Sales column; not the Sales currently assigned to the dealer.
                var requester = query.subquery(Long.class);
                var employee = requester.from(Employee.class);
                requester.select(employee.get("id")).where(
                        cb.equal(employee.get("id"), filter.getSalesEmployeeId()),
                        cb.equal(employee.get("user"), root.get("requestedBy")));
                predicates = cb.and(predicates, cb.or(
                        cb.and(cb.equal(root.get("requestType"), CreditRequestType.RELEASE_HELD_ORDER),
                                cb.equal(order.get("salesEmployee").get("id"), filter.getSalesEmployeeId())),
                        cb.and(cb.equal(root.get("requestType"), CreditRequestType.RAISE_LIMIT),
                                cb.exists(requester))));
            }
            if (filter.getFromDate() != null) {
                predicates = cb.and(predicates, cb.greaterThanOrEqualTo(
                        root.get("requestedAt"), filter.getFromDate().atStartOfDay()));
            }
            if (filter.getToDate() != null) {
                LocalDateTime end = filter.getToDate().plusDays(1).atStartOfDay();
                predicates = cb.and(predicates, cb.lessThan(root.get("requestedAt"), end));
            }
            if (StringUtils.hasText(filter.getKeyword())) {
                String pattern = "%" + filter.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                predicates = cb.and(predicates, cb.or(
                        cb.like(cb.lower(root.get("requestCode")), pattern),
                        cb.like(cb.lower(root.get("dealer").get("dealerCode")), pattern),
                        cb.like(cb.lower(root.get("dealer").get("name")), pattern),
                        cb.like(cb.lower(order.get("orderCode")), pattern)));
            }
            return predicates;
        };
    }
}
