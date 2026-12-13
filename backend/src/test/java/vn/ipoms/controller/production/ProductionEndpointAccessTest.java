package vn.ipoms.controller.production;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Roles of /production-jobs, /coating-batches and /process-logs. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductionEndpointAccessTest {
    @Autowired MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"/production-jobs", "/production-jobs/stages", "/production-jobs/1",
            "/coating-batches", "/coating-batches/1/executions", "/process-logs"})
    void rolesOutsideTheFactoryAreRefused(String path) throws Exception {
        for (String role : new String[] {"DEALER", "BRANCH", "SALES", "ACCOUNTANT"}) {
            mvc.perform(get("/api/v1" + path).with(user("u").roles(role))).andExpect(status().isForbidden());
        }
    }

    /** The default sort of /production-jobs must be a field of the entity, or the list answers an error. */
    @ParameterizedTest
    @CsvSource({"/production-jobs,LAB_LEADER", "/production-jobs,WORKER", "/production-jobs,QC",
            "/coating-batches,WORKER", "/coating-batches,LAB_LEADER",
            "/process-logs,WORKER", "/process-logs,QC", "/process-logs,LAB_LEADER"})
    void factoryRolesReadTheLists(String path, String role) throws Exception {
        mvc.perform(get("/api/v1" + path).with(user("u").roles(role))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({"/production-jobs,'{\"orderItemId\":1,\"jobNo\":\"J1\"}'", "/production-jobs/1/remake,'{\"jobNo\":\"J1\"}'"})
    void onlyTheLabLeaderCreatesJobs(String path, String body) throws Exception {
        for (String role : new String[] {"WORKER", "QC", "SALES"}) {
            mvc.perform(post("/api/v1" + path).with(user("u").roles(role))
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        }
    }
}
