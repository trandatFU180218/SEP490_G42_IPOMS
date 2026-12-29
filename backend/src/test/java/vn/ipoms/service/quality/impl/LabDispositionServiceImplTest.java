package vn.ipoms.service.quality.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.catalog.BlankRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.ProductionJobService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UC-LL-08 Decide on a defect: Rework (back to stage 2 or 3 before AR Coat), Remake (new LensWare JOB) or Cancel the
 * order line. A Cancel stops every JOB of the item and closes the other open reports of the item.
 */
@ExtendWith(MockitoExtension.class)
class LabDispositionServiceImplTest {

    private static final long LEADER_ID = 40L;
    private static final long ORDER_ID = 900L;
    private static final long ITEM_ID = 800L;
    private static final long JOB_ID = 700L;
    private static final String NEW_JOB_NO = "J-2611-050";
    private static final String REJECT_REASON = "Customer refuses to wait for the remake";

    @Mock
    private LabDispositionRepository labDispositionRepository;
    @Mock
    private DefectReportRepository defectReportRepository;
    @Mock
    private ProductionStageRepository productionStageRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private JobLensRepository jobLensRepository;
    @Mock
    private BlankRepository blankRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductionJobRepository productionJobRepository;
    @Mock
    private ProductionJobService productionJobService;
    @Mock
    private OrderStateMachineService orderStateMachineService;

    @InjectMocks
    private LabDispositionServiceImpl service;

    private RxOrder order;
    private OrderItem item;
    private ProductionJob job;
    private User leader;
    private JobLens right;
    private JobLens left;

    @BeforeEach
    void setUp() {
        order = RxOrder.builder().id(ORDER_ID).build();
        item = OrderItem.builder().id(ITEM_ID).rxOrder(order).build();
        job = job(JOB_ID, "J-2611-001", item, true);
        leader = User.builder().id(LEADER_ID).username("lab.leader").build();
        right = lens(1L, job, EyeSide.R, LensStatus.FAIL_1);
        left = lens(2L, job, EyeSide.L, LensStatus.IN_PRODUCTION);
    }

    // ---- fixtures ----

    private ProductionJob job(long id, String jobNo, OrderItem orderItem, boolean active) {
        return ProductionJob.builder().id(id).jobNo(jobNo).orderItem(orderItem).attemptNo(1).jobActive(active)
                .status(ProductionJobStatus.STOPPED).build();
    }

    private JobLens lens(long id, ProductionJob owner, EyeSide side, LensStatus status) {
        return JobLens.builder().id(id).productionJob(owner)
                .orderEye(OrderEye.builder().id(id + 10).side(side).build()).lensStatus(status).build();
    }

    private ProductionStage stage(Integer stageNo) {
        long id = stageNo == null ? 99L : stageNo;
        return ProductionStage.builder().id(id).stageNo(stageNo).name("Stage " + stageNo).build();
    }

    private StageExecution run(long id, int stageNo, String eye, StageExecutionStatus status) {
        return StageExecution.builder().id(id).productionJob(job).stage(stage(stageNo)).seq(stageNo).eye(eye)
                .status(status).build();
    }

    /** Preparation, Surface and Hard Coat FINISHED; AR Coat and Printing &amp; Packing as given. */
    private List<StageExecution> route(StageExecutionStatus hardCoat, StageExecutionStatus arCoat) {
        return new ArrayList<>(List.of(
                run(1L, 1, "BOTH", StageExecutionStatus.FINISHED),
                run(2L, 2, "BOTH", StageExecutionStatus.FINISHED),
                run(3L, 3, "BOTH", hardCoat),
                run(4L, 4, "BOTH", arCoat),
                run(5L, 5, "BOTH", StageExecutionStatus.NOT_STARTED)));
    }

    private DefectReport report(long id, ProductionJob owner, String eye) {
        return DefectReport.builder().id(id).productionJob(owner).eye(eye).build();
    }

    private DefectReport givenReport(String eye) {
        DefectReport report = report(1L, job, eye);
        when(defectReportRepository.findById(1L)).thenReturn(Optional.of(report));
        when(jobLensRepository.findByProductionJobOrderItemId(ITEM_ID)).thenReturn(List.of(right, left));
        return report;
    }

