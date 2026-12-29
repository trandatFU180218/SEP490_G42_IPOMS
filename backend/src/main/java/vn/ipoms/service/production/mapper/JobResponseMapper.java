package vn.ipoms.service.production.mapper;

import vn.ipoms.dto.response.production.JobDetailResponse;
import vn.ipoms.dto.response.production.JobLensResponse;
import vn.ipoms.dto.response.production.JobOwnerResponse;
import vn.ipoms.dto.response.production.JobPrescriptionEyeResponse;
import vn.ipoms.dto.response.production.JobResponse;
import vn.ipoms.dto.response.production.JobStageResponse;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.ProductionJobStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.service.production.ProductionPageHelper;
import vn.ipoms.service.production.StageExecutionPolicy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Mapper stateless chuyển đổi Entity sang DTO cho danh sách JOB tại xưởng và chi tiết JOB.
 */
public final class JobResponseMapper {

    private JobResponseMapper() {
    }

    public static JobResponse toJobResponse(
            ProductionJob job,
            List<StageExecution> executions,
            List<JobLens> jobLenses,
            boolean hasOpenDefect) {

        StageExecution current = pickCurrentExecution(job, executions);

        List<JobLens> activeJobLenses = new ArrayList<>();
        boolean hasCancelled = false;
        boolean anyRemade = false;
        for (JobLens lens : jobLenses) {
            if (StageExecutionPolicy.isActionableLens(lens)) {
                activeJobLenses.add(lens);
            }
            if (lens.getLensStatus() == LensStatus.CANCELLED) {
                hasCancelled = true;
            } else if (lens.getLensStatus() == LensStatus.REMADE) {
                anyRemade = true;
            }
        }

        List<JobLens> statusSourceLenses = activeJobLenses.isEmpty() ? jobLenses : activeJobLenses;
        boolean hasWaitingQc1 = false;
        boolean hasWaitingQc2 = false;
        boolean hasConfirmedFail = false;
        for (JobLens lens : statusSourceLenses) {
            LensStatus st = lens.getLensStatus();
            if (st == LensStatus.WAITING_QC1) hasWaitingQc1 = true;
            else if (st == LensStatus.WAITING_QC2) hasWaitingQc2 = true;
            else if (st == LensStatus.FAIL_1 || st == LensStatus.FAIL_2) hasConfirmedFail = true;
        }
        boolean hasRemade = activeJobLenses.isEmpty() && anyRemade;

        JobStageResponse stageResp = (current != null && current.getStage() != null)
                ? JobStageResponse.builder()
                        .id(current.getStage().getId())
                        .stageCode(ProductionPageHelper.resolveStageCode(current.getStage()))
                        .stageName(current.getStage().getName())
                        .seqNo(current.getSeq())
                        .stageNo(current.getStage().getStageNo())
                        .build()
                : null;

        JobOwnerResponse owner = (current != null && current.getWorker() != null)
                ? JobOwnerResponse.builder()
                        .employeeId(current.getWorker().getId())
                        .name(current.getWorker().getFullName())
                        .build()
                : null;

        OrderItem orderItem = job.getOrderItem();
        RxOrder order = orderItem != null ? orderItem.getRxOrder() : null;
        List<String> eyes = extractEyes(jobLenses, orderItem);
        String lensName = (orderItem != null && orderItem.getLensProduct() != null)
                ? orderItem.getLensProduct().getNameDaisy()
                : "Standard RX Lens";

        String jobStatusStr = job.getStatus() != null ? job.getStatus().name() : "ACTIVE";
        String stageStatusStr = (current != null && current.getStatus() != null)
                ? current.getStatus().name() : "NOT_STARTED";
        String lensStatusStr = !jobLenses.isEmpty() && jobLenses.get(0).getLensStatus() != null
                ? jobLenses.get(0).getLensStatus().name()
                : (current != null && current.getStatus() == StageExecutionStatus.FINISHED
                        ? "READY_TO_DELIVERY" : "IN_PRODUCTION");

        boolean arCoated = executions.stream().anyMatch(exec ->
                exec.getStatus() == StageExecutionStatus.FINISHED
                        && exec.getStage() != null
                        && ("AR Coat".equalsIgnoreCase(exec.getStage().getName())
                                || Integer.valueOf(4).equals(exec.getStage().getStageNo())));

        return JobResponse.builder()
                .id(job.getId())
                .jobNumber(job.getJobNo())
                .orderId(order != null ? order.getId() : null)
                .orderCode(order != null ? order.getOrderCode() : null)
                .orderStatus(order != null && order.getOrderStatus() != null
                        ? order.getOrderStatus().getCode() : "IN_PROCESS")
                .itemId(orderItem != null ? orderItem.getId() : null)
                .lensName(lensName)
                .eyes(eyes)
                .lensCount(eyes.size())
                .stage(stageResp)
                .step(null)
                .status(resolveDisplayStatus(job, current, hasOpenDefect, hasConfirmedFail,
                        hasWaitingQc1, hasWaitingQc2, hasCancelled, hasRemade))
                .jobStatus(jobStatusStr)
                .stageStatus(stageStatusStr)
                .lensStatus(lensStatusStr)
                .lenses(buildLensResponses(jobLenses))
                .qcGate(resolveQcGate(current, hasWaitingQc1, hasWaitingQc2))
                .owner(owner)
                .startedAt(current != null ? current.getStartedAt() : null)
                .finishedAt(current != null ? current.getCompletedAt() : null)
                .arCoated(arCoated)
                .hasPendingChangeRequest(false)
                .hasOpenDefect(hasOpenDefect)
                .build();
    }

