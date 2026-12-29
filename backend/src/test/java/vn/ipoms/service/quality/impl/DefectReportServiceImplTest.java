package vn.ipoms.service.quality.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest.QcEyeReadingRequest;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.dto.response.order.OrderPhotoFile;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.dto.response.quality.DefectReportResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.infrastructure.storage.FileStorageService;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UC-WK-03 / UC-QC-02 Report a defect (photos, QC readings, stop the JOB) and UC-QC-04 / UC-LL-07 view defect reports.
 * Mock stubbing is lenient: the detail mapping reads many optional relations and each case stubs a shared fixture.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DefectReportServiceImplTest {

    private static final long USER_ID = 5L;
    private static final long JOB_ID = 700L;
    private static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;

    @Mock
    private DefectReportRepository defectReportRepository;
    @Mock
    private LabDispositionRepository labDispositionRepository;
    @Mock
    private ProductionJobRepository productionJobRepository;
    @Mock
    private JobLensRepository jobLensRepository;
    @Mock
    private StageExecutionRepository stageExecutionRepository;
    @Mock
    private ProductionStageRepository productionStageRepository;
    @Mock
    private DefectCodeRepository defectCodeRepository;
    @Mock
    private EmployeeRepository employeeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private QcInspectionRepository qcInspectionRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private DefectReportServiceImpl service;

    private ProductionJob job;
    private JobLens right;
    private JobLens left;
    private Employee reporter;
    private Employee responsibleWorker;
    private DefectCode scratch;

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        job = ProductionJob.builder().id(JOB_ID).jobNo("J-2612-001").jobActive(true)
                .status(ProductionJobStatus.ACTIVE).build();
        right = lens(1L, job, EyeSide.R, LensStatus.IN_PRODUCTION);
        left = lens(2L, job, EyeSide.L, LensStatus.IN_PRODUCTION);
        reporter = Employee.builder().id(50L).fullName("Reporter").department("PRODUCTION").build();
        responsibleWorker = Employee.builder().id(101L).fullName("Responsible worker").build();
        scratch = DefectCode.builder().id(7L).code("SC-01").name("Scratch").build();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    // ---- fixtures ----

    private JobLens lens(long id, ProductionJob owner, EyeSide side, LensStatus status) {
        OrderEye eye = side == null ? null : OrderEye.builder().id(id + 10).side(side).build();
        return JobLens.builder().id(id).productionJob(owner).orderEye(eye).lensStatus(status).build();
    }

    private ProductionStage stage(Integer stageNo, String name) {
        long id = stageNo == null ? 99L : stageNo;
        return ProductionStage.builder().id(id).stageNo(stageNo).name(name).build();
    }

    private ProductionStage stage(int stageNo) {
        return stage(stageNo, "Stage " + stageNo);
    }

    private StageExecution run(long id, ProductionJob owner, ProductionStage stage, String eye,
                               StageExecutionStatus status) {
        return StageExecution.builder().id(id).productionJob(owner).stage(stage)
                .seq(stage == null ? null : stage.getStageNo()).eye(eye).status(status).build();
    }

    private StageExecution run(long id, int stageNo, StageExecutionStatus status) {
        return run(id, job, stage(stageNo), "BOTH", status);
    }

    private MultipartFile photo(String name, String type, long size) {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(size == 0);
        when(file.getOriginalFilename()).thenReturn(name);
        when(file.getContentType()).thenReturn(type);
        when(file.getSize()).thenReturn(size);
        return file;
    }

    private ErrorCode errorOf(Runnable call) {
        try {
            call.run();
        } catch (AppException ex) {
            return ex.getErrorCode();
        }
        throw new AssertionError("Expected an AppException");
    }

    // ==== reportDefect ====

    /** JOB 700 with lenses R and L, defect code 7, stage 2, reporter account 5, responsible worker 101. */
    private void givenReportable(List<JobLens> lenses, List<StageExecution> runs) {
        when(productionJobRepository.findById(JOB_ID)).thenReturn(Optional.of(job));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(lenses);
        when(defectReportRepository.existsOpenByProductionJobId(JOB_ID)).thenReturn(false);
        when(defectCodeRepository.findById(7L)).thenReturn(Optional.of(scratch));
        when(defectCodeRepository.findById(1L)).thenReturn(Optional.of(scratch));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(stage(2, "Surface")));
        when(productionStageRepository.findById(3L)).thenReturn(Optional.of(stage(3, "Hard Coat")));
        when(employeeRepository.findByUserId(USER_ID)).thenReturn(Optional.of(reporter));
        when(employeeRepository.findById(101L)).thenReturn(Optional.of(responsibleWorker));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(runs);
        when(defectReportRepository.save(any(DefectReport.class))).thenAnswer(call -> {
            DefectReport report = call.getArgument(0);
            report.setId(999L);
            return report;
        });
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(call -> call.getArgument(0));
    }

    private List<StageExecution> surfaceRunning() {
        return new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED),
                run(2L, 2, StageExecutionStatus.IN_PROCESS)));
    }

    private List<StageExecution> surfaceFinished() {
        return new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED),
                run(2L, 2, StageExecutionStatus.FINISHED), run(3L, 3, StageExecutionStatus.NOT_STARTED)));
    }

    private ReportDefectRequest.ReportDefectRequestBuilder request(String eye) {
        return ReportDefectRequest.builder().eye(eye).defectCodeId(7L).originStageId(2L)
                .description("Chipped edge").responsibleEmployeeId(101L);
    }

    private DefectReport savedReport() {
        ArgumentCaptor<DefectReport> saved = ArgumentCaptor.forClass(DefectReport.class);
        verify(defectReportRepository).save(saved.capture());
        return saved.getValue();
    }

    private List<QcInspection> savedInspections(int count) {
        ArgumentCaptor<QcInspection> saved = ArgumentCaptor.forClass(QcInspection.class);
        verify(qcInspectionRepository, times(count)).save(saved.capture());
        return saved.getAllValues();
    }

    @Test
    @DisplayName("UTC001 reportDefect: worker reports one eye; the running stage and the JOB stop")
    void utc001WorkerReportsOneEye() {
        List<StageExecution> runs = surfaceRunning();
        givenReportable(List.of(right, left), runs);

        DefectReportResponse response = service.reportDefect(JOB_ID, request(" r ").build(), null, USER_ID);

        DefectReport report = savedReport();
        assertThat(response.getId()).isEqualTo(999L);
        assertThat(report.getSource()).isEqualTo(DefectSource.WORKER);
        assertThat(report.getEye()).isEqualTo("R");
        assertThat(report.getQcRecommendation()).isEqualTo("REWORK");
        assertThat(report.getDefectCode()).isSameAs(scratch);
        assertThat(report.getResponsibleStage().getStageNo()).isEqualTo(2);
        assertThat(report.getResponsibleWorker()).isSameAs(responsibleWorker);
        assertThat(report.getReportedBy()).isSameAs(reporter);
        assertThat(report.getQcInspection()).isNull();
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        StageExecution surface = runs.get(1);
        assertThat(surface.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
        assertThat(surface.getStopReason()).isEqualTo("Chipped edge");
        assertThat(surface.getWorker()).isSameAs(reporter);
        assertThat(surface.getStartedAt()).isNotNull();
        assertThat(surface.getCompletedAt()).isNotNull();
        assertThat(surface.getNgQty()).isEqualTo(1);
        verify(qcInspectionRepository, never()).save(any());
        verify(attachmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC002 reportDefect: without a request both eyes, defect code 1, stage 2 and a default text are used")
    void utc002ReportWithoutRequest() {
        List<StageExecution> runs = surfaceRunning();
        givenReportable(List.of(right, left), runs);

        service.reportDefect(JOB_ID, null, List.of(), USER_ID);

        DefectReport report = savedReport();
        assertThat(report.getEye()).isEqualTo("BOTH");
        assertThat(report.getDescription()).isEqualTo("Defect reported");
        assertThat(report.getResponsibleWorker()).isNull();
        verify(defectCodeRepository).findById(1L);
        verify(productionStageRepository).findById(2L);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(runs.get(1).getNgQty()).isEqualTo(2);
    }

    @Test
    @DisplayName("UTC003 reportDefect: the running stage keeps its worker and start time; "
            + "an unknown responsible worker is left empty; an eye without lens falls back to the JOB lenses")
    void utc003ReportKeepsRunWorker() {
        Employee surfaceWorker = Employee.builder().id(60L).fullName("Surface worker").build();
        LocalDateTime started = LocalDateTime.of(2026, 12, 29, 8, 0);
        StageExecution running = run(9L, job, null, "BOTH", StageExecutionStatus.IN_PROCESS);
        running.setWorker(surfaceWorker);
        running.setStartedAt(started);
        givenReportable(List.of(left), new ArrayList<>(List.of(running)));
        when(employeeRepository.findById(102L)).thenReturn(Optional.empty());

        service.reportDefect(JOB_ID, request("R").responsibleEmployeeId(102L).build(), null, USER_ID);

        assertThat(savedReport().getResponsibleWorker()).isNull();
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(running.getWorker()).isSameAs(surfaceWorker);
        assertThat(running.getStartedAt()).isEqualTo(started);
        assertThat(running.getStatus()).isEqualTo(StageExecutionStatus.STOPPED);
    }

    @Test
    @DisplayName("UTC004 reportDefect: when no stage is running the next stage is left untouched")
    void utc004ReportNextStageNotStarted() {
        List<StageExecution> runs = new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED),
                run(2L, 2, StageExecutionStatus.NOT_STARTED)));
        givenReportable(List.of(right, left), runs);

        service.reportDefect(JOB_ID, request("R").build(), null, USER_ID);

        assertThat(runs.get(1).getStatus()).isEqualTo(StageExecutionStatus.NOT_STARTED);
        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC005 reportDefect: every stage finished, only the JOB is stopped")
    void utc005ReportAllStagesFinished() {
        List<StageExecution> runs = new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED)));
        givenReportable(List.of(right, left), runs);

        service.reportDefect(JOB_ID, request("R").build(), null, USER_ID);

        assertThat(job.getStatus()).isEqualTo(ProductionJobStatus.STOPPED);
        verify(productionJobRepository).save(job);
        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC006 reportDefect: photos are stored under the report; empty parts are ignored")
    void utc006ReportStoresPhotos() {
        givenReportable(List.of(right, left), surfaceRunning());
        User uploader = User.builder().id(USER_ID).username("worker").build();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(uploader));
        MultipartFile named = photo("lens.jpg", "image/jpeg", 1000);
        MultipartFile unnamed = photo("", "image/png", 2000);
        when(fileStorageService.store(named, "defects/999")).thenReturn("defects/999/a.jpg");
        when(fileStorageService.store(unnamed, "defects/999")).thenReturn("defects/999/b.png");

        service.reportDefect(JOB_ID, request("R").build(),
                Arrays.asList(named, null, photo("x.jpg", "image/jpeg", 0), unnamed), USER_ID);

        ArgumentCaptor<Attachment> saved = ArgumentCaptor.forClass(Attachment.class);
        verify(attachmentRepository, times(2)).save(saved.capture());
        Attachment first = saved.getAllValues().get(0);
        assertThat(first.getFileUrl()).isEqualTo("defects/999/a.jpg");
        assertThat(first.getFileName()).isEqualTo("lens.jpg");
        assertThat(first.getMimeType()).isEqualTo("image/jpeg");
        assertThat(first.getFileSize()).isEqualTo(1000);
        assertThat(first.getUploadedBy()).isSameAs(uploader);
        assertThat(first.getDefectReport().getId()).isEqualTo(999L);
        assertThat(saved.getAllValues().get(1).getFileName()).isEqualTo("defect-photo");
    }

    @Test
    @DisplayName("UTC007 reportDefect: a rolled-back report removes its stored photos; a committed one keeps them")
    void utc007RolledBackReportRemovesPhotos() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(User.builder().id(USER_ID).build()));
        MultipartFile first = photo("a.jpg", "image/jpeg", 1000);
        MultipartFile second = photo("b".repeat(256) + ".jpg", "image/webp", 1000);
        when(fileStorageService.store(first, "defects/999")).thenReturn("defects/999/a.jpg");
        when(fileStorageService.store(second, "defects/999")).thenReturn("defects/999/b.webp");
        doThrow(new AppException(ErrorCode.FILE_STORAGE_ERROR)).when(fileStorageService).delete("defects/999/a.jpg");

        service.reportDefect(JOB_ID, request("R").build(), List.of(first, second), USER_ID);
        List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
        syncs.forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
        verify(fileStorageService, never()).delete(anyString());
        syncs.forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(fileStorageService).delete("defects/999/a.jpg");
        verify(fileStorageService).delete("defects/999/b.webp");
        ArgumentCaptor<Attachment> saved = ArgumentCaptor.forClass(Attachment.class);
        verify(attachmentRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues().get(1).getFileName()).isEqualTo("defect-photo");
    }

    @Test
    @DisplayName("UTC008 reportDefect: 5 photos of exactly 5 MB are accepted")
    void utc008FivePhotosOfFiveMb() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(User.builder().id(USER_ID).build()));
        when(fileStorageService.store(any(), anyString())).thenReturn("defects/999/p.jpg");
        List<MultipartFile> photos = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            photos.add(photo("p" + i + ".jpg", "image/jpeg", MAX_PHOTO_BYTES));
        }

        service.reportDefect(JOB_ID, request("R").build(), photos, USER_ID);

        verify(attachmentRepository, times(5)).save(any());
    }

    @Test
    @DisplayName("UTC009 reportDefect: 6 photos")
    void utc009SixPhotos() {
        List<MultipartFile> photos = Collections.nCopies(6, photo("p.jpg", "image/jpeg", 1000));

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), photos, USER_ID)))
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(productionJobRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("UTC010 reportDefect: a photo of 5 MB + 1 byte")
    void utc010PhotoTooLarge() {
        List<MultipartFile> photos = List.of(photo("p.jpg", "image/jpeg", MAX_PHOTO_BYTES + 1));

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), photos, USER_ID)))
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(defectReportRepository, never()).save(any());
    }

    @ParameterizedTest(name = "contentType = [{0}]")
    @NullSource
    @ValueSource(strings = {"application/pdf"})
    @DisplayName("UTC011 reportDefect: a photo that is not JPG, PNG or WEBP")
    void utc011PhotoWrongType(String contentType) {
        List<MultipartFile> photos = List.of(photo("p.pdf", contentType, 1000));

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), photos, USER_ID)))
                .isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC012 reportDefect: the uploader account is not found")
    void utc012UploaderNotFound() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(),
                List.of(photo("p.jpg", "image/jpeg", 1000)), USER_ID))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(fileStorageService, never()).store(any(), anyString());
    }

    @Test
    @DisplayName("UTC013 reportDefect: JOB not found")
    void utc013JobNotFound() {
        when(productionJobRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.reportDefect(99L, request("R").build(), null, USER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    @DisplayName("UTC014 reportDefect: the JOB is closed")
    void utc014JobClosed() {
        givenReportable(List.of(right, left), surfaceRunning());
        job.setJobActive(false);

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), null, USER_ID)))
                .isEqualTo(ErrorCode.JOB_STATE_CHANGED);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.IN_PRODUCTION);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC015 reportDefect: the JOB already has an open defect report")
    void utc015DefectAlreadyOpen() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(defectReportRepository.existsOpenByProductionJobId(JOB_ID)).thenReturn(true);

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), null, USER_ID)))
                .isEqualTo(ErrorCode.DEFECT_ALREADY_OPEN);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC016 reportDefect: the JOB has no lens")
    void utc016JobWithoutLens() {
        givenReportable(List.of(), surfaceRunning());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), null, USER_ID)))
                .isEqualTo(ErrorCode.BAD_REQUEST);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC017 reportDefect: defect code not found")
    void utc017DefectCodeNotFound() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(defectCodeRepository.findById(98L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").defectCodeId(98L).build(), null, USER_ID)))
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC018 reportDefect: origin stage not found")
    void utc018StageNotFound() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(productionStageRepository.findById(98L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").originStageId(98L).build(), null,
                USER_ID))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC019 reportDefect: the signed-in account is not an employee")
    void utc019ReporterNotEmployee() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(employeeRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), null, USER_ID)))
                .isEqualTo(ErrorCode.FORBIDDEN);
        verify(defectReportRepository, never()).save(any());
    }

    private List<StageExecution> arCoated() {
        return new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED),
                run(2L, 2, StageExecutionStatus.FINISHED), run(3L, 3, StageExecutionStatus.FINISHED),
                run(4L, 4, StageExecutionStatus.FINISHED), run(5L, 5, StageExecutionStatus.IN_PROCESS),
                run(6L, job, null, "BOTH", StageExecutionStatus.FINISHED)));
    }

    @Test
    @DisplayName("UTC020 reportDefect: after AR Coat the recommendation defaults to REMAKE")
    void utc020ArCoatedDefaultsToRemake() {
        givenReportable(List.of(right, left), arCoated());

        service.reportDefect(JOB_ID, request("R").originStageId(3L).build(), null, USER_ID);

        assertThat(savedReport().getQcRecommendation()).isEqualTo("REMAKE");
    }

    @Test
    @DisplayName("UTC021 reportDefect: REWORK is refused after AR Coat")
    void utc021ReworkAfterArCoat() {
        givenReportable(List.of(right, left), arCoated());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").qcRecommendation("rework").build(), null,
                USER_ID))).isEqualTo(ErrorCode.AR_COATED_ONCE);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC022 reportDefect: REMAKE may be recommended before AR Coat")
    void utc022RemakeBeforeArCoat() {
        givenReportable(List.of(right, left), surfaceRunning());

        service.reportDefect(JOB_ID, request("R").qcRecommendation(" remake ").build(), null, USER_ID);

        assertThat(savedReport().getQcRecommendation()).isEqualTo("REMAKE");
    }

    @Test
    @DisplayName("UTC023 reportDefect: unknown recommendation")
    void utc023UnknownRecommendation() {
        givenReportable(List.of(right, left), surfaceRunning());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").qcRecommendation("REPAIR").build(), null,
                USER_ID))).isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC024 reportDefect: a report at the QC1 station needs the responsible worker")
    void utc024QcReportWithoutResponsibleWorker() {
        List<StageExecution> runs = new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED),
                run(2L, job, stage(2, "QC1"), "BOTH", StageExecutionStatus.IN_PROCESS)));
        givenReportable(List.of(right, left), runs);

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").responsibleEmployeeId(null).build(), null,
                USER_ID))).isEqualTo(ErrorCode.VALIDATION_FAILED);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC025 reportDefect: a lens waiting for QC1 cannot fail QC1 while Surface is still running")
    void utc025QcReportSurfaceNotFinished() {
        right.setLensStatus(LensStatus.WAITING_QC1);
        givenReportable(List.of(right, left), surfaceRunning());

        assertThat(errorOf(() -> service.reportDefect(JOB_ID, request("R").build(), null, USER_ID)))
                .isEqualTo(ErrorCode.SURFACE_NOT_FINISHED);
        verify(defectReportRepository, never()).save(any());
    }

    @Test
    @DisplayName("UTC026 reportDefect: QC fails the right eye at QC1 and passes the left eye")
    void utc026QcFailsOneEyePassesOther() {
        reporter.setDepartment("qc");
        right.setLensStatus(LensStatus.WAITING_QC1);
        left.setLensStatus(LensStatus.WAITING_QC1);
        givenReportable(List.of(right, left), surfaceFinished());
        QcJobPassRequest inspection = QcJobPassRequest.builder().checkpoint(" qc1 ").eyes(List.of(
                QcEyeReadingRequest.builder().eye("R").result("FAIL").measuredSph(new BigDecimal("-1.50"))
                        .remarks("  ").build(),
                QcEyeReadingRequest.builder().eye("l").result("pass").measuredSph(new BigDecimal("-2.00"))
                        .measuredCyl(new BigDecimal("-0.25")).measuredAxis(180).remarks("OK").build())).build();

        service.reportDefect(JOB_ID, request("R").inspection(inspection).build(), null, USER_ID);

        List<QcInspection> inspections = savedInspections(2);
        QcInspection rightCheck = inspections.get(0);
        assertThat(rightCheck.getResult()).isEqualTo(QcResult.FAIL);
        assertThat(rightCheck.getCheckpoint()).isEqualTo(QcCheckpoint.QC1);
        assertThat(rightCheck.getRemarks()).isEqualTo("Chipped edge");
        assertThat(rightCheck.getMeasuredSph()).isEqualByComparingTo("-1.50");
        QcInspection leftCheck = inspections.get(1);
        assertThat(leftCheck.getResult()).isEqualTo(QcResult.PASS);
        assertThat(leftCheck.getRemarks()).isEqualTo("OK");
        assertThat(leftCheck.getMeasuredAxis()).isEqualTo(180);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.PASS_1);
        DefectReport report = savedReport();
        assertThat(report.getSource()).isEqualTo(DefectSource.QC);
        assertThat(report.getQcInspection()).isSameAs(rightCheck);
        assertThat(report.getResponsibleWorker()).isSameAs(responsibleWorker);
    }

    @Test
    @DisplayName("UTC027 reportDefect: a FAIL reading for the other eye fails it too; "
            + "the report links the reported eye")
    void utc027QcFailsBothReadingsLinksReportedEye() {
        reporter.setDepartment("Quality");
        right.setLensStatus(LensStatus.WAITING_QC1);
        left.setLensStatus(LensStatus.WAITING_QC1);
        JobLens secondRight = lens(3L, job, EyeSide.R, LensStatus.WAITING_QC1);
        givenReportable(List.of(right, left, secondRight), surfaceFinished());
        QcJobPassRequest inspection = QcJobPassRequest.builder().eyes(List.of(
                QcEyeReadingRequest.builder().eye("R").result("FAIL").remarks("Edge chip").build(),
                QcEyeReadingRequest.builder().eye("L").result("PASS").build())).build();

        service.reportDefect(JOB_ID, request("L").inspection(inspection).build(), null, USER_ID);

        List<QcInspection> inspections = savedInspections(3);
        assertThat(inspections.get(0).getRemarks()).isEqualTo("Edge chip");
        assertThat(secondRight.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(inspections.get(1).getResult()).isEqualTo(QcResult.FAIL);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
        assertThat(savedReport().getQcInspection()).isSameAs(inspections.get(1));
    }

    @Test
    @DisplayName("UTC028 reportDefect: a lens waiting for QC2 without readings gets one FAIL inspection at QC2")
    void utc028QcFailWithoutReadingsAtQc2() {
        right.setLensStatus(LensStatus.WAITING_QC2);
        givenReportable(List.of(right, left), surfaceFinished());

        service.reportDefect(JOB_ID, request("R").inspection(new QcJobPassRequest()).build(), null, USER_ID);

        QcInspection inspection = savedInspections(1).get(0);
        assertThat(inspection.getJobLens()).isSameAs(right);
        assertThat(inspection.getCheckpoint()).isEqualTo(QcCheckpoint.QC2);
        assertThat(inspection.getResult()).isEqualTo(QcResult.FAIL);
        assertThat(inspection.getMeasuredSph()).isEqualByComparingTo("0");
        assertThat(inspection.getMeasuredAxis()).isZero();
        assertThat(inspection.getRemarks()).isEqualTo("Chipped edge");
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_2);
    }

    @Test
    @DisplayName("UTC029 reportDefect: a report at the QC2 station uses QC2 from the origin stage; "
            + "an unknown checkpoint and empty readings are ignored")
    void utc029QcStationQc2FromOriginStage() {
        JobLens noEye = lens(3L, job, null, LensStatus.IN_PRODUCTION);
        JobLens noSide = lens(4L, job, EyeSide.L, LensStatus.IN_PRODUCTION);
        noSide.getOrderEye().setSide(null);
        List<StageExecution> runs = new ArrayList<>(List.of(run(1L, 1, StageExecutionStatus.FINISHED),
                run(2L, 2, StageExecutionStatus.FINISHED),
                run(3L, job, stage(3, "QC2"), "BOTH", StageExecutionStatus.IN_PROCESS)));
        givenReportable(List.of(noEye, noSide, right), runs);
        QcJobPassRequest inspection = QcJobPassRequest.builder().checkpoint("XYZ").eyes(Arrays.asList(null,
                QcEyeReadingRequest.builder().eye(null).result("FAIL").build(),
                QcEyeReadingRequest.builder().eye(" ").result("FAIL").build())).build();

        service.reportDefect(JOB_ID, request("BOTH").originStageId(3L).inspection(inspection).build(), null,
                USER_ID);

        QcInspection only = savedInspections(1).get(0);
        assertThat(only.getCheckpoint()).isEqualTo(QcCheckpoint.QC2);
        assertThat(only.getJobLens()).isSameAs(noEye);
        assertThat(noEye.getLensStatus()).isEqualTo(LensStatus.FAIL_2);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_2);
    }

    @Test
    @DisplayName("UTC030 reportDefect: QC2 given in the request; only a PASS reading for the other eye is sent")
    void utc030QcCheckpointQc2Given() {
        reporter.setDepartment("QC");
        right.setLensStatus(LensStatus.WAITING_QC2);
        left.setLensStatus(LensStatus.WAITING_QC2);
        givenReportable(List.of(right, left), surfaceFinished());
        QcJobPassRequest inspection = QcJobPassRequest.builder().checkpoint("QC2").eyes(List.of(
                QcEyeReadingRequest.builder().eye("L").result("PASS").build())).build();

        service.reportDefect(JOB_ID, request("R").inspection(inspection).build(), null, USER_ID);

        List<QcInspection> inspections = savedInspections(2);
        assertThat(inspections.get(0).getJobLens()).isSameAs(left);
        assertThat(inspections.get(0).getResult()).isEqualTo(QcResult.PASS);
        assertThat(inspections.get(0).getRemarks()).isNull();
        assertThat(inspections.get(1).getJobLens()).isSameAs(right);
        assertThat(inspections.get(1).getResult()).isEqualTo(QcResult.FAIL);
        assertThat(left.getLensStatus()).isEqualTo(LensStatus.PASS_2);
        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_2);
    }

    @Test
    @DisplayName("UTC031 reportDefect: origin stage without a stage number counts as stage 2")
    void utc031OriginStageWithoutNumber() {
        givenReportable(List.of(right, left), surfaceRunning());
        when(productionStageRepository.findById(99L)).thenReturn(Optional.of(stage(null, "Unknown")));
        right.setLensStatus(LensStatus.IN_PRODUCTION);

        service.reportDefect(JOB_ID, request("R").originStageId(99L).build(), null, USER_ID);

        assertThat(right.getLensStatus()).isEqualTo(LensStatus.FAIL_1);
    }

    // ==== getDefectReports ====

    private static final Pageable PAGE = PageRequest.of(0, 20);

    private void givenSearchReturns(List<DefectReport> reports) {
        when(defectReportRepository.searchDefectReports(any(), anyBoolean(), anyBoolean(), anyBoolean(), any(),
                any(), any())).thenReturn(new PageImpl<>(reports, PAGE, reports.size()));
    }

    @Test
    @DisplayName("UTC032 getDefectReports: no filter searches every report")
    void utc032ListWithoutFilter() {
        givenSearchReturns(List.of());

        Page<DefectReportDetailResponse> page = service.getDefectReports(null, null, null, null, PAGE);

        assertThat(page.getContent()).isEmpty();
        verify(defectReportRepository).searchDefectReports(isNull(), eq(false), eq(false), eq(false),
                eq(List.of(DispositionDecision.REWORK)), isNull(), any());
    }

    @Test
    @DisplayName("UTC033 getDefectReports: DECIDED only, with a keyword and a JOB")
    void utc033ListDecidedWithKeyword() {
        givenSearchReturns(List.of());

        service.getDefectReports(List.of("decided"), "", " J-26 ", JOB_ID, PAGE);

        verify(defectReportRepository).searchDefectReports(eq(JOB_ID), eq(true), eq(false), eq(false), any(),
                eq("%j-26%"), any());
    }

    @Test
    @DisplayName("UTC034 getDefectReports: AWAITING_LAB_DECISION only")
    void utc034ListAwaitingOnly() {
        givenSearchReturns(List.of());

        service.getDefectReports(List.of("AWAITING_LAB_DECISION"), "ALL", null, null, PAGE);

        verify(defectReportRepository).searchDefectReports(isNull(), eq(false), eq(true), eq(false), any(),
                isNull(), any());
    }

    @Test
    @DisplayName("UTC035 getDefectReports: both statuses mean no status filter")
    void utc035ListBothStatuses() {
        givenSearchReturns(List.of());

        service.getDefectReports(List.of("DECIDED,AWAITING_LAB_DECISION"), null, null, null, PAGE);

        verify(defectReportRepository).searchDefectReports(isNull(), eq(false), eq(false), eq(false), any(),
                isNull(), any());
    }

    @Test
    @DisplayName("UTC036 getDefectReports: an unknown status returns an empty page without searching")
    void utc036ListUnknownStatus() {
        Page<DefectReportDetailResponse> page = service.getDefectReports(List.of("OPEN"), null, null, null, PAGE);

        assertThat(page.getContent()).isEmpty();
        verify(defectReportRepository, never()).searchDefectReports(any(), anyBoolean(), anyBoolean(), anyBoolean(),
                any(), any(), any());
    }

    @ParameterizedTest(name = "decision = {0} -> {1}")
    @CsvSource({"REMAKE,REMAKE", "new_blank,REMAKE", "Rework,REWORK", "SAME_LENS,REWORK", "cancelled,CANCELLED",
            "REJECTED,CANCELLED"})
    @DisplayName("UTC037 getDefectReports: decision filter")
    void utc037ListDecisionFilter(String decision, DispositionDecision expected) {
        givenSearchReturns(List.of());

        service.getDefectReports(null, decision, null, null, PAGE);

        verify(defectReportRepository).searchDefectReports(isNull(), eq(false), eq(false), eq(true),
                eq(List.of(expected)), isNull(), any());
    }

    @Test
    @DisplayName("UTC038 getDefectReports: an unknown decision returns an empty page without searching")
    void utc038ListUnknownDecision() {
        Page<DefectReportDetailResponse> page = service.getDefectReports(null, "XYZ", null, null, PAGE);

        assertThat(page.getContent()).isEmpty();
        verify(defectReportRepository, never()).searchDefectReports(any(), anyBoolean(), anyBoolean(), anyBoolean(),
                any(), any(), any());
    }

    @Test
    @DisplayName("UTC039 getDefectReports: one page is mapped with batch queries; stages are loaded once for reports "
            + "without runs")
    void utc039ListMapsPageWithBatchQueries() {
        ProductionJob second = ProductionJob.builder().id(701L).jobNo("J-2612-002").attemptNo(null)
                .orderItem(OrderItem.builder().id(801L).eyes(null).build()).build();
        DefectReport decided = DefectReport.builder().id(1L).productionJob(job).eye("R")
                .responsibleStage(stage(null, "Unknown")).build();
        DefectReport awaiting = DefectReport.builder().id(2L).productionJob(second).build();
        DefectReport loose = DefectReport.builder().id(3L).build();
        givenSearchReturns(List.of(decided, awaiting, loose));
        LabDisposition disposition = LabDisposition.builder().defectReport(decided)
                .decision(DispositionDecision.REWORK).returnStage(stage(2, "Surface")).build();
        when(labDispositionRepository.findByDefectReportIdIn(List.of(1L, 2L, 3L))).thenReturn(List.of(disposition));
        when(jobLensRepository.findByProductionJobIdIn(any())).thenReturn(List.of(right));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(any())).thenReturn(List.of(
                run(1L, 1, StageExecutionStatus.FINISHED), run(2L, 2, StageExecutionStatus.NOT_STARTED)));
        Attachment photo = Attachment.builder().id(9L).fileName("lens.jpg").defectReport(decided).build();
        Attachment orphan = Attachment.builder().id(10L).fileName("x.jpg").build();
        when(defectReportRepository.findPhotosByDefectReportIdIn(any())).thenReturn(List.of(photo, orphan));
        when(qcInspectionRepository.findByJobLensIdInOrderByInspectedAtDesc(List.of(1L))).thenReturn(List.of(
                QcInspection.builder().id(5L).jobLens(right).build(), QcInspection.builder().id(6L).build()));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(stage(1), stage(2)));

        Page<DefectReportDetailResponse> page = service.getDefectReports(null, null, null, null, PAGE);

        List<DefectReportDetailResponse> content = page.getContent();
        assertThat(content).extracting(DefectReportDetailResponse::getStatus)
                .containsExactly("DECIDED", "AWAITING_LAB_DECISION", "AWAITING_LAB_DECISION");
        DefectReportDetailResponse first = content.get(0);
        assertThat(first.getDecision().getDecision()).isEqualTo("REWORK");
        assertThat(first.getDecision().getReworkStage().getStageCode()).isEqualTo("SURFACE");
        assertThat(first.getPhotoCount()).isEqualTo(1);
        assertThat(first.getJobStage().getStageNo()).isEqualTo(2);
        assertThat(first.getRouteStageIds()).containsExactly(1L, 2L);
        assertThat(first.getFailLevel()).isEqualTo("FAIL_1");
        assertThat(first.getOriginStage().getStageCode()).isEqualTo("UNKNOWN");
        DefectReportDetailResponse second2 = content.get(1);
        assertThat(second2.getRouteStageIds()).containsExactly(1L, 2L);
        assertThat(second2.getLensName()).isEqualTo("Standard Lens");
        assertThat(second2.getPrescription()).isEmpty();
        assertThat(second2.getReworkCount()).isZero();
        assertThat(second2.getJobStage().getStageCode()).isEqualTo("SURFACE");
        assertThat(content.get(2).getJobId()).isNull();
        verify(productionStageRepository, times(1)).findAllByOrderByStageNoAsc();
    }

    @Test
    @DisplayName("UTC040 getDefectReports: reports without a JOB skip the lens, run and inspection queries")
    void utc040ListReportsWithoutJob() {
        givenSearchReturns(List.of(DefectReport.builder().id(3L).build()));
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(stage(1)));

        Page<DefectReportDetailResponse> page = service.getDefectReports(null, null, null, null, PAGE);

        assertThat(page.getContent()).hasSize(1);
        verify(jobLensRepository, never()).findByProductionJobIdIn(any());
        verify(stageExecutionRepository, never()).findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(any());
        verify(qcInspectionRepository, never()).findByJobLensIdInOrderByInspectedAtDesc(any());
    }

    // ==== getDefectReportDetail ====

    @Test
    @DisplayName("UTC041 getDefectReportDetail: a decided QC2 report with every relation filled")
    void utc041DetailFull() {
        RxOrder order = RxOrder.builder().id(900L).orderCode("RX-2612-0001").urgent(true).build();
        Coating coating = Coating.builder().id(3L).name("Hard coat only").hasArCoat(false).build();
        LensProduct product = LensProduct.builder().id(50L).nameDaisy("Daisy 1.60").coating(coating).build();
        OrderEye rightEye = OrderEye.builder().id(11L).side(EyeSide.R).sph(new BigDecimal("-1.75"))
                .cyl(new BigDecimal("-0.50")).axis(90).addPower(new BigDecimal("1.25")).build();
        OrderItem item = OrderItem.builder().id(800L).rxOrder(order).lensProduct(product)
                .eyes(new ArrayList<>(List.of(rightEye))).build();
        job.setOrderItem(item);
        job.setAttemptNo(3);
        right.setOrderEye(rightEye);
        right.setBlank(Blank.builder().id(4L).blankCode("BL-160").build());
        Employee inspector = Employee.builder().id(51L).fullName("QC Lan").build();
        LocalDateTime inspectedAt = LocalDateTime.of(2026, 12, 29, 10, 0);
        QcInspection reportCheck = QcInspection.builder().id(31L).jobLens(right).checkpoint(QcCheckpoint.QC2)
                .result(QcResult.FAIL).inspectedBy(inspector).inspectedAt(inspectedAt).build();
        QcInspection oldQc1 = QcInspection.builder().id(30L).jobLens(right).checkpoint(QcCheckpoint.QC1)
                .result(QcResult.PASS).build();
        QcInspection leftCheck = QcInspection.builder().id(32L).jobLens(left).checkpoint(QcCheckpoint.QC2)
                .result(QcResult.PASS).build();
        DefectReport report = DefectReport.builder().id(1L).productionJob(job).eye("R").source(DefectSource.WORKER)
                .defectCode(scratch).responsibleStage(stage(3, "Hard Coat")).description("Peeling")
                .responsibleWorker(Employee.builder().id(101L).employeeCode("EMP-101").fullName("Nam").build())
                .reportedBy(Employee.builder().id(60L).fullName("Worker Nam").build())
                .qcRecommendation("REMAKE").qcInspection(reportCheck).build();
        LabDisposition disposition = LabDisposition.builder().defectReport(report)
                .decision(DispositionDecision.REMAKE).eye("R").returnStage(stage(2, "Surface"))
                .remakeJob(ProductionJob.builder().id(750L).jobNo("J-2612-050").build())
                .reason("New blank").decidedBy(User.builder().id(40L).username("lab.leader").build()).build();
        when(defectReportRepository.findById(1L)).thenReturn(Optional.of(report));
        when(labDispositionRepository.findByDefectReportId(1L)).thenReturn(Optional.of(disposition));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(left, right));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of(
                run(1L, 1, StageExecutionStatus.FINISHED), run(2L, 2, StageExecutionStatus.FINISHED),
                run(4L, 4, StageExecutionStatus.FINISHED), run(5L, 5, StageExecutionStatus.IN_PROCESS)));
        when(attachmentRepository.findByDefectReportId(1L)).thenReturn(List.of(
                Attachment.builder().id(9L).fileName("lens.jpg").build()));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(1L)).thenReturn(List.of(oldQc1, reportCheck));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(2L)).thenReturn(List.of(leftCheck));

        DefectReportDetailResponse detail = service.getDefectReportDetail(1L);

        assertThat(detail.getStatus()).isEqualTo("DECIDED");
        assertThat(detail.getSource()).isEqualTo("WORKER");
        assertThat(detail.getCheckpoint()).isEqualTo("QC2");
        assertThat(detail.getFailLevel()).isEqualTo("FAIL_2");
        assertThat(detail.getQcRecommendation()).isEqualTo("REMAKE");
        assertThat(detail.getOrderId()).isEqualTo(900L);
        assertThat(detail.getOrderCode()).isEqualTo("RX-2612-0001");
        assertThat(detail.getPriority()).isEqualTo("URGENT");
        assertThat(detail.getItemId()).isEqualTo(800L);
        assertThat(detail.getLensId()).isEqualTo(50L);
        assertThat(detail.getLensName()).isEqualTo("Daisy 1.60");
        assertThat(detail.getCoatingName()).isEqualTo("Hard coat only");
        assertThat(detail.isSkipArCoat()).isTrue();
        assertThat(detail.getJobNumber()).isEqualTo("J-2612-001");
        assertThat(detail.getJobStage().getStageNo()).isEqualTo(5);
        assertThat(detail.getRouteStageIds()).containsExactly(1L, 2L, 4L, 5L);
        assertThat(detail.getDefectCode().getCode()).isEqualTo("SC-01");
        assertThat(detail.getOriginStage().getStageCode()).isEqualTo("HARD_COAT");
        assertThat(detail.getResponsible().getCode()).isEqualTo("EMP-101");
        assertThat(detail.getResponsible().getEmployeeId()).isEqualTo(101L);
        assertThat(detail.getPhotos()).extracting(DefectReportDetailResponse.PhotoInfo::fileName)
                .containsExactly("lens.jpg");
        assertThat(detail.getReportedBy()).isEqualTo("Worker Nam");
        assertThat(detail.getConfirmedBy()).isEqualTo("QC Lan");
        assertThat(detail.getConfirmedAt()).isEqualTo(inspectedAt);
        assertThat(detail.getDecision().getDecision()).isEqualTo("REMAKE");
        assertThat(detail.getDecision().getReworkStage().getStageCode()).isEqualTo("SURFACE");
        assertThat(detail.getDecision().getNewJobNumber()).isEqualTo("J-2612-050");
        assertThat(detail.getDecision().getDecidedBy()).isEqualTo("lab.leader");
        assertThat(detail.getBlankCode()).isEqualTo("BL-160");
        assertThat(detail.getReworkCount()).isEqualTo(2);
        assertThat(detail.isArCoated()).isTrue();
        assertThat(detail.getPrescription()).hasSize(1);
        assertThat(detail.getPrescription().get(0).getEye()).isEqualTo("R");
        assertThat(detail.getPrescription().get(0).getSph()).isEqualTo(-1.75);
        assertThat(detail.getPrescription().get(0).getAdd()).isEqualTo(1.25);
        assertThat(detail.getInspections()).extracting(DefectReportDetailResponse.InspectionInfo::getEye)
                .containsExactly("R", "L");
        assertThat(detail.getInspections().get(0).getResult()).isEqualTo("FAIL");
        assertThat(detail.getInspections().get(0).getInspectedBy()).isEqualTo("QC Lan");
        assertThat(detail.getInspections().get(1).getResult()).isEqualTo("PASS");
    }

    @Test
    @DisplayName("UTC042 getDefectReportDetail: a report without JOB or any relation uses the default values")
    void utc042DetailEmpty() {
        DefectReport report = DefectReport.builder().id(2L).build();
        when(defectReportRepository.findById(2L)).thenReturn(Optional.of(report));
        when(labDispositionRepository.findByDefectReportId(2L)).thenReturn(Optional.empty());
        when(attachmentRepository.findByDefectReportId(2L)).thenReturn(List.of());
        when(productionStageRepository.findAllByOrderByStageNoAsc()).thenReturn(List.of(stage(1), stage(2)));

        DefectReportDetailResponse detail = service.getDefectReportDetail(2L);

        assertThat(detail.getStatus()).isEqualTo("AWAITING_LAB_DECISION");
        assertThat(detail.getSource()).isEqualTo("QC");
        assertThat(detail.getEye()).isEqualTo("BOTH");
        assertThat(detail.getFailLevel()).isEqualTo("FAIL_1");
        assertThat(detail.getQcRecommendation()).isEqualTo("REWORK");
        assertThat(detail.getPriority()).isEqualTo("NORMAL");
        assertThat(detail.getLensName()).isEqualTo("Standard Lens");
        assertThat(detail.getReportedBy()).isEqualTo("Worker");
        assertThat(detail.getJobStage().getStageCode()).isEqualTo("SURFACE");
        assertThat(detail.getRouteStageIds()).containsExactly(1L, 2L);
        assertThat(detail.getDefectCode()).isNull();
        assertThat(detail.getConfirmedBy()).isNull();
        assertThat(detail.getDecision()).isNull();
        assertThat(detail.getInspections()).isEmpty();
        verify(jobLensRepository, never()).findByProductionJobId(anyLong());
        verify(stageExecutionRepository, never()).findByProductionJobIdOrderBySeqAsc(anyLong());
    }

    @Test
    @DisplayName("UTC043 getDefectReportDetail: missing values in the decision, worker, QC check, product and "
            + "prescription fall back to defaults")
    void utc043DetailPartial() {
        RxOrder order = RxOrder.builder().id(900L).urgent(false).build();
        LensProduct product = LensProduct.builder().id(50L).nameDaisy("Daisy 1.50")
                .coating(Coating.builder().id(1L).name("Crizal").hasArCoat(true).build()).build();
        OrderEye blankEye = OrderEye.builder().id(12L).side(null).sph(null).cyl(null).build();
        job.setOrderItem(OrderItem.builder().id(800L).rxOrder(order).lensProduct(product)
                .eyes(new ArrayList<>(List.of(blankEye))).build());
        job.setAttemptNo(1);
        JobLens noEye = lens(3L, job, null, LensStatus.FAIL_2);
        QcInspection check = QcInspection.builder().id(33L).build();
        DefectReport report = DefectReport.builder().id(4L).productionJob(job).eye("L").source(DefectSource.QC)
                .responsibleStage(stage(3, "Hard Coat")).qcRecommendation("  ")
                .responsibleWorker(Employee.builder().id(101L).fullName("Nam").build())
                .qcInspection(check).build();
        when(defectReportRepository.findById(4L)).thenReturn(Optional.of(report));
        when(labDispositionRepository.findByDefectReportId(4L)).thenReturn(Optional.of(new LabDisposition()));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(noEye));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of(
                run(2L, 2, StageExecutionStatus.STOPPED), run(4L, 4, StageExecutionStatus.NOT_STARTED),
                run(8L, job, null, "BOTH", StageExecutionStatus.NOT_STARTED)));
        when(attachmentRepository.findByDefectReportId(4L)).thenReturn(List.of());
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(3L)).thenReturn(List.of());

        DefectReportDetailResponse detail = service.getDefectReportDetail(4L);

        assertThat(detail.getDecision().getDecision()).isNull();
        assertThat(detail.getDecision().getReworkStage()).isNull();
        assertThat(detail.getDecision().getNewJobNumber()).isNull();
        assertThat(detail.getDecision().getDecidedBy()).isEqualTo("Lab Leader");
        assertThat(detail.getResponsible().getCode()).isEqualTo("EMP101");
        assertThat(detail.getCheckpoint()).isNull();
        assertThat(detail.getConfirmedBy()).isEqualTo("QC Inspector");
        assertThat(detail.getFailLevel()).isEqualTo("FAIL_2");
        assertThat(detail.getQcRecommendation()).isEqualTo("REWORK");
        assertThat(detail.getPriority()).isEqualTo("NORMAL");
        assertThat(detail.getCoatingName()).isEqualTo("Crizal");
        assertThat(detail.isSkipArCoat()).isFalse();
        assertThat(detail.getReworkCount()).isZero();
        assertThat(detail.isArCoated()).isFalse();
        assertThat(detail.getJobStage().getStageNo()).isEqualTo(2);
        assertThat(detail.getBlankCode()).isNull();
        assertThat(detail.getPrescription().get(0).getEye()).isEqualTo("L");
        assertThat(detail.getPrescription().get(0).getSph()).isZero();
        assertThat(detail.getPrescription().get(0).getAxis()).isNull();
        assertThat(detail.getInspections()).hasSize(1);
        assertThat(detail.getInspections().get(0).getEye()).isEqualTo("L");
        assertThat(detail.getInspections().get(0).getCheckpoint()).isNull();
        assertThat(detail.getInspections().get(0).getResult()).isNull();
        assertThat(detail.getInspections().get(0).getInspectedBy()).isNull();
    }

    @Test
    @DisplayName("UTC044 getDefectReportDetail: QC1 report; inspections without checkpoint filter use the latest one")
    void utc044DetailQc1LatestInspection() {
        JobLens noEye = lens(3L, job, null, LensStatus.FAIL_1);
        JobLens noSide = lens(4L, job, EyeSide.R, LensStatus.FAIL_1);
        noSide.getOrderEye().setSide(null);
        QcInspection qc1 = QcInspection.builder().id(34L).checkpoint(QcCheckpoint.QC1).result(QcResult.FAIL).build();
        QcInspection noCheckpoint = QcInspection.builder().id(35L).jobLens(right).result(QcResult.FAIL).build();
        DefectReport qc1Report = DefectReport.builder().id(5L).productionJob(job).qcInspection(qc1).build();
        when(defectReportRepository.findById(5L)).thenReturn(Optional.of(qc1Report));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(noSide, right, noEye));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of(
                run(9L, job, null, "BOTH", StageExecutionStatus.IN_PROCESS)));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(1L)).thenReturn(List.of(qc1));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(3L)).thenReturn(List.of(qc1));
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(4L)).thenReturn(List.of(qc1));

        DefectReportDetailResponse detail = service.getDefectReportDetail(5L);

        assertThat(detail.getFailLevel()).isEqualTo("FAIL_1");
        assertThat(detail.getJobStage().getStageCode()).isEqualTo("SURFACE");
        assertThat(detail.getInspections()).extracting(DefectReportDetailResponse.InspectionInfo::getEye)
                .containsExactly("L", "R", "L");

        qc1Report.setQcInspection(noCheckpoint);
        when(qcInspectionRepository.findByJobLensIdOrderByInspectedAtDesc(1L)).thenReturn(List.of(noCheckpoint));
        assertThat(service.getDefectReportDetail(5L).getInspections()).extracting(
                DefectReportDetailResponse.InspectionInfo::getResult).containsExactly("FAIL", "FAIL", "FAIL");
    }

    @Test
    @DisplayName("UTC045 getDefectReportDetail: report not found")
    void utc045DetailNotFound() {
        when(defectReportRepository.findById(99L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.getDefectReportDetail(99L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    // ==== getPhoto ====

    @Test
    @DisplayName("UTC046 getPhoto: returns the stored photo")
    void utc046GetPhoto() {
        Resource content = new ByteArrayResource(new byte[] {1, 2, 3});
        Attachment photo = Attachment.builder().id(9L).fileUrl("defects/1/a.jpg").fileName("lens.jpg")
                .mimeType("image/jpeg").build();
        when(attachmentRepository.findByIdAndDefectReportId(9L, 1L)).thenReturn(Optional.of(photo));
        when(fileStorageService.load("defects/1/a.jpg")).thenReturn(content);

        OrderPhotoFile file = service.getPhoto(1L, 9L);

        assertThat(file.resource()).isSameAs(content);
        assertThat(file.fileName()).isEqualTo("lens.jpg");
        assertThat(file.mimeType()).isEqualTo("image/jpeg");
    }

    @Test
    @DisplayName("UTC047 getPhoto: the photo does not belong to the report")
    void utc047GetPhotoNotFound() {
        when(attachmentRepository.findByIdAndDefectReportId(9L, 2L)).thenReturn(Optional.empty());

        assertThat(errorOf(() -> service.getPhoto(2L, 9L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @ParameterizedTest(name = "mimeType = [{0}]")
    @NullSource
    @ValueSource(strings = {"application/pdf"})
    @DisplayName("UTC048 getPhoto: the attachment is not an image")
    void utc048GetPhotoNotImage(String mimeType) {
        Attachment file = Attachment.builder().id(9L).fileUrl("defects/1/a.pdf").mimeType(mimeType).build();
        when(attachmentRepository.findByIdAndDefectReportId(9L, 1L)).thenReturn(Optional.of(file));

        assertThat(errorOf(() -> service.getPhoto(1L, 9L))).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verify(fileStorageService, never()).load(anyString());
    }
}
