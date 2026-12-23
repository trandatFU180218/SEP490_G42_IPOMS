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
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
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
 * GBR-LL-18 / GBR-LL-26: a remake runs on the LensWare JOB number the Lab Leader records; IPOMS never makes one up.
 * Without a number the decision is refused before anything changes: no JOB, no decision, lenses and order as they were.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RemakeJobNumberRequiredTest {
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

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("UTC_QC_014 [Abnormal]: Remake không có số JOB bị từ chối 400, không tạo JOB, báo cáo lỗi chưa được quyết định")
    void remakeWithoutJobNumberIsRefused(String jobNumber) {
        RxOrder order = RxOrder.builder().id(100L).build();
        OrderItem item = OrderItem.builder().id(200L).rxOrder(order).build();
        ProductionJob job = ProductionJob.builder().id(300L).jobNo("J-300").orderItem(item)
                .status(ProductionJobStatus.ACTIVE).jobActive(true).attemptNo(1).build();
        JobLens right = lens(job, 1L, EyeSide.R, LensStatus.FAIL_1);
        JobLens left = lens(job, 2L, EyeSide.L, LensStatus.PASS_1);
        when(jobLensRepository.findByProductionJobId(300L)).thenReturn(List.of(right, left));
        when(jobLensRepository.findByProductionJobOrderItemId(200L)).thenReturn(List.of(right, left));
        when(defectReportRepository.findById(999L)).thenReturn(Optional.of(
                DefectReport.builder().id(999L).productionJob(job).eye("R").build()));
        when(userRepository.findById(USER)).thenReturn(Optional.of(User.builder().id(USER).build()));

        assertThatThrownBy(() -> service.executeRemake(999L, jobNumber, 5L, null, "R", null, USER))
                .isInstanceOfSatisfying(AppException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(error.getFieldErrors()).extracting("field").containsExactly("jobNumber");
                });

        verify(productionJobService, never()).createRemakeJob(any(), any(), any(), any(), any(), anyBoolean(), any());
        verify(labDispositionRepository, never()).save(any());
        verify(productionJobRepository, never()).save(any());
        verify(jobLensRepository, never()).save(any());
        verify(stageExecutionRepository, never()).save(any());
        verify(orderStateMachineService, never()).transition(any(), any(), any(), any());
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(job.isJobActive()).isTrue();
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
    }

    private static JobLens lens(ProductionJob job, long id, EyeSide side, LensStatus status) {
        OrderEye eye = OrderEye.builder().id(id).side(side).build();
        return JobLens.builder().id(id).productionJob(job).orderEye(eye).lensStatus(status).build();
    }
}
