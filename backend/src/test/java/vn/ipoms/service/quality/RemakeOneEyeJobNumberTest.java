package vn.ipoms.service.quality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.quality.DefectReport;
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
 * GBR-LL-04 / GBR-LL-26: one eye remade while the other is still made on the old JOB keeps that JOB open, so its number is
 * taken and the server refuses it (409 JOB_NUMBER_IN_USE); the Lab Leader enters the new LensWare number. Once the
 * other eye is done the old JOB is closed and the remake keeps the old number.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RemakeOneEyeJobNumberTest {
    private static final long USER = 80L;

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

    @Test
    @DisplayName("UTC_QC_016 [Abnormal]: Remake mắt R giữ số JOB cũ khi mắt L còn sản xuất bị từ chối 409, không tạo JOB")
    void oldNumberWhileOtherEyeRuns() {
        ProductionJob job = pair(LensStatus.IN_PRODUCTION);
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-300")).thenReturn(Optional.of(job));

        assertThatThrownBy(() -> service.executeRemake(999L, "J-300", 5L, null, "R", null, USER))
                .isInstanceOfSatisfying(AppException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.JOB_NUMBER_IN_USE));
        verify(productionJobService, never()).createRemakeJob(any(), any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    @DisplayName("UTC_QC_017 [Normal]: Mắt L đã qua QC2 thì Remake mắt R giữ số JOB cũ, JOB cũ đóng")
    void oldNumberWhenOtherEyeIsDone() {
        ProductionJob job = pair(LensStatus.PASS_2);
        when(productionJobRepository.findByJobNoIgnoreCaseAndJobActiveTrue("J-300")).thenReturn(Optional.of(job));
        when(productionJobService.createRemakeJob(any(), any(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(ProductionJob.builder().id(301L).jobNo("J-300").build());

        service.executeRemake(999L, "J-300", 5L, null, "R", null, USER);

        verify(productionJobService).createRemakeJob(300L, "J-300", 5L, null, "R", false, USER);
    }

    private ProductionJob pair(LensStatus otherEye) {
        RxOrder order = RxOrder.builder().id(100L).build();
        OrderItem item = OrderItem.builder().id(200L).rxOrder(order).build();
        ProductionJob job = ProductionJob.builder().id(300L).jobNo("J-300").orderItem(item)
                .status(ProductionJobStatus.ACTIVE).jobActive(true).attemptNo(1).build();
        JobLens right = lens(job, 1L, EyeSide.R, LensStatus.FAIL_1);
        JobLens left = lens(job, 2L, EyeSide.L, otherEye);
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(right, left));
        when(jobLensRepository.findByProductionJobOrderItemId(200L)).thenReturn(List.of(right, left));
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(
                DefectReport.builder().id(999L).productionJob(job).eye("R").build()));
        when(userRepository.findById(USER)).thenReturn(Optional.of(User.builder().id(USER).build()));
        when(labDispositionRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        return job;
    }

    private static JobLens lens(ProductionJob job, long id, EyeSide side, LensStatus status) {
        OrderEye eye = OrderEye.builder().id(id).side(side).build();
        return JobLens.builder().id(id).productionJob(job).orderEye(eye).lensStatus(status).build();
    }
}