    public static JobDetailResponse toJobDetailResponse(
            ProductionJob job,
            List<StageExecution> executions,
            List<JobLens> jobLenses,
            boolean hasOpenDefect) {

        JobResponse base = toJobResponse(job, executions, jobLenses, hasOpenDefect);
        OrderItem orderItem = job.getOrderItem();

        List<JobPrescriptionEyeResponse> prescription = new ArrayList<>();
        if (orderItem != null && orderItem.getEyes() != null) {
            for (OrderEye eye : orderItem.getEyes()) {
                prescription.add(JobPrescriptionEyeResponse.builder()
                        .eye(eye.getSide() != null ? eye.getSide().name() : "L")
                        .sph(toDoubleOrZero(eye.getSph()))
                        .cyl(toDoubleOrZero(eye.getCyl()))
                        .axis(toDouble(eye.getAxis()))
                        .add(toDouble(eye.getAddPower()))
                        .quantity(1)
                        .build());
            }
        }

        var product = orderItem != null ? orderItem.getLensProduct() : null;
        var coating = product != null ? product.getCoating() : null;
        String coatingName = coating != null ? coating.getName() : null;
        boolean skipAr = coating != null && !coating.isHasArCoat();
        String refIndex = (product != null && product.getRefractiveIndex() != null
                && product.getRefractiveIndex().getIndexValue() != null)
                ? product.getRefractiveIndex().getIndexValue().toString()
                : "1.56";

        List<Long> stageIdList = executions.stream()
                .filter(exec -> exec.getStage() != null)
                .map(exec -> exec.getStage().getId())
                .distinct()
                .toList();

        List<String> blankCodes = jobLenses.stream()
                .filter(lens -> lens.getBlank() != null
                        && lens.getBlank().getBlankCode() != null
                        && !lens.getBlank().getBlankCode().isBlank())
                .map(lens -> lens.getBlank().getBlankCode())
                .distinct()
                .toList();
        String blankCode = blankCodes.isEmpty() ? null : String.join(", ", blankCodes);

        return JobDetailResponse.builder()
                .id(base.getId())
                .jobNumber(base.getJobNumber())
                .orderId(base.getOrderId())
                .orderCode(base.getOrderCode())
                .orderStatus(base.getOrderStatus())
                .itemId(base.getItemId())
                .lensName(base.getLensName())
                .eyes(base.getEyes())
                .lensCount(base.getLensCount())
                .stage(base.getStage())
                .step(base.getStep())
                .status(base.getStatus())
                .jobStatus(base.getJobStatus())
                .stageStatus(base.getStageStatus())
                .lensStatus(base.getLensStatus())
                .lenses(base.getLenses())
                .qcGate(base.getQcGate())
                .owner(base.getOwner())
                .startedAt(base.getStartedAt())
                .finishedAt(base.getFinishedAt())
                .arCoated(base.isArCoated())
                .hasPendingChangeRequest(base.isHasPendingChangeRequest())
                .hasOpenDefect(base.isHasOpenDefect())
                .coatingName(coatingName)
                .skipArCoat(skipAr)
                .hasArCoat(!skipAr)
                .refractiveIndex(refIndex)
                .prescription(prescription)
                .blankCode(blankCode)
                .routeStageIds(stageIdList)
                .orderStageIds(stageIdList)
                .replacesJob(null)
                .replacedBy(null)
                .reworkCount(job.getAttemptNo() != null && job.getAttemptNo() > 1 ? job.getAttemptNo() - 1 : 0)
                .build();
    }

