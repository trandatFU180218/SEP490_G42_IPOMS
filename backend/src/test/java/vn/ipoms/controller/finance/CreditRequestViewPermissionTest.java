package vn.ipoms.controller.finance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Permission Matrix "Credit request | View": GET /credit-requests needs CREDIT_REQUEST_VIEW (Sales, Accountant,
 * Director, seeded by init-db 18). A Dealer Head Office account keeps DEALER_COMMERCIAL_VIEW (UC-DE-05) but is refused.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CreditRequestViewPermissionTest {
    @Autowired MockMvc mvc;

    @Test
    @WithMockUser(authorities = {"ROLE_DEALER", "DEALER_COMMERCIAL_VIEW", "DEALER_FINANCE_VIEW", "PAYMENT_VIEW"})
    void dealerAccountIsRefused() throws Exception {
        mvc.perform(get("/api/v1/credit-requests")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/credit-requests/1")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"ROLE_ACCOUNTANT", "CREDIT_REQUEST_VIEW", "CREDIT_REQUEST_REVIEW"})
    void accountantListsEveryRequest() throws Exception {
        mvc.perform(get("/api/v1/credit-requests")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = {"ROLE_DIRECTOR", "CREDIT_REQUEST_VIEW", "CREDIT_REQUEST_REVIEW"})
    void directorListsEveryRequest() throws Exception {
        mvc.perform(get("/api/v1/credit-requests")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(authorities = {"ROLE_ACCOUNTANT", "CREDIT_REQUEST_REVIEW"})
    void reviewWithoutViewIsRefused() throws Exception {
        mvc.perform(get("/api/v1/credit-requests")).andExpect(status().isForbidden());
    }
}
