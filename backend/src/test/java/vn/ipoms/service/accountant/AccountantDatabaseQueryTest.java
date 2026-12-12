package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.account.UserRoleRepository;

/** Queries of the Accountant use cases run against the H2 schema built from the entities. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccountantDatabaseQueryTest {
    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    @Autowired UserRoleRepository userRoles;
    @Autowired EmployeeRepository employees;
    @Autowired vn.ipoms.repository.approval.CreditRequestRepository creditRequests;
    @Autowired vn.ipoms.repository.finance.PaymentRequestRepository paymentRequests;

    private Employee sales(Role role, String code, UserAccountStatus status, LocalDateTime deletedAt) {
        User account = users.saveAndFlush(User.builder().username("t-" + code).passwordHash("x")
                .status(status).deletedAt(deletedAt).build());
        userRoles.saveAndFlush(UserRole.builder().id(new UserRoleId(account.getId(), role.getId()))
                .user(account).role(role).build());
        return employees.saveAndFlush(Employee.builder().employeeCode(code).fullName(code)
                .department("SALES").user(account).build());
    }

    /** UC-AC-04: only a Sales whose login account is active and not deleted can be chosen as Sales in charge. */
    @Test
    void lockedOrDeletedAccountIsNotAnActiveSales() {
        Role role = roles.findAll().stream().filter(r -> "SALES".equals(r.getCode())).findFirst()
                .orElseGet(() -> roles.saveAndFlush(Role.builder().code("SALES").name("Sales").build()));
        Employee active = sales(role, "NV801", UserAccountStatus.ACTIVE, null);
        Employee locked = sales(role, "NV802", UserAccountStatus.LOCKED, null);
        Employee deleted = sales(role, "NV803", UserAccountStatus.ACTIVE, LocalDateTime.of(2026, 12, 1, 8, 0));

        assertThat(employees.isActiveSales(active.getId())).isTrue();
        assertThat(employees.isActiveSales(locked.getId())).isFalse();
        assertThat(employees.isActiveSales(deleted.getId())).isFalse();
    }

    /** UC-AC-05: the Sales and keyword filters run on the database (outer join on the held order). */
    @Test
    void creditRequestSalesFilterRunsOnTheDatabase() {
        var filter = new vn.ipoms.dto.request.approval.CreditRequestFilter();
        filter.setSalesEmployeeId(1L);
        filter.setKeyword("RX");

        assertThat(creditRequests.findAll(vn.ipoms.repository.approval.CreditRequestSpecification.from(filter),
                org.springframework.data.domain.PageRequest.of(0, 20))).isEmpty();
    }

    /** UC-AC-08: the Sales filter (evidence submitter) runs on the database. */
    @Test
    void paymentSalesFilterRunsOnTheDatabase() {
        var filter = new vn.ipoms.dto.request.finance.PaymentRequestFilter();
        filter.setSalesEmployeeId(1L);

        assertThat(paymentRequests.findAll(vn.ipoms.repository.finance.PaymentRequestSpecification.from(filter, false),
                org.springframework.data.domain.PageRequest.of(0, 20))).isEmpty();
    }

    /** UC-AC-05 / UC-AC-08: every sortable column of the two lists sorts on the database. */
    @Test
    void sortableColumnsRunOnTheDatabase() {
        for (String property : List.of("requestCode", "requestType", "dealer.name", "requestedAt", "status")) {
            assertThat(creditRequests.findAll(vn.ipoms.repository.approval.CreditRequestSpecification.from(
                    new vn.ipoms.dto.request.approval.CreditRequestFilter()), org.springframework.data.domain.PageRequest.of(0, 20,
                    org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, property)))).isEmpty();
        }
        for (String property : List.of("requestCode", "dealer.name", "requestAmount", "transferContent",
                "evidenceSubmittedAt", "status", "createdAt")) {
            assertThat(paymentRequests.findAll(vn.ipoms.repository.finance.PaymentRequestSpecification.from(
                    new vn.ipoms.dto.request.finance.PaymentRequestFilter(), false), org.springframework.data.domain.PageRequest.of(0, 20,
                    org.springframework.data.domain.Sort.by(property)))).isEmpty();
        }
    }
}
