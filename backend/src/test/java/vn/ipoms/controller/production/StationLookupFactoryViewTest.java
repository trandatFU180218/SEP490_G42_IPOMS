package vn.ipoms.controller.production;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;

/** GBR-CM-05: the Worker scanning a JOB number at the station receives no dealer and no end customer. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StationLookupFactoryViewTest {

    @Autowired MockMvc mvc;
    @MockBean ProductionJobRepository productionJobRepository;
    @MockBean JobLensRepository jobLensRepository;
    @MockBean StageExecutionRepository stageExecutionRepository;

    @Test
    @DisplayName("Worker: /station/lookup có mã đơn, không có tên đại lý và tên khách")
    void lookupHasNoDealerOrCustomer() throws Exception {
        Dealer dealer = new Dealer();
        dealer.setName("Dai ly 801");
        RxOrder order = new RxOrder();
        order.setId(5L);
        order.setOrderCode("80001-RX-0001");
        order.setDealer(dealer);
        order.setCustomerName("Nguyen Van Khach");
        OrderItem item = new OrderItem();
        item.setRxOrder(order);
        ProductionJob job = new ProductionJob();
        job.setId(9L);
        job.setJobNo("JOB-801");
        job.setOrderItem(item);
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("JOB-801")).thenReturn(Optional.of(job));
        when(jobLensRepository.findByProductionJobId(anyLong())).thenReturn(List.of());
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(anyLong())).thenReturn(List.of());

        mvc.perform(get("/api/v1/station/lookup").param("jobNo", "JOB-801").with(user("w").roles("WORKER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value("80001-RX-0001"))
                .andExpect(jsonPath("$.data.dealerName").doesNotExist())
                .andExpect(jsonPath("$.data.customerName").doesNotExist());
    }
}
