package vn.ipoms.controller.account;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.SystemParameter;
import vn.ipoms.entity.enums.ParameterValueType;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.SystemParameterRepository;
import vn.ipoms.security.UserPrincipal;

/** UC-SA-13 step 2: each parameter shows who changed it last (username, not only the id). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SystemParameterUpdatedByTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired SystemParameterRepository parameters;

    private SystemParameter parameter(String key) {
        return parameters.saveAndFlush(SystemParameter.builder().paramKey(key).paramValue("old")
                .valueType(ParameterValueType.STRING).build());
    }

    /** A signed-in account with {@code authority}: the actor recorded on the change. */
    private static RequestPostProcessor signedIn(User account, String authority) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(authority));
        UserPrincipal principal = UserPrincipal.builder().id(account.getId()).username(account.getUsername())
                .enabled(true).authorities(authorities).build();
        return authentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    @Test
    @WithMockUser(authorities = "SYSTEM_PARAMETER_MANAGE")
    void updateReturnsTheEditorUsernameAndTheListShowsIt() throws Exception {
        User editor = users.saveAndFlush(User.builder().username("t-param-editor").passwordHash("test").build());
        SystemParameter changed = parameter("T_PARAM_CHANGED");

        mvc.perform(put("/api/v1/system-parameters/{key}", changed.getParamKey())
                        .with(signedIn(editor, "SYSTEM_PARAMETER_MANAGE")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"new\",\"version\":" + changed.getVersion() + ",\"reason\":\"test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updatedBy").value(editor.getId()))
                .andExpect(jsonPath("$.data.updatedByUser.id").value(editor.getId()))
                .andExpect(jsonPath("$.data.updatedByUser.username").value("t-param-editor"));

        mvc.perform(get("/api/v1/system-parameters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.key == 'T_PARAM_CHANGED')].updatedByUser.username")
                        .value(contains("t-param-editor")));
    }

    @Test
    @WithMockUser
    void neverChangedParameterHasNoEditor() throws Exception {
        parameter("T_PARAM_UNTOUCHED");

        mvc.perform(get("/api/v1/system-parameters/{key}", "T_PARAM_UNTOUCHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updatedBy").doesNotExist())
                .andExpect(jsonPath("$.data.updatedByUser").doesNotExist());
    }
}
