package vn.ipoms.service.production.validator;

import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.service.production.QcGatePolicy;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.util.ArrayList;
import java.util.List;

/**
 * Tập hợp các quy tắc kiểm tra hợp lệ cho thao tác quét tại trạm của Worker (UC-WK-01, UC-WK-02, GBR-WK-01).
 */
public final class WorkerStationValidator {

    private WorkerStationValidator() {
    }

    /** UC-WK-02 bước 11.1: JOB đã bị Lab Leader đóng (Cancelled hoặc bị thay thế bởi Remake) không cho phép quét tiếp. */
    public static void requireOpenJob(ProductionJob job) {
        if (!job.isJobActive()) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
    }

    public static void requireStartable(
            StageExecution exec,
            List<StageExecution> allRuns,
            List<JobLens> lenses) {

        requireOpenJob(exec.getProductionJob());
        if (exec.getStatus() != StageExecutionStatus.NOT_STARTED) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn không ở trạng thái chờ bắt đầu");
        }
        if (!StageExecutionPolicy.isCurrent(exec, allRuns)) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }

        List<StageExecution> currentRuns = StageExecutionPolicy.latestBySeq(allRuns);
        for (StageExecution other : currentRuns) {
            if (exec.getSeq() != null && exec.getSeq() > 1
                    && other.getSeq() != null && other.getSeq() < exec.getSeq()
                    && StageExecutionPolicy.eyesOverlap(other, exec)
                    && other.getStatus() != StageExecutionStatus.FINISHED) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Công đoạn trước chưa hoàn thành, không thể bắt đầu công đoạn này");
            }
            if (!other.getId().equals(exec.getId()) && other.getStatus() == StageExecutionStatus.IN_PROCESS) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Có công đoạn khác đang thực hiện, vui lòng hoàn thành trước khi bắt đầu công đoạn mới");
            }
        }

        List<JobLens> targetLenses = resolveTargetLenses(lenses, exec.getEye());
        int stageNo = (exec.getStage() != null && exec.getStage().getStageNo() != null)
                ? exec.getStage().getStageNo() : 0;

        for (JobLens lens : targetLenses) {
            LensStatus st = lens.getLensStatus();
            if (stageNo == 3 && !isPastQc1OrRework(st)) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Tròng kính chưa đạt kiểm định QC1 (PASS_1), không thể bắt đầu công đoạn Phủ cứng");
            }
            if (stageNo == QcGatePolicy.PRINTING_PACKING_STAGE_NO && !isPastQc2(st)) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Tròng kính chưa đạt kiểm định QC2 (PASS_2), không thể bắt đầu công đoạn In & Đóng gói");
            }
            if (st == LensStatus.WAITING_QC1 || st == LensStatus.WAITING_QC2) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Tròng kính đang chờ kiểm tra chất lượng (QC), không thể bắt đầu công đoạn mới");
            }
            if (st == LensStatus.FAIL_1 || st == LensStatus.FAIL_2 || st == LensStatus.CANCELLED) {
                throw new AppException(ErrorCode.BAD_REQUEST,
                        "Tròng kính đang ở trạng thái lỗi hoặc chờ xử lý, không thể bắt đầu công đoạn mới");
            }
        }
    }

    public static void requireFinishable(
            StageExecution exec,
            List<StageExecution> allRuns,
            Employee actor) {

        requireOpenJob(exec.getProductionJob());
        if (exec.getStatus() != StageExecutionStatus.IN_PROCESS) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Công đoạn không ở trạng thái đang thực hiện");
        }
        if (!StageExecutionPolicy.isCurrent(exec, allRuns)) {
            throw new AppException(ErrorCode.JOB_STATE_CHANGED);
        }
        // GBR-WK-01, UC-WK-02 bước 11.2: chỉ thợ đã bắt đầu công đoạn mới được hoàn thành công đoạn đó (MSG-CM-23).
        if (exec.getWorker() != null && !exec.getWorker().getId().equals(actor.getId())) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }
    }

    private static List<JobLens> resolveTargetLenses(List<JobLens> lenses, String eyeScope) {
        List<JobLens> actionable = new ArrayList<>();
        List<JobLens> matching = new ArrayList<>();
        for (JobLens lens : lenses) {
            if (StageExecutionPolicy.isActionableLens(lens)) {
                actionable.add(lens);
                if (StageExecutionPolicy.matchesEye(lens, eyeScope)) {
                    matching.add(lens);
                }
            }
        }
        if (!matching.isEmpty()) {
            return matching;
        }
        return actionable.isEmpty() ? lenses : actionable;
    }

    private static boolean isPastQc1OrRework(LensStatus st) {
        return st == LensStatus.PASS_1
                || st == LensStatus.REWORK
                || st == LensStatus.PASS_2
                || st == LensStatus.READY_TO_DELIVERY
                || st == LensStatus.DELIVERED;
    }

    private static boolean isPastQc2(LensStatus st) {
        return st == LensStatus.PASS_2
                || st == LensStatus.READY_TO_DELIVERY
                || st == LensStatus.DELIVERED;
    }
}
