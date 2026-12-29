package vn.ipoms.service.production.mapper;

import vn.ipoms.dto.response.order.OrderEyeResponse;
import vn.ipoms.dto.response.order.OrderPhotoResponse;
import vn.ipoms.dto.response.production.LabOrderSummaryResponse;
import vn.ipoms.dto.response.production.PackingOrderResponse;
import vn.ipoms.dto.response.production.ProductionSetupItemResponse;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.common.Attachment;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.order.CannotProduceReport;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.OrderStatusHistory;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.StageExecution;
import vn.ipoms.service.production.StageExecutionPolicy;
import vn.ipoms.service.production.validator.LabOrderValidator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Mapper stateless chuyển đổi Entity sang DTO cho danh sách đơn của Lab Leader, hàng chờ đóng gói và màn hình thiết lập sản xuất.
 */
public final class LabOrderResponseMapper {

    private LabOrderResponseMapper() {
    }

    public static LabOrderSummaryResponse toLabSummary(
            RxOrder order,
            int itemCount,
            CannotProduceReport latestCp,
            String recallStatus,
            List<OrderStatusHistory> sortedHistories,
            Function<Long, String> actorNameByIdResolver,
            Function<vn.ipoms.entity.account.User, String> userDisplayNameResolver) {

        String statusCode = (order.getOrderStatus() != null && order.getOrderStatus().getCode() != null)
                ? order.getOrderStatus().getCode() : "RECEIVED";
        LocalDate dueDate = order.getExpectedDate() != null ? order.getExpectedDate() : order.getRequestedDate();

        LabOrderSummaryResponse.CannotProduceInfo cpInfo = null;
        if (latestCp != null) {
            String reporterName = actorNameByIdResolver.apply(latestCp.getCreatedBy());
            cpInfo = LabOrderSummaryResponse.CannotProduceInfo.builder()
                    .reasonCategory(latestCp.getReasonCategory() != null
                            ? "RC_" + latestCp.getReasonCategory().getId() : null)
                    .reason(latestCp.getExplanation())
                    .reportedBy(reporterName)
                    .reportedAt(latestCp.getCreatedAt())
                    .build();
        }

        String waitingBlankNote = null;
        if ("WAITING_BLANK".equalsIgnoreCase(statusCode) || order.getExpectedBlankDate() != null) {
            for (OrderStatusHistory h : sortedHistories) {
                if (h.getToStatus() != null && "WAITING_BLANK".equalsIgnoreCase(h.getToStatus().getCode())) {
                    if (h.getReason() != null && !h.getReason().isBlank()) {
                        waitingBlankNote = h.getReason();
                    }
                    break;
                }
            }
        }

        LabOrderSummaryResponse.CancellationInfo cancelInfo = null;
        if ("CANCELLED".equalsIgnoreCase(statusCode)) {
            for (OrderStatusHistory h : sortedHistories) {
                if (h.getToStatus() != null && "CANCELLED".equalsIgnoreCase(h.getToStatus().getCode())) {
                    String cancelledBy = h.getChangedBy() != null
                            ? userDisplayNameResolver.apply(h.getChangedBy()) : "System";
                    String prevStatus = (h.getFromStatus() != null && h.getFromStatus().getCode() != null)
                            ? h.getFromStatus().getCode() : "RECEIVED";
                    String reason = h.getReason() != null ? h.getReason()
                            : (order.getCloseReason() != null ? order.getCloseReason() : "");
                    cancelInfo = LabOrderSummaryResponse.CancellationInfo.builder()
                            .previousStatus(prevStatus)
                            .reasonCategory(null)
                            .reason(reason)
                            .cancelledBy(cancelledBy)
                            .cancelledAt(h.getChangedAt())
                            .build();
                    break;
                }
            }
        }

        return LabOrderSummaryResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .status(statusCode)
                .isUrgent(order.isUrgent())
                .dueDate(dueDate)
                .itemCount(itemCount)
                .onHold(order.isHoldCredit() || order.isHoldDiscount())
                .expectedBlankDate(order.getExpectedBlankDate())
                .waitingBlankNote(waitingBlankNote)
                .cannotProduce(cpInfo)
                .recallStatus(recallStatus)
                .cancellation(cancelInfo)
                .build();
    }

