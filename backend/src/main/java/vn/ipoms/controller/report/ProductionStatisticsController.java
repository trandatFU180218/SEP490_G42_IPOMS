package vn.ipoms.controller.report;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.PageResponse;
import vn.ipoms.dto.request.report.ProductionSourceFilter;
import vn.ipoms.dto.request.report.ProductionStatisticsFilter;
import vn.ipoms.dto.response.report.ProductionStatisticsResponse;
import vn.ipoms.service.report.ProductionStatisticsService;
import vn.ipoms.util.AppConstants;

@RestController
@RequestMapping(AppConstants.API_V1 + "/reports/production-statistics")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('PRODUCTION_REPORT_VIEW')")
public class ProductionStatisticsController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ProductionStatisticsService service;

    @GetMapping
    public ApiResponse<ProductionStatisticsResponse> statistics(@Valid ProductionStatisticsFilter filter) {
        return ApiResponse.ok(service.getStatistics(filter));
    }

    @GetMapping("/sources")
    public ApiResponse<PageResponse<ProductionStatisticsResponse.SourceRow>> sources(
            @Valid ProductionSourceFilter filter, @PageableDefault Pageable pageable) {
        return ApiResponse.ok(service.getSources(filter, pageable));
    }

    @GetMapping(value = "/export", produces = XLSX)
    @PreAuthorize("hasAuthority('PRODUCTION_REPORT_EXPORT')")
    public ResponseEntity<byte[]> export(@Valid ProductionStatisticsFilter filter) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=production-statistics.xlsx")
                .contentType(MediaType.parseMediaType(XLSX))
                .body(service.export(filter));
    }
}
