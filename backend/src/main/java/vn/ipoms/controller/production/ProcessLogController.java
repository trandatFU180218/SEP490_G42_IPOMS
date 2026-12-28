package vn.ipoms.controller.production;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.response.production.ProcessLogResponse;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.service.production.ProcessLogService;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.util.AppConstants;

import java.time.LocalDate;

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
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = AppConstants.DEFAULT_PAGE_SIZE) Pageable pageable) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new AppException(ErrorCode.VALIDATION_FAILED, "Ngày bắt đầu không được lớn hơn ngày kết thúc");
        }
        return ApiResponse.ok(processLogService.getProcessLogs(
                fastOnly, employeeId, jobId, from, to, ProductionPageHelper.clamp(pageable)));
    }
}
