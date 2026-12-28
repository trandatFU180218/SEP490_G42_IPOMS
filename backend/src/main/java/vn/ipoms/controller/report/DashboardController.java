package vn.ipoms.controller.report;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.DashboardFilter;
import vn.ipoms.dto.request.report.DashboardExportFilter;
import vn.ipoms.dto.request.report.DashboardSourceFilter;
import vn.ipoms.dto.response.report.DashboardResponses;
import vn.ipoms.service.report.DashboardService;
import vn.ipoms.util.AppConstants;
import vn.ipoms.util.DateTimeUtils;

@Tag(name = "Dashboard", description = "Dashboard figures and their Excel export")
@RestController
@RequestMapping(AppConstants.API_V1 + "/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");

    private final DashboardService service;

    @Operation(summary = "Get the overview dashboard")
    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('DASHBOARD_OVERVIEW_VIEW')")
    public ApiResponse<DashboardResponses.Overview> overview(@Valid DashboardFilter filter) {
        return ApiResponse.ok(service.overview(filter));
    }

    @Operation(summary = "Get the products dashboard")
    @GetMapping("/products")
    @PreAuthorize("hasAuthority('DASHBOARD_OVERVIEW_VIEW')")
    public ApiResponse<DashboardResponses.Products> products(@Valid DashboardFilter filter) {
        return ApiResponse.ok(service.products(filter));
    }

    @Operation(summary = "Get the blanks dashboard")
    @GetMapping("/blanks")
    @PreAuthorize("hasAuthority('DASHBOARD_BLANK_VIEW')")
    public ApiResponse<DashboardResponses.Blanks> blanks(@Valid DashboardFilter filter) {
        return ApiResponse.ok(service.blanks(filter));
    }

    @Operation(summary = "Get the RX technical dashboard")
    @GetMapping("/rx-technical")
    @PreAuthorize("hasAuthority('DASHBOARD_RX_VIEW')")
    public ApiResponse<DashboardResponses.RxTechnical> rx(@Valid DashboardFilter filter) {
        return ApiResponse.ok(service.rxTechnical(filter));
    }

    @Operation(summary = "List the source rows behind a dashboard (paged)")
    @GetMapping("/sources")
    @PreAuthorize("hasAnyAuthority('DASHBOARD_OVERVIEW_VIEW','DASHBOARD_BLANK_VIEW','DASHBOARD_RX_VIEW')")
    public ApiResponse<PageResponse<DashboardResponses.SourceRow>> sources(@Valid DashboardSourceFilter filter,
            @PageableDefault Pageable pageable) {
        return ApiResponse.ok(service.sources(filter, pageable));
    }

    @Operation(summary = "Export a dashboard screen to Excel",
            description = "`screen` identifies the dashboard screen to export.")
    @GetMapping(value = "/{screen}/export", produces = XLSX)
    @PreAuthorize("hasAuthority('DASHBOARD_EXPORT')")
    public ResponseEntity<byte[]> export(@PathVariable String screen, @Valid DashboardExportFilter filter) {
        byte[] file = service.export(screen, filter);
        String fileName = "IPOMS_Dashboard_" + screen + "_" + DateTimeUtils.now().format(FILE_TIME) + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + fileName)
                .contentType(MediaType.parseMediaType(XLSX))
                .body(file);
    }
}
