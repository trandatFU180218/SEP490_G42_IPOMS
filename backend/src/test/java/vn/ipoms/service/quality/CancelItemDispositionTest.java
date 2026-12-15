package vn.ipoms.service.quality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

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
import vn.ipoms.service.quality.impl.LabDispositionServiceImpl;

/**
 * UC-LL-08 step 3.3 for a defect report of one eye. The item (one pair on one JOB) is what is cancelled, since a pair is
 * never delivered as a single eye (DR-13); the order is Cancelled when no item is left, otherwise it goes on.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CancelItemDispositionTest {
    private static final long USER = 80L;
    private static final String REASON = "Không còn phôi phù hợp để sản xuất lại tròng này";

    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private DefectReportRepository defectReportRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private BlankRepository blankRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private ProductionJobService productionJobService;
    @Mock private OrderStateMachineService orderStateMachineService;
    @InjectMocks private LabDispositionServiceImpl service;

    private final RxOrder order = RxOrder.builder().id(100L).build();
    private final List<ProductionJob> orderJobs = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(userRepository.findById(USER)).thenReturn(Optional.of(User.builder().id(USER).build()));
        when(labDispositionRepository.save(any(LabDisposition.class))).thenAnswer(call -> call.getArgument(0));
        when(productionJobRepository.findByRxOrderId(100L)).thenReturn(orderJobs);
    }

    @Test
    @DisplayName("UTC_QC_006 [Normal]: Huỷ mắt R khi mắt L vẫn đang sản xuất thì cả cặp dừng và đơn 1 cặp thành Cancelled")
    void oneEyeWhileTheOtherIsInProduction() {
        ProductionJob job = job(300L, item(200L), true);
        JobLens right = lens(job, 1L, EyeSide.R, LensStatus.FAIL_1);
        JobLens left = lens(job, 2L, EyeSide.L, LensStatus.IN_PRODUCTION);
        List<StageExecution> runs = runs(job, StageExecutionStatus.FINISHED, StageExecutionStatus.IN_PROCESS,
                StageExecutionStatus.NOT_STARTED);
        have(job, right, left);

        LabDisposition decision = cancel(job, "R");

        assertThat(decision.getDecision()).isEqualTo(DispositionDecision.CANCELLED);
        assertThat(decision.getEye()).isEqualTo("R");
        assertStopped(job);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(runs).extracting(StageExecution::getStatus).containsExactly(StageExecutionStatus.FINISHED,
                StageExecutionStatus.STOPPED, StageExecutionStatus.NOT_STARTED);
        assertOrderCancelled();
    }

    @Test
    @DisplayName("UTC_QC_007 [Normal]: Huỷ mắt R khi mắt L đã Ready to Delivery thì đơn 1 cặp vẫn thành Cancelled (DR-13)")
    void oneEyeWhileTheOtherIsReady() {
        ProductionJob job = job(300L, item(200L), true);
        JobLens right = lens(job, 1L, EyeSide.R, LensStatus.FAIL_2);
        JobLens left = lens(job, 2L, EyeSide.L, LensStatus.READY_TO_DELIVERY);
        have(job, right, left);

        cancel(job, "R");

        assertStopped(job);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertOrderCancelled();
    }

    @Test
    @DisplayName("UTC_QC_008 [Normal]: Cặp còn lại đang sản xuất thì đơn giữ nguyên trạng thái và cặp đó không đổi")
    void otherItemStillInProduction() {
        ProductionJob job = failedPair();
        ProductionJob other = job(301L, item(201L), true);
        JobLens otherRight = lens(other, 3L, EyeSide.R, LensStatus.PASS_2);
        JobLens otherLeft = lens(other, 4L, EyeSide.L, LensStatus.READY_TO_DELIVERY);
        have(other, otherRight, otherLeft);

        cancel(job, "R");

        assertStopped(job);
        assertThat(other.isJobActive()).isTrue();
        assertThat(other.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
        assertThat(otherRight.getLensStatus()).isEqualTo(LensStatus.PASS_2);
        assertThat(order.getCloseReason()).isNull();
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
    }

    @Test
    @DisplayName("UTC_QC_009 [Normal]: Cặp còn lại đã Ready to Delivery thì đơn chuyển sang Ready to Delivery")
    void otherItemAlreadyReady() {
        ProductionJob job = failedPair();
        ProductionJob other = job(301L, item(201L), true);
        have(other, lens(other, 3L, EyeSide.R, LensStatus.READY_TO_DELIVERY),
                lens(other, 4L, EyeSide.L, LensStatus.READY_TO_DELIVERY));

        cancel(job, "R");

        assertThat(other.getStatus()).isEqualTo(ProductionJobStatus.COMPLETED);
        verify(orderStateMachineService).transition(eq(100L), eq(OrderStatusCode.READY_TO_DELIVERY), anyString(), eq(USER));
        verify(orderStateMachineService, never()).transition(any(), eq(OrderStatusCode.CANCELLED), any(), any());
    }

    @Test
    @DisplayName("UTC_QC_010 [Normal]: Huỷ mắt R đang làm lại thì JOB cũ còn giữ mắt L của cặp cũng dừng")
    void remadeEyeCancelledStopsTheJobOfTheOtherEye() {
        OrderItem item = item(200L);
        ProductionJob first = job(300L, item, true);
        JobLens scrapped = lens(first, 1L, EyeSide.R, LensStatus.REMADE);
        JobLens left = lens(first, 2L, EyeSide.L, LensStatus.PASS_1);
        List<StageExecution> firstRuns = runs(first, StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED);
        have(first, scrapped, left);
        ProductionJob remake = job(302L, item, true);
        JobLens right = lens(remake, 1L, EyeSide.R, LensStatus.FAIL_1);
        have(remake, right);
        when(productionJobRepository.findByOrderItemIdOrderByAttemptNoAsc(200L)).thenReturn(List.of(first, remake));

        cancel(remake, "R");

        assertStopped(first);
        assertStopped(remake);
        assertThat(firstRuns).extracting(StageExecution::getStatus)
                .containsExactly(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
        assertThat(scrapped.getLensStatus()).isEqualTo(LensStatus.REMADE);
        assertOrderCancelled();
    }

    @Test
    @DisplayName("UTC_QC_011 [Normal]: Báo cáo lỗi còn mở của cùng cặp được quyết định theo, báo cáo đã quyết định giữ nguyên")
    void otherOpenReportsOfTheItemAreDecided() {
        ProductionJob job = failedPair();
        DefectReport open = DefectReport.builder().id(998L).productionJob(job).eye("L").build();
        DefectReport decided = DefectReport.builder().id(997L).productionJob(job).eye("L").build();
        DefectReport current = DefectReport.builder().id(999L).productionJob(job).eye("R").build();
        when(defectReportRepository.findByProductionJobIdOrderByReportedAtDesc(300L)).thenReturn(List.of(current, open, decided));
        when(labDispositionRepository.findByDefectReportId(997L)).thenReturn(Optional.of(new LabDisposition()));

        cancel(job, "R");

        ArgumentCaptor<LabDisposition> saved = ArgumentCaptor.forClass(LabDisposition.class);
        verify(labDispositionRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(row -> row.getDefectReport().getId()).containsExactly(999L, 998L);
        LabDisposition other = saved.getAllValues().get(1);
        assertThat(other.getDecision()).isEqualTo(DispositionDecision.CANCELLED);
        assertThat(other.getEye()).isEqualTo("L");
        // chk_lab_disposition_cancelled: a Cancelled decision has a reason of at least 20 characters.
        assertThat(other.getReason()).startsWith("Item cancelled").hasSizeGreaterThanOrEqualTo(20);
    }

    @Test
    @DisplayName("UTC_QC_012 [Abnormal]: Cặp đã huỷ thì Rework, Remake và Cancel đều bị từ chối (409), không lưu gì")
    void cancelledItemTakesNoMoreDecisions() {
        ProductionJob job = job(300L, item(200L), false);
        JobLens right = lens(job, 1L, EyeSide.R, LensStatus.CANCELLED);
        JobLens left = lens(job, 2L, EyeSide.L, LensStatus.CANCELLED);
        when(jobLensRepository.findByProductionJobOrderItemId(200L)).thenReturn(List.of(right, left));
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(
                DefectReport.builder().id(999L).productionJob(job).eye("R").build()));

        for (ThrowingCallable decision : List.<ThrowingCallable>of(
                () -> service.executeRework(999L, 2L, "R", REASON, USER),
                () -> service.executeRemake(999L, "JOB-NEW", null, null, "R", REASON, USER),
                () -> service.executeReject(999L, "R", REASON, USER))) {
            assertThatThrownBy(decision).isInstanceOfSatisfying(AppException.class, error -> {
                assertThat(error.getErrorCode()).isEqualTo(ErrorCode.JOB_STATE_CHANGED);
                assertThat(error.getErrorCode().getStatus().value()).isEqualTo(409);
            });
        }

        verify(labDispositionRepository, never()).save(any());
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.CANCELLED);
    }

    private ProductionJob failedPair() {
        ProductionJob job = job(300L, item(200L), true);
        have(job, lens(job, 1L, EyeSide.R, LensStatus.FAIL_1), lens(job, 2L, EyeSide.L, LensStatus.PASS_1));
        return job;
    }

    private LabDisposition cancel(ProductionJob job, String eye) {
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(
                DefectReport.builder().id(999L).productionJob(job).eye(eye).build()));
        return service.executeReject(999L, eye, REASON, USER);
    }

    private void assertStopped(ProductionJob job) {
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(job.isJobActive()).isFalse();
    }

    /** The state machine writes order_status_history with this reason and user. */
    private void assertOrderCancelled() {
        assertThat(order.getCloseReason()).isEqualTo(REASON);
        verify(orderStateMachineService).transition(100L, OrderStatusCode.CANCELLED, REASON, USER);
    }

    private OrderItem item(long id) {
        return OrderItem.builder().id(id).rxOrder(order).build();
    }

    private ProductionJob job(long id, OrderItem item, boolean active) {
        ProductionJob job = ProductionJob.builder().id(id).jobNo("JOB-" + id).orderItem(item)
                .status(ProductionJobStatus.ACTIVE).jobActive(active).build();
        orderJobs.add(job);
        return job;
    }

    private static JobLens lens(ProductionJob job, long eyeId, EyeSide side, LensStatus status) {
        return JobLens.builder().id(job.getId() * 10 + eyeId).productionJob(job).lensStatus(status)
                .orderEye(OrderEye.builder().id(eyeId).side(side).build()).build();
    }

    private void have(ProductionJob job, JobLens... lenses) {
        when(jobLensRepository.findByProductionJobId(job.getId())).thenReturn(List.of(lenses));
    }

    private List<StageExecution> runs(ProductionJob job, StageExecutionStatus... statuses) {
        List<StageExecution> runs = new ArrayList<>();
        for (int index = 0; index < statuses.length; index++) {
            runs.add(StageExecution.builder().id(job.getId() * 10 + index).productionJob(job).seq(index + 1)
                    .status(statuses[index]).build());
        }
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(job.getId())).thenReturn(runs);
        return runs;
    }
}
