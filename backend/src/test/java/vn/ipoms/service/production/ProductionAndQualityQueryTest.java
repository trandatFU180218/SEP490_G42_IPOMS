package vn.ipoms.service.production;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.dto.response.quality.DefectReportDetailResponse;
import vn.ipoms.service.quality.DefectReportService;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that all refactored JPQL queries for Lab Leader, QC and Worker execute cleanly against H2/Hibernate
 * (no syntax errors, valid pagination, sorting, keyword search and batch fetching).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProductionAndQualityQueryTest {

    @Autowired private LabOrderService labOrderService;
    @Autowired private JobOperationService jobOperationService;
    @Autowired private ProcessLogService processLogService;
    @Autowired private DefectReportService defectReportService;

    @Test
    @DisplayName("Refactored JPQL queries for lab orders, packing, jobs, process logs and defect reports execute cleanly")
    void allRefactoredListQueriesExecuteCleanlyOnH2() {
        Page<LabOrderSummaryResponse> labDueAsc = labOrderService.getLabOrders(
                null, List.of("RECEIVED", "IN_PROCESS"), null, PageRequest.of(0, 20));
        assertThat(labDueAsc).isNotNull();

        Page<LabOrderSummaryResponse> labDueDesc = labOrderService.getLabOrders(
                "ORD", null, false, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "dueDate")));
        assertThat(labDueDesc).isNotNull();

        Page<LabOrderSummaryResponse> labCancelled = labOrderService.getLabOrders(
                null, List.of("CANCELLED"), null, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "cancelledAt")));
        assertThat(labCancelled).isNotNull();

        Page<PackingOrderResponse> packing = labOrderService.getPackingOrders("JOB", PageRequest.of(0, 20));
        assertThat(packing).isNotNull();

        Page<JobResponse> jobsPaged = jobOperationService.getJobs(
                null, "JOB", null, null, null, null, PageRequest.of(0, 20));
        assertThat(jobsPaged).isNotNull();

        Page<JobResponse> jobsByStatus = jobOperationService.getJobs(
                null, null, null, null, List.of("IN_PROGRESS", "WAITING_QC"), null, PageRequest.of(0, 20));
        assertThat(jobsByStatus).isNotNull();

        Page<JobResponse> jobByCode = jobOperationService.getJobs(
                "NON-EXISTENT-JOB", null, null, null, null, null, PageRequest.of(0, 20));
        assertThat(jobByCode.getContent()).isEmpty();

        Page<ProcessLogResponse> logs = processLogService.getProcessLogs(
                true, null, null, LocalDate.of(2026, 1, 1), LocalDate.of(2027, 12, 31), PageRequest.of(0, 20));
        assertThat(logs).isNotNull();

        Page<DefectReportDetailResponse> defects = defectReportService.getDefectReports(
                List.of("AWAITING_LAB_DECISION"), "REWORK", "SCRATCH", null, PageRequest.of(0, 20));
        assertThat(defects).isNotNull();
    }
}
