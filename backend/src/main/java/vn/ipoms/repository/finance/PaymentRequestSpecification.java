package vn.ipoms.repository.finance;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.finance.PaymentRequestFilter;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.finance.PaymentRequest;

public final class PaymentRequestSpecification {

    private PaymentRequestSpecification() {
    }

    public static Specification<PaymentRequest> forSales(
            Long salesUserId, PaymentRequestFilter filter) {
        return (root, query, cb) -> {
            Join<PaymentRequest, Dealer> dealer = root.join("dealer");
            Subquery<Long> assignmentQuery = query.subquery(Long.class);
            Root<SalesAssignment> assignment = assignmentQuery.from(SalesAssignment.class);
            assignmentQuery.select(assignment.get("id")).where(
                    cb.equal(assignment.get("dealer"), dealer),
                    cb.equal(assignment.get("salesEmployee").get("user").get("id"), salesUserId),
                    cb.isNull(assignment.get("endAt")));

            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.exists(assignmentQuery));

            if (filter.getDealerId() != null) {
                conditions.add(cb.equal(dealer.get("id"), filter.getDealerId()));
            }
            if (filter.getStatus() != null) {
                conditions.add(cb.equal(root.get("status"), filter.getStatus()));
            }
            if (filter.getFromDate() != null) {
                conditions.add(cb.greaterThanOrEqualTo(
                        root.<LocalDateTime>get("createdAt"),
                        filter.getFromDate().atStartOfDay()));
            }
            if (filter.getToDate() != null) {
                conditions.add(cb.lessThan(
                        root.<LocalDateTime>get("createdAt"),
                        filter.getToDate().plusDays(1).atStartOfDay()));
            }
            if (StringUtils.hasText(filter.getKeyword())) {
                String keyword = filter.getKeyword().trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!")
                        .replace("%", "!%")
                        .replace("_", "!_");
                String pattern = "%" + keyword + "%";
                conditions.add(cb.or(
                        cb.like(cb.lower(root.get("requestCode")), pattern, '!'),
                        cb.like(cb.lower(root.get("transferContent")), pattern, '!'),
                        cb.like(cb.lower(dealer.get("dealerCode")), pattern, '!'),
                        cb.like(cb.lower(dealer.get("name")), pattern, '!')));
            }

            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
