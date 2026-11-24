package vn.ipoms.repository.account;

import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.UserAccountStatus;

import java.util.Locale;

public final class UserSpecification {

    private UserSpecification() {
    }

    public static Specification<User> keyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> {
            var linkedEmployee = query.subquery(Long.class);
            var employee = linkedEmployee.from(Employee.class);
            linkedEmployee.select(employee.get("id")).where(
                    cb.equal(employee.get("user").get("id"), root.get("id")),
                    cb.or(cb.like(cb.lower(employee.get("employeeCode")), pattern),
                            cb.like(cb.lower(employee.get("fullName")), pattern)));
            return cb.or(cb.like(cb.lower(root.get("username")), pattern),
                    cb.like(cb.lower(root.get("email")), pattern),
                    cb.like(root.get("phone"), pattern),
                    cb.exists(linkedEmployee));
        };
    }

    public static Specification<User> status(UserAccountStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<User> role(Long roleId) {
        if (roleId == null) {
            return null;
        }
        return (root, query, cb) -> {
            query.distinct(true);
            return cb.equal(root.join("userRoles", JoinType.INNER).get("role").get("id"), roleId);
        };
    }

    public static Specification<User> notDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    /** SA-02 manages internal employee accounts only; dealer/branch accounts are out of scope. */
    public static Specification<User> internalEmployeeOnly() {
        return (root, query, cb) -> {
            var employee = query.subquery(Long.class);
            var employeeRoot = employee.from(Employee.class);
            employee.select(employeeRoot.get("id"))
                    .where(cb.equal(employeeRoot.get("user").get("id"), root.get("id")));
            return cb.exists(employee);
        };
    }
}
