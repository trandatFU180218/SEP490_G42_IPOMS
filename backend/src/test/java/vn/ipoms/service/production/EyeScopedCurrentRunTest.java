package vn.ipoms.service.production;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.CoatingBatch;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.RxOrderStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.CoatingBatchRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.ProductionStepRepository;
import vn.ipoms.repository.production.RxOrderStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.common.CodeGeneratorService;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.impl.CoatingBatchServiceImpl;
import vn.ipoms.service.production.impl.OrderStageProgressServiceImpl;
import vn.ipoms.service.production.impl.WorkerStationServiceImpl;
import vn.ipoms.service.quality.impl.QcInspectionServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Current run per JOB x stage x eye (DR-11). Scenario: QC1 failed the right eye at the end of Surface, the left eye
 * passed; the Lab Leader sent the right eye back to Surface. The JOB then has the original BOTH rows and one new
 * Surface row for R. A JOB never reworked keeps one row per stage, as before.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EyeScopedCurrentRunTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private ProductionStepRepository productionStepRepository;
    @Mock private RxOrderStageRepository rxOrderStageRepository;
    @Mock private CoatingBatchRepository coatingBatchRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private CodeGeneratorService codeGeneratorService;
    @Mock private QcInspectionRepository qcInspectionRepository;
    @Mock private DefectReportRepository defectReportRepository;
    @Mock private DefectGroupRepository defectGroupRepository;
    @Mock private DefectCodeRepository defectCodeRepository;
    @Mock private vn.ipoms.repository.order.OrderItemRepository orderItemRepository;
    @Mock private vn.ipoms.repository.order.OrderEyeRepository orderEyeRepository;
    @Mock private vn.ipoms.repository.account.UserRepository userRepository;
    @Mock private vn.ipoms.repository.catalog.BlankRepository blankRepository;

    private WorkerStationServiceImpl station;

    private final ProductionStage prep = stage(1L, 1);
    private final ProductionStage surface = stage(2L, 2);
    private final ProductionStage hardCoat = stage(3L, 3);
    private final ProductionStage printing = stage(5L, 5);
    private final Employee firstWorker = Employee.builder().id(8L).fullName("First worker").build();
    private final Employee reworkWorker = Employee.builder().id(9L).fullName("Rework worker").build();

    private RxOrder order;
    private ProductionJob job;
    private JobLens lensR;
    private JobLens lensL;
    private StageExecution s1;
    private StageExecution s2;
    private StageExecution s3;
    private StageExecution s5;
    private StageExecution reworkR;
    private final List<StageExecution> runs = new ArrayList<>();

    private static ProductionStage stage(Long id, int no) {
        return ProductionStage.builder().id(id).stageNo(no).name("Stage " + no).build();
    }

    private StageExecution run(Long id, ProductionStage stage, int seq, String eye, StageExecutionStatus status) {
        StageExecution exec = StageExecution.builder().id(id).productionJob(job).stage(stage).seq(seq).eye(eye)
                .status(status).build();
        if (status != StageExecutionStatus.NOT_STARTED) {
            exec.setWorker(firstWorker);
            exec.setStartedAt(LocalDateTime.of(2026, 11, 20, 8, 0));
        }
        if (status == StageExecutionStatus.FINISHED) exec.setCompletedAt(LocalDateTime.of(2026, 11, 20, 8, 40));
        return exec;
    }

    @BeforeEach
    void setUp() {
        order = RxOrder.builder().id(100L).build();
        OrderItem item = OrderItem.builder().id(200L).rxOrder(order).build();
        job = ProductionJob.builder().id(300L).jobNo("JOB-300").orderItem(item).attemptNo(1).jobActive(true).build();
        lensR = JobLens.builder().id(401L).productionJob(job).lensStatus(LensStatus.REWORK)
                .orderEye(OrderEye.builder().id(41L).side(EyeSide.R).build()).build();
        lensL = JobLens.builder().id(402L).productionJob(job).lensStatus(LensStatus.PASS_1)
                .orderEye(OrderEye.builder().id(42L).side(EyeSide.L).build()).build();

        s1 = run(1L, prep, 1, "BOTH", StageExecutionStatus.FINISHED);
        s2 = run(2L, surface, 2, "BOTH", StageExecutionStatus.FINISHED);
        s3 = run(3L, hardCoat, 3, "BOTH", StageExecutionStatus.NOT_STARTED);
        s5 = run(5L, printing, 4, "BOTH", StageExecutionStatus.NOT_STARTED);
        reworkR = run(10L, surface, 2, "R", StageExecutionStatus.NOT_STARTED);
        reworkR.setRework(true);
        runs.addAll(List.of(s1, s2, reworkR, s3, s5));

        station = new WorkerStationServiceImpl(employeeRepository, stageExecutionRepository, jobLensRepository,
                productionJobRepository, passwordEncoder, orderStateMachineService, productionStepRepository);
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(300L)).thenReturn(runs);
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(lensR, lensL));
        when(productionJobRepository.findById(300L)).thenReturn(Optional.of(job));
        when(employeeRepository.findByUserId(anyLong())).thenReturn(Optional.of(reworkWorker));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        for (StageExecution exec : runs) {
            when(stageExecutionRepository.findById(exec.getId())).thenReturn(Optional.of(exec));
        }
    }

    // --- Policy ---

    @Test
    @DisplayName("A JOB never reworked keeps one current row per stage, the newest, as before")
    void noReworkKeepsTheOldSelection() {
        StageExecution duplicate = run(20L, surface, 2, "BOTH", StageExecutionStatus.FINISHED);
        List<StageExecution> plain = List.of(s1, s2, duplicate, s3, s5);
        assertThat(StageExecutionPolicy.latestBySeq(plain)).containsExactly(s1, duplicate, s3, s5);
    }

    @Test
    @DisplayName("After a one-eye Rework the new row is current for R, the earlier BOTH row stays current for L")
    void currentRowPerEye() {
        assertThat(StageExecutionPolicy.latestBySeq(runs)).containsExactly(s1, s2, reworkR, s3, s5);
        assertThat(StageExecutionPolicy.currentRows(runs, "R")).containsExactly(s1, reworkR, s3, s5);
        assertThat(StageExecutionPolicy.currentRows(runs, "L")).containsExactly(s1, s2, s3, s5);
        assertThat(StageExecutionPolicy.isCurrent(s2, runs)).isTrue();

        // A later Rework of both eyes replaces both rows of Surface.
        StageExecution reworkBoth = run(11L, surface, 2, "BOTH", StageExecutionStatus.NOT_STARTED);
        List<StageExecution> withBoth = List.of(s1, s2, reworkR, reworkBoth, s3, s5);
        assertThat(StageExecutionPolicy.latestBySeq(withBoth)).containsExactly(s1, reworkBoth, s3, s5);
        assertThat(StageExecutionPolicy.isCurrent(s2, withBoth)).isFalse();
        assertThat(StageExecutionPolicy.isCurrent(reworkR, withBoth)).isFalse();
    }

    // --- T2: worker station ---

    @Test
    @DisplayName("T2: the station starts and completes the new R row; the left eye and its earlier run are untouched")
    void reworkOfTheRightEyeLeavesTheLeftEyeAlone() {
        StageExecution started = station.startJob(300L, 9L);
        assertThat(started).isSameAs(reworkR);
        assertThat(reworkR.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);

        station.completeJob(300L, 9L);

        assertThat(reworkR.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(s2.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(s2.getWorker()).isSameAs(firstWorker);
    }

    @Test
    @DisplayName("T2: the Hard Coat run of both eyes waits for the right eye's Surface rework")
    void bothEyeStageWaitsForTheReworkedEye() {
        assertThatThrownBy(() -> station.scanStartStage(3L, 9L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("T2: the barcode lookup lists the new R row and the earlier BOTH row of Surface")
    void lookupShowsBothEyes() {
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("JOB-300")).thenReturn(Optional.of(job));
        var lookup = station.lookupByJobNo("JOB-300");
        assertThat(lookup.getStages()).extracting(s -> s.getId()).containsExactly(1L, 2L, 10L, 3L, 5L);
    }

    // --- T11: only the current run is started or completed ---

    @Test
    @DisplayName("T11: a run replaced by a newer run of its eye cannot be started, completed, or listed at the station")
    void replacedRunIsHistory() {
        StageExecution oldHardCoat = run(30L, hardCoat, 3, "BOTH", StageExecutionStatus.NOT_STARTED);
        StageExecution newHardCoat = run(31L, hardCoat, 3, "BOTH", StageExecutionStatus.NOT_STARTED);
        StageExecution oldInProcess = run(32L, printing, 4, "BOTH", StageExecutionStatus.IN_PROCESS);
        StageExecution newPrinting = run(33L, printing, 4, "BOTH", StageExecutionStatus.NOT_STARTED);
        runs.clear();
        runs.addAll(List.of(s1, s2, oldHardCoat, newHardCoat, oldInProcess, newPrinting));
        when(stageExecutionRepository.findById(30L)).thenReturn(Optional.of(oldHardCoat));
        when(stageExecutionRepository.findById(32L)).thenReturn(Optional.of(oldInProcess));
        when(stageExecutionRepository.findByStageIdAndStatus(3L, StageExecutionStatus.NOT_STARTED))
                .thenReturn(List.of(oldHardCoat, newHardCoat));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(any()))
                .thenReturn(runs);

        assertThatThrownBy(() -> station.scanStartStage(30L, 9L))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.JOB_STATE_CHANGED);
        assertThatThrownBy(() -> station.scanFinishStage(32L, 9L))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.JOB_STATE_CHANGED);
        assertThat(oldInProcess.getStatus()).isEqualTo(StageExecutionStatus.IN_PROCESS);
        assertThat(station.getStationQueue(3L)).containsExactly(newHardCoat);
    }

    @Test
    @DisplayName("T11: completing a coating batch completes only the current runs of the batch")
    void coatingBatchCompletesCurrentRunsOnly() {
        CoatingBatch batch = CoatingBatch.builder().id(70L).worker(firstWorker).stage(hardCoat).build();
        StageExecution replaced = run(40L, hardCoat, 3, "BOTH", StageExecutionStatus.IN_PROCESS);
        StageExecution current = run(41L, hardCoat, 3, "BOTH", StageExecutionStatus.IN_PROCESS);
        runs.clear();
        runs.addAll(List.of(s1, s2, replaced, current));
        WorkerStationService stationMock = org.mockito.Mockito.mock(WorkerStationService.class);
        CoatingBatchServiceImpl batches = new CoatingBatchServiceImpl(coatingBatchRepository, stageExecutionRepository,
                productionStageRepository, employeeRepository, codeGeneratorService, stationMock);
        when(coatingBatchRepository.findById(70L)).thenReturn(Optional.of(batch));
        when(coatingBatchRepository.save(any(CoatingBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stageExecutionRepository.findByCoatingBatchId(70L)).thenReturn(List.of(replaced, current));

        when(employeeRepository.findByUserId(8L)).thenReturn(Optional.of(firstWorker));

        batches.completeBatch(70L, 8L);

        verify(stationMock).scanFinishStage(eq(41L), any());
        verify(stationMock, never()).scanFinishStage(eq(40L), any());
    }

    // --- QC2 per eye ---

    @Test
    @DisplayName("QC2: the left eye passes on its own finished coating; the right eye waits for its rework rows")
    void qc2ReadsTheRunsOfTheLensEye() {
        ProductionStage arCoat = stage(4L, 4);
        StageExecution ar = run(4L, arCoat, 4, "BOTH", StageExecutionStatus.FINISHED);
        StageExecution print = run(6L, printing, 5, "BOTH", StageExecutionStatus.NOT_STARTED);
        StageExecution arR = run(12L, arCoat, 4, "R", StageExecutionStatus.NOT_STARTED);
        runs.clear();
        runs.addAll(List.of(s1, s2, ar, print, arR));
        lensL.setLensStatus(LensStatus.WAITING_QC2);
        lensR.setLensStatus(LensStatus.WAITING_QC2);
        QcInspectionServiceImpl qc = new QcInspectionServiceImpl(qcInspectionRepository, defectReportRepository,
                defectGroupRepository, defectCodeRepository, jobLensRepository, productionJobRepository,
                stageExecutionRepository, productionStageRepository, employeeRepository);
        when(jobLensRepository.findById(402L)).thenReturn(Optional.of(lensL));
        when(jobLensRepository.findById(401L)).thenReturn(Optional.of(lensR));
        when(employeeRepository.findByUserId(90L)).thenReturn(Optional.of(firstWorker));
        when(qcInspectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        qc.submitQcPass(402L, QcCheckpoint.QC2, BigDecimal.ZERO, BigDecimal.ZERO, 0, null, 90L);
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.PASS_2);
        assertThatThrownBy(() -> qc.submitQcPass(401L, QcCheckpoint.QC2, BigDecimal.ZERO, BigDecimal.ZERO, 0, null, 90L))
                .isInstanceOf(AppException.class);
        assertThat(lensR.getLensStatus()).isEqualTo(LensStatus.WAITING_QC2);
    }

    // --- Order progress (Sales / Dealer) ---

    @Test
    @DisplayName("T10: order progress shows Surface open while the right eye's rework is pending, done once it is finished")
    void orderProgressWaitsForEveryEye() {
        OrderStageProgressServiceImpl progress = new OrderStageProgressServiceImpl(rxOrderStageRepository,
                productionJobRepository, stageExecutionRepository, jobLensRepository);
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(List.of(
                RxOrderStage.builder().stage(prep).build(), RxOrderStage.builder().stage(surface).build()));
        when(productionJobRepository.findByRxOrderId(100L)).thenReturn(List.of(job));
        when(stageExecutionRepository.findByProductionJobIdInOrderBySeqAscIdAsc(List.of(300L))).thenReturn(runs);

        var stages = progress.getStageProgress(100L);
        assertThat(stages.get(0).getJobs().get(0).getStatus()).isEqualTo("FINISHED");
        assertThat(stages.get(1).getJobs().get(0).getStatus()).isEqualTo("NOT_STARTED");
        assertThat(stages.get(1).getJobs().get(0).isRework()).isTrue();

        reworkR.setStatus(StageExecutionStatus.FINISHED);
        reworkR.setCompletedAt(LocalDateTime.of(2026, 12, 5, 9, 0));
        assertThat(progress.getStageProgress(100L).get(1).getJobs().get(0).getStatus()).isEqualTo("FINISHED");
    }

    @Test
    @DisplayName("T10: after a one-eye Remake the order is ready only when both eyes are packed")
    void readyOnlyWhenBothEyesArePacked() {
        ProductionJob remake = ProductionJob.builder().id(301L).jobNo("JOB-301").orderItem(job.getOrderItem())
                .attemptNo(2).jobActive(true).build();
        JobLens oldR = JobLens.builder().id(401L).productionJob(job).lensStatus(LensStatus.REMADE)
                .orderEye(lensR.getOrderEye()).build();
        JobLens newR = JobLens.builder().id(403L).productionJob(remake).lensStatus(LensStatus.PASS_2)
                .orderEye(lensR.getOrderEye()).build();
        lensL.setLensStatus(LensStatus.PASS_2);
        when(productionJobRepository.findByRxOrderId(100L)).thenReturn(List.of(job, remake));
        when(jobLensRepository.findByProductionJobIdIn(any())).thenReturn(List.of(oldR, lensL, newR));
        when(jobLensRepository.findById(402L)).thenReturn(Optional.of(lensL));
        when(jobLensRepository.findById(403L)).thenReturn(Optional.of(newR));

        station.markLensReadyToDelivery(402L);
        verify(orderStateMachineService, never()).transition(eq(100L), eq(OrderStatusCode.READY_TO_DELIVERY), anyString(), any());

        station.markLensReadyToDelivery(403L);
        verify(orderStateMachineService).transition(eq(100L), eq(OrderStatusCode.READY_TO_DELIVERY), anyString(), any());
    }

    // --- T4: one-eye Remake ---

    @Test
    @DisplayName("T4: a Remake of the right eye creates one lens (one blank used) and one route row per stage for R")
    void oneEyeRemakeCreatesOneLens() {
        vn.ipoms.entity.catalog.Blank blank = vn.ipoms.entity.catalog.Blank.builder().id(77L).build();
        lensR.setBlank(blank);
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(200L)).thenReturn(List.of(job));
        when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(80L)).thenReturn(Optional.of(vn.ipoms.entity.account.User.builder().id(80L).build()));
        when(orderEyeRepository.findByOrderItemId(200L)).thenReturn(List.of(lensR.getOrderEye(), lensL.getOrderEye()));
        var jobs = new vn.ipoms.service.production.impl.ProductionJobServiceImpl(productionJobRepository, jobLensRepository,
                stageExecutionRepository, productionStageRepository, rxOrderStageRepository, orderItemRepository,
                orderEyeRepository, userRepository, blankRepository, orderStateMachineService);

        ProductionJob remake = jobs.createRemakeJob(300L, "RMK-1", null, null, "R", true, 80L);

        var lenses = org.mockito.ArgumentCaptor.forClass(JobLens.class);
        verify(jobLensRepository).save(lenses.capture());
        assertThat(lenses.getAllValues()).singleElement().satisfies(lens -> {
            assertThat(lens.getProductionJob()).isSameAs(remake);
            assertThat(lens.getOrderEye().getSide()).isEqualTo(EyeSide.R);
            assertThat(lens.getBlank()).isSameAs(blank);
        });
        assertThat(lensL.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(job.isJobActive()).isTrue();
        // The parent has two Surface rows (BOTH and the R rework): the remake route still has one row per stage.
        var rows = org.mockito.ArgumentCaptor.forClass(StageExecution.class);
        verify(stageExecutionRepository, org.mockito.Mockito.atLeastOnce()).save(rows.capture());
        assertThat(rows.getAllValues()).extracting(StageExecution::getSeq).containsExactly(1, 2, 3, 4);
        assertThat(rows.getAllValues()).extracting(StageExecution::getEye).containsOnly("R");
    }

    @Test
    @DisplayName("UTC_PROD_015 [Normal]: Remake một mắt đi đủ mọi công đoạn của đơn dù JOB cũ chỉ còn việc của mắt kia")
    void oneEyeRemakeRunsEveryStageOfTheOrder() {
        // What a one-eye Remake after QC1 leaves on the JOB: the stages still to do belong to the left eye only.
        s3.setEye("L");
        s5.setEye("L");
        lensR.setBlank(vn.ipoms.entity.catalog.Blank.builder().id(77L).build());
        when(rxOrderStageRepository.findByIdRxOrderIdOrderByStageStageNoAsc(100L)).thenReturn(
                List.of(prep, surface, hardCoat, printing).stream()
                        .map(stage -> vn.ipoms.entity.production.RxOrderStage.builder().stage(stage).build()).toList());
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(200L)).thenReturn(List.of(job));
        when(productionJobRepository.save(any(ProductionJob.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findById(80L)).thenReturn(Optional.of(vn.ipoms.entity.account.User.builder().id(80L).build()));
        when(orderEyeRepository.findByOrderItemId(200L)).thenReturn(List.of(lensR.getOrderEye(), lensL.getOrderEye()));
        var jobs = new vn.ipoms.service.production.impl.ProductionJobServiceImpl(productionJobRepository, jobLensRepository,
                stageExecutionRepository, productionStageRepository, rxOrderStageRepository, orderItemRepository,
                orderEyeRepository, userRepository, blankRepository, orderStateMachineService);

        jobs.createRemakeJob(300L, "RMK-1", null, null, "R", true, 80L);

        var rows = org.mockito.ArgumentCaptor.forClass(StageExecution.class);
        verify(stageExecutionRepository, org.mockito.Mockito.times(4)).save(rows.capture());
        assertThat(rows.getAllValues()).extracting(StageExecution::getStage).containsExactly(prep, surface, hardCoat, printing);
        assertThat(rows.getAllValues()).extracting(StageExecution::getSeq).containsExactly(1, 2, 3, 4);
        assertThat(rows.getAllValues()).allSatisfy(row -> {
            assertThat(row.getEye()).isEqualTo("R");
            assertThat(row.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
        });
        // The other eye keeps its own stages.
        assertThat(s3.getEye()).isEqualTo("L");
        assertThat(s5.getEye()).isEqualTo("L");
    }
}
