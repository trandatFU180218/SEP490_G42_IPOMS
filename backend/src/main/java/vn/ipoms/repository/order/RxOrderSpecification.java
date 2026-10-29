package vn.ipoms.repository.order;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.entity.order.RxOrder;

/**
 * Filters of GET /rx-orders. Each method returns null when its argument is empty, so callers
 * can chain them with Specification.where(...).and(...) without null checks.
 */
public final class RxOrderSpecification {

    private RxOrderSpecification() {
    }

    /** Data scope of a Head Office account or a Sales (assigned dealers). */
    public static Specification<RxOrder> dealerIdIn(Collection<Long> dealerIds) {
        if (dealerIds == null) {
            return null;
        }
        return (root, query, cb) -> dealerIds.isEmpty()
                ? cb.disjunction()
                : root.get("dealer").get("id").in(dealerIds);
    }

    public static Specification<RxOrder> dealerIdEq(Long dealerId) {
        if (dealerId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("dealer").get("id"), dealerId);
    }

    /** Data scope of a Branch account, or the branch filter of Head Office / Sales. */
    public static Specification<RxOrder> branchIdEq(Long branchId) {
        if (branchId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("branch").get("id"), branchId);
    }

    public static Specification<RxOrder> statusIdIn(Collection<Long> statusIds) {
        if (statusIds == null || statusIds.isEmpty()) {
            return null;
        }
        return (root, query, cb) -> root.get("orderStatus").get("id").in(statusIds);
    }

    /** Order code or customer name, partial and case-insensitive (GBR-24). */
    public static Specification<RxOrder> keyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("orderCode")), pattern),
                cb.like(cb.lower(root.get("customerName")), pattern));
    }

    /** Order date range, both ends inclusive. */
    public static Specification<RxOrder> createdBetween(LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) {
            return null;
        }
        return (root, query, cb) -> {
            if (fromDate == null) {
                return cb.lessThan(root.get("createdAt"), toDate.plusDays(1).atStartOfDay());
            }
            if (toDate == null) {
                return cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay());
            }
            return cb.and(
                    cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay()),
                    cb.lessThan(root.get("createdAt"), toDate.plusDays(1).atStartOfDay()));
        };
    }

    /** Drafts are visible only to their creator (GBR-18, GBR-23). */
    public static Specification<RxOrder> hideOthersDrafts(Long draftStatusId, Long currentUserId) {
        return (root, query, cb) -> cb.or(
                cb.notEqual(root.get("orderStatus").get("id"), draftStatusId),
                cb.equal(root.get("createdBy"), currentUserId));
    }
}
