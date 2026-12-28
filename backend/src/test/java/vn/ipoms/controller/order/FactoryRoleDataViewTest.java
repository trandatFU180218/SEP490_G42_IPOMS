package vn.ipoms.controller.order;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * GBR-CM-05: Lab Leader and QC never receive dealer data, debt or the end customer; the Lab Leader has no customer name
 * or address either (decision 25/12). The order code and the recall status stay. CS keeps every party.
 */
class FactoryRoleDataViewTest extends RoleDataFixture {

    // ----- GET /rx-orders/{id}: factory view -----

    @ParameterizedTest
    @ValueSource(strings = {"LAB_LEADER", "QC"})
    @DisplayName("LL / QC: chi tiết đơn không có đại lý, chi nhánh, địa chỉ, cờ giữ tín dụng, người yêu cầu thu hồi")
    void factoryDetailHasNoDealerData(String role) throws Exception {
        markHeldForCredit();

        detail(staff(role))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value("80001-RX-0001"))
                .andExpect(absent("$.data.dealerId"))
                .andExpect(absent("$.data.dealerCode"))
                .andExpect(absent("$.data.dealerName"))
                .andExpect(absent("$.data.branchId"))
                .andExpect(absent("$.data.branchName"))
                .andExpect(absent("$.data.contactAddress"))
                .andExpect(absent("$.data.customerName"))
                .andExpect(jsonPath("$.data.holdCredit").value(false))
                .andExpect(jsonPath("$.data.recallRequests[0].status").value("PENDING"))
                .andExpect(absent("$.data.recallRequests[0].requestedByName"))
                .andExpect(absent("$.data.recallRequests[0].decidedByName"));
    }

    @Test
    @DisplayName("CS vẫn thấy chi nhánh, địa chỉ, khách và tên người yêu cầu thu hồi")
    void customerServiceKeepsTheParties() throws Exception {
        detail(staff("CS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.branchName").value("Chi nhanh Cau Giay"))
                .andExpect(jsonPath("$.data.contactAddress").value("12 Tran Duy Hung"))
                .andExpect(jsonPath("$.data.customerName").value("Nguyen Van Khach"))
                .andExpect(jsonPath("$.data.recallRequests[0].requestedByName").value("t-br-801"));
    }
    // ----- Lab Leader screens -----

    @Test
    @DisplayName("LL: /lab-orders không có tên khách và không tìm được đơn theo tên khách")
    void labOrdersHaveNoCustomerName() throws Exception {
        mvc.perform(get("/api/v1/lab-orders").with(user(staff("LAB_LEADER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].orderCode").value("80001-RX-0001"))
                .andExpect(absent("$.data.content[0].customerName"));
        mvc.perform(get("/api/v1/lab-orders").param("keyword", "Khach").with(user(staff("LAB_LEADER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
        mvc.perform(get("/api/v1/lab-orders").param("keyword", "RX-0001").with(user(staff("LAB_LEADER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("LL: /production-setup không có khách, địa chỉ, người yêu cầu thu hồi; vẫn biết đơn đang bị thu hồi")
    void productionSetupHasNoCustomerOrRequester() throws Exception {
        mvc.perform(get("/api/v1/rx-orders/" + order.getId() + "/production-setup").with(user(staff("LAB_LEADER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value("80001-RX-0001"))
                .andExpect(absent("$.data.customerName"))
                .andExpect(absent("$.data.contactAddress"))
                .andExpect(jsonPath("$.data.recall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.recall.reason").value("Khach doi y"))
                .andExpect(absent("$.data.recall.requestedBy"));
    }
}
