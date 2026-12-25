package vn.ipoms.controller.scope;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Dealer and branch data scope: a Head Office reads only its own dealer, credit status and branches (GBR-DE-04), a
 * Branch only its own branch, a Sales only the dealers currently assigned. Out of scope answers 404 (MSG-CM-24).
 */
class DealerDataScopeTest extends DataScopeFixture {

    @Test
    @DisplayName("Head Office: GET /dealers/{id} của mình 200, của đại lý khác 404")
    void headOfficeReadsItsOwnDealerOnly() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId()).with(user(headOfficeOfA())))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/dealers/" + dealerB.getId()).with(user(headOfficeOfA())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Head Office: credit-status của mình 200, của đại lý khác 404")
    void headOfficeReadsItsOwnCreditStatusOnly() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId() + "/credit-status").with(user(headOfficeOfA())))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/dealers/" + dealerB.getId() + "/credit-status").with(user(headOfficeOfA())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Branch: không mở được thông tin đại lý và công nợ (403)")
    void branchCannotOpenDealerOrCredit() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId()).with(user(branchA1Account())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId() + "/credit-status").with(user(branchA1Account())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sales: đại lý được giao 200, đại lý khác 404, đại lý đã hết phân công 404")
    void salesReadsAssignedDealersOnly() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId()).with(user(salesOfA())))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/dealers/" + dealerB.getId()).with(user(salesOfA())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId() + "/credit-status").with(user(salesWhoLeftA())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("/dealers/{id}/branches: Branch chỉ thấy chi nhánh mình, Head Office thấy mọi chi nhánh của mình")
    void branchOptionsFollowTheScope() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId() + "/branches").with(user(branchA1Account())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains(branchA1.getId().intValue())));
        mvc.perform(get("/api/v1/dealers/" + dealerA.getId() + "/branches").with(user(headOfficeOfA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id",
                        containsInAnyOrder(branchA1.getId().intValue(), branchA2.getId().intValue())));
    }

    @Test
    @DisplayName("/dealers/{id}/branches của đại lý khác: 404 cho Head Office, Branch và Sales không được giao")
    void branchOptionsOfAnotherDealerAreNotFound() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealerB.getId() + "/branches").with(user(headOfficeOfA())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/dealers/" + dealerB.getId() + "/branches").with(user(branchA1Account())))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/dealers/" + dealerB.getId() + "/branches").with(user(salesOfA())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("/branches: Head Office chỉ nhận chi nhánh của mình; Branch bị từ chối (403)")
    void branchListFollowsTheScope() throws Exception {
        mvc.perform(get("/api/v1/branches").with(user(headOfficeOfA())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2));
        mvc.perform(get("/api/v1/branches").with(user(branchA1Account())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("/branches/{id}: Head Office mở chi nhánh đại lý khác: 404")
    void branchOfAnotherDealerIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/branches/" + branchA2.getId()).with(user(headOfficeOfA())))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/branches/" + branchB1.getId()).with(user(headOfficeOfA())))
                .andExpect(status().isNotFound());
    }
}
