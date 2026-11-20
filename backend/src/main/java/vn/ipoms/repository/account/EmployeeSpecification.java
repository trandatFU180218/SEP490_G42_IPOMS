package vn.ipoms.repository.account;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;
import vn.ipoms.dto.request.account.EmployeeFilter;
import vn.ipoms.entity.account.Employee;

public final class EmployeeSpecification {
    private EmployeeSpecification() { }

    public static Specification<Employee> from(EmployeeFilter filter) {
        return (root, query, cb) -> {
            var result = cb.conjunction();
            if (StringUtils.hasText(filter.getKeyword())) {
                String pattern = "%" + filter.getKeyword().trim().toLowerCase(Locale.ROOT) + "%";
                result = cb.and(result, cb.or(cb.like(cb.lower(root.get("employeeCode")), pattern),
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("phone")), pattern)));
            }
            if (StringUtils.hasText(filter.getDepartment())) {
                result = cb.and(result, cb.equal(cb.lower(root.get("department")),
                        filter.getDepartment().trim().toLowerCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(filter.getPosition())) {
                result = cb.and(result, cb.equal(cb.lower(root.get("position")),
                        filter.getPosition().trim().toLowerCase(Locale.ROOT)));
            }
            if (filter.getStatus() != null) result = cb.and(result, cb.equal(root.get("status"), filter.getStatus()));
            if (StringUtils.hasText(filter.getRole())) {
                var role = root.join("user").join("userRoles").join("role");
                result = cb.and(result, cb.or(cb.equal(role.get("code"), filter.getRole().toUpperCase(Locale.ROOT)),
                        cb.equal(role.get("baseRole").get("code"), filter.getRole().toUpperCase(Locale.ROOT))));
                query.distinct(true);
            }
            return result;
        };
    }
}
