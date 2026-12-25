package vn.ipoms.controller.scope;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Payment request scope (GBR-DE-04, UC-AC-09): a Head Office sees the requests of its own dealer, a Sales those of the
 * dealers currently assigned, a Branch account none (no PAYMENT_VIEW). Out of scope answers 404 (MSG-CM-24).
 */
class PaymentDataScopeTest extends DataScopeFixture {

    @Test
    @DisplayName("Head Office: danh sách chỉ có yêu cầu của đại lý mình")
    void headOfficeListsItsOwnRequests() throws Exception {
        mvc.perform(get("/api/v1/payment-requests").with(user(headOfficeOfA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].requestCode", contains("PR-70001")));
    }

    @Test
    @DisplayName("Head Office: chi tiết của mình 200, của đại lý khác 404")
    void headOfficeOpensItsOwnRequestOnly() throws Exception {
        mvc.perform(get("/api/v1/payment-requests/" + paymentA.getId()).with(user(headOfficeOfA())))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/payment-requests/" + paymentB.getId()).with(user(headOfficeOfA())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Branch: danh sách và chi tiết thanh toán bị từ chối (403)")
    void branchCannotSeePayments() throws Exception {
        mvc.perform(get("/api/v1/payment-requests").with(user(branchA1Account())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/payment-requests/" + paymentA.getId()).with(user(branchA1Account())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sales: chỉ yêu cầu của đại lý đang được giao; đại lý khác 404")
    void salesSeesAssignedDealersOnly() throws Exception {
        mvc.perform(get("/api/v1/payment-requests").with(user(salesOfA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].requestCode", contains("PR-70001")));
        mvc.perform(get("/api/v1/payment-requests/" + paymentB.getId()).with(user(salesOfA())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/payment-requests/" + paymentA.getId()).with(user(salesWhoLeftA())))
                .andExpect(status().isNotFound());
    }
}
