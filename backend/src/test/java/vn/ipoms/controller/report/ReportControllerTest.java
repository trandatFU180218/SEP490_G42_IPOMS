package vn.ipoms.controller.report;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;
import vn.ipoms.dto.response.report.WorkerStatisticsResponse;
import vn.ipoms.service.report.WorkerStatisticsService;
import vn.ipoms.util.AppConstants;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The figures themselves are tested with Production Statistics in SharedProductionFiguresTest. */
@ExtendWith(MockitoExtension.class)
class ReportControllerTest {

    @Mock
    private WorkerStatisticsService workerStatisticsService;

    @InjectMocks
    private ReportController reportController;

    @Test
    @DisplayName("getWorkerStatistics passes the inclusive day range to the shared statistics service")
    void getWorkerStatistics_PassesTheRange() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        WorkerStatisticsResponse expected = WorkerStatisticsResponse.builder().from("2026-11-01").to("2026-11-30").build();
        when(workerStatisticsService.getStatistics(from, to)).thenReturn(expected);

        assertThat(reportController.getWorkerStatistics(from, to).getData()).isSameAs(expected);
    }

    @Test
    @DisplayName("getWorkerStatistics defaults to the last 30 days up to today in factory time")
    void getWorkerStatistics_DefaultRange() {
        LocalDate today = LocalDate.now(AppConstants.ZONE_ID);
        reportController.getWorkerStatistics(null, null);
        verify(workerStatisticsService).getStatistics(today.minusDays(30), today);
    }

    @Test
    @DisplayName("getWorkerStatistics is limited to Lab Leader / Director with the production report permission")
    void getWorkerStatistics_RequiresRole() throws NoSuchMethodException {
        PreAuthorize rule = ReportController.class.getMethod("getWorkerStatistics", LocalDate.class, LocalDate.class)
                .getAnnotation(PreAuthorize.class);
        assertThat(rule.value()).contains("LAB_LEADER", "DIRECTOR", "PRODUCTION_REPORT_VIEW");
    }
}
