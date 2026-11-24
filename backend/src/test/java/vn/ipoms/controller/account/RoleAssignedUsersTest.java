package vn.ipoms.controller.account;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleAssignedUsersTest {
    @Autowired MockMvc mvc;
    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    @Autowired UserRoleRepository userRoles;
    @Autowired EmployeeRepository employees;
    @Autowired EntityManager em;

    private Role role(String code) {
        return roles.saveAndFlush(Role.builder().code(code).name(code + " name").build());
    }

    private User user(String username, UserAccountStatus status) {
        return users.saveAndFlush(User.builder().username(username).passwordHash("test").status(status).build());
    }

    private void assign(User user, Role role) {
        userRoles.saveAndFlush(UserRole.builder().id(new UserRoleId(user.getId(), role.getId()))
                .user(user).role(role).build());
    }

    @Test
    @WithMockUser(authorities = "ROLE_MANAGE")
    void countsEveryAssignedAccountIncludingInactiveAndZeroForUnusedRole() throws Exception {
        Role used = role("T_COUNT_USED");
        Role empty = role("T_COUNT_EMPTY");
        assign(user("t-count-active", UserAccountStatus.ACTIVE), used);
        assign(user("t-count-inactive", UserAccountStatus.INACTIVE), used);
        em.clear();

        mvc.perform(get("/api/v1/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == %d)].assignedUsers", used.getId()).value(contains(2)))
                .andExpect(jsonPath("$.data[?(@.id == %d)].assignedUsers", empty.getId()).value(contains(0)));
    }

    @Test
    @WithMockUser(authorities = "ACCOUNT_MANAGE")
    void rolesNestedInUserResponseLeaveAssignedUsersNull() throws Exception {
        Role role = role("T_COUNT_NESTED");
        User account = user("t-count-nested", UserAccountStatus.ACTIVE);
        employees.saveAndFlush(Employee.builder().employeeCode("NV991").fullName("Nested Role")
                .department("SALES").user(account).build());
        assign(account, role);
        em.clear();

        mvc.perform(get("/api/v1/users/{id}", account.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roles[0].id").value(role.getId()))
                .andExpect(jsonPath("$.data.roles[0].assignedUsers").value(nullValue()));
    }
}
