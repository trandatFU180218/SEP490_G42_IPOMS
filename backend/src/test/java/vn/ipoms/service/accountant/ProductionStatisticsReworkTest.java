package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.repository.report.OverviewReportRepository;
import vn.ipoms.repository.report.ProductionReportRepository;
import vn.ipoms.repository.report.ReportRows.FirstPass;
import vn.ipoms.repository.report.ReportRows.StageRun;
import vn.ipoms.service.report.impl.ProductionStatisticsServiceImpl;

/**
 * GBR-AC-12 / UC-AC-13 and file 00 §1.1: a Rework (work again on the same lens) is not a Remake and still counts as
 * output, in the Rework group (WorkerOutputRules).
 */
class ProductionStatisticsReworkTest {

    @Test
    void reworkIsNotCountedAsRemake() {
        ProductionReportRepository production = mock(ProductionReportRepository.class);
        var service = new ProductionStatisticsServiceImpl(production, mock(OverviewReportRepository.class), null, null);
        LocalDate from = LocalDate.of(2026, 11, 1), to = LocalDate.of(2026, 11, 30);
        StageRun rework = new StageRun(1, 3L, "W3", "Worker", 2L, 2, "Surface", false, "FINISHED", true, null, null, 0, false,
                "JOB-1", "ORIGINAL", "RX-1", null, null, 2, 0);
        when(production.productionRows(eq(from), eq(to), eq(2L), eq(3L))).thenReturn(List.of(rework));
        when(production.qcFirstPass(any(), any())).thenReturn(new FirstPass(100, 90));
        var filter = new ProductionStatisticsFilter();
        filter.setFrom(from);
        filter.setTo(to);
        filter.setCompareFrom(LocalDate.of(2026, 10, 1));
        filter.setCompareTo(LocalDate.of(2026, 10, 31));
        filter.setStageId(2L);
        filter.setEmployeeId(3L);

        var stats = service.getStatistics(filter);

        assertThat(stats.totals().current().remakes()).isZero();
        assertThat(stats.totals().current().lenses()).isEqualTo(2);
        assertThat(stats.totals().current().rework()).isEqualTo(2);
        assertThat(stats.totals().current().original()).isZero();
    }
}
