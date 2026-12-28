package vn.ipoms.repository.order;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.RecallRequestStatus;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.entity.order.RxOrder;

/** Dynamic conditions of GET /rx-orders; a null result means "no condition". */
public final class RxOrderSpecification {

    private RxOrderSpecification() {
    }

    public static Specification<RxOrder> notDeleted() {
        return (root, query, cb) -> cb.isFalse(root.get("deleted"));
    }

    public static Specification<RxOrder> submittedAndReleasedForCs() {
        return (root, query, cb) -> cb.and(
                cb.isNotNull(root.get("submittedAt")),
                cb.isFalse(root.get("holdDiscount")),
                cb.isFalse(root.get("holdCredit")));
    }

    public static Specification<RxOrder> csKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }

        String pattern = containsPattern(keyword);

        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("orderCode")), pattern, '!'),
                cb.like(cb.lower(root.get("dealer").get("name")), pattern, '!'),
                cb.like(cb.lower(root.get("dealer").get("dealerCode")), pattern, '!'));
    }

    /** Order code or customer name; partial and case-insensitive. */
    public static Specification<RxOrder> keyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }

        String pattern = containsPattern(keyword);

        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("orderCode")), pattern, '!'),
                cb.like(cb.lower(root.get("customerName")), pattern, '!'));
    }

    /** "Contains" pattern with '!' as the escape character, so % and _ in the keyword are plain characters. */
    private static String containsPattern(String keyword) {
        return "%" + keyword.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_") + "%";
    }

    public static Specification<RxOrder> statusIn(List<OrderStatusCode> codes) {
        if (codes == null || codes.isEmpty()) {
            return null;
        }
        List<String> names = codes.stream().map(Enum::name).toList();
        return (root, query, cb) -> root.get("orderStatus").get("code").in(names);
    }

    public static Specification<RxOrder> dealer(Long dealerId) {
        return dealerId == null ? null
                : (root, query, cb) -> cb.equal(root.get("dealer").get("id"), dealerId);
    }

    public static Specification<RxOrder> branch(Long branchId) {
        return branchId == null ? null
                : (root, query, cb) -> cb.equal(root.get("branch").get("id"), branchId);
    }

    /** Order date (submitted_at) on or after the start of fromDate. */
    public static Specification<RxOrder> submittedFrom(LocalDate fromDate) {
        return fromDate == null ? null
                : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("submittedAt"), fromDate.atStartOfDay());
    }

    /** Order date (submitted_at) before the day after toDate, so the whole toDate is included. */
    public static Specification<RxOrder> submittedTo(LocalDate toDate) {
        return toDate == null ? null
                : (root, query, cb) -> cb.lessThan(root.get("submittedAt"), toDate.plusDays(1).atStartOfDay());
    }

    /**
     * true: the order has a PENDING recall request (UC-DE-03); false: it has none. A subquery,
     * so the page is not multiplied by the recall rows and paging stays correct.
     */
    public static Specification<RxOrder> recallPending(Boolean pending) {
        if (pending == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Long> recall = query.subquery(Long.class);
            Root<RecallRequest> request = recall.from(RecallRequest.class);
            recall.select(request.get("id"))
                    .where(cb.equal(request.get("rxOrder"), root),
                            cb.equal(request.get("status"), RecallRequestStatus.PENDING));
            return pending ? cb.exists(recall) : cb.not(cb.exists(recall));
        };
    }

    /**
     * Data scope of a Sales (GBR-CM-23, MSG-AC-05): the orders of the dealers currently assigned to the Sales owning
     * this web account. The Sales in charge recorded on the order is kept for display only and does not grant access,
     * so after a reassignment the new Sales sees the dealer's earlier orders and the previous Sales no longer does.
     */
    public static Specification<RxOrder> salesUser(Long userId) {
        return (root, query, cb) -> {
            var assignment = query.subquery(Long.class);
            var row = assignment.from(vn.ipoms.entity.dealer.SalesAssignment.class);
            assignment.select(row.get("id")).where(
                    cb.equal(row.get("dealer"), root.get("dealer")),
                    cb.equal(row.get("salesEmployee").get("user").get("id"), userId),
                    cb.isNull(row.get("endAt")));
            return cb.exists(assignment);
        };
    }

    /** Drafts are visible only to their creator (GBR-CM-18, GBR-CM-23). */
    public static Specification<RxOrder> draftVisibleTo(Long userId) {
        return (root, query, cb) -> cb.or(
                cb.notEqual(root.get("orderStatus").get("code"), OrderStatusCode.DRAFT.name()),
                cb.equal(root.get("createdBy"), userId));
    }
}
