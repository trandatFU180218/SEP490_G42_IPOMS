package vn.ipoms;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.ipoms.audit.PaymentCancellationAudit;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.PaymentRequestStatus;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.dealer.DealerRepository;
import vn.ipoms.repository.finance.PaymentRequestRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IpomsApplicationTests {

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;
    @Autowired
    private MockMvc mvc;

    @Test
    void customerServiceCanReadLookupButNotManageEmployees() throws Exception {
        var cs = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user("cs").roles("CS");
        var get = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/employees/lookup");
        mvc.perform(get.with(cs))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/employees").with(cs))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isForbidden());
    }

    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private PaymentCancellationAudit paymentCancellationAudit;
    @Autowired
    private PaymentRequestRepository paymentRequestRepository;
    @Autowired
    private DealerRepository dealerRepository;
    @Autowired
    private UserRepository userRepository;

    @Test
    void readsCancellationReasonAfterCommit() {
        var transaction = new TransactionTemplate(transactionManager);
        Long id = transaction.execute(status -> {
            var user = userRepository.save(User.builder().username("test-cancel-dealer")
                    .passwordHash("unused-in-test").build());
            var dealer = dealerRepository.save(Dealer.builder().dealerCode("TESTCANCEL")
                    .name("Cancellation test").address("Test address").phone("0900000000")
                    .email("cancel-test@example.invalid").contactPerson("Test")
                    .headOfficeUser(user).build());
            return paymentRequestRepository.save(PaymentRequest.builder().dealer(dealer)
                    .requestCode("PR-2611-9999").transferContent("PR26119999 TESTCANCEL")
                    .requestAmount(BigDecimal.TEN).debtAtCreation(BigDecimal.TEN)
                    .createdBy(user.getId()).build()).getId();
        });

        transaction.executeWithoutResult(status -> {
            var request = paymentRequestRepository.findByIdForUpdate(id).orElseThrow();
            request.setStatus(PaymentRequestStatus.CANCELLED);
            request.setCancelledAt(LocalDateTime.of(2026, 11, 22, 12, 0));
            paymentCancellationAudit.record("Incorrect payment amount");
        });

        var cancellation = transaction.execute(status -> paymentCancellationAudit.find(id));
        assertThat(cancellation).isPresent();
        assertThat(cancellation.orElseThrow().reason()).isEqualTo("Incorrect payment amount");
    }

    @Test
    void contextLoads() {
        // Verifies Spring application context loads without errors
    }

    @Test
    void sectionCApiSurfaceIsRegisteredAfterDevelopMerge() {
        Set<String> routes = handlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(mapping -> mapping.getPatternValues().stream()
                        .flatMap(path -> mapping.getMethodsCondition().getMethods().stream()
                                .map(method -> method.name() + " " + path)))
                .collect(Collectors.toSet());

        assertThat(routes).contains(
                // System Admin
                "GET /api/v1/roles", "POST /api/v1/roles", "PUT /api/v1/roles/{id}",
                "DELETE /api/v1/roles/{id}", "GET /api/v1/permissions",
                "GET /api/v1/users", "POST /api/v1/users", "PUT /api/v1/users/{id}",
                "PUT /api/v1/users/{id}/roles", "POST /api/v1/users/{id}/activate",
                "POST /api/v1/users/{id}/deactivate", "POST /api/v1/users/{id}/reset-password",
                "POST /api/v1/users/{id}/reset-pin", "GET /api/v1/employees",
                "GET /api/v1/employees/lookup", "POST /api/v1/auth/change-password", "POST /api/v1/auth/logout",
                "POST /api/v1/employees", "PUT /api/v1/employees/{id}",
                "GET /api/v1/system-parameters", "PUT /api/v1/system-parameters/{key}",
                "GET /api/v1/price-lists", "POST /api/v1/price-lists",
                "PUT /api/v1/price-lists/{id}", "POST /api/v1/price-lists/{id}/publish",
                "GET /api/v1/technical-limits", "POST /api/v1/technical-limits",
                "PUT /api/v1/technical-limits/{id}", "DELETE /api/v1/technical-limits/{id}",
                "GET /api/v1/catalog/blank-imports", "GET /api/v1/catalog/blank-imports/{id}",
                "POST /api/v1/catalog/blank-imports",
                "GET /api/v1/catalog/production-stages", "POST /api/v1/production-stages/{id}/steps",
                "GET /api/v1/catalog/defect-groups", "GET /api/v1/catalog/defect-codes",
                // Accountant
                "GET /api/v1/dealers", "GET /api/v1/dealers/{id}",
                "GET /api/v1/dealers/{id}/credit-status", "PUT /api/v1/dealers/{id}/credit-terms",
                "POST /api/v1/dealers/{id}/sales-assignment", "PUT /api/v1/dealers/{id}/verify-code",
                "GET /api/v1/credit-requests", "GET /api/v1/credit-requests/{id}",
                "POST /api/v1/credit-requests/{id}/approve", "POST /api/v1/credit-requests/{id}/reject",
                "GET /api/v1/payment-requests", "GET /api/v1/payment-requests/{id}",
                "GET /api/v1/payment-requests/{id}/allocation-preview",
                "POST /api/v1/payment-requests/{id}/confirm", "POST /api/v1/payment-requests/{id}/reject",
                "GET /api/v1/payment-requests/export", "GET /api/v1/reports/production-statistics",
                "GET /api/v1/reports/production-statistics/sources",
                "GET /api/v1/reports/production-statistics/export",
                // Sales
                "POST /api/v1/credit-requests", "POST /api/v1/approval-requests",
                "POST /api/v1/payment-requests/{id}/cancel",
                "POST /api/v1/warranty-requests", "POST /api/v1/warranty-requests/{id}/cancel",
                "GET /api/v1/warranty-requests/{requestId}/media/{attachmentId}",
                // Director
                "GET /api/v1/approval-requests", "GET /api/v1/approval-requests/{id}",
                "POST /api/v1/approval-requests/{id}/approve", "POST /api/v1/approval-requests/{id}/reject",
                "GET /api/v1/dashboard/overview", "GET /api/v1/dashboard/products",
                "GET /api/v1/dashboard/blanks", "GET /api/v1/dashboard/rx-technical",
                "GET /api/v1/dashboard/sources", "GET /api/v1/dashboard/{screen}/export");
        assertThat(routes).doesNotContain("POST /api/v1/auth/setup-password");
    }
}
