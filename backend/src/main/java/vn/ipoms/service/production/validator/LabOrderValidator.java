package vn.ipoms.service.production.validator;

import vn.ipoms.dto.request.production.CancelOrderRequest;
import vn.ipoms.dto.request.production.ProductionSetupItemDraftRequest;
import vn.ipoms.dto.request.production.WaitingBlankRequest;
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.entity.order.OrderItem;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.production.JobLens;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;
import vn.ipoms.exception.AppException;
import vn.ipoms.exception.ErrorCode;
import vn.ipoms.exception.ErrorResponse;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tập hợp các quy tắc kiểm tra hợp lệ cho Lab Leader khi thiết lập sản xuất, phát hành đơn, chờ phôi, hủy đơn và kiểm tra điều kiện đóng gói.
 */
public final class LabOrderValidator {

    public static final int DIA_SPECIAL_MIN = 40;
    public static final int MAX_REASON_LEN = 255;
    public static final Set<String> REVIEW_STATUSES = Set.of("RECEIVED", "WAITING_BLANK");
    public static final Set<String> CANCELLABLE_STATUSES = Set.of(
            "RECEIVED", "WAITING_BLANK", "READY_FOR_PRODUCTION", "IN_PROCESS");
    public static final Set<Integer> REQUIRED_STAGE_NOS = Set.of(1, 2, 3, 5);

    private LabOrderValidator() {
    }

    public static void requireInReview(RxOrder order, boolean hasCannotProduceReport) {
        String code = order.getOrderStatus() != null && order.getOrderStatus().getCode() != null
                ? order.getOrderStatus().getCode().toUpperCase() : "";
        if (!REVIEW_STATUSES.contains(code) || order.isHoldCredit() || order.isHoldDiscount() || hasCannotProduceReport) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
    }

    public static void requireSetupEditable(RxOrder order, boolean hasCannotProduceReport, boolean hasPendingRecall) {
        requireInReview(order, hasCannotProduceReport);
        if (hasPendingRecall) {
            throw new AppException(ErrorCode.SETUP_LOCKED);
        }
    }

