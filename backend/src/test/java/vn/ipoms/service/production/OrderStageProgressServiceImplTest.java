package vn.ipoms.service.production;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.dto.response.order.OrderStageResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.service.production.impl.OrderStageProgressServiceImpl;

/** Stage progress of an order for the Lab Leader order detail (UC-LL-02). */
@ExtendWith(MockitoExtension.class)
class OrderStageProgressServiceImplTest {

    private static final long ORDER_ID = 10L;

    @Mock private RxOrderStageRepository rxOrderStageRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @InjectMocks private OrderStageProgressServiceImpl service;

    private static ProductionStage stage(long id, int no, String name) {
        ProductionStage stage = new ProductionStage();
        stage.setId(id);
        stage.setStageNo(no);
        stage.setName(name);
        return stage;
    }

    private static RxOrderStage orderStage(ProductionStage stage) {
        RxOrderStage orderStage = new RxOrderStage();
        orderStage.setStage(stage);
        return orderStage;
    }

    private static ProductionJob job(long id, String jobNo, boolean active, AttemptType type) {
        return ProductionJob.builder().id(id).jobNo(jobNo).jobActive(active).attemptType(type).build();
    }

    private static StageExecution execution(ProductionJob job, ProductionStage stage, int seq, StageExecutionStatus status,
                                            boolean rework, String worker) {
        Employee employee = worker == null ? null : Employee.builder().fullName(worker).build();
        return StageExecution.builder().productionJob(job).stage(stage).seq(seq).status(status).rework(rework)
                .worker(employee).startedAt(LocalDateTime.of(2026, 11, 27, 8, 0)).build();
    }

    private static JobLens lens(ProductionJob job, EyeSide side) {
        OrderEye eye = new OrderEye();
        eye.setSide(side);
        return JobLens.builder().productionJob(job).orderEye(eye).build();
    }

    @Test
    void should_returnEmpty_when_orderNotReleased() {
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(ORDER_ID)).thenReturn(List.of());

        assertThat(service.getStageProgress(ORDER_ID)).isEmpty();
        verify(productionJobRepository, never()).findByRxOrderId(ORDER_ID);
    }

    @Test
    void should_reportProgressPerStage_from_latestExecutionOfActiveJobs() {
        ProductionStage surface = stage(1L, 1, "Surface");
        ProductionStage hardCoat = stage(2L, 2, "Hard Coat");
        ProductionStage arCoat = stage(3L, 3, "AR Coat");
        ProductionJob job1 = job(100L, "J-001", true, AttemptType.ORIGINAL);
        ProductionJob job2 = job(101L, "J-002", true, AttemptType.ORIGINAL);
        ProductionJob replaced = job(99L, "J-000", false, AttemptType.ORIGINAL);
        ProductionJob warranty = job(102L, "J-003", true, AttemptType.WARRANTY_REMAKE);

        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(ORDER_ID))
                .thenReturn(List.of(orderStage(surface), orderStage(hardCoat), orderStage(arCoat)));
        when(productionJobRepository.findByRxOrderId(ORDER_ID)).thenReturn(List.of(job2, replaced, job1, warranty));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(anyList())).thenReturn(List.of(
                execution(job1, surface, 1, StageExecutionStatus.FINISHED, false, "Worker A"),
                execution(job2, surface, 1, StageExecutionStatus.FINISHED, false, "Worker B"),
                execution(job1, hardCoat, 2, StageExecutionStatus.FINISHED, false, "Worker A"),
                // job1 was sent back to Hard Coat: the later (rework) execution wins.
                execution(job1, hardCoat, 4, StageExecutionStatus.IN_PROCESS, true, "Worker C"),
                execution(job2, hardCoat, 2, StageExecutionStatus.NOT_STARTED, false, null)));
        when(jobLensRepository.findByProductionJobId(100L)).thenReturn(List.of(lens(job1, EyeSide.L), lens(job1, EyeSide.R)));
        when(jobLensRepository.findByProductionJobId(101L)).thenReturn(List.of(lens(job2, EyeSide.L)));

        List<OrderStageResponse> stages = service.getStageProgress(ORDER_ID);

        assertThat(stages).extracting(OrderStageResponse::getStageName).containsExactly("Surface", "Hard Coat", "AR Coat");
        assertThat(stages).extracting(OrderStageResponse::getProgress).containsExactly("DONE", "IN_PROGRESS", "NOT_STARTED");
        // Only active, non-warranty JOBs, sorted by JOB number; eyes R before L.
        assertThat(stages.get(0).getJobs()).extracting(OrderStageResponse.StageJob::getJobNumber).containsExactly("J-001", "J-002");
        assertThat(stages.get(0).getJobs().get(0).getEyes()).containsExactly("R", "L");
        OrderStageResponse.StageJob reworked = stages.get(1).getJobs().get(0);
        assertThat(reworked.getStatus()).isEqualTo("IN_PROCESS");
        assertThat(reworked.isRework()).isTrue();
        assertThat(reworked.getWorkerName()).isEqualTo("Worker C");
        assertThat(stages.get(2).getJobs()).extracting(OrderStageResponse.StageJob::getStatus).containsOnly("NOT_STARTED");
    }

    /** FE-03: the order detail groups the rows by lens pair. */
    @Test
    void should_tellWhichLensPair_eachJobRowBelongsTo() {
        ProductionStage surface = stage(1L, 1, "Surface");
        ProductionJob job = job(100L, "J-001", true, AttemptType.ORIGINAL);
        OrderItem item = new OrderItem();
        item.setId(55L);
        job.setOrderItem(item);
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(ORDER_ID)).thenReturn(List.of(orderStage(surface)));
        when(productionJobRepository.findByRxOrderId(ORDER_ID)).thenReturn(List.of(job));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(anyList())).thenReturn(List.of());
        when(jobLensRepository.findByProductionJobId(100L)).thenReturn(List.of());

        assertThat(service.getStageProgress(ORDER_ID).get(0).getJobs())
                .extracting(OrderStageResponse.StageJob::getItemId).containsExactly(55L);
    }
}
