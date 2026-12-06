package vn.ipoms.repository.dealer;

import java.util.Locale;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.DealerCodeStatus;

/** Dynamic conditions of GET /dealers; a null result means "no condition". */
public final class DealerSpecification {

    private DealerSpecification() {
    }

    /** Dealer code, name, tax code or phone; partial and case-insensitive. */
    public static Specification<Dealer> keyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("dealerCode")), pattern),
                cb.like(cb.lower(root.get("name")), pattern),
                cb.like(root.get("taxCode"), pattern),
                cb.like(root.get("phone"), pattern));
    }

    public static Specification<Dealer> status(DealerStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Dealer> statusIn(java.util.Collection<DealerStatus> statuses) {
        return statuses == null || statuses.isEmpty() ? null : (root, query, cb) -> root.get("status").in(statuses);
    }

    public static Specification<Dealer> codeStatus(DealerCodeStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("codeStatus"), status);
    }

    public static Specification<Dealer> assignedToSalesEmployee(Long employeeId) {
        if (employeeId == null) return null;
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<SalesAssignment> assignment = sub.from(SalesAssignment.class);
            sub.select(assignment.get("id")).where(
                    cb.equal(assignment.get("dealer"), root),
                    cb.equal(assignment.get("salesEmployee").get("id"), employeeId),
                    cb.isNull(assignment.get("endAt")));
            return cb.exists(sub);
        };
    }

    /** Data scope of a Sales: dealers currently assigned to the Sales owning this web account. */
    public static Specification<Dealer> assignedToSalesUser(Long userId) {
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<SalesAssignment> assignment = sub.from(SalesAssignment.class);
            sub.select(assignment.get("id")).where(
                    cb.equal(assignment.get("dealer"), root),
                    cb.equal(assignment.get("salesEmployee").get("user").get("id"), userId),
                    cb.isNull(assignment.get("endAt")));
            return cb.exists(sub);
        };
    }
}