    public static PackingOrderResponse toPackingOrderResponse(
            RxOrder order,
            List<ProductionJob> jobs,
            Map<Long, List<JobLens>> lensesByJob,
            Map<Long, List<StageExecution>> execsByJob) {

        List<ProductionJob> activeJobs = new ArrayList<>();
        List<JobLens> allOrderLenses = new ArrayList<>();
        for (ProductionJob job : jobs) {
            if (job.isJobActive()) {
                activeJobs.add(job);
            }
            allOrderLenses.addAll(lensesByJob.getOrDefault(job.getId(), List.of()));
        }

        List<PackingOrderResponse.PendingLensDto> pendingLenses = new ArrayList<>();
        Set<Long> pendingLensIds = new HashSet<>();
        for (JobLens lens : StageExecutionPolicy.effectiveLenses(allOrderLenses)) {
            if (lens.getLensStatus() == LensStatus.CANCELLED) {
                continue;
            }
            if (!LabOrderValidator.isPassedQc2OrBeyond(lens.getLensStatus())) {
                pendingLensIds.add(lens.getId());
                pendingLenses.add(toPendingLensDto(
                        lens.getProductionJob() != null ? lens.getProductionJob().getJobNo() : null, lens));
            }
        }

        int finishedJobCount = 0;
        for (ProductionJob job : activeJobs) {
            List<JobLens> actionableLenses = new ArrayList<>();
            boolean allPassedQc2 = true;
            for (JobLens lens : lensesByJob.getOrDefault(job.getId(), List.of())) {
                if (!StageExecutionPolicy.isActionableLens(lens)) {
                    continue;
                }
                actionableLenses.add(lens);
                if (!LabOrderValidator.isPassedQc2OrBeyond(lens.getLensStatus())) {
                    allPassedQc2 = false;
                }
            }
            if (!actionableLenses.isEmpty() && allPassedQc2) {
                if (isRouteFinished(execsByJob.getOrDefault(job.getId(), List.of()))) {
                    finishedJobCount++;
                } else {
                    for (JobLens lens : actionableLenses) {
                        if (pendingLensIds.add(lens.getId())) {
                            pendingLenses.add(toPendingLensDto(job.getJobNo(), lens));
                        }
                    }
                }
            }
        }

        boolean canMarkReady = order.getOrderStatus() != null
                && "IN_PROCESS".equalsIgnoreCase(order.getOrderStatus().getCode())
                && !activeJobs.isEmpty()
                && pendingLenses.isEmpty();

        LocalDate dueDate = order.getExpectedDate() != null ? order.getExpectedDate() : order.getRequestedDate();
        return PackingOrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .status(order.getOrderStatus() != null ? order.getOrderStatus().getCode() : null)
                .isUrgent(order.isUrgent())
                .dueDate(dueDate)
                .jobCount(activeJobs.size())
                .finishedJobCount(finishedJobCount)
                .canMarkReady(canMarkReady)
                .pendingLenses(pendingLenses)
                .build();
    }

