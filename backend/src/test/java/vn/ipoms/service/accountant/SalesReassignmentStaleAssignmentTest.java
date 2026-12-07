package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import vn.ipoms.dto.request.dealer.ReassignSalesRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.Role;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.account.UserRole;
import vn.ipoms.entity.account.UserRoleId;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.dealer.SalesAssignment;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.RoleRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.account.UserRoleRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.dealer.SalesAssignmentRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.dealer.DealerService;

/**
 * UC-AC-04: the reassignment names the Sales assignment that was current when the form opened. A second request built
 * on the same assignment is refused with STALE_DATA (MSG-AC-09) and saves nothing, even when the same account sends both.
 * Both requests carry the dealer's current version, so only the outdated assignment id can refuse the second one.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SalesReassignmentStaleAssignmentTest {
    @Autowired DealerService dealerService;
    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    @Autowired UserRoleRepository userRoles;
    @Autowired EmployeeRepository employees;
    @Autowired DealerRepository dealers;
    @Autowired SalesAssignmentRepository assignments;

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    private User user(String name) {
        return users.saveAndFlush(User.builder().username(name).passwordHash("x").status(UserAccountStatus.ACTIVE).build());
    }

    private Employee sales(Role role, String code) {
        User account = user("t-" + code);
        userRoles.saveAndFlush(UserRole.builder().id(new UserRoleId(account.getId(), role.getId()))
                .user(account).role(role).build());
        return employees.saveAndFlush(Employee.builder().employeeCode(code).fullName(code)
                .department("SALES").user(account).build());
    }

    private static ReassignSalesRequest request(Employee to, Long currentAssignmentId, Integer version) {
        var request = new ReassignSalesRequest();
        request.setSalesEmployeeId(to.getId());
        request.setReason("Region change");
        request.setVersion(version);
        request.setCurrentAssignmentId(currentAssignmentId);
        return request;
    }

    @Test
    void secondReassignmentOnTheSameAssignmentIsRefused() {
        Role role = roles.findAll().stream().filter(r -> "SALES".equals(r.getCode())).findFirst()
                .orElseGet(() -> roles.saveAndFlush(Role.builder().code("SALES").name("Sales").build()));
        Employee salesA = sales(role, "NV701");
        Employee salesB = sales(role, "NV702");
        Employee salesC = sales(role, "NV703");
        User accountant = user("t-acc-701");
        User owner = user("t-owner-701");
        Dealer dealer = dealers.saveAndFlush(Dealer.builder().dealerCode("70001").codeStatus(DealerCodeStatus.VERIFIED)
                .name("D 701").address("A").phone("0970000701").email("d701@t.vn").contactPerson("C")
                .defaultDiscountPct(BigDecimal.ZERO).creditLimit(BigDecimal.valueOf(5_000_000))
                .status(DealerStatus.ACTIVE).headOfficeUser(owner).createdBy(owner.getId())
                .updatedBy(accountant.getId()).build());
        SalesAssignment opened = assignments.saveAndFlush(SalesAssignment.builder().dealer(dealer).salesEmployee(salesA)
                .startAt(LocalDateTime.of(2026, 11, 1, 8, 0)).build());

        var authorities = List.of(new SimpleGrantedAuthority("ROLE_ACCOUNTANT"),
                new SimpleGrantedAuthority("DEALER_FINANCE_MANAGE"));
        var principal = UserPrincipal.builder().id(accountant.getId()).username(accountant.getUsername())
                .authorities(authorities).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
        Integer versionBefore = dealer.getVersion();

        dealerService.reassignSales(dealer.getId(), request(salesB, opened.getId(), versionBefore));
        Integer versionAfter = dealers.findById(dealer.getId()).orElseThrow().getVersion();

        // The same account changed nothing on the dealer row itself: the version does not tell the two requests apart.
        assertThat(versionAfter).isEqualTo(versionBefore);
        assertThatThrownBy(() -> dealerService.reassignSales(dealer.getId(), request(salesC, opened.getId(), versionAfter)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode()).isEqualTo(ErrorCode.STALE_DATA);
        assertThat(assignments.findFirstByDealerIdAndEndAtIsNull(dealer.getId()))
                .get().extracting(sa -> sa.getSalesEmployee().getId()).isEqualTo(salesB.getId());
        assertThat(assignments.findHistoryByDealerId(dealer.getId())).hasSize(2);
    }
}
