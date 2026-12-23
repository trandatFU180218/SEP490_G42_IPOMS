package vn.ipoms.controller.report;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "Worker Statistics", description = "Per-worker production statistics")
@RestController
@RequestMapping(AppConstants.API_V1 + "/reports")
@RequiredArgsConstructor
public class ReportController {

    private final WorkerStatisticsService workerStatisticsService;

    /**
     * UC-LL-11 (Lab Leader, Director secondary). Dates inclusive; default the last 30 days up to today (factory time).
     */
    @Operation(summary = "Get worker statistics",
            description = "UC-LL-11. Dates are inclusive (`yyyy-MM-dd`). `to` defaults to today in factory time, `from` to 30 days before `to`.")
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