    private static StageExecution pickCurrentExecution(ProductionJob job, List<StageExecution> executions) {
        if (executions.isEmpty()) {
            return null;
        }
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.IN_PROCESS) {
                return exec;
            }
        }
        if (job.getStatus() == ProductionJobStatus.STOPPED) {
            for (StageExecution exec : executions) {
                if (exec.getStatus() == StageExecutionStatus.STOPPED) {
                    return exec;
                }
            }
        }
        for (StageExecution exec : executions) {
            if (exec.getStatus() == StageExecutionStatus.NOT_STARTED) {
                return exec;
            }
        }
        return executions.get(executions.size() - 1);
    }

    private static String resolveQcGate(StageExecution current, boolean hasWaitingQc1, boolean hasWaitingQc2) {
        if (hasWaitingQc1) return "QC1";
        if (hasWaitingQc2) return "QC2";
        if (current != null && current.getStage() != null) {
            if ("QC1".equalsIgnoreCase(current.getStage().getName())) return "QC1";
            if ("QC2".equalsIgnoreCase(current.getStage().getName())) return "QC2";
        }
        return null;
    }

    private static List<String> extractEyes(List<JobLens> jobLenses, OrderItem orderItem) {
        if (!jobLenses.isEmpty()) {
            Set<String> eyes = new LinkedHashSet<>();
            for (JobLens lens : jobLenses) {
                eyes.add(resolveEyeName(lens));
            }
            return new ArrayList<>(eyes);
        }
        if (orderItem != null && orderItem.getEyes() != null) {
            return orderItem.getEyes().stream()
                    .map(eye -> eye.getSide() != null ? eye.getSide().name() : "L")
                    .toList();
        }
        return List.of("R", "L");
    }

    private static List<JobLensResponse> buildLensResponses(List<JobLens> jobLenses) {
        return jobLenses.stream()
                .sorted(Comparator.comparingInt(l ->
                        (l.getOrderEye() != null && l.getOrderEye().getSide() != null)
                                ? l.getOrderEye().getSide().ordinal() : 0))
                .map(lens -> JobLensResponse.builder()
                        .eye(resolveEyeName(lens))
                        .lensStatus(lens.getLensStatus() != null ? lens.getLensStatus().name() : "IN_PRODUCTION")
                        .build())
                .toList();
    }

    private static String resolveEyeName(JobLens lens) {
        return (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : "L";
    }

    private static Double toDouble(Number value) {
        return value != null ? value.doubleValue() : null;
    }

    private static double toDoubleOrZero(Number value) {
        return value != null ? value.doubleValue() : 0.0;
    }

    private static String resolveDisplayStatus(
            ProductionJob job,
            StageExecution current,
            boolean hasAwaitingLabDecision,
            boolean hasConfirmedFail,
            boolean hasWaitingQc1,
            boolean hasWaitingQc2,
            boolean hasCancelled,
            boolean hasRemade) {
        if (job.getStatus() == ProductionJobStatus.COMPLETED) return "FINISHED";
        if (hasAwaitingLabDecision || hasConfirmedFail) return "FAIL";
        if (hasWaitingQc1 || hasWaitingQc2) return "WAITING_QC";
        if (hasCancelled) return "CANCELLED";
        if (hasRemade) return "REPLACED";
        if (job.getStatus() == ProductionJobStatus.STOPPED) return "STOPPED";
        if (current != null && current.getStage() != null
                && ("QC1".equalsIgnoreCase(current.getStage().getName())
                        || "QC2".equalsIgnoreCase(current.getStage().getName()))
                && current.getStatus() != StageExecutionStatus.FINISHED) {
            return "WAITING_QC";
        }
        if (current != null) {
            if (current.getStatus() == StageExecutionStatus.FINISHED) return "FINISHED";
            if (current.getStatus() == StageExecutionStatus.IN_PROCESS) return "IN_PROGRESS";
            if (current.getStatus() == StageExecutionStatus.STOPPED) return "STOPPED";
        }
        return "NOT_STARTED";
    }
}
