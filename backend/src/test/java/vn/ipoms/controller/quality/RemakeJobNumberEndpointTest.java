package vn.ipoms.controller.quality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.security.UserPrincipal;

/** POST /defect-reports/{id}/disposition with REMAKE and no JOB number: 400 from the real service, nothing written. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RemakeJobNumberEndpointTest {

    @Autowired MockMvc mvc;
    @Autowired ProductionJobRepository productionJobRepository;
    @Autowired LabDispositionRepository labDispositionRepository;

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"decision\":\"REMAKE\",\"blankId\":1}",
            "{\"decision\":\"REMAKE\",\"blankId\":1,\"jobNumber\":\"\"}",
            "{\"decision\":\"NEW_BLANK\",\"blankId\":1,\"jobNumber\":\"   \"}"})
    @DisplayName("UTC_QC_015 [Abnormal]: Quyết định Remake không có số JOB trả 400 VALIDATION_FAILED, không tạo JOB")
    void remakeWithoutJobNumberIs400(String body) throws Exception {
        long jobsBefore = productionJobRepository.count();
        long decisionsBefore = labDispositionRepository.count();

        mvc.perform(post("/api/v1/defect-reports/1/disposition").with(labLeader())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("jobNumber"));

        assertThat(productionJobRepository.count()).isEqualTo(jobsBefore);
        assertThat(labDispositionRepository.count()).isEqualTo(decisionsBefore);
    }

    private static RequestPostProcessor labLeader() {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_LAB_LEADER"));
        UserPrincipal principal = UserPrincipal.builder().id(43L).username("lab-leader")
                .enabled(true).authorities(authorities).build();
        return authentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }
}
