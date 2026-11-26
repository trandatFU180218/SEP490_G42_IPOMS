package vn.ipoms.service.warranty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.ipoms.dto.response.warranty.WarrantyTicketItemResponse;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.WarrantyTicketSource;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyTicket;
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

/** The warranty ticket of an order covers only the lines that were not cancelled (UC-LL-08, UC-CS-03). */
@ExtendWith(MockitoExtension.class)
class WarrantyTicketCoveredItemsTest {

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
    void cancelledLineIsNotCovered() {
        RxOrder order = RxOrder.builder().id(100L).orderCode("RX-100")
                .dealer(Dealer.builder().id(7L).name("Dealer").build()).build();
        WarrantyTicket ticket = WarrantyTicket.builder().id(1L).ticketCode("WT-2611-001").rxOrder(order)
                .source(WarrantyTicketSource.AUTO).build();
        ProductionJob active = ProductionJob.builder().id(31L).jobActive(true).build();
        ProductionJob stopped = ProductionJob.builder().id(32L).jobActive(false).build();

        when(warrantyTicketRepository.findWithDetailsById(1L)).thenReturn(Optional.of(ticket));
        when(orderItemRepository.findByRxOrderIdOrderByLineNoAsc(100L)).thenReturn(List.of(
                OrderItem.builder().id(1L).rxOrder(order).quantity(1).build(),
                OrderItem.builder().id(2L).rxOrder(order).quantity(1).build()));
        when(jobLensRepository.findByProductionJobOrderItemId(1L)).thenReturn(List.of(
                JobLens.builder().productionJob(active).lensStatus(LensStatus.DELIVERED).build()));
        when(jobLensRepository.findByProductionJobOrderItemId(2L)).thenReturn(List.of(
                JobLens.builder().productionJob(stopped).lensStatus(LensStatus.CANCELLED).build()));

        var detail = service.getTicketDetail(1L);

        assertThat(detail.items()).extracting(WarrantyTicketItemResponse::itemId).containsExactly(1L);
    }
}
