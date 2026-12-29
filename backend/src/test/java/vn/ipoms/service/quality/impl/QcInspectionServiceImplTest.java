package vn.ipoms.service.quality.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest.QcEyeReadingRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectGroup;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UC-QC-01 Record QC result, UC-QC-02 Report defect, UC-WK-03 Worker reports a defect.
 * QC1 needs the eye's Surface run FINISHED; QC2 needs the last coating stage FINISHED and Printing &amp; Packing not
 * started (QcGatePolicy). A failed lens stops the JOB and every running stage.
 */
@ExtendWith(MockitoExtension.class)
class QcInspectionServiceImplTest {

    private static final long JOB_ID = 100L;
    private static final long QC_ID = 51L;
    private static final long WORKER_ID = 1L;
    private static final long RESPONSIBLE_WORKER_ID = 101L;

    @Mock
    private QcInspectionRepository qcInspectionRepository;
    @Mock
    private DefectReportRepository defectReportRepository;
    @Mock
    private DefectGroupRepository defectGroupRepository;
    @Mock
    private DefectCodeRepository defectCodeRepository;
    @Mock
    private JobLensRepository jobLensRepository;
    @Mock
    private ProductionJobRepository productionJobRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private ProductionStageRepository productionStageRepository;
    @Mock
    private EmployeeRepository employeeRepository;

    @InjectMocks
    private QcInspectionServiceImpl service;

    private ProductionJob job;
    private Employee inspector;
    private Employee worker;
    private Employee responsibleWorker;
    private DefectCode scratch;

    @BeforeEach
    void setUp() {
        job = ProductionJob.builder().id(JOB_ID).jobNo("J-2612-001").status(ProductionJobStatus.ACTIVE).build();
        inspector = Employee.builder().id(QC_ID).fullName("QC inspector").build();
        worker = Employee.builder().id(WORKER_ID).fullName("Surface worker").build();
        responsibleWorker = Employee.builder().id(RESPONSIBLE_WORKER_ID).fullName("Responsible worker").build();
        scratch = DefectCode.builder().id(7L).code("SC-01").name("Scratch").build();
    }

    // ---- fixtures ----

    private JobLens lens(long id, EyeSide side, LensStatus status) {
        OrderEye orderEye = side == null ? null : OrderEye.builder().id(id + 1000).side(side).build();
        return JobLens.builder().id(id).productionJob(job).orderEye(orderEye).lensStatus(status).build();
    }

    private ProductionStage stage(int stageNo) {
        return ProductionStage.builder().id((long) stageNo).stageNo(stageNo).name("Stage " + stageNo).build();
    }

    private StageExecution run(long id, int stageNo, String eye, StageExecutionStatus status) {
        return StageExecution.builder().id(id).productionJob(job).stage(stage(stageNo)).seq(stageNo).eye(eye)
                .status(status).build();
    }

    /** Coat One route: Preparation, Surface, Hard Coat (QC2 gate), Printing &amp; Packing. */
    private List<StageExecution> coatOneRoute(StageExecutionStatus hardCoat, StageExecutionStatus printing) {
        return new ArrayList<>(List.of(
                run(1L, 1, "BOTH", StageExecutionStatus.FINISHED),
                run(2L, 2, "BOTH", StageExecutionStatus.FINISHED),
                run(3L, 3, "BOTH", hardCoat),
                run(5L, 5, "BOTH", printing)));
    }

    private List<StageExecution> surfaceOnly(StageExecutionStatus surface) {
        return new ArrayList<>(List.of(
                run(1L, 1, "BOTH", StageExecutionStatus.FINISHED),
                run(2L, 2, "BOTH", surface)));
    }

    private void givenLens(JobLens lens, List<StageExecution> runs) {
        when(jobLensRepository.findById(lens.getId())).thenReturn(Optional.of(lens));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(runs);
    }

    private void givenJob(List<JobLens> lenses) {
        when(productionJobRepository.findById(JOB_ID)).thenReturn(Optional.of(job));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(lenses);
    }

