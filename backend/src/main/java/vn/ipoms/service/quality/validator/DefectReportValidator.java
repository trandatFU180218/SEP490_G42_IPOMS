package vn.ipoms.service.quality.validator;

import org.springframework.web.multipart.MultipartFile;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;
import vn.ipoms.service.production.QcGatePolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Validation rules for defect reporting and defect report filtering (UC-QC-02, UC-WK-03).
 */
public final class DefectReportValidator {

    public static final Set<String> PHOTO_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_PHOTO_BYTES = 5L * 1024 * 1024;
    private static final int MAX_PHOTO_COUNT = 5;

    private DefectReportValidator() {
    }

    /** Empty parts are ignored; a wrong type, size or count refuses the whole report before anything is saved. */
    public static List<MultipartFile> requireValidPhotos(List<MultipartFile> photos) {
        List<MultipartFile> files = new ArrayList<>();
        if (photos != null) {
            for (MultipartFile photo : photos) {
                if (photo != null && !photo.isEmpty()) {
                    files.add(photo);
                }
            }
        }
        String message = null;
        if (files.size() > MAX_PHOTO_COUNT) {
            message = "Up to " + MAX_PHOTO_COUNT + " photos.";
        } else {
            for (MultipartFile file : files) {
                if (file.getContentType() == null || !PHOTO_TYPES.contains(file.getContentType())) {
                    message = "Photos must be JPG, PNG or WEBP.";
                    break;
                }
                if (file.getSize() > MAX_PHOTO_BYTES) {
                    message = "Each photo must be at most 5 MB.";
                    break;
                }
            }
        }
        if (message != null) {
            throw AppException.withFieldErrors(ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("photos", message)));
        }
        return files;
    }

    public static void requireReportableJob(ProductionJob job, boolean hasOpenDefect, List<JobLens> lenses) {
        if (!job.isJobActive()) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
        if (hasOpenDefect) {
            throw new AppException(ErrorCode.DEFECT_ALREADY_OPEN);
        }
        if (lenses.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "No job lenses found for job " + job.getId());
        }
    }

    public static String requireRecommendation(Object rawObj, boolean arCoated) {
        String rawRec = rawObj != null ? rawObj.toString().trim().toUpperCase() : "";
        if (rawRec.isBlank()) {
            return arCoated ? "REMAKE" : "REWORK";
        }
        if ("REWORK".equals(rawRec)) {
            if (arCoated) {
                throw new AppException(ErrorCode.AR_COATED_ONCE);
            }
            return "REWORK";
        }
        if ("REMAKE".equals(rawRec)) {
            return "REMAKE";
        }
        throw new AppException(ErrorCode.VALIDATION_FAILED, "Đề xuất xử lý chỉ nhận REWORK hoặc REMAKE");
    }

    public static void requireQcPrerequisites(
            boolean isQc,
            Employee responsibleWorker,
            QcCheckpoint checkpoint,
            List<JobLens> checkedLenses,
            List<StageExecution> allRuns) {
        if (!isQc) {
            return;
        }
        if (responsibleWorker == null) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Báo cáo lỗi từ QC bắt buộc chọn nhân viên chịu trách nhiệm (MSG-QC-04)");
        }
        if (checkpoint == QcCheckpoint.QC1) {
            for (JobLens checked : checkedLenses) {
                if (!QcGatePolicy.surfaceFinished(allRuns, QcGatePolicy.sideOf(checked))) {
                    throw new AppException(ErrorCode.SURFACE_NOT_FINISHED);
                }
            }
        }
    }

    /**
     * Maps a decision filter token to enum values.
     * Returns null when no decision filter should be applied, or an empty list when the token is unrecognized.
     */
    public static List<DispositionDecision> resolveDecisionFilter(String decision) {
        if (decision == null || decision.isBlank() || "ALL".equalsIgnoreCase(decision.trim())) {
            return null;
        }
        String upper = decision.trim().toUpperCase();
        if ("REMAKE".equals(upper) || "NEW_BLANK".equals(upper)) {
            return List.of(DispositionDecision.REMAKE);
        }
        if ("REWORK".equals(upper) || "SAME_LENS".equals(upper)) {
            return List.of(DispositionDecision.REWORK);
        }
        if ("CANCELLED".equals(upper) || "REJECTED".equals(upper)) {
            return List.of(DispositionDecision.CANCELLED);
        }
        return List.of();
    }
}
