package vn.ipoms.service.accountant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.repository.report.AnalyticsRepository;
import vn.ipoms.service.report.impl.ProductionStatisticsServiceImpl;

/**
 * GBR-AC-12 / UC-AC-13 and file 00 §1.1: a Rework (work again on the same lens) is not a Remake and still counts as
 * output. Enabled once the production side has separated Rework from Remake.
 */
@Disabled("UC-AC-12/13: waiting for the production module to separate Rework from Remake")
class ProductionStatisticsReworkTest {

    @Test
    void reworkIsNotCountedAsRemake() {
        AnalyticsRepository analytics = mock(AnalyticsRepository.class);
        var service = new ProductionStatisticsServiceImpl(analytics, null, null);
        LocalDate from = LocalDate.of(2026, 11, 1), to = LocalDate.of(2026, 11, 30);
        Map<String, Object> rework = new HashMap<>(Map.of("id", 1L, "worker_id", 3L, "stage_id", 2L, "stage_no", 2,
                "status", "FINISHED", "is_rework", true, "attempt_type", "ORIGINAL", "quantity", 2, "is_batch", false,
                "ng_qty", 0));
        when(analytics.productionRows(eq(from), eq(to), eq(2L), eq(3L))).thenReturn(List.of(rework));
        when(analytics.qcFirstPass(any(), any())).thenReturn(Map.of("inspected", 100L, "passed_first", 90L));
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
    }
}
