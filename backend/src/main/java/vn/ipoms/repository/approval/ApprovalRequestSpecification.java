package vn.ipoms.repository.approval;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.approval.ApprovalRequestFilter;
import vn.ipoms.entity.approval.ApprovalRequest;

public final class ApprovalRequestSpecification {
    private ApprovalRequestSpecification() { }

    public static Specification<ApprovalRequest> from(ApprovalRequestFilter filter) {
        return (root, query, cb) -> {
            var result = cb.conjunction();
            if (filter.getDealerId() != null) {
                result = cb.and(result, cb.or(
                        cb.equal(root.get("dealer").get("id"), filter.getDealerId()),
                        cb.equal(root.get("rxOrder").get("dealer").get("id"), filter.getDealerId()),
                        cb.equal(root.get("warrantyRequest").get("orderItem").get("rxOrder")
                                .get("dealer").get("id"), filter.getDealerId())));
            }
            if (filter.getStatus() != null) result = cb.and(result, cb.equal(root.get("status"), filter.getStatus()));
            if (filter.getType() != null) result = cb.and(result, cb.equal(root.get("requestType"), filter.getType()));
            if (filter.getFromDate() != null) result = cb.and(result, cb.greaterThanOrEqualTo(
                    root.get("requestedAt"), filter.getFromDate().atStartOfDay()));
            if (filter.getToDate() != null) {
                LocalDateTime end = filter.getToDate().plusDays(1).atStartOfDay();
                result = cb.and(result, cb.lessThan(root.get("requestedAt"), end));
            }
            if (filter.getSalesEmployeeId() != null) {
                var sub = query.subquery(Long.class);
                var assignment = sub.from(vn.ipoms.entity.dealer.SalesAssignment.class);
                var dealerId = cb.<Long>selectCase()
                        .when(cb.isNotNull(root.get("dealer")), root.get("dealer").get("id"))
                        .when(cb.isNotNull(root.get("rxOrder")), root.get("rxOrder").get("dealer").get("id"))
                        .otherwise(root.get("warrantyRequest").get("orderItem").get("rxOrder").get("dealer").get("id"));
                sub.select(assignment.get("id")).where(
                        cb.equal(assignment.get("dealer").get("id"), dealerId),
                        cb.equal(assignment.get("salesEmployee").get("id"), filter.getSalesEmployeeId()),
                        cb.isNull(assignment.get("endAt")));
                result = cb.and(result, cb.exists(sub));
            }
            if (StringUtils.hasText(filter.getKeyword())) {
                String pattern = "%" + filter.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                result = cb.and(result, cb.or(
                        cb.like(cb.lower(root.get("requestCode")), pattern),
                        cb.like(cb.lower(root.get("dealer").get("dealerCode")), pattern),
                        cb.like(cb.lower(root.get("dealer").get("name")), pattern),
                        cb.like(cb.lower(root.get("rxOrder").get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("rxOrder").get("dealer").get("dealerCode")), pattern),
                        cb.like(cb.lower(root.get("rxOrder").get("dealer").get("name")), pattern)));
            }
            return result;
        };
    }
}
