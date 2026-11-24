package vn.ipoms.controller.account;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmployeeControllerTest {
    private static final String EMPLOYEES = "/api/v1/employees";
    @Autowired MockMvc mvc;
    @Autowired EmployeeRepository employees;
    @Autowired UserRepository users;

    private User account(String username, LocalDateTime deletedAt) {
        return users.save(User.builder().username(username).passwordHash("test")
                .status(UserAccountStatus.LOCKED).deletedAt(deletedAt).build());
    }

    private Employee employee(String code, User user) {
        return employees.saveAndFlush(Employee.builder().employeeCode(code).fullName(code)
                .department("SALES").user(user).build());
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE_MANAGE")
    void adminReadsLinkedAccountOnDetailAndList() throws Exception {
        User user = account("a2-linked", null);
        Employee row = employee("A2-LINK", user);
        mvc.perform(get(EMPLOYEES + "/{id}", row.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.linkedUser", aMapWithSize(3)))
                .andExpect(jsonPath("$.data.linkedUser.id").value(user.getId()))
                .andExpect(jsonPath("$.data.linkedUser.username").value("a2-linked"))
                .andExpect(jsonPath("$.data.linkedUser.status").value("LOCKED"));
        mvc.perform(get(EMPLOYEES).param("keyword", row.getEmployeeCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].linkedUser.id").value(user.getId()));
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE_MANAGE")
    void missingEmployeeReturnsNotFound() throws Exception {
        mvc.perform(get(EMPLOYEES + "/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = "DEALER_FINANCE_MANAGE")
    void accountantCanListEmployeesWithoutTheirAccountsButCannotReadDetail() throws Exception {
        Employee row = employee("A2-SALES", account("a2-sales", null));
        mvc.perform(get(EMPLOYEES + "/{id}", row.getId())).andExpect(status().isForbidden());
        mvc.perform(get(EMPLOYEES).param("keyword", row.getEmployeeCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(row.getId()))
                .andExpect(jsonPath("$.data.content[0].linkedUser").hasJsonPath())
                .andExpect(jsonPath("$.data.content[0].linkedUser").value(nullValue()));
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE_MANAGE")
    void softDeletedAccountIsHiddenOnDetailAndList() throws Exception {
        Employee row = employee("A2-DELETED", account("a2-deleted", LocalDateTime.now()));
        mvc.perform(get(EMPLOYEES + "/{id}", row.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.linkedUser").value(nullValue()));
        mvc.perform(get(EMPLOYEES).param("keyword", row.getEmployeeCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].linkedUser").value(nullValue()));
    }

    @Test
    @WithMockUser(authorities = "EMPLOYEE_MANAGE")
    void writeResponsesIncludeTheCurrentLink() throws Exception {
        String body = """
                {"employeeCode":"%s","fullName":"Employee","department":"SALES","status":"ACTIVE","version":0}
                """;
        mvc.perform(post(EMPLOYEES).contentType(MediaType.APPLICATION_JSON).content(body.formatted("A2-NEW")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.linkedUser").hasJsonPath())
                .andExpect(jsonPath("$.data.linkedUser").value(nullValue()));
        User user = account("a2-update", null);
        Employee row = employee("A2-UPDATE", user);
        mvc.perform(put(EMPLOYEES + "/{id}", row.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(row.getEmployeeCode())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.linkedUser.id").value(user.getId()));
    }
}
