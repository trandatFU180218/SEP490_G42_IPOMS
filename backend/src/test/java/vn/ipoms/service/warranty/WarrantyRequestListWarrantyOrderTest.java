package vn.ipoms.service.warranty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import vn.ipoms.dto.response.warranty.WarrantyRequestResponse;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.warranty.impl.WarrantyRequestServiceImpl;

/** UC-CS-14: the work queue must show the "-BH" order a request already has, not only the request detail. */
@ExtendWith(MockitoExtension.class)
class WarrantyRequestListWarrantyOrderTest {

    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private RxOrderRepository rxOrderRepository;

    @InjectMocks private WarrantyRequestServiceImpl service;

    @BeforeEach
    void signInAsCustomerService() {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken("cs", "n/a", "ROLE_CS"));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listRowsCarryTheWarrantyOrderOfTheirRequest() {
        givenPageOf(request(10L), request(9L));
        // Two orders for request 10, oldest first: the newest one wins, as on the request detail.
        List<RxOrder> orders = List.of(
                warrantyOrder(27L, "RX-025-BH-OLD", 10L),
                warrantyOrder(28L, "RX-025-BH", 10L));
        when(rxOrderRepository.findByWarrantyRequestIdInAndDeletedFalseOrderByIdAsc(anyCollection()))
                .thenReturn(orders);

        List<WarrantyRequestResponse> rows = search().getContent();

        assertThat(rows.get(0).getWarrantyOrder())
                .isEqualTo(new WarrantyRequestResponse.WarrantyOrderInfo(28L, "RX-025-BH", null));
        assertThat(rows.get(1).getWarrantyOrder()).isNull();
        verify(rxOrderRepository).findByWarrantyRequestIdInAndDeletedFalseOrderByIdAsc(List.of(10L, 9L));
    }

    @SuppressWarnings("unchecked")
    private Page<WarrantyRequestResponse> search() {
        return service.searchRequests((Specification<WarrantyRequest>) mock(Specification.class),
                PageRequest.of(0, 20));
    }

    @SuppressWarnings("unchecked")
    private void givenPageOf(WarrantyRequest... requests) {
        when(warrantyRequestRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(requests)));
    }

    private static WarrantyRequest request(Long id) {
        WarrantyRequest request = mock(WarrantyRequest.class, RETURNS_DEEP_STUBS);
        when(request.getId()).thenReturn(id);
        // The row mapper reads the JOB numbers; this test does not care about them.
        when(request.getOrderItem().getProductionJobs()).thenReturn(List.of());
        return request;
    }

    private static RxOrder warrantyOrder(Long id, String code, Long requestId) {
        WarrantyRequest owner = WarrantyRequest.builder().id(requestId).build();
        return RxOrder.builder().id(id).orderCode(code).warrantyRequest(owner).build();
    }
}
