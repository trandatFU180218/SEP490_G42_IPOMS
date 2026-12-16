package vn.ipoms.controller.production;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.service.production.ProcessLogService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Process Logs", description = "Production process history")
@RestController
@RequestMapping(AppConstants.API_V1 + "/process-logs")
@PreAuthorize("hasAnyRole('WORKER', 'QC', 'LAB_LEADER')")
@RequiredArgsConstructor
public class ProcessLogController {

    private final ProcessLogService processLogService;

    @Operation(summary = "List process logs (paged, filterable)")
    @GetMapping
    public ApiResponse<Page<ProcessLogResponse>> getProcessLogs(
            @RequestParam(required = false) Boolean fastOnly,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return ApiResponse.ok(processLogService.getProcessLogs(fastOnly, employeeId, jobId, from, to, pageable));
    }
}
