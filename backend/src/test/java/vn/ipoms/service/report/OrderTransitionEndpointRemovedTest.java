package vn.ipoms.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import vn.ipoms.security.UserPrincipal;

/**
 * The generic POST /rx-orders/{id}/transition is gone: it let a Lab Leader or Admin set any status of the matrix with
 * none of the checks of the action endpoints. Runs on the MySQL base for a real order with the project schema.
 */
class OrderTransitionEndpointRemovedTest extends ReportMySqlTest {

    @ParameterizedTest
    @ValueSource(strings = {"LAB_LEADER", "ADMIN"})
    @DisplayName("UTC_ORD_007 [Abnormal]: POST /rx-orders/{id}/transition không còn: 404, đơn giữ trạng thái, không ghi lịch sử")
    void transitionEndpointNoLongerChangesTheOrder(String role) throws Exception {
        ReportTestData.Pair pair = data.pair("RX-TRANSITION", 1, "RECEIVED", "2026-11-02T08:00");
        int historyBefore = historyRows(pair.order());

        mvc.perform(post("/api/v1/rx-orders/" + pair.order() + "/transition").with(user(signedIn(role)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatus\":\"READY_FOR_PRODUCTION\",\"reason\":\"skip the checks\"}"))
                .andExpect(status().isNotFound());

        entities.clear();
        assertThat(jdbc.queryForObject("""
                SELECT s.code FROM rx_order o JOIN order_status s ON s.id = o.order_status_id WHERE o.id = ?""",
                String.class, pair.order())).isEqualTo("RECEIVED");
        assertThat(historyRows(pair.order())).isEqualTo(historyBefore);
    }

    private int historyRows(long orderId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM order_status_history WHERE rx_order_id = ?", Integer.class, orderId);
    }

    private static UserPrincipal signedIn(String role) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        return UserPrincipal.builder().id(ReportTestData.USER).username("user-" + role).enabled(true)
                .authorities(authorities).build();
    }
}