    public static LocalDate requireFutureOrTodayDate(WaitingBlankRequest request, ZoneId zone) {
        LocalDate date = request != null ? request.getExpectedDate() : null;
        if (date == null || date.isBefore(LocalDate.now(zone))) {
            throw AppException.withFieldErrors(
                    ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("expectedDate", "Invalid date.")),
                    "Expected date is required and cannot be in the past.");
        }
        return date;
    }

    public static String validateOptionalNote(WaitingBlankRequest request) {
        String raw = request != null && request.getNote() != null ? request.getNote() : "";
        if (raw.length() > MAX_REASON_LEN) {
            throw new AppException(ErrorCode.VALIDATION_FAILED,
                    "Note is limited to " + MAX_REASON_LEN + " characters.");
        }
        return raw.trim().isEmpty() ? null : raw.trim();
    }

    public static String requireCancelOrderValid(RxOrder order, boolean hasPendingRecall, CancelOrderRequest request) {
        String currentCode = order.getOrderStatus() != null && order.getOrderStatus().getCode() != null
                ? order.getOrderStatus().getCode().toUpperCase() : "";
        if (!CANCELLABLE_STATUSES.contains(currentCode)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        // Đơn "-BH" (miễn phí hoặc tính phí) không được phép hủy khi đã vào sản xuất (file 00 §5, 03/12/2026).
        if (order.getWarrantyRequest() != null && OrderStatusCode.IN_PROCESS.name().equals(currentCode)) {
            throw new AppException(ErrorCode.ORDER_STATE_CHANGED);
        }
        if (hasPendingRecall) {
            throw new AppException(ErrorCode.RECALL_PENDING);
        }
        String rawReason = request != null && request.getReason() != null ? request.getReason() : "";
        if (rawReason.trim().isEmpty() || rawReason.length() > MAX_REASON_LEN) {
            throw AppException.withFieldErrors(
                    ErrorCode.VALIDATION_FAILED,
                    List.of(new ErrorResponse.FieldViolation("reason", "Invalid reason.")),
                    "Reason is required (max " + MAX_REASON_LEN + " characters).");
        }
        return rawReason.trim();
    }

    public static void validateStagesForRelease(
            List<Long> chosenStageIds,
            Map<Long, ProductionStage> stageById,
            List<ErrorResponse.FieldViolation> errors) {
        boolean invalidStageId = false;
        Set<Integer> chosenStageNos = new HashSet<>();
        for (Long stageId : chosenStageIds) {
            ProductionStage stage = stageById.get(stageId);
            if (stage == null) {
                invalidStageId = true;
            } else if (stage.getStageNo() != null) {
                chosenStageNos.add(stage.getStageNo());
            }
        }
        if (invalidStageId || !chosenStageNos.containsAll(REQUIRED_STAGE_NOS)) {
            errors.add(new ErrorResponse.FieldViolation("stageIds", "Stages 1, 2, 3 and 5 are required."));
        }
    }

    public static void validateItemBlankBaseAndDia(
            int index,
            ProductionSetupItemDraftRequest draft,
            List<Blank> allowedBlanks,
            Double reqBase,
            int diaMax,
            List<ErrorResponse.FieldViolation> errors) {
        boolean validBlank = false;
        if (draft.getBlankId() != null) {
            for (Blank b : allowedBlanks) {
                if (b.getId().equals(draft.getBlankId())
                        && b.getBlankCode() != null && !b.getBlankCode().isBlank()) {
                    validBlank = true;
                    break;
                }
            }
        }
        if (!validBlank) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].blankId",
                    "Select a suggested coded blank."));
        }

        if (reqBase != null && draft.getBase() != null && Double.compare(draft.getBase(), reqBase) != 0
                && (draft.getBaseChangeReason() == null || draft.getBaseChangeReason().trim().isEmpty())) {
            errors.add(new ErrorResponse.FieldViolation("items[" + index + "].baseChangeReason",
                    "Base change needs a reason."));
        }

        if (Boolean.TRUE.equals(draft.getDiaSpecial())) {
            Double dia = draft.getDia();
            boolean intDia = dia != null && Double.isFinite(dia) && dia % 1 == 0;
            int diaVal = intDia ? dia.intValue() : -1;
            boolean hasDiaReason = draft.getDiaReason() != null && !draft.getDiaReason().trim().isEmpty();
            if (!intDia || diaVal < DIA_SPECIAL_MIN || diaVal > diaMax || !hasDiaReason) {
                errors.add(new ErrorResponse.FieldViolation(
                        "items[" + index + "].dia",
                        "Special diameter must be " + DIA_SPECIAL_MIN + "\u2013" + diaMax + " with a reason."));
            }
        }
    }

    public static void validateReadyToDelivery(
            RxOrder order,
            List<ProductionJob> activeJobs,
            List<JobLens> effectiveLenses,
            boolean allRoutesFinished) {
        if (order.getOrderStatus() == null
                || !OrderStatusCode.IN_PROCESS.name().equalsIgnoreCase(order.getOrderStatus().getCode())) {
            throw new AppException(ErrorCode.BAD_REQUEST,
                    "Đơn hàng phải ở trạng thái Đang sản xuất (IN_PROCESS) mới có thể chuyển sang sẵn sàng giao hàng");
        }
        if (activeJobs.isEmpty()) {
            throw new AppException(ErrorCode.BAD_REQUEST, "Đơn hàng chưa có JOB sản xuất nào");
        }
        for (JobLens lens : effectiveLenses) {
            if (!isPassedQc2OrBeyond(lens.getLensStatus())) {
                throw new AppException(ErrorCode.ORDER_NOT_READY,
                        "Đơn hàng chưa đủ điều kiện chuyển sang sẵn sàng giao hàng (các tròng kính phải hoàn thành QC2)");
            }
        }
        if (!allRoutesFinished) {
            throw new AppException(ErrorCode.ORDER_NOT_READY,
                    "Đơn hàng chưa đủ điều kiện chuyển sang sẵn sàng giao hàng (công đoạn In & Đóng gói chưa hoàn thành)");
        }
    }

    public static boolean isPassedQc2OrBeyond(LensStatus status) {
        return status == LensStatus.PASS_2
                || status == LensStatus.READY_TO_DELIVERY
                || status == LensStatus.DELIVERED;
    }

    public static void requireMatchingDraftCount(List<ProductionSetupItemDraftRequest> drafts, List<OrderItem> items) {
        if (drafts == null || drafts.size() != items.size()) {
            throw new AppException(ErrorCode.SETUP_INCOMPLETE);
        }
    }
}
