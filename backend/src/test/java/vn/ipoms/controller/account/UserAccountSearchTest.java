package vn.ipoms.controller.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserAccountSearchTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired EmployeeRepository employees;

    private User internalAccount(String username, String code, String fullName) {
        User user = users.save(User.builder().username(username).passwordHash("test").build());
        employees.saveAndFlush(Employee.builder().employeeCode(code).fullName(fullName)
                .department("SALES").user(user).build());
        return user;
    }

    @ParameterizedTest
    @ValueSource(strings = {"nv730", "aNh Kh", "A3-OPERATOR"})
    @WithMockUser(authorities = "ACCOUNT_MANAGE")
    void findsOnlyTheMatchingInternalAccountAndReturnsItsDepartment(String keyword) throws Exception {
        User match = internalAccount("a3-operator", "NV730", "Trần Anh Khoa");
        internalAccount("a3-finance", "NV820", "Lê Minh");

        mvc.perform(get("/api/v1/users").param("keyword", keyword))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(match.getId()))
                .andExpect(jsonPath("$.data.content[0].employeeDepartment").value("SALES"));
    }
}
