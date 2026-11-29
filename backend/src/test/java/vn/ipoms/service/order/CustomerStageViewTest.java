package vn.ipoms.service.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.service.order.impl.CustomerStageView;

/** FE-03: a Dealer / Branch sees only the stage name and its status for each lens pair (user decision 30/11). */
class CustomerStageViewTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 30, 8, 15);

    private static OrderStageResponse stageWith(String jobStatus) {
        return OrderStageResponse.builder()
                .stageId(3L).stageNo(3).stageName("Hard Coat").batch(true)
                .setById(6L).setByName("lab.user").setAt(AT)
                .progress("IN_PROGRESS")
                .jobs(List.of(OrderStageResponse.StageJob.builder()
                        .jobId(91L).jobNumber("JOB-SECRET").itemId(55L).eyes(List.of("R", "L"))
                        .status(jobStatus).rework(true).workerName("Worker Name")
                        .startedAt(AT).completedAt(AT)
                        .build()))
                .build();
    }

    @Test
    void keepsOnlyStageNameAndStatus() {
        OrderStageResponse view = CustomerStageView.of(List.of(stageWith("FINISHED"))).get(0);

        assertThat(view).usingRecursiveComparison().isEqualTo(OrderStageResponse.builder()
                .stageId(3L).stageNo(3).stageName("Hard Coat")
                .jobs(List.of(OrderStageResponse.StageJob.builder().itemId(55L).status("FINISHED").build()))
                .build());
    }

    @Test
    void sendsNoInternalValueInTheJson() throws Exception {
        String json = new ObjectMapper().registerModule(new JavaTimeModule())
                .writeValueAsString(CustomerStageView.of(List.of(stageWith("FINISHED"))));

        assertThat(json).contains("Hard Coat", "FINISHED")
                .doesNotContain("lab.user", "JOB-SECRET", "Worker Name", "IN_PROGRESS", "2026", "\"R\"");
    }

    @Test
    void showsAStoppedStageAsRunning() {
        List<OrderStageResponse> view = CustomerStageView.of(List.of(stageWith("STOPPED")));

        assertThat(view.get(0).getJobs().get(0).getStatus()).isEqualTo("IN_PROCESS");
    }

    @Test
    void doesNotModifyTheSourceList() {
        OrderStageResponse source = stageWith("STOPPED");

        CustomerStageView.of(List.of(source));

        assertThat(source).usingRecursiveComparison().isEqualTo(stageWith("STOPPED"));
    }

    @Test
    void handlesStagesWithoutJobRows() {
        OrderStageResponse bare = OrderStageResponse.builder().stageId(1L).stageNo(1).stageName("Preparation").build();

        assertThat(CustomerStageView.of(List.of(bare)).get(0).getJobs()).isEmpty();
    }
}
