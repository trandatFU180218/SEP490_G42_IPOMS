package vn.ipoms.service.production;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import vn.ipoms.dto.request.production.BatchCompleteRequest;
import vn.ipoms.dto.request.production.BatchStartRequest;
import vn.ipoms.dto.request.quality.QcJobPassRequest;
import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.catalog.Coating;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.catalog.RefractiveIndex;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatus;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.repository.account.EmployeeRepository;
import vn.ipoms.repository.production.JobLensRepository;
import vn.ipoms.repository.production.ProductionJobRepository;
import vn.ipoms.repository.production.StageExecutionRepository;
import vn.ipoms.repository.quality.DefectReportRepository;
import vn.ipoms.repository.quality.LabDispositionRepository;
import vn.ipoms.service.production.impl.JobOperationServiceImpl;
import vn.ipoms.service.quality.QcInspectionService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobOperationServiceImplTest {

    @Mock private ProductionJobRepository productionJobRepository;
    @Mock private StageExecutionRepository stageExecutionRepository;
    @Mock private JobLensRepository jobLensRepository;
    @Mock private EmployeeRepository employeeRepository;
    @Mock private DefectReportRepository defectReportRepository;
    @Mock private LabDispositionRepository labDispositionRepository;
    @Mock private WorkerStationService workerStationService;
    @Mock private QcInspectionService qcInspectionService;

    @InjectMocks
    private JobOperationServiceImpl service;

    private ProductionStage stage(long id, int no, String name) {
        return ProductionStage.builder().id(id).stageNo(no).name(name).build();
    }

    private ProductionJob sampleJob(long id, String jobNo, ProductionJobStatus status, boolean active) {
        RxOrder order = RxOrder.builder()
                .id(100L).orderCode("ORD-100")
                .orderStatus(OrderStatus.builder().code("IN_PROCESS").build())
                .build();
        LensProduct lp = LensProduct.builder()
                .id(10L).nameDaisy("SV 1.60")
                .coating(Coating.builder().id(1L).name("SHMC").hasArCoat(true).build())
                .refractiveIndex(RefractiveIndex.builder().id(1L).indexValue(new BigDecimal("1.60")).build())
                .build();
        OrderItem item = OrderItem.builder().id(200L).rxOrder(order).lensProduct(lp).build();
        item.setEyes(List.of(
                OrderEye.builder().id(1L).side(EyeSide.R).sph(new BigDecimal("-2.00")).cyl(new BigDecimal("-0.50"))
                        .axis(90).addPower(new BigDecimal("1.00")).build(),
                OrderEye.builder().id(2L).side(EyeSide.L).build()));
        return ProductionJob.builder()
                .id(id).jobNo(jobNo).orderItem(item).status(status).jobActive(active).attemptNo(1).build();
    }

    @Test
    @DisplayName("UTC001 getJobs: quét mã vạch trả về JOB đang mở hoặc trang rỗng khi không tìm thấy")
    void getJobs_ByBarcodeCode() {
        when(productionJobRepository.findByJobNoIgnoreCaseOrderByJobActiveDescAttemptNoDesc("NO-JOB"))
                .thenReturn(List.of());
        assertThat(service.getJobs("NO-JOB", null, null, null, null, null, PageRequest.of(0, 10))).isEmpty();

        ProductionJob job = sampleJob(10L, "JOB-010", ProductionJobStatus.ACTIVE, true);
        StageExecution exec = StageExecution.builder()
                .id(1L).productionJob(job).stage(stage(4L, 4, "AR Coat")).seq(4)
                .status(StageExecutionStatus.FINISHED).completedAt(LocalDateTime.now()).build();
        when(productionJobRepository.findByJobNoIgnoreCaseOrderByJobActiveDescAttemptNoDesc("JOB-010"))
                .thenReturn(List.of(job));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(List.of(10L)))
                .thenReturn(List.of(exec));
        when(jobLensRepository.findByProductionJobIdIn(List.of(10L))).thenReturn(List.of(
                JobLens.builder().id(1L).productionJob(job).orderEye(OrderEye.builder().side(EyeSide.R).build())
                        .lensStatus(LensStatus.PASS_2).build()));
        when(defectReportRepository.findJobIdsWithOpenDefect(List.of(10L))).thenReturn(List.of());

        Page<JobResponse> page = service.getJobs(" JOB-010 ", null, null, null, List.of("FINISHED"), null, PageRequest.of(0, 10));
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).isArCoated()).isTrue();
        assertThat(page.getContent().get(0).getStatus()).isEqualTo("FINISHED");
    }

    @Test
    @DisplayName("UTC002 getJobs: tìm kiếm phân trang không có statusFilter tự quy đổi sang ID JOB đang mở")
    void getJobs_PagedWithIdsResolution() {
        ProductionJob stoppedJob = sampleJob(10L, "JOB-010", ProductionJobStatus.STOPPED, false);
        ProductionJob activeSuccessor = sampleJob(11L, "JOB-011", ProductionJobStatus.ACTIVE, true);
        when(productionJobRepository.findAllById(List.of(10L, 12L))).thenReturn(List.of(stoppedJob, activeSuccessor));
        activeSuccessor.setId(12L);
        ProductionJob successorFor10 = sampleJob(99L, "JOB-099", ProductionJobStatus.ACTIVE, true);
        when(productionJobRepository.findByOrderItemIdInAndJobActiveTrue(Set.of(200L)))
                .thenReturn(List.of(successorFor10));
        when(productionJobRepository.searchLatestJobs(eq(100L), eq("%job%"), eq(true), eq(List.of(99L, 12L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(successorFor10)));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(List.of(99L)))
                .thenReturn(List.of());
        when(jobLensRepository.findByProductionJobIdIn(List.of(99L))).thenReturn(List.of());
        when(defectReportRepository.findJobIdsWithOpenDefect(List.of(99L))).thenReturn(List.of());

        Page<JobResponse> result = service.getJobs(null, "JOB", List.of(10L, 12L), null, null, 100L, PageRequest.of(0, 10));
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getStatus()).isEqualTo("NOT_STARTED");
    }

    @Test
    @DisplayName("UTC003 getJobs: lọc trạng thái hiển thị WAITING_QC, FAIL, IN_PROGRESS, STOPPED, CANCELLED, REPLACED")
    void getJobs_StatusFilterAndDerivedStatuses() {
        ProductionJob jWaitQc1 = sampleJob(1L, "J1", ProductionJobStatus.ACTIVE, true);
        ProductionJob jFail = sampleJob(2L, "J2", ProductionJobStatus.ACTIVE, true);
        ProductionJob jStopped = sampleJob(3L, "J3", ProductionJobStatus.STOPPED, true);
        ProductionJob jCancelled = sampleJob(4L, "J4", ProductionJobStatus.ACTIVE, true);
        ProductionJob jReplaced = sampleJob(5L, "J5", ProductionJobStatus.ACTIVE, true);
        ProductionJob jInProg = sampleJob(6L, "J6", ProductionJobStatus.ACTIVE, true);

        Employee worker = Employee.builder().id(5L).fullName("Worker A").build();
        StageExecution eQc1 = StageExecution.builder().id(11L).productionJob(jWaitQc1).stage(stage(9L, 2, "QC1"))
                .seq(2).status(StageExecutionStatus.NOT_STARTED).build();
        StageExecution eStopped = StageExecution.builder().id(12L).productionJob(jStopped).stage(stage(2L, 2, "Surface"))
                .seq(2).status(StageExecutionStatus.STOPPED).build();
        StageExecution eInProg = StageExecution.builder().id(13L).productionJob(jInProg).stage(stage(2L, 2, "Surface"))
                .seq(2).status(StageExecutionStatus.IN_PROCESS).worker(worker).startedAt(LocalDateTime.now()).build();

        when(productionJobRepository.searchLatestJobs(eq(null), eq(null), eq(false), anyList(), eq(Pageable.unpaged())))
                .thenReturn(new PageImpl<>(List.of(jWaitQc1, jFail, jStopped, jCancelled, jReplaced, jInProg)));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(anyList()))
                .thenReturn(List.of(eQc1, eStopped, eInProg));
        when(jobLensRepository.findByProductionJobIdIn(anyList())).thenReturn(List.of(
                JobLens.builder().id(1L).productionJob(jWaitQc1).lensStatus(LensStatus.WAITING_QC1).build(),
                JobLens.builder().id(2L).productionJob(jFail).lensStatus(LensStatus.FAIL_1).build(),
                JobLens.builder().id(3L).productionJob(jCancelled).lensStatus(LensStatus.CANCELLED).build(),
                JobLens.builder().id(4L).productionJob(jReplaced).lensStatus(LensStatus.REMADE).build()));
        when(defectReportRepository.findJobIdsWithOpenDefect(anyList())).thenReturn(List.of(2L));

        Page<JobResponse> filtered = service.getJobs(null, null, null, List.of("IN_PROGRESS", "WAITING_QC"), null, null, PageRequest.of(0, 10));
        assertThat(filtered.getContent()).extracting(JobResponse::getJobNumber).containsExactlyInAnyOrder("J1", "J6");
    }

    @Test
    @DisplayName("UTC004 getJobDetail: ánh xạ toa kính, mã phôi, lớp phủ, số lần làm lại và báo lỗi khi thiếu")
    void getJobDetail_FoundAndNotFound() {
        when(productionJobRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getJobDetail(999L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.RESOURCE_NOT_FOUND);

        ProductionJob job = sampleJob(10L, "JOB-010", ProductionJobStatus.ACTIVE, true);
        job.setAttemptNo(3);
        StageExecution exec = StageExecution.builder().id(1L).productionJob(job).stage(stage(2L, 2, "Surface"))
                .seq(1).status(StageExecutionStatus.IN_PROCESS).build();
        JobLens lensR = JobLens.builder().id(1L).productionJob(job)
                .orderEye(OrderEye.builder().side(EyeSide.R).build())
                .blank(Blank.builder().id(1L).blankCode("BLK-01").build())
                .lensStatus(LensStatus.WAITING_QC2).build();
        JobLens lensL = JobLens.builder().id(2L).productionJob(job)
                .orderEye(OrderEye.builder().side(EyeSide.L).build())
                .blank(Blank.builder().id(2L).blankCode(" ").build())
                .lensStatus(LensStatus.IN_PRODUCTION).build();

        when(productionJobRepository.findById(10L)).thenReturn(Optional.of(job));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of(exec));
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of(lensR, lensL));
        when(defectReportRepository.existsOpenByProductionJobId(10L)).thenReturn(false);

        JobDetailResponse detail = service.getJobDetail(10L);
        assertThat(detail.getReworkCount()).isEqualTo(2);
        assertThat(detail.getBlankCode()).isEqualTo("BLK-01");
        assertThat(detail.getCoatingName()).isEqualTo("SHMC");
        assertThat(detail.isHasArCoat()).isTrue();
        assertThat(detail.getRefractiveIndex()).isEqualTo("1.60");
        assertThat(detail.getPrescription()).hasSize(2);
        assertThat(detail.getQcGate()).isEqualTo("QC2");
    }

    @Test
    @DisplayName("UTC005 startJob & completeJob: uỷ quyền sang workerStationService hoặc ném FORBIDDEN khi thiếu nhân viên")
    void startAndCompleteJob_SuccessAndForbidden() {
        when(employeeRepository.findByUserId(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.startJob(10L, 99L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> service.completeJob(10L, 99L))
                .isInstanceOf(AppException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.FORBIDDEN);
        verifyNoInteractions(workerStationService);

        Employee emp = Employee.builder().id(30L).build();
        ProductionJob job = sampleJob(10L, "JOB-010", ProductionJobStatus.ACTIVE, true);
        when(employeeRepository.findByUserId(20L)).thenReturn(Optional.of(emp));
        when(productionJobRepository.findById(10L)).thenReturn(Optional.of(job));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of());
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of());
        when(defectReportRepository.existsOpenByProductionJobId(10L)).thenReturn(false);

        JobResponse started = service.startJob(10L, 20L);
        assertThat(started.getJobNumber()).isEqualTo("JOB-010");
        verify(workerStationService).startJob(10L, 20L);

        JobResponse completed = service.completeJob(10L, 20L);
        assertThat(completed.getJobNumber()).isEqualTo("JOB-010");
        verify(workerStationService).completeJob(10L, 20L);
    }

    @Test
    @DisplayName("UTC006 qcPass: tìm nhân viên kiểm định và uỷ quyền sang qcInspectionService")
    void qcPass_Success() {
        Employee inspector = Employee.builder().id(40L).build();
        ProductionJob job = sampleJob(10L, "JOB-010", ProductionJobStatus.COMPLETED, true);
        QcJobPassRequest req = new QcJobPassRequest();
        when(employeeRepository.findByUserId(25L)).thenReturn(Optional.of(inspector));
        when(qcInspectionService.passJobQc(10L, 40L, req)).thenReturn(job);
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of());
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of());
        when(defectReportRepository.existsOpenByProductionJobId(10L)).thenReturn(false);

        JobResponse resp = service.qcPass(10L, 25L, req);
        assertThat(resp.getStatus()).isEqualTo("FINISHED");
        verify(qcInspectionService).passJobQc(10L, 40L, req);
    }

    @Test
    @DisplayName("UTC007 batchStart & batchComplete: xử lý request null, danh sách jobIds và danh sách items")
    void batchStartAndBatchComplete_AllBranches() {
        assertThat(service.batchStart(null, 20L)).isEmpty();
        assertThat(service.batchStart(new BatchStartRequest(null), 20L)).isEmpty();
        assertThat(service.batchComplete(null, 20L)).isEmpty();
        assertThat(service.batchComplete(BatchCompleteRequest.builder().build(), 20L)).isEmpty();

        Employee emp = Employee.builder().id(30L).build();
        ProductionJob job = sampleJob(10L, "JOB-010", ProductionJobStatus.ACTIVE, true);
        when(employeeRepository.findByUserId(20L)).thenReturn(Optional.of(emp));
        when(productionJobRepository.findById(10L)).thenReturn(Optional.of(job));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(10L)).thenReturn(List.of());
        when(jobLensRepository.findByProductionJobId(10L)).thenReturn(List.of());
        when(defectReportRepository.existsOpenByProductionJobId(10L)).thenReturn(false);

        List<JobResponse> started = service.batchStart(new BatchStartRequest(List.of(10L)), 20L);
        assertThat(started).hasSize(1);

        List<JobResponse> completedByIds = service.batchComplete(
                BatchCompleteRequest.builder().jobIds(List.of(10L)).build(), 20L);
        assertThat(completedByIds).hasSize(1);

        List<JobResponse> completedByItems = service.batchComplete(
                BatchCompleteRequest.builder()
                        .jobIds(List.of())
                        .items(List.of(
                                BatchCompleteRequest.BatchCompleteItemRequest.builder().jobId(10L).build(),
                                BatchCompleteRequest.BatchCompleteItemRequest.builder().jobId(null).build()))
                        .build(),
                20L);
        assertThat(completedByItems).hasSize(1);
    }

    @Test
    @DisplayName("UTC008 getJobs: xử lý mã rỗng, bộ lọc rỗng, ID thiếu và JOB tối giản không có statusFilter")
    void getJobs_BlankCodeAndMinimalEntity() {
        ProductionJob minimalJob = ProductionJob.builder()
                .id(50L).jobNo("JOB-MIN").jobActive(true).build();

        when(productionJobRepository.findByJobNoIgnoreCaseOrderByJobActiveDescAttemptNoDesc("JOB-MIN"))
                .thenReturn(List.of(minimalJob));
        when(stageExecutionRepository.findWithDetailsByProductionJobIdInOrderBySeqAscIdAsc(List.of(50L)))
                .thenReturn(List.of());
        when(jobLensRepository.findByProductionJobIdIn(List.of(50L))).thenReturn(List.of());
        when(defectReportRepository.findJobIdsWithOpenDefect(List.of(50L))).thenReturn(List.of());

        Page<JobResponse> byCodeNoFilter = service.getJobs(
                "JOB-MIN", null, null, null, null, null, PageRequest.of(0, 10));
        assertThat(byCodeNoFilter.getContent()).singleElement().satisfies(r -> {
            assertThat(r.getStatus()).isEqualTo("NOT_STARTED");
            assertThat(r.getLensName()).isEqualTo("Standard RX Lens");
            assertThat(r.getOrderStatus()).isEqualTo("IN_PROCESS");
        });

        // Blank code + empty displayStatuses + ids with missing/active job
        ProductionJob activeOnly = sampleJob(60L, "JOB-060", ProductionJobStatus.ACTIVE, true);
        when(productionJobRepository.findAllById(List.of(60L, 999L))).thenReturn(List.of(activeOnly));
        when(productionJobRepository.searchLatestJobs(
                eq(null), eq(null), eq(true), eq(List.of(60L, 999L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<JobResponse> emptyPaged = service.getJobs(
                "   ", " ", List.of(60L, 999L), List.of(), List.of(), null, PageRequest.of(0, 10));
        assertThat(emptyPaged).isEmpty();
    }

    @Test
    @DisplayName("UTC009 getJobDetail: xử lý thông số mắt/sản phẩm/lượt chạy tối giản và trạng thái STOPPED")
    void getJobDetail_MinimalFieldsAndStoppedStage() {
        OrderItem minimalItem = OrderItem.builder().id(201L).build();
        minimalItem.setEyes(List.of(OrderEye.builder().id(1L).build()));
        ProductionJob stoppedJob = ProductionJob.builder()
                .id(70L).jobNo("JOB-070").orderItem(minimalItem)
                .status(ProductionJobStatus.STOPPED).jobActive(true).attemptNo(1).build();
        StageExecution stoppedExec = StageExecution.builder()
                .id(1L).productionJob(stoppedJob).stage(stage(1L, 1, "Prep")).seq(1)
                .status(StageExecutionStatus.STOPPED).build();
        JobLens minimalLens = JobLens.builder().id(1L).productionJob(stoppedJob).build();

        when(productionJobRepository.findById(70L)).thenReturn(Optional.of(stoppedJob));
        when(stageExecutionRepository.findByProductionJobIdOrderBySeqAsc(70L)).thenReturn(List.of(stoppedExec));
        when(jobLensRepository.findByProductionJobId(70L)).thenReturn(List.of(minimalLens));
        when(defectReportRepository.existsOpenByProductionJobId(70L)).thenReturn(false);

        JobDetailResponse detail = service.getJobDetail(70L);
        assertThat(detail.getStatus()).isEqualTo("STOPPED");
        assertThat(detail.getRefractiveIndex()).isEqualTo("1.56");
        assertThat(detail.getBlankCode()).isNull();
        assertThat(detail.getReworkCount()).isZero();
        assertThat(detail.getPrescription()).singleElement().satisfies(p -> {
            assertThat(p.getEye()).isEqualTo("L");
            assertThat(p.getSph()).isZero();
        });
    }

    @Test
    @DisplayName("UTC010 getJobs: xử lý JOB đã đóng có orderItem null trong bộ lọc ID")
    void getJobs_InactiveJobWithNullOrderItem() {
        ProductionJob inactiveNoItem = ProductionJob.builder()
                .id(80L).jobNo("JOB-080").jobActive(false).orderItem(null).build();
        when(productionJobRepository.findAllById(List.of(80L))).thenReturn(List.of(inactiveNoItem));
        when(productionJobRepository.searchLatestJobs(
                eq(null), eq(null), eq(true), eq(List.of(80L)), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertThat(service.getJobs(null, null, List.of(80L), null, null, null, PageRequest.of(0, 10))).isEmpty();
    }
}
