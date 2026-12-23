package vn.ipoms.controller.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.OrderStatusRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.security.UserPrincipal;
import vn.ipoms.service.order.impl.OrderStateMachineServiceImpl;
import vn.ipoms.service.production.LabOrderService;

/**
 * Report 3 (Table 2.7, GBR-CM-10): a cancelled order is final and cannot be restored. The ways into Cancelled stay:
 * an item decided Cancelled (UC-LL-08), a returned order withdrawn by its entrant (UC-DE-13) or by CS for a "-BH" order,
 * and the Lab Leader still reads the cancelled orders log.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CancelledOrderFinalTest {

    private static final OrderStateMachineServiceImpl STATE_MACHINE = new OrderStateMachineServiceImpl(
            mock(RxOrderRepository.class), mock(OrderStatusRepository.class),
            mock(OrderStatusHistoryRepository.class), mock(UserRepository.class));

    @Autowired MockMvc mvc;
    @MockBean LabOrderService labOrderService;

    @ParameterizedTest
    @EnumSource(OrderStatusCode.class)
    @DisplayName("UTC_ORD_008 [Abnormal]: Đơn Cancelled không chuyển sang trạng thái nào khác")
    void cancelledIsFinal(OrderStatusCode target) {
        assertThat(STATE_MACHINE.canTransition(OrderStatusCode.CANCELLED, target)).isFalse();
    }

    @Test
    @DisplayName("UTC_ORD_009 [Normal]: Các đường vào Cancelled vẫn còn (UC-LL-08, UC-DE-13, CS rút đơn -BH)")
    void waysIntoCancelledStay() {
        assertThat(STATE_MACHINE.getValidTransitions(OrderStatusCode.CANCELLED)).isEmpty();
        for (OrderStatusCode from : List.of(OrderStatusCode.RETURNED, OrderStatusCode.READY_FOR_PRODUCTION,
                OrderStatusCode.IN_PROCESS, OrderStatusCode.DRAFT, OrderStatusCode.PENDING)) {
            assertThat(STATE_MACHINE.canTransition(from, OrderStatusCode.CANCELLED)).as(from.name()).isTrue();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"LAB_LEADER", "ADMIN"})
    @DisplayName("UTC_ORD_010 [Abnormal]: POST /rx-orders/{id}/restore không còn: 404")
    void restoreEndpointIsGone(String role) throws Exception {
        mvc.perform(post("/api/v1/rx-orders/1/restore").with(user(signedIn(role))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("UTC_ORD_011 [Normal]: Lab Leader vẫn xem được danh sách đơn đã hủy")
    void cancelledOrdersLogStays() throws Exception {
        when(labOrderService.getLabOrders(isNull(), eq(List.of("CANCELLED")), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(LabOrderSummaryResponse.builder().id(7L).status("CANCELLED").build())));

        mvc.perform(get("/api/v1/lab-orders").param("statusCodes", "CANCELLED").with(user("u").roles("LAB_LEADER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].status").value("CANCELLED"));

        verify(labOrderService).getLabOrders(isNull(), eq(List.of("CANCELLED")), isNull(), any());
    }

    private static UserPrincipal signedIn(String role) {
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
        return UserPrincipal.builder().id(5L).username("user-" + role).enabled(true).authorities(authorities).build();
    }
}