    public static ProductionSetupItemResponse toSetupItemResponse(
            OrderItem item,
            List<OrderEye> eyes,
            Double techLimit) {

        List<OrderEyeResponse> eyeResponses = eyes.stream()
                .map(eye -> OrderEyeResponse.builder()
                        .id(eye.getId())
                        .side(eye.getSide() != null ? eye.getSide().name() : null)
                        .sph(toDouble(eye.getSph()))
                        .cyl(toDouble(eye.getCyl()))
                        .axis(toDouble(eye.getAxis()))
                        .addPower(toDouble(eye.getAddPower()))
                        .pdFar(toDouble(eye.getPdFar()))
                        .pdNear(toDouble(eye.getPdNear()))
                        .decentration(toDouble(eye.getDecentration()))
                        .base(toDouble(eye.getBase()))
                        .dia(toDouble(eye.getDia()))
                        .prism(toDouble(eye.getPrism()))
                        .prismBaseIn(toDouble(eye.getPrismBaseIn()))
                        .prismBaseOut(toDouble(eye.getPrismBaseOut()))
                        .prismBaseUp(toDouble(eye.getPrismBaseUp()))
                        .prismBaseDown(toDouble(eye.getPrismBaseDown()))
                        .quantity(item.getQuantity())
                        .build())
                .toList();

        LensProduct lp = item.getLensProduct();
        var coating = lp != null ? lp.getCoating() : null;
        String lensType = (lp != null && lp.getLensType() != null && lp.getLensType().getName() != null)
                ? lp.getLensType().getName() : "Single Vision";
        String lensDesign = (lp != null && lp.getLensDesign() != null && lp.getLensDesign().getName() != null)
                ? lp.getLensDesign().getName() : "Spherical";
        String refIndex = (lp != null && lp.getRefractiveIndex() != null && lp.getRefractiveIndex().getIndexValue() != null)
                ? lp.getRefractiveIndex().getIndexValue().toString() : "1.56";
        String coatingName = (coating != null && coating.getName() != null) ? coating.getName() : "";
        boolean hasArCoat = coating != null && coating.isHasArCoat();

        boolean ultraThin = item.getServices() != null && item.getServices().stream().anyMatch(
                svc -> svc.getAdditionalService() != null && svc.getAdditionalService().isMandatoryOverLimit());

        ProductionSetupItemResponse.FrameSizeDto frameSize = (item.getFrameA() != null && item.getFrameB() != null)
                ? ProductionSetupItemResponse.FrameSizeDto.builder()
                        .a(item.getFrameA().doubleValue())
                        .b(item.getFrameB().doubleValue())
                        .dbl(item.getFrameC() != null ? item.getFrameC().doubleValue() : 0.0)
                        .build()
                : null;

        return ProductionSetupItemResponse.builder()
                .itemId(item.getId())
                .lensId(lp != null ? lp.getId() : 1L)
                .lensName(lp != null ? lp.getNameDaisy() : "Standard RX Lens")
                .lwCode(lp != null ? lp.getLwCode() : null)
                .lensType(lensType)
                .lensDesign(lensDesign)
                .refractiveIndex(refIndex)
                .coatingName(coatingName)
                .hasArCoat(hasArCoat)
                .skipArCoat(!hasArCoat)
                .ultraThin(ultraThin)
                .mirrorColor(item.getMirrorColor())
                .frameSize(frameSize)
                .requestedBase(extractRequestedBase(eyes))
                .technicalLimit(techLimit)
                .eyes(eyeResponses)
                .build();
    }

    public static List<OrderPhotoResponse> toOrderPhotoResponses(List<Attachment> attachments) {
        return attachments.stream()
                .map(a -> OrderPhotoResponse.builder()
                        .id(a.getId())
                        .fileName(a.getFileName())
                        .mimeType(a.getMimeType())
                        .fileSize(a.getFileSize())
                        .uploadedAt(a.getUploadedAt())
                        .build())
                .toList();
    }

    public static boolean isRouteFinished(List<StageExecution> executions) {
        return StageExecutionPolicy.latestBySeq(executions).stream()
                .allMatch(exec -> exec.getStatus() == StageExecutionStatus.FINISHED);
    }

    public static Double extractRequestedBase(List<OrderEye> eyes) {
        for (OrderEye eye : eyes) {
            if (eye.getBase() != null) {
                return eye.getBase().doubleValue();
            }
        }
        return null;
    }

    private static Double toDouble(Number value) {
        return value != null ? value.doubleValue() : null;
    }

    private static PackingOrderResponse.PendingLensDto toPendingLensDto(String jobNo, JobLens lens) {
        String eye = (lens.getOrderEye() != null && lens.getOrderEye().getSide() != null)
                ? lens.getOrderEye().getSide().name() : null;
        return PackingOrderResponse.PendingLensDto.builder()
                .jobNumber(jobNo)
                .eye(eye)
                .lensStatus(lens.getLensStatus() != null ? lens.getLensStatus().name() : null)
                .build();
    }
}
