package vn.ipoms.repository.dealer;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.enums.ActiveStatus;

public final class BranchSpecification {

    private BranchSpecification() {
    }

    public static Specification<Branch> forDealer(Long dealerId) {
        return (root, query, cb) -> cb.equal(root.get("dealer").get("id"), dealerId);
    }

    public static Specification<Branch> keyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }

        String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        String pattern = "%" + escaped + "%";

        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("branchCode")), pattern, '!'),
                cb.like(cb.lower(root.get("name")), pattern, '!'));
    }

    public static Specification<Branch> status(ActiveStatus status) {
        return status == null ? null
                : (root, query, cb) -> cb.equal(root.get("status"), status);
    }
}
