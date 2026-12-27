package vn.ipoms.controller.order;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import vn.ipoms.security.UserPrincipal;

/**
 * GBR-CM-08 / CM-25: Dealer and Branch accounts see retail prices only, never the discount or the order total.
 * GBR-DE-04: a Branch account sees no credit terms. Sales, Accountant and Director keep prices and the discount.
 */
class DealerAccountPriceViewTest extends RoleDataFixture {

    // ----- GET /rx-orders/{id}: prices by role -----

    @Test
    @DisplayName("Head Office: chi tiết đơn chỉ có giá lẻ, không có % chiết khấu hay tổng sau chiết khấu")
    void headOfficeDetailHasRetailOnly() throws Exception {
        detail(headOffice())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.retailTotal").value(1000000))
                .andExpect(absent("$.data.discountPercent"))
                .andExpect(absent("$.data.discountInput"))
                .andExpect(absent("$.data.netAmount"))
                .andExpect(absent("$.data.total"));
    }

    @Test
    @DisplayName("Branch: chi tiết đơn chỉ có giá lẻ, không có % chiết khấu hay tổng sau chiết khấu")
    void branchDetailHasRetailOnly() throws Exception {
        detail(branchAccount())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.retailTotal").value(1000000))
                .andExpect(absent("$.data.discountPercent"))
                .andExpect(absent("$.data.discountInput"))
                .andExpect(absent("$.data.netAmount"))
                .andExpect(absent("$.data.total"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SALES", "ACCOUNTANT", "DIRECTOR"})
    @DisplayName("Sales / Kế toán / Giám đốc vẫn thấy % chiết khấu, tổng đơn và đại lý")
    void financeRolesKeepPricesAndParties(String role) throws Exception {
        UserPrincipal principal = "SALES".equals(role)
                ? principal(salesUser.getId(), null, null, "SALES")
                : staff(role);
        detail(principal)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.discountPercent").value(12))
                .andExpect(jsonPath("$.data.total").value(880000))
                .andExpect(jsonPath("$.data.dealerName").value("Dai ly 801"))
                .andExpect(jsonPath("$.data.branchName").value("Chi nhanh Cau Giay"));
    }

    @Test
    @DisplayName("Danh sách đơn của đại lý: giá lẻ, không có tổng sau chiết khấu (đã đúng, giữ nguyên)")
    void dealerListHasRetailOnly() throws Exception {
        mvc.perform(get("/api/v1/rx-orders").with(user(headOffice())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].retailTotal").value(1000000))
                .andExpect(absent("$.data.content[0].total"));
    }
    // ----- GET /dealers/me, /dealers/{id} -----

    @Test
    @DisplayName("Branch: /dealers/me không có hạn mức, hạn thanh toán, % chiết khấu")
    void branchMyDealerHasNoCreditTermsOrDiscount() throws Exception {
        mvc.perform(get("/api/v1/dealers/me").with(user(branchAccount())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dealerCode").value("80001"))
                .andExpect(absent("$.data.creditLimit"))
                .andExpect(absent("$.data.paymentTermDays"))
                .andExpect(absent("$.data.defaultDiscountPct"));
    }

    @Test
    @DisplayName("Head Office: /dealers/me có hạn mức, không có % chiết khấu")
    void headOfficeMyDealerHasCreditButNoDiscount() throws Exception {
        mvc.perform(get("/api/v1/dealers/me").with(user(headOffice())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditLimit").value(50000000))
                .andExpect(jsonPath("$.data.paymentTermDays").value(30))
                .andExpect(absent("$.data.defaultDiscountPct"));
    }

    @Test
    @DisplayName("Head Office: /dealers/{id} của chính mình không có % chiết khấu")
    void headOfficeDealerDetailHasNoDiscount() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealer.getId()).with(user(headOffice())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creditLimit").value(50000000))
                .andExpect(absent("$.data.defaultDiscountPct"));
    }

    @Test
    @DisplayName("Sales được giao: /dealers/{id} vẫn có % chiết khấu để điền sẵn form đơn")
    void salesDealerDetailKeepsDiscount() throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealer.getId())
                        .with(user(principal(salesUser.getId(), null, null, "SALES", "DEALER_COMMERCIAL_VIEW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultDiscountPct").value(12))
                .andExpect(jsonPath("$.data.creditLimit").value(50000000));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACCOUNTANT", "DIRECTOR"})
    @DisplayName("Kế toán / Giám đốc: /dealers/{id} vẫn có % chiết khấu và hạn mức")
    void financeDealerDetailKeepsEverything(String role) throws Exception {
        mvc.perform(get("/api/v1/dealers/" + dealer.getId())
                        .with(user(principal(1L, null, null, role, "DEALER_COMMERCIAL_VIEW", "DEALER_FINANCE_VIEW"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultDiscountPct").value(12))
                .andExpect(jsonPath("$.data.creditLimit").value(50000000));
    }
}
