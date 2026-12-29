package vn.ipoms.service.quality;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ResourceNotFoundException;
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
import vn.ipoms.service.quality.impl.DefectReportServiceImpl;

/** UC-WK-03 / UC-QC-02 photos: the file content is written to the storage and read back (UC-QC-04). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DefectReportPhotoTest {
    private static final byte[] CONTENT = {1, 2, 3, 4};

    @TempDir Path uploadDir;
    @Mock private DefectReportRepository defectReportRepository;
    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private DefectCodeRepository defectCodeRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private UserRepository userRepository;
    @Mock private QcInspectionRepository qcInspectionRepository;
    @Mock private AttachmentRepository attachmentRepository;

    private DefectReportServiceImpl service;
    private ProductionJob job;
    private final List<Attachment> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        service = new DefectReportServiceImpl(defectReportRepository, labDispositionRepository, productionJobRepository,
                jobLensRepository, stageExecutionRepository, productionStageRepository, defectCodeRepository,
                employeeRepository, userRepository, qcInspectionRepository, attachmentRepository,
                new FileStorageService(uploadDir.toString()));

        job = ProductionJob.builder().id(10L).jobNo("JOB-001").build();
        JobLens lens = JobLens.builder().id(201L).productionJob(job).lensStatus(LensStatus.IN_PRODUCTION)
                .orderEye(OrderEye.builder().id(301L).side(EyeSide.R).build()).build();
        when(productionJobRepository.findById(10L)).thenReturn(Optional.of(job));
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(lens));
        when(defectCodeRepository.findById(1L)).thenReturn(Optional.of(DefectCode.builder().id(1L).code("SCR").build()));
        when(productionStageRepository.findById(2L))
                .thenReturn(Optional.of(ProductionStage.builder().id(2L).stageNo(2).name("Surface").build()));
        when(employeeRepository.findByUserId(5L))
                .thenReturn(Optional.of(Employee.builder().id(5L).department("PRODUCTION").build()));
        when(userRepository.findById(5L)).thenReturn(Optional.of(User.builder().id(5L).build()));
        when(defectReportRepository.save(any())).thenAnswer(call -> {
            DefectReport report = call.getArgument(0);
            report.setId(999L);
            return report;
        });
        when(attachmentRepository.save(any())).thenAnswer(call -> {
            saved.add(call.getArgument(0));
            return call.getArgument(0);
        });
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void photoContentIsStoredAndCanBeReadBack() throws Exception {
        report(List.of(photo("image/jpeg", CONTENT), photo("image/png", CONTENT), photo("image/webp", CONTENT)));

        assertThat(saved).hasSize(3);
        Attachment first = saved.get(0);
        assertThat(first.getFileUrl()).startsWith("defects/999/");
        assertThat(Files.readAllBytes(uploadDir.resolve(first.getFileUrl()))).isEqualTo(CONTENT);

        when(attachmentRepository.findByIdAndDefectReportId(7L, 999L)).thenReturn(Optional.of(first));
        var file = service.getPhoto(999L, 7L);
        assertThat(file.resource().getContentAsByteArray()).isEqualTo(CONTENT);
        assertThat(file.mimeType()).isEqualTo("image/jpeg");
    }

    @Test
    void photoOfAnotherReportIsNotFound() {
        when(attachmentRepository.findByIdAndDefectReportId(7L, 1000L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPhoto(1000L, 7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void wrongTypeTooLargeOrTooManyPhotosRefuseTheReport() {
        assertRefused(List.of(photo("application/pdf", CONTENT)));
        assertRefused(List.of(photo("image/jpeg", new byte[5 * 1024 * 1024 + 1])));
        assertRefused(Collections.nCopies(6, photo("image/jpeg", CONTENT)));
        verify(defectReportRepository, never()).save(any());
        assertThat(saved).isEmpty();
    }

    @Test
    void limitsAreInclusive() {
        report(Collections.nCopies(5, photo("image/jpeg", new byte[5 * 1024 * 1024])));

        assertThat(saved).hasSize(5);
    }

    @Test
    void rolledBackReportLeavesNoFile() throws Exception {
        report(List.of(photo("image/jpeg", CONTENT)));

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        try (Stream<Path> files = Files.walk(uploadDir)) {
            assertThat(files.filter(Files::isRegularFile)).isEmpty();
        }
    }

    @Test
    @DisplayName("UTC_QC_013 [Abnormal]: JOB đã đóng không nhận báo lỗi mới (409), trạng thái tròng giữ nguyên")
    void closedJobTakesNoReport() {
        job.setJobActive(false);

        assertThatThrownBy(() -> report(List.of())).isInstanceOfSatisfying(AppException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.JOB_STATE_CHANGED));
        verify(defectReportRepository, never()).save(any());
        verify(jobLensRepository, never()).save(any());
    }

    private void assertRefused(List<MultipartFile> photos) {
        assertThatThrownBy(() -> report(photos)).isInstanceOfSatisfying(AppException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
    }

    private void report(List<MultipartFile> photos) {
        service.reportDefect(10L, ReportDefectRequest.builder()
                .eye("R").defectCodeId(1L).originStageId(2L).build(), photos, 5L);
    }

    private static MultipartFile photo(String type, byte[] content) {
        return new MockMultipartFile("photos", "lens.jpg", type, content);
    }
}
