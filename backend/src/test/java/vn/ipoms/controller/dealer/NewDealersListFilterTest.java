package vn.ipoms.controller.dealer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;
import vn.ipoms.entity.enums.UserAccountStatus;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.dealer.DealerRepository;

/**
 * UC-AC-14 step 2 (New Dealers): Rejected dealers are left out by the server through the statuses parameter, so
 * the page content, the total and the page count only count the dealers to verify.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NewDealersListFilterTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired DealerRepository dealers;

    private void dealer(String code, DealerStatus status) {
        User owner = users.saveAndFlush(User.builder().username("t-" + code).passwordHash("x")
                .status(UserAccountStatus.ACTIVE).build());
        dealers.saveAndFlush(Dealer.builder().dealerCode(code).codeStatus(DealerCodeStatus.TO_VERIFY).name("D " + code)
                .address("A").phone("09" + code.substring(3)).email(code + "@t.vn").contactPerson("C")
                .defaultDiscountPct(BigDecimal.ZERO).creditLimit(BigDecimal.valueOf(5_000_000)).status(status)
                .headOfficeUser(owner).createdBy(owner.getId()).build());
    }

    @Test
    @WithMockUser(authorities = {"ROLE_ACCOUNTANT", "DEALER_FINANCE_VIEW", "DEALER_FINANCE_MANAGE"})
    void rejectedDealersAreFilteredBeforePaging() throws Exception {
        dealer("TMP90001", DealerStatus.ACTIVE);
        dealer("TMP90002", DealerStatus.PENDING_APPROVAL);
        dealer("TMP90003", DealerStatus.REJECTED);

        mvc.perform(get("/api/v1/dealers").param("codeStatus", "TO_VERIFY")
                        .param("statuses", "PENDING_APPROVAL,ACTIVE,INACTIVE").param("sort", "createdAt")
                        .param("keyword", "TMP9000").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(1));
    }
}
