package vn.ipoms.controller.production;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.production.JobOperationService;
import vn.ipoms.service.production.LabOrderService;

/** Over HTTP: no token is a 401, and a signed-in account is the one passed on as the person doing the action. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobActorEndpointTest {

    @Autowired MockMvc mvc;
    @MockBean JobOperationService jobOperationService;
    @MockBean LabOrderService labOrderService;

    @Test
    void startingAJobWithoutATokenIs401() throws Exception {
        mvc.perform(post("/api/v1/jobs/1/start")).andExpect(status().isUnauthorized());

        verifyNoInteractions(jobOperationService);
    }

    @Test
    void savingTheProductionSetupWithoutATokenIs401() throws Exception {
        mvc.perform(put("/api/v1/rx-orders/1/production-setup")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(labOrderService);
    }

    @Test
    void theSignedInWorkerIsTheOneWhoStartsTheJob() throws Exception {
        mvc.perform(post("/api/v1/jobs/1/start").with(signedIn(42L, "WORKER"))).andExpect(status().isOk());

        verify(jobOperationService).startJob(1L, 42L);
    }

    @Test
    void theSignedInLabLeaderIsTheOneWhoSavesTheProductionSetup() throws Exception {
        mvc.perform(put("/api/v1/rx-orders/1/production-setup").with(signedIn(43L, "LAB_LEADER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());

        verify(labOrderService).saveProductionSetup(eq(1L), any(), eq(43L));
    }

    private static RequestPostProcessor signedIn(Long userId, String role) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        UserPrincipal principal = UserPrincipal.builder().id(userId).username("user-" + userId)
                .enabled(true).authorities(authorities).build();
        return authentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
