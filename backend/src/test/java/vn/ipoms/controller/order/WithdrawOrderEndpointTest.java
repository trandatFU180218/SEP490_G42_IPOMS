package vn.ipoms.controller.order;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** UC-DE-13 step 3.2: reason check and roles of POST /rx-orders/{id}/withdraw. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WithdrawOrderEndpointTest {
    @Autowired MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"reason\":null}", "{\"reason\":\"   \"}"})
    @DisplayName("UTC_ORD_005 [Abnormal]: Thiếu lý do trả 400 (MSG-CM-02)")
    void reasonIsRequired(String body) throws Exception {
        mvc.perform(post("/api/v1/rx-orders/1/withdraw").with(user("u").roles("DEALER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("reason"))
                .andExpect(jsonPath("$.errors[0].message").value("The reason field is required."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACCOUNTANT", "DIRECTOR", "LAB_LEADER", "QC", "WORKER", "ADMIN"})
    @DisplayName("UTC_ORD_006 [Abnormal]: Vai trò khác Dealer, Branch, Sales, CS bị từ chối 403 (CS: ReturnedWarrantyOrderTest)")
    void otherRolesAreForbidden(String role) throws Exception {
        mvc.perform(post("/api/v1/rx-orders/1/withdraw").with(user("u").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
    }
}
