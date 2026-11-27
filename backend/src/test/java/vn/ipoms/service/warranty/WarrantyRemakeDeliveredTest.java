package vn.ipoms.service.warranty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.delivery.DeliveryItemRepository;
import vn.ipoms.repository.order.OrderItemRepository;
import vn.ipoms.repository.order.RxOrderRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.warranty.WarrantyRequestRepository;
import vn.ipoms.repository.warranty.WarrantyTicketRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.warranty.impl.WarrantyTicketServiceImpl;

/** UC-CS-03 Step 10.2: delivering a warranty remake closes the linked warranty request (Table 2.12 "Closed"). */
@ExtendWith(MockitoExtension.class)
class WarrantyRemakeDeliveredTest {

    @Mock private WarrantyTicketRepository warrantyTicketRepository;
    @Mock private RxOrderRepository rxOrderRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private DeliveryItemRepository deliveryItemRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private WarrantyRequestRepository warrantyRequestRepository;
    @Mock private JobLensRepository jobLensRepository;

    @InjectMocks private WarrantyTicketServiceImpl service;

    @Test
    void warrantyOrderClosesTheRequestItWasCreatedFor() {
        WarrantyRequest request = request(5L, WarrantyProcessingStatus.CHARGEABLE);
        RxOrder bhOrder = RxOrder.builder().id(200L).orderCode("RX-2611-0001-BH").warrantyRequest(request).build();
        when(rxOrderRepository.findByIdAndDeletedFalse(200L)).thenReturn(Optional.of(bhOrder));

        List<WarrantyRequest> closed = service.closeRequestsForDeliveredRemake(200L);

        assertThat(closed).containsExactly(request);
        assertClosed(request);
        verify(warrantyRequestRepository, never()).findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(anyLong());
    }

    @Test
    void originalOrderClosesOnlyTheRequestsWhoseRemakeIsInProduction() {
        RxOrder original = RxOrder.builder().id(100L).orderCode("RX-2611-0002").build();
        WarrantyRequest remade = request(6L, WarrantyProcessingStatus.IN_PRODUCTION);
        WarrantyRequest awaitingQc = request(7L, WarrantyProcessingStatus.AWAITING_QC);
        when(rxOrderRepository.findByIdAndDeletedFalse(100L)).thenReturn(Optional.of(original));
        when(warrantyRequestRepository.findByOrderItemRxOrderIdOrderByRequestedAtDescIdDesc(100L))
                .thenReturn(List.of(remade, awaitingQc));

        List<WarrantyRequest> closed = service.closeRequestsForDeliveredRemake(100L);

        assertThat(closed).containsExactly(remade);
        assertClosed(remade);
        assertThat(awaitingQc.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.AWAITING_QC);
        assertThat(awaitingQc.getClosedAt()).isNull();
    }

    @Test
    void requestAlreadyClosedIsLeftUnchanged() {
        WarrantyRequest request = request(8L, WarrantyProcessingStatus.CLOSED);
        RxOrder bhOrder = RxOrder.builder().id(201L).warrantyRequest(request).build();
        when(rxOrderRepository.findByIdAndDeletedFalse(201L)).thenReturn(Optional.of(bhOrder));

        assertThat(service.closeRequestsForDeliveredRemake(201L)).isEmpty();
        assertThat(request.getClosedAt()).isNull();
    }

    private static WarrantyRequest request(Long id, WarrantyProcessingStatus status) {
        return WarrantyRequest.builder().id(id).processingStatus(status).build();
    }

    private static void assertClosed(WarrantyRequest request) {
        assertThat(request.getProcessingStatus()).isEqualTo(WarrantyProcessingStatus.CLOSED);
        assertThat(request.getClosedAt()).isNotNull();
        assertThat(request.getCloseReason()).isEqualTo("Warranty remake delivered");
    }
}
