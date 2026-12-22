package vn.ipoms.controller.report;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.report.WorkerStatisticsResponse;
import vn.ipoms.service.report.WorkerStatisticsService;
import vn.ipoms.util.AppConstants;

import java.time.LocalDate;

@RestController
@RequestMapping(AppConstants.API_V1 + "/reports")
@RequiredArgsConstructor
public class ReportController {

    private final WorkerStatisticsService workerStatisticsService;

    /**
     * UC-LL-11 (Lab Leader, Director secondary). Dates inclusive; default the last 30 days up to today (factory time).
     */
    @GetMapping("/worker-statistics")
    @PreAuthorize("hasAnyRole('LAB_LEADER', 'DIRECTOR') and hasAuthority('PRODUCTION_REPORT_VIEW')")
    public ApiResponse<WorkerStatisticsResponse> getWorkerStatistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = LocalDate.now(AppConstants.ZONE_ID);
        LocalDate toDate = to != null ? to : today;
        LocalDate fromDate = from != null ? from : toDate.minusDays(30);

        return ApiResponse.ok(workerStatisticsService.getStatistics(fromDate, toDate));
    }
}