    private void inspectionSaveReturnsArgument() {
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void reportSaveReturnsArgument() {
        when(defectReportRepository.save(any(DefectReport.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private List<QcInspection> savedInspections(int count) {
        ArgumentCaptor<QcInspection> saved = ArgumentCaptor.forClass(QcInspection.class);
        verify(qcInspectionRepository, times(count)).save(saved.capture());
        return saved.getAllValues();
    }

    private QcEyeReadingRequest reading(String eye, String sph) {
        return QcEyeReadingRequest.builder().eye(eye).measuredSph(sph == null ? null : new BigDecimal(sph)).build();
    }

    private QcJobPassRequest passRequest(QcEyeReadingRequest... readings) {
        return QcJobPassRequest.builder().eyes(Arrays.asList(readings)).build();
    }

    private ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        throw new AssertionError("Expected an AppException");
    }

    private QcInspection passQc1(long lensId) {
        return service.submitQcPass(lensId, QcCheckpoint.QC1, new BigDecimal("-1.75"), new BigDecimal("-0.50"), 90,
                "OK", QC_ID);
    }

    private QcInspection passQc2(long lensId) {
        return service.submitQcPass(lensId, QcCheckpoint.QC2, BigDecimal.ZERO, BigDecimal.ZERO, 0, "OK", QC_ID);
    }

    private DefectReport failQc(long lensId, QcCheckpoint checkpoint, long stageId) {
        return service.submitQcFail(lensId, checkpoint, BigDecimal.ZERO, BigDecimal.ZERO, 0, 7L, stageId,
                RESPONSIBLE_WORKER_ID, "Scratch on the front", QC_ID);
    }

    // ---- getLensInspectionDetail ----

    @Test
    @DisplayName("UTC001 getLensInspectionDetail: returns the lens")
    void utc001GetLensInspectionDetail() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        when(jobLensRepository.findById(1L)).thenReturn(Optional.of(lens));

        assertThat(service.getLensInspectionDetail(1L)).isSameAs(lens);
    }

    @Test
    @DisplayName("UTC002 getLensInspectionDetail: lens not found")
    void utc002GetLensInspectionDetailNotFound() {
        when(jobLensRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.getLensInspectionDetail(99L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---- submitQcPass ----

    @Test
    @DisplayName("UTC003 submitQcPass: QC1 passes when Surface is finished")
    void utc003SubmitQcPassQc1() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenLens(lens, surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findByUserId(QC_ID)).thenReturn(Optional.of(inspector));
        inspectionSaveReturnsArgument();

        QcInspection result = passQc1(1L);

        assertThat(result.getResult()).isEqualTo(QcResult.PASS);
        assertThat(result.getCheckpoint()).isEqualTo(QcCheckpoint.QC1);
        assertThat(result.getMeasuredSph()).isEqualByComparingTo("-1.75");
        assertThat(result.getMeasuredCyl()).isEqualByComparingTo("-0.50");
        assertThat(result.getMeasuredAxis()).isEqualTo(90);
        assertThat(result.getRemarks()).isEqualTo("OK");
        assertThat(result.getInspectedBy()).isSameAs(inspector);
        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        verify(jobLensRepository).save(lens);
    }

    @Test
    @DisplayName("UTC004 submitQcPass: QC1 while Surface is still running")
    void utc004SubmitQcPassQc1SurfaceNotFinished() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenLens(lens, surfaceOnly(StageExecutionStatus.IN_PROCESS));

        assertThat(errorOf(() -> passQc1(1L))).isEqualTo(ErrorCode.SURFACE_NOT_FINISHED);
        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC005 submitQcPass: after a right-eye rework the left eye still reads its finished Surface run")
    void utc005SubmitQcPassOtherEyeAfterOneEyeRework() {
        JobLens left = lens(2L, EyeSide.L, LensStatus.WAITING_QC1);
        List<StageExecution> runs = surfaceOnly(StageExecutionStatus.FINISHED);
        runs.add(run(20L, 2, "R", StageExecutionStatus.IN_PROCESS));
        givenLens(left, runs);
        when(employeeRepository.findByUserId(QC_ID)).thenReturn(Optional.of(inspector));
        inspectionSaveReturnsArgument();

        passQc1(2L);

        assertThat(left.getLensStatus()).isEqualTo(LensStatus.PASS_1);
    }

    @Test
    @DisplayName("UTC006 submitQcPass: inspector found by employee id when no account matches")
    void utc006SubmitQcPassInspectorByEmployeeId() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenLens(lens, surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findByUserId(QC_ID)).thenReturn(Optional.empty());
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        inspectionSaveReturnsArgument();

        assertThat(passQc1(1L).getInspectedBy()).isSameAs(inspector);
    }

    @Test
    @DisplayName("UTC007 submitQcPass: inspector not found")
    void utc007SubmitQcPassInspectorNotFound() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenLens(lens, surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findByUserId(QC_ID)).thenReturn(Optional.empty());
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> passQc1(1L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC008 submitQcPass: lens not found")
    void utc008SubmitQcPassLensNotFound() {
        when(jobLensRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> passQc1(99L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC009 submitQcPass: QC2 passes on a Coat One route (Hard Coat is the gate)")
    void utc009SubmitQcPassQc2CoatOne() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC2);
        givenLens(lens, coatOneRoute(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED));
        when(employeeRepository.findByUserId(QC_ID)).thenReturn(Optional.of(inspector));
        inspectionSaveReturnsArgument();

        QcInspection result = passQc2(1L);

        assertThat(result.getCheckpoint()).isEqualTo(QcCheckpoint.QC2);
        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.PASS_2);
    }

    @Test
    @DisplayName("UTC010 submitQcPass: QC2 on a lens that is not waiting for QC2")
    void utc010SubmitQcPassQc2LensNotWaiting() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.PASS_1);
        givenLens(lens, coatOneRoute(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED));

        assertThat(errorOf(() -> passQc2(1L))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC011 submitQcPass: QC2 while the gate stage is still running")
    void utc011SubmitQcPassQc2GateNotFinished() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC2);
        givenLens(lens, coatOneRoute(StageExecutionStatus.IN_PROCESS, StageExecutionStatus.NOT_STARTED));

        assertThat(errorOf(() -> passQc2(1L))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC012 submitQcPass: QC2 after Printing & Packing has started")
    void utc012SubmitQcPassQc2PrintingStarted() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC2);
        givenLens(lens, coatOneRoute(StageExecutionStatus.FINISHED, StageExecutionStatus.IN_PROCESS));

        assertThat(errorOf(() -> passQc2(1L))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC013 submitQcPass: QC2 on a route without any coating stage")
    void utc013SubmitQcPassQc2RouteWithoutGate() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC2);
        List<StageExecution> runs = surfaceOnly(StageExecutionStatus.FINISHED);
        runs.add(run(5L, 5, "BOTH", StageExecutionStatus.NOT_STARTED));
        givenLens(lens, runs);

        assertThat(errorOf(() -> passQc2(1L))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC014 submitQcPass: QC2 passes on a route with AR Coat (AR Coat is the gate)")
    void utc014SubmitQcPassQc2WithArCoat() {
        JobLens lens = lens(1L, EyeSide.L, LensStatus.WAITING_QC2);
        List<StageExecution> runs = coatOneRoute(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED);
        runs.add(run(4L, 4, "BOTH", StageExecutionStatus.FINISHED));
        givenLens(lens, runs);
        when(employeeRepository.findByUserId(QC_ID)).thenReturn(Optional.of(inspector));
        inspectionSaveReturnsArgument();

        passQc2(1L);

        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.PASS_2);
    }

    // ---- passJobQc ----

    @Test
    @DisplayName("UTC015 passJobQc: both lenses pass QC1 with the SPH measured for each eye")
    void utc015PassJobQcBothEyesWithReadings() {
        JobLens right = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        JobLens left = lens(2L, EyeSide.L, LensStatus.WAITING_QC1);
        givenJob(List.of(right, left));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(surfaceOnly(StageExecutionStatus.FINISHED));

        ProductionJob result = service.passJobQc(JOB_ID, QC_ID,
                passRequest(reading("R", "-1.75"), reading("L", "-2.00")));

        List<QcInspection> saved = savedInspections(2);
        assertThat(result).isSameAs(job);
        assertThat(saved).extracting(QcInspection::getCheckpoint).containsOnly(QcCheckpoint.QC1);
        assertThat(saved.get(0).getMeasuredSph()).isEqualByComparingTo("-1.75");
        assertThat(saved.get(1).getMeasuredSph()).isEqualByComparingTo("-2.00");
        assertThat(saved.get(0).getMeasuredCyl()).isEqualByComparingTo("0");
        assertThat(saved.get(0).getMeasuredAxis()).isZero();
        assertThat(saved.get(0).getRemarks()).isEqualTo("QC Passed");
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.PASS_1);
    }

    @Test
    @DisplayName("UTC016 passJobQc: without readings every value falls back to the default")
    void utc016PassJobQcWithoutReadings() {
        JobLens right = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenJob(List.of(right));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(surfaceOnly(StageExecutionStatus.FINISHED));

        service.passJobQc(JOB_ID, QC_ID);

        QcInspection saved = savedInspections(1).get(0);
        assertThat(saved.getMeasuredSph()).isEqualByComparingTo("0");
        assertThat(saved.getMeasuredCyl()).isEqualByComparingTo("0");
        assertThat(saved.getMeasuredAxis()).isZero();
        assertThat(saved.getRemarks()).isEqualTo("QC Passed");
    }

    @Test
    @DisplayName("UTC017 passJobQc: empty or blank eye readings are ignored; the eye is matched case-insensitively")
    void utc017PassJobQcIgnoresBlankReadings() {
        JobLens right = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenJob(List.of(right));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(surfaceOnly(StageExecutionStatus.FINISHED));
        QcEyeReadingRequest full = QcEyeReadingRequest.builder().eye(" r ").measuredSph(new BigDecimal("-1.00"))
                .measuredCyl(new BigDecimal("-0.25")).measuredAxis(180).remarks("Good").build();

        service.passJobQc(JOB_ID, QC_ID, passRequest(null, reading(null, "-9.00"), reading("  ", "-8.00"), full));

        QcInspection saved = savedInspections(1).get(0);
        assertThat(saved.getMeasuredSph()).isEqualByComparingTo("-1.00");
        assertThat(saved.getMeasuredCyl()).isEqualByComparingTo("-0.25");
        assertThat(saved.getMeasuredAxis()).isEqualTo(180);
        assertThat(saved.getRemarks()).isEqualTo("Good");
    }

    @Test
    @DisplayName("UTC018 passJobQc: lenses without an eye side get the default values")
    void utc018PassJobQcLensesWithoutEye() {
        JobLens noEye = lens(1L, null, LensStatus.WAITING_QC1);
        JobLens noSide = lens(2L, EyeSide.R, LensStatus.WAITING_QC1);
        noSide.getOrderEye().setSide(null);
        givenJob(List.of(noEye, noSide));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(surfaceOnly(StageExecutionStatus.FINISHED));

        service.passJobQc(JOB_ID, QC_ID, new QcJobPassRequest());

        assertThat(savedInspections(2)).extracting(QcInspection::getRemarks).containsOnly("QC Passed");
        assertThat(noEye.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        assertThat(noSide.getLensStatus()).isEqualTo(LensStatus.PASS_1);
    }

    @Test
    @DisplayName("UTC019 passJobQc: a lens waiting for QC2 is checked at QC2; the QC1 lens is left alone; "
            + "a reading without SPH uses 0")
    void utc019PassJobQcPrefersQc2() {
        JobLens right = lens(1L, EyeSide.R, LensStatus.WAITING_QC2);
        JobLens left = lens(2L, EyeSide.L, LensStatus.WAITING_QC1);
        givenJob(List.of(left, right));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(coatOneRoute(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED));

        service.passJobQc(JOB_ID, QC_ID, passRequest(reading("R", null)));

        QcInspection saved = savedInspections(1).get(0);
        assertThat(saved.getCheckpoint()).isEqualTo(QcCheckpoint.QC2);
        assertThat(saved.getMeasuredSph()).isEqualByComparingTo("0");
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.PASS_2);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
    }

    @Test
    @DisplayName("UTC020 passJobQc: JOB not found")
    void utc020PassJobQcJobNotFound() {
        when(productionJobRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.passJobQc(99L, QC_ID, null))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC021 passJobQc: JOB without lenses")
    void utc021PassJobQcNoLens() {
        givenJob(List.of());

        assertThat(errorOf(() -> service.passJobQc(JOB_ID, QC_ID, null))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC022 passJobQc: inspector not found")
    void utc022PassJobQcInspectorNotFound() {
        givenJob(List.of(lens(1L, EyeSide.R, LensStatus.WAITING_QC1)));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.passJobQc(JOB_ID, QC_ID, null))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC023 passJobQc: no lens is waiting for QC")
    void utc023PassJobQcNoLensWaiting() {
        givenJob(List.of(lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION), lens(2L, EyeSide.L, LensStatus.PASS_1)));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));

        assertThat(errorOf(() -> service.passJobQc(JOB_ID, QC_ID, null))).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(qcInspectionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC024 passJobQc: QC1 while Surface is still running")
    void utc024PassJobQcSurfaceNotFinished() {
        JobLens right = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenJob(List.of(right));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID))
                .thenReturn(surfaceOnly(StageExecutionStatus.IN_PROCESS));

        assertThat(errorOf(() -> service.passJobQc(JOB_ID, QC_ID, null))).isEqualTo(ErrorCode.SURFACE_NOT_FINISHED);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
        verify(qcInspectionRepository, never()).save(any());
    }

    // ---- submitQcFail ----

    private void givenFailLookups(long stageId) {
        when(employeeRepository.findById(RESPONSIBLE_WORKER_ID)).thenReturn(Optional.of(responsibleWorker));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(defectCodeRepository.findById(7L)).thenReturn(Optional.of(scratch));
        when(productionStageRepository.findById(stageId)).thenReturn(Optional.of(stage((int) stageId)));
    }

    @Test
    @DisplayName("UTC025 submitQcFail: QC1 fail stops the JOB and every running stage, and opens a QC defect report")
    void utc025SubmitQcFailQc1() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        List<StageExecution> runs = surfaceOnly(StageExecutionStatus.FINISHED);
        StageExecution running = run(30L, 3, "L", StageExecutionStatus.IN_PROCESS);
        StageExecution waiting = run(40L, 4, "BOTH", StageExecutionStatus.NOT_STARTED);
        runs.addAll(List.of(running, waiting));
        givenLens(lens, runs);
        givenFailLookups(2L);
        inspectionSaveReturnsArgument();
        reportSaveReturnsArgument();

        DefectReport report = failQc(1L, QcCheckpoint.QC1, 2L);

        QcInspection inspection = savedInspections(1).get(0);
        assertThat(inspection.getResult()).isEqualTo(QcResult.FAIL);
        assertThat(inspection.getRemarks()).isEqualTo("Scratch on the front");
        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(running.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(running.getStopReason()).isEqualTo("QC Fail: Scratch");
        assertThat(waiting.getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
        assertThat(report.getSource()).isEqualTo(DefectSource.QC);
        assertThat(report.getEye()).isEqualTo("R");
        assertThat(report.getQcInspection()).isSameAs(inspection);
        assertThat(report.getDefectCode()).isSameAs(scratch);
        assertThat(report.getResponsibleStage().getStageNo()).isEqualTo(2);
        assertThat(report.getResponsibleWorker()).isSameAs(responsibleWorker);
        assertThat(report.getReportedBy()).isSameAs(inspector);
        verify(productionJobRepository).save(job);
    }

    @Test
    @DisplayName("UTC026 submitQcFail: QC2 fail sets the lens to FAIL_2")
    void utc026SubmitQcFailQc2() {
        JobLens lens = lens(1L, EyeSide.L, LensStatus.WAITING_QC2);
        givenLens(lens, coatOneRoute(StageExecutionStatus.FINISHED, StageExecutionStatus.NOT_STARTED));
        givenFailLookups(3L);
        inspectionSaveReturnsArgument();
        reportSaveReturnsArgument();

        DefectReport report = failQc(1L, QcCheckpoint.QC2, 3L);

        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.FAIL_2);
        assertThat(savedInspections(1).get(0).getCheckpoint()).isEqualTo(QcCheckpoint.QC2);
        assertThat(report.getEye()).isEqualTo("L");
    }

    @Test
    @DisplayName("UTC027 submitQcFail: a lens without an eye, or whose eye has no side, is reported as eye L")
    void utc027SubmitQcFailLensWithoutEye() {
        JobLens noEye = lens(1L, null, LensStatus.WAITING_QC1);
        JobLens noSide = lens(2L, EyeSide.R, LensStatus.WAITING_QC1);
        noSide.getOrderEye().setSide(null);
        givenLens(noEye, surfaceOnly(StageExecutionStatus.FINISHED));
        when(jobLensRepository.findById(2L)).thenReturn(Optional.of(noSide));
        givenFailLookups(2L);
        inspectionSaveReturnsArgument();
        reportSaveReturnsArgument();

        assertThat(failQc(1L, QcCheckpoint.QC1, 2L).getEye()).isEqualTo("L");
        assertThat(failQc(2L, QcCheckpoint.QC1, 2L).getEye()).isEqualTo("L");
    }

    @Test
    @DisplayName("UTC028 submitQcFail: responsible worker is missing")
    void utc028SubmitQcFailWithoutResponsibleWorker() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenLens(lens, surfaceOnly(StageExecutionStatus.FINISHED));

        assertThat(errorOf(() -> service.submitQcFail(1L, QcCheckpoint.QC1, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                7L, 2L, "Scratch on the front", QC_ID))).isEqualTo(ErrorCode.VALIDATION_FAILED);
        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.WAITING_QC1);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC029 submitQcFail: responsible worker not found")
    void utc029SubmitQcFailResponsibleWorkerNotFound() {
        givenLens(lens(1L, EyeSide.R, LensStatus.WAITING_QC1), surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findById(RESPONSIBLE_WORKER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> failQc(1L, QcCheckpoint.QC1, 2L))).isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC030 submitQcFail: inspector not found")
    void utc030SubmitQcFailInspectorNotFound() {
        givenLens(lens(1L, EyeSide.R, LensStatus.WAITING_QC1), surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findById(RESPONSIBLE_WORKER_ID)).thenReturn(Optional.of(responsibleWorker));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> failQc(1L, QcCheckpoint.QC1, 2L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC031 submitQcFail: defect code not found")
    void utc031SubmitQcFailDefectCodeNotFound() {
        givenLens(lens(1L, EyeSide.R, LensStatus.WAITING_QC1), surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findById(RESPONSIBLE_WORKER_ID)).thenReturn(Optional.of(responsibleWorker));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(defectCodeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.submitQcFail(1L, QcCheckpoint.QC1, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                999L, 2L, RESPONSIBLE_WORKER_ID, "x", QC_ID))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC032 submitQcFail: responsible stage not found")
    void utc032SubmitQcFailStageNotFound() {
        givenLens(lens(1L, EyeSide.R, LensStatus.WAITING_QC1), surfaceOnly(StageExecutionStatus.FINISHED));
        when(employeeRepository.findById(RESPONSIBLE_WORKER_ID)).thenReturn(Optional.of(responsibleWorker));
        when(employeeRepository.findById(QC_ID)).thenReturn(Optional.of(inspector));
        when(defectCodeRepository.findById(7L)).thenReturn(Optional.of(scratch));
        when(productionStageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> failQc(1L, QcCheckpoint.QC1, 99L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC033 submitQcFail: QC1 while Surface is still running")
    void utc033SubmitQcFailSurfaceNotFinished() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.WAITING_QC1);
        givenLens(lens, surfaceOnly(StageExecutionStatus.IN_PROCESS));

        assertThat(errorOf(() -> failQc(1L, QcCheckpoint.QC1, 2L))).isEqualTo(ErrorCode.SURFACE_NOT_FINISHED);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.ACTIVE);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC034 submitQcFail: lens not found")
    void utc034SubmitQcFailLensNotFound() {
        when(jobLensRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> failQc(99L, QcCheckpoint.QC1, 2L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---- submitWorkerDefectReport ----

    private DefectReport workerReport(long lensId, long stageId) {
        return service.submitWorkerDefectReport(lensId, 7L, stageId, "Chipped edge", WORKER_ID);
    }

    private void givenWorkerReport(JobLens lens, int stageNo, List<StageExecution> runs) {
        when(jobLensRepository.findById(lens.getId())).thenReturn(Optional.of(lens));
        when(employeeRepository.findById(WORKER_ID)).thenReturn(Optional.of(worker));
        when(defectCodeRepository.findById(7L)).thenReturn(Optional.of(scratch));
        when(productionStageRepository.findById((long) stageNo)).thenReturn(Optional.of(stage(stageNo)));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(runs);
        reportSaveReturnsArgument();
    }

    @Test
    @DisplayName("UTC035 submitWorkerDefectReport: defect at stage 2 sets the lens to FAIL_1")
    void utc035WorkerReportStage2() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION);
        givenWorkerReport(lens, 2, surfaceOnly(StageExecutionStatus.IN_PROCESS));

        workerReport(1L, 2L);

        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
    }

    @Test
    @DisplayName("UTC036 submitWorkerDefectReport: defect at stage 3 sets the lens to FAIL_2")
    void utc036WorkerReportStage3() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION);
        givenWorkerReport(lens, 3, coatOneRoute(StageExecutionStatus.IN_PROCESS, StageExecutionStatus.NOT_STARTED));

        workerReport(1L, 3L);

        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.FAIL_2);
    }

    @Test
    @DisplayName("UTC037 submitWorkerDefectReport: stops the JOB and opens a WORKER defect report")
    void utc037WorkerReportStopsJob() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION);
        List<StageExecution> runs = surfaceOnly(StageExecutionStatus.IN_PROCESS);
        givenWorkerReport(lens, 2, runs);

        DefectReport report = workerReport(1L, 2L);

        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        assertThat(runs.get(1).getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(runs.get(1).getStopReason()).isEqualTo("Worker defect: Scratch");
        assertThat(runs.get(0).getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(report.getSource()).isEqualTo(DefectSource.WORKER);
        assertThat(report.getEye()).isEqualTo("R");
        assertThat(report.getQcInspection()).isNull();
        assertThat(report.getResponsibleWorker()).isSameAs(worker);
        assertThat(report.getReportedBy()).isSameAs(worker);
        assertThat(report.getDescription()).isEqualTo("Chipped edge");
        verify(jobLensRepository).save(lens);
    }

    @Test
    @DisplayName("UTC038 submitWorkerDefectReport: a lens without an eye, or whose eye has no side, "
            + "is reported as eye L")
    void utc038WorkerReportLensWithoutSide() {
        JobLens noSide = lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION);
        noSide.getOrderEye().setSide(null);
        JobLens noEye = lens(2L, null, LensStatus.IN_PRODUCTION);
        givenWorkerReport(noSide, 2, surfaceOnly(StageExecutionStatus.IN_PROCESS));
        when(jobLensRepository.findById(2L)).thenReturn(Optional.of(noEye));

        assertThat(workerReport(1L, 2L).getEye()).isEqualTo("L");
        assertThat(workerReport(2L, 2L).getEye()).isEqualTo("L");
    }

    @Test
    @DisplayName("UTC039 submitWorkerDefectReport: lens not found")
    void utc039WorkerReportLensNotFound() {
        when(jobLensRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> workerReport(99L, 2L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC040 submitWorkerDefectReport: worker not found")
    void utc040WorkerReportWorkerNotFound() {
        when(jobLensRepository.findById(1L)).thenReturn(Optional.of(lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION)));
        when(employeeRepository.findById(WORKER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> workerReport(1L, 2L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC041 submitWorkerDefectReport: defect code not found")
    void utc041WorkerReportDefectCodeNotFound() {
        when(jobLensRepository.findById(1L)).thenReturn(Optional.of(lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION)));
        when(employeeRepository.findById(WORKER_ID)).thenReturn(Optional.of(worker));
        when(defectCodeRepository.findById(7L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> workerReport(1L, 2L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC042 submitWorkerDefectReport: responsible stage not found")
    void utc042WorkerReportStageNotFound() {
        JobLens lens = lens(1L, EyeSide.R, LensStatus.IN_PRODUCTION);
        when(jobLensRepository.findById(1L)).thenReturn(Optional.of(lens));
        when(employeeRepository.findById(WORKER_ID)).thenReturn(Optional.of(worker));
        when(defectCodeRepository.findById(7L)).thenReturn(Optional.of(scratch));
        when(productionStageRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> workerReport(1L, 99L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(lens.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        verify(defectReportRepository, never()).save(any());
    }

    // ---- getDefectReports ----

    @Test
    @DisplayName("UTC043 getDefectReports: returns the page found by the filter")
    void utc043GetDefectReports() {
        Specification<DefectReport> spec = (root, query, builder) -> null;
        Pageable pageable = PageRequest.of(0, 20);
        Page<DefectReport> page = new PageImpl<>(List.of(DefectReport.builder().id(5L).build()), pageable, 1);
        when(defectReportRepository.findAll(spec, pageable)).thenReturn(page);

        assertThat(service.getDefectReports(spec, pageable)).isSameAs(page);
    }

    // ---- getDefectReportDetail ----

    @Test
    @DisplayName("UTC044 getDefectReportDetail: returns the report")
    void utc044GetDefectReportDetail() {
        DefectReport report = DefectReport.builder().id(5L).build();
        when(defectReportRepository.findWithDetailsById(5L)).thenReturn(Optional.of(report));

        assertThat(service.getDefectReportDetail(5L)).isSameAs(report);
    }

    @Test
    @DisplayName("UTC045 getDefectReportDetail: report not found")
    void utc045GetDefectReportDetailNotFound() {
        when(defectReportRepository.findWithDetailsById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.getDefectReportDetail(99L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ---- listDefectGroups ----

    @Test
    @DisplayName("UTC046 listDefectGroups: returns every group ordered by code")
    void utc046ListDefectGroups() {
        List<DefectGroup> groups = List.of(DefectGroup.builder().id(1L).code("G1").build(),
                DefectGroup.builder().id(2L).code("G2").build());
        when(defectGroupRepository.findAllByOrderByCodeAsc()).thenReturn(groups);

        assertThat(service.listDefectGroups()).isSameAs(groups);
    }

    // ---- listDefectCodesByGroup ----

    @Test
    @DisplayName("UTC047 listDefectCodesByGroup: returns the active codes of the group")
    void utc047ListDefectCodesByGroup() {
        when(defectCodeRepository.findByDefectGroupIdAndActiveTrue(1L)).thenReturn(List.of(scratch));

        assertThat(service.listDefectCodesByGroup(1L)).containsExactly(scratch);
    }
}
