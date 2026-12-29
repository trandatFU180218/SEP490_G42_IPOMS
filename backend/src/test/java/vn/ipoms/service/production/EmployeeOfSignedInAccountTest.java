package vn.ipoms.service.production;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ipoms.dto.request.quality.ReportDefectRequest;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.entity.quality.DefectCode;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.quality.QcInspection;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.account.UserRepository;
import vn.ipoms.repository.common.AttachmentRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.ProductionStageRepository;
import vn.ipoms.repository.production.ProductionStepRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectCodeRepository;
import vn.ipoms.repository.quality.DefectGroupRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.repository.quality.QcInspectionRepository;
import vn.ipoms.service.order.OrderStateMachineService;
import vn.ipoms.service.production.impl.JobOperationServiceImpl;
import vn.ipoms.service.production.impl.WorkerStationServiceImpl;
import vn.ipoms.service.quality.impl.DefectReportServiceImpl;
import vn.ipoms.service.quality.impl.QcInspectionServiceImpl;

/**
 * Output and inspections are credited to the employee linked to the signed-in account (GBR-WK-01), found through
 * employee.user_id. The ids are chosen so that a mix-up is visible: account 20 belongs to employee 30, another
 * person has employee id 20, and employee 40 belongs to account 30.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmployeeOfSignedInAccountTest {

    private static final long ACCOUNT_ID = 20L;
    private static final long ACCOUNT_WITHOUT_EMPLOYEE_ID = 21L;
    private static final long JOB_ID = 10L;

    @Mock private EmployeeRepository employeeRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private OrderStateMachineService orderStateMachineService;
    @Mock private ProductionStepRepository productionStepRepository;
    @Mock private DefectReportRepository defectReportRepository;
    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private QcInspectionRepository qcInspectionRepository;
    @Mock private DefectGroupRepository defectGroupRepository;
    @Mock private DefectCodeRepository defectCodeRepository;
    @Mock private ProductionStageRepository productionStageRepository;
    @Mock private UserRepository userRepository;
    @Mock private AttachmentRepository attachmentRepository;

    private final Employee linkedEmployee = employee(30L, ACCOUNT_ID, "Linked to account 20");
    private final Employee employeeWithTheAccountId = employee(ACCOUNT_ID, 25L, "Employee id 20, another person");
    private final Employee employeeOfAccount30 = employee(40L, 30L, "Linked to account 30");
    private final Employee employeeWithTheOtherAccountId =
            employee(ACCOUNT_WITHOUT_EMPLOYEE_ID, 26L, "Employee id 21, another person");

    private final ProductionStage surface = ProductionStage.builder().id(2L).stageNo(2).name("Surface").build();
    private final ProductionJob job = ProductionJob.builder().id(JOB_ID).jobNo("JOB-010")
            .status(ProductionJobStatus.ACTIVE).build();
    private final JobLens rightLens = JobLens.builder().id(201L).productionJob(job)
            .orderEye(OrderEye.builder().id(301L).side(EyeSide.R).build())
            .lensStatus(LensStatus.IN_PRODUCTION).build();

    private JobOperationServiceImpl jobs;
    private DefectReportServiceImpl defectReports;

    @BeforeEach
    void setUp() {
        WorkerStationServiceImpl station = new WorkerStationServiceImpl(employeeRepository, stageExecutionRepository,
                jobLensRepository, productionJobRepository, passwordEncoder, orderStateMachineService,
                productionStepRepository);
        QcInspectionServiceImpl qc = new QcInspectionServiceImpl(qcInspectionRepository, defectReportRepository,
                defectGroupRepository, defectCodeRepository, jobLensRepository, productionJobRepository,
                stageExecutionRepository, productionStageRepository, employeeRepository);
        jobs = new JobOperationServiceImpl(productionJobRepository, stageExecutionRepository, jobLensRepository,
                employeeRepository, defectReportRepository, labDispositionRepository, station, qc);
        defectReports = new DefectReportServiceImpl(defectReportRepository, labDispositionRepository,
                productionJobRepository, jobLensRepository, stageExecutionRepository, productionStageRepository,
                defectCodeRepository, employeeRepository, userRepository, qcInspectionRepository,
                attachmentRepository, null);

        employees(linkedEmployee, employeeWithTheAccountId, employeeOfAccount30, employeeWithTheOtherAccountId);
        when(productionJobRepository.findById(JOB_ID)).thenReturn(Optional.of(job));
        when(jobLensRepository.findByProductionJobId(JOB_ID)).thenReturn(List.of(rightLens));
        when(stageExecutionRepository.save(any(StageExecution.class))).thenAnswer(call -> call.getArgument(0));
        when(qcInspectionRepository.save(any(QcInspection.class))).thenAnswer(call -> call.getArgument(0));
        when(defectReportRepository.save(any(DefectReport.class))).thenAnswer(call -> call.getArgument(0));
    }

    // ------------------------------------------------------------------ the employee linked to the account

    @Test
    void startCreditsTheEmployeeLinkedToTheAccount() {
        StageExecution run = run(StageExecutionStatus.NOT_STARTED, null);

        jobs.startJob(JOB_ID, ACCOUNT_ID);

        assertThat(run.getWorker()).isSameAs(linkedEmployee);
    }

    @Test
    void completeIsAllowedForTheEmployeeLinkedToTheAccount() {
        StageExecution run = run(StageExecutionStatus.IN_PROCESS, linkedEmployee);

        jobs.completeJob(JOB_ID, ACCOUNT_ID);

        assertThat(run.getStatus()).isEqualTo(StageExecutionStatus.FINISHED);
        assertThat(run.getWorker()).isSameAs(linkedEmployee);
    }

    @Test
    void qcPassRecordsTheEmployeeLinkedToTheAccountAsInspector() {
        rightLens.setLensStatus(LensStatus.WAITING_QC1);
        run(StageExecutionStatus.FINISHED, linkedEmployee);

        jobs.qcPass(JOB_ID, ACCOUNT_ID, null);

        ArgumentCaptor<QcInspection> saved = ArgumentCaptor.forClass(QcInspection.class);
        verify(qcInspectionRepository).save(saved.capture());
        assertThat(saved.getValue().getInspectedBy()).isSameAs(linkedEmployee);
    }

    @Test
    void aDefectReportNamesTheEmployeeLinkedToTheAccountAsReporter() {
        run(StageExecutionStatus.IN_PROCESS, linkedEmployee);
        defectCatalog();

        defectReports.reportDefect(JOB_ID, defectBody(), null, ACCOUNT_ID);

        ArgumentCaptor<DefectReport> saved = ArgumentCaptor.forClass(DefectReport.class);
        verify(defectReportRepository).save(saved.capture());
        assertThat(saved.getValue().getReportedBy()).isSameAs(linkedEmployee);
    }

    // ------------------------------------------------------------------ an account without an employee record

    @Test
    void startIsForbiddenForAnAccountWithoutAnEmployee() {
        run(StageExecutionStatus.NOT_STARTED, null);

        assertForbidden(() -> jobs.startJob(JOB_ID, ACCOUNT_WITHOUT_EMPLOYEE_ID));

        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    void completeIsForbiddenForAnAccountWithoutAnEmployee() {
        // The run was started by the person whose employee id equals the account id.
        run(StageExecutionStatus.IN_PROCESS, employeeWithTheOtherAccountId);

        assertForbidden(() -> jobs.completeJob(JOB_ID, ACCOUNT_WITHOUT_EMPLOYEE_ID));

        verify(stageExecutionRepository, never()).save(any());
    }

    @Test
    void qcPassIsForbiddenForAnAccountWithoutAnEmployee() {
        rightLens.setLensStatus(LensStatus.WAITING_QC1);
        run(StageExecutionStatus.FINISHED, linkedEmployee);

        assertForbidden(() -> jobs.qcPass(JOB_ID, ACCOUNT_WITHOUT_EMPLOYEE_ID, null));

        verify(qcInspectionRepository, never()).save(any());
        verify(jobLensRepository, never()).save(any());
    }

    @Test
    void aDefectReportIsForbiddenForAnAccountWithoutAnEmployee() {
        run(StageExecutionStatus.IN_PROCESS, linkedEmployee);
        defectCatalog();

        assertForbidden(() -> defectReports.reportDefect(JOB_ID, defectBody(), null, ACCOUNT_WITHOUT_EMPLOYEE_ID));

        verify(defectReportRepository, never()).save(any());
        verify(stageExecutionRepository, never()).save(any());
        verify(qcInspectionRepository, never()).save(any());
    }

    // ------------------------------------------------------------------ fixtures

    private static Employee employee(long employeeId, long accountId, String name) {
        return Employee.builder().id(employeeId).fullName(name).department("PRODUCTION")
                .user(User.builder().id(accountId).username("account-" + accountId).build()).build();
    }

    /** employee.user_id and employee.id answer as the database would, so a lookup by the wrong id finds someone. */
    private void employees(Employee... rows) {
        when(employeeRepository.findByUserId(anyLong())).thenReturn(Optional.empty());
        when(employeeRepository.findById(anyLong())).thenReturn(Optional.empty());
        for (Employee row : rows) {
            when(employeeRepository.findByUserId(row.getUser().getId())).thenReturn(Optional.of(row));
            when(employeeRepository.findById(row.getId())).thenReturn(Optional.of(row));
        }
    }

    private StageExecution run(StageExecutionStatus status, Employee worker) {
        StageExecution run = StageExecution.builder().id(101L).productionJob(job).stage(surface).seq(1)
                .status(status).worker(worker).build();
        if (status != StageExecutionStatus.NOT_STARTED) {
            run.setStartedAt(LocalDateTime.now().minusMinutes(30));
        }
        if (status == StageExecutionStatus.FINISHED) {
            run.setCompletedAt(LocalDateTime.now().minusMinutes(5));
        }
        when(stageExecutionRepository.findById(101L)).thenReturn(Optional.of(run));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(JOB_ID)).thenReturn(List.of(run));
        when(jobLensRepository.findById(rightLens.getId())).thenReturn(Optional.of(rightLens));
        return run;
    }

    private void defectCatalog() {
        when(defectCodeRepository.findById(1L))
                .thenReturn(Optional.of(DefectCode.builder().id(1L).code("SCRATCH").name("Scratch").build()));
        when(productionStageRepository.findById(2L)).thenReturn(Optional.of(surface));
    }

    private static ReportDefectRequest defectBody() {
        return ReportDefectRequest.builder()
                .eye("R")
                .defectCodeId(1L)
                .originStageId(2L)
                .description("Scratch on the front")
                .build();
    }

    private static void assertForbidden(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.FORBIDDEN);
    }
}
