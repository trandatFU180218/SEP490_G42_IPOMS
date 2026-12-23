package vn.ipoms.controller.quality;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.ipoms.dto.ApiResponse;
import vn.ipoms.dto.request.quality.RejectDispositionRequest;
import vn.ipoms.dto.request.quality.RemakeDispositionRequest;
import vn.ipoms.dto.request.quality.ReworkDispositionRequest;
import vn.ipoms.dto.response.quality.LabDispositionResponse;
import vn.ipoms.entity.quality.LabDisposition;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.security.SecurityUtils;
import vn.ipoms.service.quality.LabDispositionService;
import vn.ipoms.util.AppConstants;

@Tag(name = "Lab Dispositions", description = "Rework, remake and reject decisions on defect reports")
@RestController
@RequestMapping(AppConstants.API_V1 + "/qc/dispositions")
@PreAuthorize("hasAnyRole('LAB_LEADER', 'ADMIN')")
@RequiredArgsConstructor
public class LabDispositionController {

    private final LabDispositionService labDispositionService;

    @Operation(summary = "Send a defective lens back for rework")
    @PostMapping("/rework")
    public ApiResponse<LabDispositionResponse> executeRework(@Valid @RequestBody ReworkDispositionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        LabDisposition disposition = labDispositionService.executeRework(
                request.getDefectReportId(),
                request.getReturnStageId(),
                request.getEye(),
                request.getReason(),
                userId
        );
        return ApiResponse.ok(LabDispositionResponse.from(disposition));
    }

    @Operation(summary = "Remake a defective lens under a new job number")
    @PostMapping("/remake")
    public ApiResponse<LabDispositionResponse> executeRemake(@Valid @RequestBody RemakeDispositionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        LabDisposition disposition = labDispositionService.executeRemake(
                request.getDefectReportId(),
                request.getNewJobNo(),
                null,
                null,
                request.getEye(),
                request.getReason(),
                userId
        );
        return ApiResponse.ok(LabDispositionResponse.from(disposition));
    }

    @Operation(summary = "Reject a defective lens")
    @PostMapping("/reject")
    public ApiResponse<LabDispositionResponse> executeReject(@Valid @RequestBody RejectDispositionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElseThrow(() -> new AppException(ErrorCode.UNAUTHORIZED));
        LabDisposition disposition = labDispositionService.executeReject(
                request.getDefectReportId(),
                request.getEye(),
                request.getReason(),
                userId
        );
        return ApiResponse.ok(LabDispositionResponse.from(disposition));
    }
}