    private void givenLeader() {
        when(userRepository.findById(LEADER_ID)).thenReturn(Optional.of(leader));
    }

    private void givenItemAlreadyCancelled() {
        when(defectReportRepository.findById(1L)).thenReturn(Optional.of(report(1L, job, "R")));
        JobLens cancelled = lens(3L, job, EyeSide.R, LensStatus.CANCELLED);
        when(jobLensRepository.findByProductionJobOrderItemId(ITEM_ID)).thenReturn(List.of(cancelled, left));
    }

    private void dispositionSaveReturnsArgument() {
        when(labDispositionRepository.save(any(LabDisposition.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private List<StageExecution> savedReworkRows(int count) {
        ArgumentCaptor<StageExecution> saved = ArgumentCaptor.forClass(StageExecution.class);
        verify(stageExecutionRepository, times(count)).save(saved.capture());
        return saved.getAllValues();
    }

    private ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        throw new AssertionError("Expected an AppException");
    }

    // ==== executeRework ====

    private void givenRework(int returnStageNo, List<StageExecution> runs, List<JobLens> lenses) {
        when(productionStageRepository.findById((long) returnStageNo)).thenReturn(Optional.of(stage(returnStageNo)));
        givenLeader();
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(runs);
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(lenses);
        dispositionSaveReturnsArgument();
    }

    @Test
    @DisplayName("UTC001 executeRework: back to Surface re-opens Surface and Hard Coat for the reported eye")
    void utc001ReworkToSurface() {
        DefectReport report = givenReport("R");
        JobLens oldRemade = lens(3L, job, EyeSide.R, LensStatus.REMADE);
        List<StageExecution> runs = route(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED);
        runs.add(StageExecution.builder().id(6L).productionJob(job).status(StageExecutionStatus.NOT_STARTED).build());
        givenRework(2, runs, List.of(right, left, oldRemade));

        LabDisposition result = service.executeRework(1L, 2L, "Re-surface the right lens", LEADER_ID);

        assertThat(result.getDecision()).isEqualTo(DispositionDecision.REWORK);
        assertThat(result.getEye()).isEqualTo("R");
        assertThat(result.getReturnStage().getStageNo()).isEqualTo(2);
        assertThat(result.getReason()).isEqualTo("Re-surface the right lens");
        assertThat(result.getDecidedBy()).isSameAs(leader);
        assertThat(result.getDefectReport()).isSameAs(report);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.REWORK);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        assertThat(oldRemade.getLensStatus()).isEqualTo(LensStatus.REMADE);
        List<StageExecution> rows = savedReworkRows(2);
        assertThat(rows).extracting(StageExecution::getSeq).containsExactly(2, 3);
        assertThat(rows).allSatisfy(row -> {
            assertThat(row.getEye()).isEqualTo("R");
            assertThat(row.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
            assertThat(row.isRework()).isTrue();
            assertThat(row.getLabDisposition()).isSameAs(result);
        });
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.IN_PROCESS,
                "Rework approved for stage: Stage 2", LEADER_ID);
    }

    @Test
    @DisplayName("UTC002 executeRework: back to Hard Coat re-opens Hard Coat only")
    void utc002ReworkToHardCoat() {
        givenReport("R");
        givenRework(3, route(StageExecutionStatus.STOPPED, StageExecutionStatus.NOT_STARTED), List.of(right, left));

        service.executeRework(1L, 3L, "Re-coat the right lens", LEADER_ID);

        assertThat(savedReworkRows(1)).extracting(StageExecution::getSeq).containsExactly(3);
    }

    @Test
    @DisplayName("UTC003 executeRework: return stage 1 is not allowed")
    void utc003ReworkToStage1() {
        givenReport("R");
        when(productionStageRepository.findById(1L)).thenReturn(Optional.of(stage(1)));

        assertThat(errorOf(() -> service.executeRework(1L, 1L, "x", LEADER_ID))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC004 executeRework: return stage 4 is not allowed")
    void utc004ReworkToStage4() {
        givenReport("R");
        when(productionStageRepository.findById(4L)).thenReturn(Optional.of(stage(4)));

        assertThat(errorOf(() -> service.executeRework(1L, 4L, "x", LEADER_ID))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC005 executeRework: AR Coat already finished for the eye")
    void utc005ReworkAfterArCoat() {
        givenReport("R");
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage(2)));
        givenLeader();
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(route(StageExecutionStatus.FINISHED, StageExecutionStatus.FINISHED));

        assertThat(errorOf(() -> service.executeRework(1L, 2L, "x", LEADER_ID))).isEqualTo(ErrorCode.BAD_REQUEST);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC006 executeRework: AR Coat still running is allowed and is re-opened too")
    void utc006ReworkWhileArCoatRunning() {
        givenReport("R");
        givenRework(2, route(StageExecutionStatus.FINISHED, StageExecutionStatus.IN_PROCESS), List.of(right, left));

        service.executeRework(1L, 2L, "x", LEADER_ID);

        assertThat(savedReworkRows(3)).extracting(StageExecution::getSeq).containsExactly(2, 3, 4);
    }

    @Test
    @DisplayName("UTC007 executeRework: defect report not found")
    void utc007ReworkReportNotFound() {
        when(defectReportRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeRework(99L, 2L, "x", LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC008 executeRework: the order line is already cancelled")
    void utc008ReworkItemCancelled() {
        givenItemAlreadyCancelled();

        assertThat(errorOf(() -> service.executeRework(1L, 2L, "x", LEADER_ID)))
                .isEqualTo(ErrorCode.JOB_STATE_CHANGED);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC009 executeRework: return stage not found")
    void utc009ReworkStageNotFound() {
        givenReport("R");
        when(productionStageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeRework(1L, 99L, "x", LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC010 executeRework: Lab Leader account not found")
    void utc010ReworkLeaderNotFound() {
        givenReport("R");
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage(2)));
        when(userRepository.findById(LEADER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeRework(1L, 2L, "x", LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC011 executeRework: the chosen eye wins over the report; AR Coat of the other eye does not block")
    void utc011ReworkChosenEyeOtherEyeArCoated() {
        givenReport("BOTH");
        List<StageExecution> runs = route(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED);
        runs.add(run(14L, 4, "L", StageExecutionStatus.FINISHED));
        givenRework(2, runs, List.of(right, left));

        LabDisposition result = service.executeRework(1L, 2L, " r ", "Re-surface the right lens", LEADER_ID);

        assertThat(result.getEye()).isEqualTo("R");
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.REWORK);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
    }

    @Test
    @DisplayName("UTC012 executeRework: the return stage has no run yet, so one rework row is added for it")
    void utc012ReworkStageWithoutRun() {
        givenReport("R");
        List<StageExecution> runs = new ArrayList<>(List.of(
                run(1L, 1, "BOTH", StageExecutionStatus.FINISHED),
                run(2L, 2, "BOTH", StageExecutionStatus.FINISHED),
                StageExecution.builder().id(6L).productionJob(job).status(StageExecutionStatus.NOT_STARTED).build()));
        givenRework(3, runs, List.of(right, left));

        service.executeRework(1L, 3L, "x", LEADER_ID);

        StageExecution row = savedReworkRows(1).get(0);
        assertThat(row.getSeq()).isEqualTo(3);
        assertThat(row.getStage().getStageNo()).isEqualTo(3);
        assertThat(row.isRework()).isTrue();
    }

    @Test
    @DisplayName("UTC013 executeRework: the return stage has not started yet, so no row is added")
    void utc013ReworkStageNotStarted() {
        givenReport("R");
        List<StageExecution> runs = new ArrayList<>(List.of(
                run(1L, 1, "BOTH", StageExecutionStatus.FINISHED),
                run(2L, 2, "BOTH", StageExecutionStatus.FINISHED),
                StageExecution.builder().id(3L).productionJob(job).stage(stage(3)).eye("BOTH")
                        .status(StageExecutionStatus.NOT_STARTED).build()));
        givenRework(3, runs, List.of(right, left));

        LabDisposition result = service.executeRework(1L, 3L, "x", LEADER_ID);

        assertThat(result.getDecision()).isEqualTo(DispositionDecision.REWORK);
        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC014 executeRework: JOB without an order line changes no order status")
    void utc014ReworkJobWithoutOrderItem() {
        ProductionJob loose = job(JOB_ID, "J-2611-001", null, true);
        when(defectReportRepository.findById(1L)).thenReturn(Optional.of(report(1L, loose, "R")));
        givenRework(2, route(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED), List.of(right));

        service.executeRework(1L, 2L, "x", LEADER_ID);

        assertThat(loose.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
        verify(jobLensRepository, never()).findByProductionJobOrderItemId(anyLong());
        verify(orderStateMachineService, never()).transition(anyLong(), any(), anyString(), anyLong());
    }

    @Test
    @DisplayName("UTC015 executeRework: order line without an order changes no order status")
    void utc015ReworkItemWithoutOrder() {
        item.setRxOrder(null);
        givenReport("R");
        givenRework(2, route(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED), List.of(right, left));

        service.executeRework(1L, 2L, "x", LEADER_ID);

        verify(orderStateMachineService, never()).transition(anyLong(), any(), anyString(), anyLong());
    }

    @Test
    @DisplayName("UTC016 executeRework: return stage without a stage number")
    void utc016ReworkStageWithoutNumber() {
        givenReport("R");
        when(productionStageRepository.findById(99L)).thenReturn(Optional.of(stage(null)));

        assertThat(errorOf(() -> service.executeRework(1L, 99L, "x", LEADER_ID))).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    // ==== executeRemake ====

    private ProductionJob givenRemake(List<JobLens> lenses, String jobNo, Optional<ProductionJob> activeWithJobNo) {
        givenLeader();
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(lenses);
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue(jobNo)).thenReturn(activeWithJobNo);
        return ProductionJob.builder().id(750L).jobNo(jobNo).build();
    }

    private void givenRemakeJobCreated(ProductionJob remakeJob) {
        when(productionJobService.createRemakeJob(eq(JOB_ID), eq(remakeJob.getJobNo()), any(), any(), anyString(),
                anyBoolean(), eq(LEADER_ID))).thenReturn(remakeJob);
        dispositionSaveReturnsArgument();
    }

    @Test
    @DisplayName("UTC017 executeRemake: one eye is remade; the other eye continues on the parent JOB")
    void utc017RemakeOneEye() {
        givenReport("R");
        ProductionJob remakeJob = givenRemake(List.of(right, left), NEW_JOB_NO, Optional.empty());
        List<StageExecution> runs = new ArrayList<>(List.of(
                run(1L, 1, "BOTH", StageExecutionStatus.FINISHED),
                run(2L, 2, "BOTH", StageExecutionStatus.FINISHED),
                run(3L, 3, "BOTH", StageExecutionStatus.NOT_STARTED)));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(runs);
        givenRemakeJobCreated(remakeJob);

        LabDisposition result = service.executeRemake(1L, NEW_JOB_NO, "Remake", LEADER_ID);

        assertThat(right.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
        assertThat(job.isJobActive()).isTrue();
        assertThat(runs.get(2).getEye()).isEqualTo("L");
        assertThat(runs.get(0).getEye()).isEqualTo("BOTH");
        assertThat(result.getDecision()).isEqualTo(DispositionDecision.REMAKE);
        assertThat(result.getEye()).isEqualTo("R");
        assertThat(result.getRemakeJob()).isSameAs(remakeJob);
        verify(productionJobService).createRemakeJob(JOB_ID, NEW_JOB_NO, null, null, "R", true, LEADER_ID);
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.IN_PROCESS,
                "Remake job created: " + NEW_JOB_NO, LEADER_ID);
    }

    @Test
    @DisplayName("UTC018 executeRemake: both eyes are remade with the chosen blank and stages")
    void utc018RemakeBothEyes() {
        givenReport("BOTH");
        ProductionJob remakeJob = givenRemake(List.of(right, left), NEW_JOB_NO, Optional.empty());
        givenRemakeJobCreated(remakeJob);

        LabDisposition result = service.executeRemake(1L, NEW_JOB_NO, 5L, List.of(1L, 2L, 3L), "Remake", LEADER_ID);

        assertThat(right.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertThat(result.getEye()).isEqualTo("BOTH");
        verify(productionJobService).createRemakeJob(JOB_ID, NEW_JOB_NO, 5L, List.of(1L, 2L, 3L), "BOTH", false,
                LEADER_ID);
        verify(stageExecutionRepository, never()).findByProductionJobIdOrderBySeqAsc(anyLong());
    }

    @Test
    @DisplayName("UTC019 executeRemake: the JOB number belongs to another active JOB")
    void utc019RemakeJobNumberUsedByOtherJob() {
        givenReport("R");
        givenRemake(List.of(right, left), NEW_JOB_NO, Optional.of(job(701L, NEW_JOB_NO, item, true)));

        assertThat(errorOf(() -> service.executeRemake(1L, NEW_JOB_NO, "Remake", LEADER_ID)))
                .isEqualTo(ErrorCode.JOB_NUMBER_IN_USE);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        verify(productionJobService, never()).createRemakeJob(anyLong(), anyString(), any(), any(), anyString(),
                anyBoolean(), anyLong());
    }

    @Test
    @DisplayName("UTC020 executeRemake: both eyes may reuse the JOB number of the current JOB")
    void utc020RemakeBothEyesReuseCurrentJobNumber() {
        givenReport("BOTH");
        ProductionJob remakeJob = givenRemake(List.of(right, left), "J-2611-001", Optional.of(job));
        givenRemakeJobCreated(remakeJob);

        LabDisposition result = service.executeRemake(1L, "J-2611-001", "Remake", LEADER_ID);

        assertThat(result.getRemakeJob()).isSameAs(remakeJob);
        verify(productionJobService).createRemakeJob(JOB_ID, "J-2611-001", null, null, "BOTH", false, LEADER_ID);
    }

    @Test
    @DisplayName("UTC021 executeRemake: one eye cannot reuse the JOB number while the other eye continues on it")
    void utc021RemakeOneEyeReuseCurrentJobNumber() {
        givenReport("R");
        givenRemake(List.of(right, left), "J-2611-001", Optional.of(job));

        assertThat(errorOf(() -> service.executeRemake(1L, "J-2611-001", "Remake", LEADER_ID)))
                .isEqualTo(ErrorCode.JOB_NUMBER_IN_USE);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
    }

    @ParameterizedTest(name = "jobNumber = [{0}]")
    @NullSource
    @ValueSource(strings = {"  "})
    @DisplayName("UTC022 executeRemake: JOB number is missing")
    void utc022RemakeWithoutJobNumber(String jobNumber) {
        assertThat(errorOf(() -> service.executeRemake(1L, jobNumber, "Remake", LEADER_ID)))
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(defectReportRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("UTC023 executeRemake: the order line is already cancelled")
    void utc023RemakeItemCancelled() {
        givenItemAlreadyCancelled();

        assertThat(errorOf(() -> service.executeRemake(1L, NEW_JOB_NO, "Remake", LEADER_ID)))
                .isEqualTo(ErrorCode.JOB_STATE_CHANGED);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC024 executeRemake: defect report not found")
    void utc024RemakeReportNotFound() {
        when(defectReportRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeRemake(99L, NEW_JOB_NO, "Remake", LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC025 executeRemake: Lab Leader account not found")
    void utc025RemakeLeaderNotFound() {
        givenReport("R");
        when(userRepository.findById(LEADER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeRemake(1L, NEW_JOB_NO, "Remake", LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(labDispositionRepository, never()).save(any());
    }

    @ParameterizedTest(name = "reason = [{0}]")
    @NullSource
    @ValueSource(strings = {"   "})
    @DisplayName("UTC026 executeRemake: widening a one-eye report to both eyes needs a reason")
    void utc026RemakeWidenedWithoutReason(String reason) {
        givenReport("R");
        givenLeader();

        assertThat(errorOf(() -> service.executeRemake(1L, NEW_JOB_NO, null, null, "BOTH", reason, LEADER_ID)))
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
    }

    @Test
    @DisplayName("UTC027 executeRemake: a one-eye report widened to both eyes with a reason remakes both lenses")
    void utc027RemakeWidenedWithReason() {
        givenReport("R");
        ProductionJob remakeJob = givenRemake(List.of(right, left), NEW_JOB_NO, Optional.empty());
        givenRemakeJobCreated(remakeJob);

        LabDisposition result = service.executeRemake(1L, NEW_JOB_NO, null, null, "BOTH",
                "Remake both lenses so the tint matches", LEADER_ID);

        assertThat(result.getEye()).isEqualTo("BOTH");
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.REMADE);
        verify(productionJobService).createRemakeJob(JOB_ID, NEW_JOB_NO, null, null, "BOTH", false, LEADER_ID);
    }

    @Test
    @DisplayName("UTC028 executeRemake: remaking the left eye keeps the right eye on the parent JOB")
    void utc028RemakeLeftEye() {
        right.setLensStatus(LensStatus.IN_PRODUCTION);
        left.setLensStatus(LensStatus.FAIL_1);
        givenReport("L");
        ProductionJob remakeJob = givenRemake(List.of(right, left), NEW_JOB_NO, Optional.empty());
        StageExecution next = run(3L, 3, "BOTH", StageExecutionStatus.NOT_STARTED);
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of(next));
        givenRemakeJobCreated(remakeJob);

        service.executeRemake(1L, NEW_JOB_NO, "Remake", LEADER_ID);

        assertThat(left.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertThat(next.getEye()).isEqualTo("R");
        verify(productionJobService).createRemakeJob(JOB_ID, NEW_JOB_NO, null, null, "L", true, LEADER_ID);
    }

    @ParameterizedTest(name = "other eye = {0}")
    @EnumSource(value = LensStatus.class, names = {"PASS_2", "READY_TO_DELIVERY", "DELIVERED", "REMADE"})
    @DisplayName("UTC029 executeRemake: the other eye has passed QC2 or is no longer in production, "
            + "so the parent JOB is not kept")
    void utc029RemakeOtherEyeDone(LensStatus otherEye) {
        left.setLensStatus(otherEye);
        givenReport("R");
        ProductionJob remakeJob = givenRemake(List.of(right, left), NEW_JOB_NO, Optional.empty());
        givenRemakeJobCreated(remakeJob);

        service.executeRemake(1L, NEW_JOB_NO, "Remake", LEADER_ID);

        assertThat(left.getLensStatus()).isEqualTo(otherEye);
        verify(productionJobService).createRemakeJob(JOB_ID, NEW_JOB_NO, null, null, "R", false, LEADER_ID);
        verify(stageExecutionRepository, never()).findByProductionJobIdOrderBySeqAsc(anyLong());
    }

    // ==== executeReject ====

    private void givenReject(List<StageExecution> runs, List<ProductionJob> orderJobs) {
        givenLeader();
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(ITEM_ID)).thenReturn(List.of(job));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(right, left));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(runs);
        dispositionSaveReturnsArgument();
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(JOB_ID)).thenReturn(List.of());
        when(productionJobRepository.findByRxOrderId(ORDER_ID)).thenReturn(orderJobs);
    }

    private ProductionJob otherItemJob(long id, LensStatus lensStatus) {
        OrderItem otherItem = OrderItem.builder().id(810L).rxOrder(order).build();
        ProductionJob other = job(id, "J-2611-002", otherItem, true);
        when(jobLensRepository.findByProductionJobId(id)).thenReturn(
                lensStatus == null ? List.of() : List.of(lens(id * 10, other, EyeSide.R, lensStatus)));
        return other;
    }

    @Test
    @DisplayName("UTC030 executeReject: reason of 19 characters")
    void utc030RejectReason19Characters() {
        givenReport("BOTH");

        assertThat(errorOf(() -> service.executeReject(1L, "1234567890123456789", LEADER_ID)))
                .isEqualTo(ErrorCode.BAD_REQUEST);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC031 executeReject: reason of 20 characters is accepted")
    void utc031RejectReason20Characters() {
        givenReport("BOTH");
        givenReject(new ArrayList<>(), List.of(job));

        LabDisposition result = service.executeReject(1L, "12345678901234567890", LEADER_ID);

        assertThat(result.getDecision()).isEqualTo(DispositionDecision.CANCELLED);
        assertThat(result.getReason()).isEqualTo("12345678901234567890");
    }

    @Test
    @DisplayName("UTC032 executeReject: cancels the order line; the order is cancelled when no line is left")
    void utc032RejectCancelsOrder() {
        DefectReport report = givenReport("BOTH");
        StageExecution finished = run(2L, 2, "BOTH", StageExecutionStatus.FINISHED);
        StageExecution running = run(3L, 3, "BOTH", StageExecutionStatus.IN_PROCESS);
        givenReject(new ArrayList<>(List.of(finished, running)), List.of(job));

        LabDisposition result = service.executeReject(1L, REJECT_REASON, LEADER_ID);

        assertThat(result.getDefectReport()).isSameAs(report);
        assertThat(result.getEye()).isEqualTo("BOTH");
        assertThat(result.getDecidedBy()).isSameAs(leader);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(job.isJobActive()).isFalse();
        assertThat(running.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(running.getStopReason()).isEqualTo("DEFECT_CANCELLED");
        assertThat(running.getCompletedAt()).isNotNull();
        assertThat(finished.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(order.getCloseReason()).isEqualTo(REJECT_REASON);
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.CANCELLED, REJECT_REASON, LEADER_ID);
    }

    @Test
    @DisplayName("UTC033 executeReject: a one-eye report cancels the whole order line; other lines keep the order open")
    void utc033RejectOneEyeOtherLineInProduction() {
        right.setLensStatus(LensStatus.IN_PRODUCTION);
        left.setLensStatus(LensStatus.FAIL_1);
        givenReport("L");
        ProductionJob other = otherItemJob(710L, LensStatus.IN_PRODUCTION);
        givenReject(new ArrayList<>(), List.of(job, other));

        LabDisposition result = service.executeReject(1L, REJECT_REASON, LEADER_ID);

        assertThat(result.getEye()).isEqualTo("L");
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(other.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(order.getCloseReason()).isNull();
        verify(orderStateMachineService, never()).transition(anyLong(), any(), anyString(), anyLong());
        verify(productionJobRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("UTC034 executeReject: reason is missing")
    void utc034RejectWithoutReason() {
        givenReport("BOTH");

        assertThat(errorOf(() -> service.executeReject(1L, null, LEADER_ID))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC035 executeReject: defect report not found")
    void utc035RejectReportNotFound() {
        when(defectReportRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeReject(99L, REJECT_REASON, LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC036 executeReject: the order line is already cancelled")
    void utc036RejectItemCancelled() {
        givenItemAlreadyCancelled();

        assertThat(errorOf(() -> service.executeReject(1L, REJECT_REASON, LEADER_ID)))
                .isEqualTo(ErrorCode.JOB_STATE_CHANGED);
        verify(labDispositionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC037 executeReject: Lab Leader account not found")
    void utc037RejectLeaderNotFound() {
        givenReport("BOTH");
        when(userRepository.findById(LEADER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.executeReject(1L, REJECT_REASON, LEADER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
    }

    @Test
    @DisplayName("UTC038 executeReject: stops every JOB of the line and closes its other open defect reports")
    void utc038RejectStopsEveryJobOfTheLine() {
        job.setJobActive(false);
        ProductionJob older = job(699L, "J-2611-000", item, false);
        ProductionJob remake = job(702L, "J-2611-003", item, true);
        JobLens olderLens = lens(30L, older, EyeSide.R, LensStatus.REMADE);
        JobLens remakeLens = lens(40L, remake, EyeSide.R, LensStatus.IN_PRODUCTION);
        DefectReport decided = report(1L, job, "R");
        DefectReport alreadyDecided = report(3L, job, "L");
        DefectReport open = report(2L, remake, null);
        StageExecution remakeRun = StageExecution.builder().id(70L).productionJob(remake).stage(stage(2)).seq(2)
                .status(StageExecutionStatus.IN_PROCESS).build();
        when(defectReportRepository.findById(1L)).thenReturn(Optional.of(decided));
        when(jobLensRepository.findByProductionJobOrderItemId(ITEM_ID)).thenReturn(List.of(olderLens, remakeLens));
        givenLeader();
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(ITEM_ID))
                .thenReturn(List.of(older, job, remake));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of());
        when(jobLensRepository.findByProductionJobId(699L)).thenReturn(List.of(olderLens));
        when(jobLensRepository.findByProductionJobId(702L)).thenReturn(List.of(remakeLens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of());
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(702L)).thenReturn(List.of(remakeRun));
        dispositionSaveReturnsArgument();
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(JOB_ID))
                .thenReturn(List.of(decided, alreadyDecided));
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(699L)).thenReturn(List.of());
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(702L)).thenReturn(List.of(open));
        when(labDispositionRepository.findByDefectReportId(3L)).thenReturn(Optional.of(new LabDisposition()));
        when(labDispositionRepository.findByDefectReportId(2L)).thenReturn(Optional.empty());
        when(productionJobRepository.findByRxOrderId(ORDER_ID)).thenReturn(List.of(older, job, remake));

        service.executeReject(1L, REJECT_REASON, LEADER_ID);

        assertThat(olderLens.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertThat(remakeLens.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(remake.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(remake.isJobActive()).isFalse();
        assertThat(remakeRun.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        verify(productionJobRepository).save(job);
        verify(productionJobRepository, never()).save(older);
        ArgumentCaptor<LabDisposition> saved = ArgumentCaptor.forClass(LabDisposition.class);
        verify(labDispositionRepository, times(2)).save(saved.capture());
        LabDisposition closed = saved.getAllValues().get(1);
        assertThat(closed.getDefectReport()).isSameAs(open);
        assertThat(closed.getDecision()).isEqualTo(DispositionDecision.CANCELLED);
        assertThat(closed.getEye()).isEqualTo("BOTH");
        assertThat(closed.getReason()).isEqualTo("Item cancelled by the decision on another defect report");
        assertThat(closed.getDecidedBy()).isSameAs(leader);
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.CANCELLED, REJECT_REASON, LEADER_ID);
    }

    @Test
    @DisplayName("UTC039 executeReject: the other lines are all ready, so the order moves to READY_TO_DELIVERY")
    void utc039RejectOtherLinesReady() {
        givenReport("BOTH");
        ProductionJob other = otherItemJob(710L, LensStatus.READY_TO_DELIVERY);
        givenReject(new ArrayList<>(), List.of(job, other));

        service.executeReject(1L, REJECT_REASON, LEADER_ID);

        assertThat(other.getStatus()).isEqualTo(ProductionJobStatus.COMPLETED);
        verify(productionJobRepository).saveAll(List.of(other));
        verify(orderStateMachineService).transition(ORDER_ID, OrderStatusCode.READY_TO_DELIVERY,
                "Item cancelled; the remaining items are ready for delivery", LEADER_ID);
        assertThat(order.getCloseReason()).isNull();
    }

    @Test
    @DisplayName("UTC040 executeReject: the other line has no lens yet, so the order status is unchanged")
    void utc040RejectOtherLineWithoutLens() {
        givenReport("BOTH");
        ProductionJob other = otherItemJob(710L, null);
        givenReject(new ArrayList<>(), List.of(job, other));

        service.executeReject(1L, REJECT_REASON, LEADER_ID);

        assertThat(other.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        verify(productionJobRepository, never()).saveAll(any());
        verify(orderStateMachineService, never()).transition(anyLong(), any(), anyString(), anyLong());
    }

    @Test
    @DisplayName("UTC041 executeReject: order line without an order changes no order status")
    void utc041RejectItemWithoutOrder() {
        item.setRxOrder(null);
        givenReport("BOTH");
        givenLeader();
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(ITEM_ID)).thenReturn(List.of(job));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(right, left));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of());
        dispositionSaveReturnsArgument();
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(JOB_ID)).thenReturn(List.of());

        service.executeReject(1L, REJECT_REASON, LEADER_ID);

        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        verify(productionJobRepository, never()).findByRxOrderId(anyLong());
        verify(orderStateMachineService, never()).transition(anyLong(), any(), anyString(), anyLong());
    }

    @Test
    @DisplayName("UTC042 executeReject: JOB without an order line stops only that JOB")
    void utc042RejectJobWithoutOrderItem() {
        ProductionJob loose = job(JOB_ID, "J-2611-001", null, true);
        when(defectReportRepository.findById(1L)).thenReturn(Optional.of(report(1L, loose, "R")));
        givenLeader();
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(right));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of());
        dispositionSaveReturnsArgument();
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(JOB_ID)).thenReturn(List.of());

        LabDisposition result = service.executeReject(1L, "L", REJECT_REASON, LEADER_ID);

        assertThat(result.getEye()).isEqualTo("L");
        assertThat(loose.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        verify(productionJobRepository, never()).findByOrderItemIdOrderByAttemptNoAsc(anyLong());
        verify(orderStateMachineService, never()).transition(anyLong(), any(), anyString(), anyLong());
    }
}
