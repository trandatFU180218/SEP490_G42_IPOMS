package vn.ipoms.controller.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.envers.AuditReaderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.ipoms.audit.AuditRevision;
import vn.ipoms.entity.account.Role;
import vn.ipoms.repository.account.RoleRepository;

/**
 * Only the system parameter UC (and finance/approval decisions) require a reason; Admin maintenance such as a role
 * update may omit it and is still audited. Not transactional: Envers writes the revision on commit.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditReasonRequirementTest {
    @Autowired MockMvc mvc;
    @Autowired RoleRepository roles;
    @Autowired EntityManagerFactory emf;

    private Role base;
    private Role custom;

    @AfterEach
    void cleanUp() {
        if (custom != null) roles.deleteById(custom.getId());
        if (base != null) roles.deleteById(base.getId());
    }

    @Test
    @WithMockUser(authorities = "ROLE_MANAGE")
    void roleUpdateWithoutReasonSucceedsAndIsAuditedWithNullReason() throws Exception {
        base = roles.saveAndFlush(Role.builder().code("T_REASON_BASE").name("Reason base").defaultRole(true).build());
        custom = roles.saveAndFlush(Role.builder().code("T_REASON_CUSTOM").name("Reason custom").baseRole(base).build());

        mvc.perform(put("/api/v1/roles/{id}", custom.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Reason custom renamed\",\"permissionIds\":[],\"version\":"
                                + custom.getVersion() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Reason custom renamed"));

        EntityManager em = emf.createEntityManager();
        try {
            List<Number> revisions = AuditReaderFactory.get(em).getRevisions(Role.class, custom.getId());
            assertThat(revisions).hasSizeGreaterThanOrEqualTo(2);
            AuditRevision latest = em.find(AuditRevision.class, revisions.get(revisions.size() - 1).intValue());
            assertThat(latest.getReason()).isNull();
        } finally {
            em.close();
        }
    }

    @Test
    @WithMockUser(authorities = "SYSTEM_PARAMETER_MANAGE")
    void systemParameterUpdateStillRequiresAReason() throws Exception {
        mvc.perform(put("/api/v1/system-parameters/{key}", "ANY_KEY").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"1\",\"version\":0,\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = {"PAYMENT_VIEW", "PAYMENT_RECONCILE"})
    void paymentRejectStillRequiresAReason() throws Exception {
        mvc.perform(post("/api/v1/payment-requests/{id}/reject", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = {"PAYMENT_VIEW", "PAYMENT_RECONCILE"})
    void paymentConfirmStillRequiresTheBankRefItsReasonIsBuiltFrom() throws Exception {
        mvc.perform(post("/api/v1/payment-requests/{id}/confirm", 1).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actualAmount\":1000,\"receivedDate\":\"2026-01-01\",\"bankRef\":\"\",\"version\":0}"))
                .andExpect(status().isBadRequest());
    }
}
