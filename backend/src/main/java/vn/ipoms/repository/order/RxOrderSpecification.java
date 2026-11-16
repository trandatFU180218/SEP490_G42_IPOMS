package vn.ipoms.repository.order;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.RxOrder;

/** Dynamic conditions of GET /rx-orders; a null result means "no condition". */
public final class RxOrderSpecification {

    private RxOrderSpecification() {
    }

    public static Specification<RxOrder> notDeleted() {
        return (root, query, cb) -> cb.isFalse(root.get("deleted"));
    }

    /** Order code or customer name; partial and case-insensitive. */
    public static Specification<RxOrder> keyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("orderCode")), pattern),
                cb.like(cb.lower(root.get("customerName")), pattern));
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

    /** Order date (created_at) on or after the start of fromDate. */
    public static Specification<RxOrder> createdFrom(LocalDate fromDate) {
        return fromDate == null ? null
                : (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay());
    }

    /** Order date (created_at) before the day after toDate, so the whole toDate is included. */
    public static Specification<RxOrder> createdTo(LocalDate toDate) {
        return toDate == null ? null
                : (root, query, cb) -> cb.lessThan(root.get("createdAt"), toDate.plusDays(1).atStartOfDay());
    }

    /** Data scope of a Sales: only orders whose Sales in charge is the Sales owning this web account. */
    public static Specification<RxOrder> salesUser(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("salesEmployee").get("user").get("id"), userId);
    }

    /** Drafts are visible only to their creator (GBR-CM-18, GBR-CM-23). */
    public static Specification<RxOrder> draftVisibleTo(Long userId) {
        return (root, query, cb) -> cb.or(
                cb.notEqual(root.get("orderStatus").get("code"), OrderStatusCode.DRAFT.name()),
                cb.equal(root.get("createdBy"), userId));
    }
}
