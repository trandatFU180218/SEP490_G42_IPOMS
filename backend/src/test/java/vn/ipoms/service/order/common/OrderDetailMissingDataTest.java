package vn.ipoms.service.order.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.ipoms.dto.response.delivery.DeliveryResponse;
import vn.ipoms.dto.response.order.CannotProduceReportResponse;
import vn.ipoms.dto.response.order.RecallRequestResponse;
import vn.ipoms.dto.response.order.RxOrderResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.RecallRequest;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.order.OrderStatusHistoryRepository;
import vn.ipoms.repository.order.RecallRequestRepository;

/** UC-DE-02: parts of the order detail with missing data are left empty instead of failing. */
class OrderDetailMissingDataTest {

    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final RxOrderDetailMapper mapper = new RxOrderDetailMapper(mock(RecallRequestRepository.class),
            mock(AttachmentRepository.class), mock(OrderStatusHistoryRepository.class), employees);

    @Test
    @DisplayName("Yêu cầu thu hồi thiếu người yêu cầu, hoặc nhân viên thiếu họ tên: tên để trống / dùng tên đăng nhập")
    void recallWithoutNames() {
        User user = User.builder().id(7L).username("cs7").build();
        when(employees.findByUserIdIn(Set.of(7L))).thenReturn(List.of(Employee.builder().user(user).build()));

        List<RecallRequestResponse> noUser = mapper.toRecallResponses(List.of(new RecallRequest()));
        List<RecallRequestResponse> mixed = mapper.toRecallResponses(List.of(
                RecallRequest.builder().requestedBy(user).build(), RecallRequest.builder().decidedBy(user).build()));

        assertThat(noUser.getFirst().getRequestedByName()).isNull();
        assertThat(mixed.get(0).getRequestedByName()).isEqualTo("cs7");
        assertThat(mixed.get(1).getRequestedByName()).isNull();
    }

    @Test
    @DisplayName("Không có dữ liệu thu hồi, giao hàng, báo cáo: trả trống, không lỗi")
    void missingPartsStayEmpty() {
        RxOrderResponse response = new RxOrderResponse();
        response.setRecallRequests(null);

        RxOrderDetailMapper.hideCommercialParties(response);

        assertThat(response.getRecallRequests()).isNull();
        assertThat(DeliveryResponse.from(null)).isNull();
        assertThat(CannotProduceReportResponse.from(null)).isNull();
        assertThat(RecallRequestResponse.from(null, null, null)).isNull();
        assertThat(CannotProduceReportResponse.from(new CannotProduceReport()).getOrderId()).isNull();
    }
}
