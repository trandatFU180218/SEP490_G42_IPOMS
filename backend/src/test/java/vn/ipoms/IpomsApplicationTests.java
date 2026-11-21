package vn.ipoms;

import static org.assertj.core.api.Assertions.assertThat;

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
                "POST /api/v1/warranty-requests", "POST /api/v1/warranty-requests/{id}/cancel",
                "GET /api/v1/warranty-requests/{requestId}/media/{attachmentId}",
                "POST /api/v1/credit-requests", "POST /api/v1/approval-requests",
                // Director
                "GET /api/v1/approval-requests", "GET /api/v1/approval-requests/{id}",
                "POST /api/v1/approval-requests/{id}/approve", "POST /api/v1/approval-requests/{id}/reject",
                "GET /api/v1/dashboard/overview", "GET /api/v1/dashboard/products",
                "GET /api/v1/dashboard/blanks", "GET /api/v1/dashboard/rx-technical",
                "GET /api/v1/dashboard/sources", "GET /api/v1/dashboard/{screen}/export");
        assertThat(routes).doesNotContain("POST /api/v1/auth/setup-password");
    }
}
