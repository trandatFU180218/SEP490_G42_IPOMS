package vn.ipoms.service.quality.validator;

import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.service.production.CancelledOrderLine;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.util.List;
import java.util.Optional;

/**
 * Validation rules for Lab Leader defect dispositions (UC-LL-08: Rework, Remake, Cancel).
 */
public final class LabDispositionValidator {

    private static final int MIN_REJECT_REASON_LENGTH = 20;

    private LabDispositionValidator() {
    }

    public static void requireItemNotCancelled(List<JobLens> itemLenses) {
        if (CancelledOrderLine.isCancelled(itemLenses)) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
    }

    public static void requireReworkStageAndNotArCoated(
            ProductionStage returnStage,
            List<StageExecution> executions,
            String targetEye) {
        if (returnStage.getStageNo() == null || (returnStage.getStageNo() != 2 && returnStage.getStageNo() != 3)) {
            throw new AppException(ErrorCode.BAD_REQUEST,
                    "Chỉ cho phép Rework về công đoạn 2 (Surface) hoặc công đoạn 3 (Hard Coat)");
        }
        for (StageExecution exec : executions) {
            if (exec.getStage() != null && Integer.valueOf(4).equals(exec.getStage().getStageNo())
                    && exec.getStatus() == StageExecutionStatus.FINISHED
                    && StageExecutionPolicy.eyesOverlap(exec.getEye(), targetEye)) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Tròng kính đã qua phủ phản quang (AR Coat), không thể Rework mà phải làm lại (Remake) hoặc từ chối");
            }
        }
    }

    /** A remake runs on the LensWare JOB number the Lab Leader records (GBR-LL-18, GBR-LL-26). */
    public static void requireJobNumber(String jobNumber) {
        if (jobNumber == null || jobNumber.isBlank()) {
            throw AppException.withFieldErrors(ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("jobNumber", "The jobNumber field is required.")));
        }
    }

    public static void requireReasonIfWidenedToBoth(String reportEye, String targetEye, String reason) {
        if (!StageExecutionPolicy.EYE_BOTH.equals(reportEye)
                && StageExecutionPolicy.EYE_BOTH.equals(targetEye)
                && (reason == null || reason.trim().isEmpty())) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Vui lòng nhập lý do khi chọn Remake cả 2 mắt (Both) để đồng màu");
        }
    }

    public static void requireRemakeJobNumberAvailable(
            String newJobNo,
            ProductionJob currentJob,
            boolean keepParentActive,
            Optional<ProductionJob> existingActive) {
        if (existingActive.isEmpty()) {
            return;
        }
        boolean sameJob = existingActive.get().getId().equals(currentJob.getId());
        if (keepParentActive && sameJob) {
            throw new AppException(ErrorCode.JOB_NUMBER_IN_USE,
                    "Mắt còn lại vẫn đang tiếp tục sản xuất trên JOB " + newJobNo + ", vui lòng nhập mã JOB khác cho tròng Remake");
        }
        if (!sameJob) {
            throw new AppException(ErrorCode.JOB_NUMBER_IN_USE, newJobNo);
        }
    }

    public static void requireRejectReason(String reason) {
        if (reason == null || reason.trim().length() < MIN_REJECT_REASON_LENGTH) {
            throw new AppException(ErrorCode.BAD_REQUEST,
                    "Lý do hủy phải có ít nhất " + MIN_REJECT_REASON_LENGTH + " ký tự");
        }
    }
}
