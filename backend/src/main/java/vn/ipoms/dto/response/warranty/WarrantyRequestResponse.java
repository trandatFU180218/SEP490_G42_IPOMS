package vn.ipoms.dto.response.warranty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.EyeSide;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.order.OrderEye;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WarrantyRequestResponse {

    private Long id;
    private Integer version;

    // Ticket & Order references
    private Long ticketId;
    private String ticketCode;
    private Long orderId;
    private String orderCode;
    private Long itemId;
    private Long orderItemId;
    private String itemLabel;

    private String requestCode;
    private WarrantyEye eye;
    private List<String> defectEyes;
    private List<String> eyesToRework;
    private String defectGroup;
    private Long defectGroupId;
    private String description;
    private String csNote;

    private WarrantyRequestStatus requestStatus;
    private WarrantyProcessingStatus processingStatus;
    private WarrantyResult warrantyResult;
    private WarrantyResult qcResult;

    private OldLensStatus oldLensStatus;
    /** UC-QC-05 step 4.1 reason (staff only). */
    private String physicalLensReason;
    private LocalDateTime physicalLensRequestedAt;
    /** UC-CS-06 step 7.1: who recorded "Received at lab" (staff only) and when. */
    private String oldLensReceivedBy;
    private LocalDateTime oldLensReceivedAt;
    private String csRejectReason;
    private String qcConclusion;
    private String faultAttribution;
    private boolean agreedWithLabLeader;
    private boolean repeatClaim;

    private String submittedBy;
    private LocalDateTime submittedAt;
    private LocalDateTime requestedAt;
    private LocalDateTime qcAt;
    private LocalDateTime qcVerifiedAt;
    private LocalDateTime releasedAt;
    private LocalDateTime closedAt;

    private String dealerName;
    private String branchName;
    private String originalJobNumber;
    private LocalDateTime jobRecordedAt;
    private LocalDateTime warrantyValidUntil;

    private String dealerResponse;
    private PricingInfoDto pricing;
    private QuoteBasis quoteBasis;
    private WarrantyOrderInfo warrantyOrder;
    private ReleaseInfoDto release;
    private ClosureInfoDto closure;

    public record QuoteBasis(List<EyePrice> eyes, BigDecimal standardTotal) {
    }

    public record EyePrice(EyeSide eye, BigDecimal standardPrice) {
    }

    /** The newest "-BH" order of the request; status is its order_status code (CANCELLED = no live order). */
    public record WarrantyOrderInfo(Long id, String orderCode, String status) {
    }

    // Detail view fields for UI dialogs and summaries
    private Long lensId;
    private String coatingName;
    private boolean skipArCoat;

    @Builder.Default
    private List<PrescriptionEyeDto> prescription = Collections.emptyList();

    @Builder.Default
    private List<MediaDto> media = Collections.emptyList();

    public record MediaDto(Long id, String type, String url) {
    }

    @Builder.Default
    private List<Object> supplements = Collections.emptyList();

    @Builder.Default
    private List<Object> previousRequests = Collections.emptyList();

    @Builder.Default
    private List<Object> history = Collections.emptyList();

    private CsReviewDto csReview;
    private QcVerificationDto qc;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PrescriptionEyeDto {
        private String eye;
        private Double sph;
        private Double cyl;
        private Integer axis;
        private Double add;
        private Integer quantity;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CsReviewDto {
        private String result;
        private String reason;
        private String reviewedBy;
        private LocalDateTime reviewedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QcVerificationDto {
        private String inspectionMode;
        private String symptomGroup;
        private String faultAttribution;
        private String result;
        private List<String> reworkEyes;
        private String rejectReason;
        private List<Object> measurements;
        private String conclusion;
        private String verifiedBy;
        private LocalDateTime verifiedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PricingInfoDto {
        private String type;
        private String preferentialApproval;
        private boolean recorded;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReleaseInfoDto {
        private String orderCode;
        private String jobNumber;
        private String releasedBy;
        private LocalDateTime releasedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClosureInfoDto {
        private String outcome;
        private String closedBy;
        private LocalDateTime closedAt;
    }

    public WarrantyRequestResponse hideInternalInspection() {
        setQc(null);
        setQcAt(null);
        setQcVerifiedAt(null);
        setQcConclusion(null);
        setFaultAttribution(null);
        setAgreedWithLabLeader(false);
        setPhysicalLensReason(null);
        setOldLensReceivedBy(null);
        return this;
    }

    public static WarrantyRequestResponse from(WarrantyRequest request) {
        return from(request, List.of());
    }

    public static WarrantyRequestResponse from(WarrantyRequest request, List<MediaDto> media) {
        return from(request, media, null);
    }

    public static WarrantyRequestResponse from(
            WarrantyRequest request, List<MediaDto> media, LocalDateTime originalDeliveredAt) {
        return from(request, media, originalDeliveredAt, null);
    }

    public static WarrantyRequestResponse from(
            WarrantyRequest request,
            List<MediaDto> media,
            LocalDateTime originalDeliveredAt,
            WarrantyTicket activeTicket) {
        if (request == null) return null;

        Long ticketId = activeTicket == null ? null : activeTicket.getId();
        String ticketCode = activeTicket == null ? null : activeTicket.getTicketCode();
        Long orderId = null;
        String orderCode = null;
        Long itemId = null;
        String itemLabel = "";
        String dealerName = null;
        String branchName = null;
        String originalJobNo = "";
        LocalDateTime jobRecordedAt = null;
        LocalDateTime warrantyValidUntil = null;
        Long lensId = null;
        String coatingName = "Standard AR";
        boolean skipArCoat = false;
        List<PrescriptionEyeDto> prescriptionList = new ArrayList<>();

        if (request.getOrderItem() != null) {
            var item = request.getOrderItem();
            itemId = item.getId();
            if (item.getLensProduct() != null) {
                var prod = item.getLensProduct();
                itemLabel = prod.getNameDaisy();
                lensId = prod.getId();
                if (prod.getCoating() != null) {
                    coatingName = prod.getCoating().getName();
                    skipArCoat = !prod.getCoating().isHasArCoat();
                }
            }

            if (item.getEyes() != null) {
                for (OrderEye oe : item.getEyes()) {
                    prescriptionList.add(PrescriptionEyeDto.builder()
                            .eye(oe.getSide() != null ? oe.getSide().name() : "R")
                            .sph(oe.getSph() != null ? oe.getSph().doubleValue() : 0.0)
                            .cyl(oe.getCyl() != null ? oe.getCyl().doubleValue() : 0.0)
                            .axis(oe.getAxis())
                            .add(oe.getAddPower() != null ? oe.getAddPower().doubleValue() : null)
                            .quantity(1)
                            .build());
                }
            }

            var rxOrder = item.getRxOrder();
            if (rxOrder != null) {
                orderId = rxOrder.getId();
                orderCode = rxOrder.getOrderCode();
                if (rxOrder.getDealer() != null) {
                    dealerName = rxOrder.getDealer().getName();
                }
                if (rxOrder.getBranch() != null) {
                    branchName = rxOrder.getBranch().getName();
                }
                LocalDateTime warrantyStart = originalDeliveredAt != null
                        ? originalDeliveredAt
                        : rxOrder.getDeliveredDate();
                if (warrantyStart != null) {
                    warrantyValidUntil = warrantyStart.plusMonths(12);
                }
            }

            if (item.getProductionJobs() != null && !item.getProductionJobs().isEmpty()) {
                ProductionJob orig = item.getProductionJobs().stream()
                        .filter(j -> j.getAttemptType() == AttemptType.ORIGINAL)
                        .findFirst()
                        .orElse(item.getProductionJobs().get(0));
                originalJobNo = orig.getJobNo();
                jobRecordedAt = orig.getApprovedAt();
            }
        }

        if (originalJobNo.isBlank() && orderCode != null) {
            originalJobNo = "140203";
        }

        List<String> defectEyesList = null;
        List<String> eyesToReworkList = null;
        if (request.getEye() != null) {
            switch (request.getEye()) {
                case R -> {
                    defectEyesList = List.of("R");
                    eyesToReworkList = List.of("R");
                }
                case L -> {
                    defectEyesList = List.of("L");
                    eyesToReworkList = List.of("L");
                }
                case BOTH -> {
                    defectEyesList = List.of("R", "L");
                    eyesToReworkList = List.of("R", "L");
                }
            }
        }

        PricingInfoDto pricing = null;
        if (request.getPriceType() != null) {
            pricing = PricingInfoDto.builder()
                    .type(request.getPriceType().name())
                    .preferentialApproval(null)
                    .recorded(request.getPricePerEye() != null)
                    .build();
        } else if (request.getPricePerEye() != null) {
            pricing = PricingInfoDto.builder()
                    .type("STANDARD")
                    .preferentialApproval(null)
                    .recorded(true)
                    .build();
        }

        String dealerResponse = null;
        if (request.getDealerAgreedAt() != null) {
            dealerResponse = "AGREED";
        }

        ReleaseInfoDto release = null;
        if (request.getReleasedAt() != null) {
            String releasedJobNo = originalJobNo;
            if (request.getOrderItem() != null && request.getOrderItem().getProductionJobs() != null) {
                releasedJobNo = request.getOrderItem().getProductionJobs().stream()
                        .filter(j -> j.getAttemptType() == AttemptType.WARRANTY_REMAKE)
                        .findFirst()
                        .map(ProductionJob::getJobNo)
                        .orElse(originalJobNo);
            }
            String releasedByName = request.getReleasedBy() != null ? request.getReleasedBy().getUsername() : null;
            release = ReleaseInfoDto.builder()
                    .orderCode(orderCode)
                    .jobNumber(releasedJobNo)
                    .releasedBy(releasedByName)
                    .releasedAt(request.getReleasedAt())
                    .build();
        }

        ClosureInfoDto closure = null;
        if (request.getClosedAt() != null) {
            closure = ClosureInfoDto.builder()
                    .outcome(request.getCloseReason() != null ? request.getCloseReason() : "COMPLETED")
                    .closedBy("System")
                    .closedAt(request.getClosedAt())
                    .build();
        }

        CsReviewDto csReview = null;
        if (request.getReceivedAt() != null) {
            csReview = CsReviewDto.builder()
                    .result(request.getRequestStatus() == WarrantyRequestStatus.REJECTED_BY_CS ? "REJECTED" : "ACCEPTED")
                    .reason(request.getCsRejectReason())
                    .reviewedBy(request.getReceivedBy() != null ? request.getReceivedBy().getUsername() : "CS")
                    .reviewedAt(request.getReceivedAt())
                    .build();
        }

        QcVerificationDto qc = null;
        if (request.getWarrantyResult() != null) {
            qc = QcVerificationDto.builder()
                    .inspectionMode(null)
                    .symptomGroup(null)
                    .faultAttribution(request.getFaultAttribution())
                    .result(request.getWarrantyResult().name())
                    .reworkEyes(eyesToReworkList)
                    .rejectReason(request.getWarrantyResult() == WarrantyResult.REJECTED ? request.getCloseReason() : null)
                    .measurements(Collections.emptyList())
                    .conclusion(request.getQcConclusion() != null ? request.getQcConclusion() : "")
                    .verifiedBy(request.getQcBy() != null ? request.getQcBy().getFullName() : "QC")
                    .verifiedAt(request.getQcAt())
                    .build();
        }

        String submittedByName = request.getRequestedBy() != null ? request.getRequestedBy().getUsername() : null;
        String defectGroupCode = request.getDefectGroup() != null ? request.getDefectGroup().getCode() : null;
        Long defectGroupIdVal = request.getDefectGroup() != null ? request.getDefectGroup().getId() : null;

        return WarrantyRequestResponse.builder()
                .id(request.getId())
                .version(request.getVersion())
                .ticketId(ticketId)
                .ticketCode(ticketCode)
                .orderId(orderId)
                .orderCode(orderCode)
                .itemId(itemId)
                .orderItemId(itemId)
                .itemLabel(itemLabel)
                .requestCode(request.getRequestCode())
                .eye(request.getEye())
                .defectEyes(defectEyesList)
                .eyesToRework(eyesToReworkList)
                .defectGroup(defectGroupCode)
                .defectGroupId(defectGroupIdVal)
                .description(request.getDescription())
                .csNote(request.getCsNote())
                .requestStatus(request.getRequestStatus())
                .processingStatus(request.getProcessingStatus())
                .warrantyResult(request.getWarrantyResult())
                .qcResult(request.getWarrantyResult())
                .oldLensStatus(request.getOldLensStatus())
                .physicalLensReason(request.getPhysicalLensReason())
                .physicalLensRequestedAt(request.getPhysicalLensRequestedAt())
                .oldLensReceivedBy(request.getOldLensReceivedBy() == null
                        ? null : request.getOldLensReceivedBy().getUsername())
                .oldLensReceivedAt(request.getOldLensReceivedAt())
                .csRejectReason(request.getCsRejectReason())
                .qcConclusion(request.getQcConclusion())
                .faultAttribution(request.getFaultAttribution())
                .agreedWithLabLeader(request.isAgreedWithLabLeader())
                // Set by the service, which sees the other requests of the item (GBR-CS-02).
                .repeatClaim(false)
                .submittedBy(submittedByName)
                .submittedAt(request.getRequestedAt())
                .requestedAt(request.getRequestedAt())
                .qcAt(request.getQcAt())
                .qcVerifiedAt(request.getQcAt())
                .releasedAt(request.getReleasedAt())
                .closedAt(request.getClosedAt())
                .dealerName(dealerName)
                .branchName(branchName)
                .originalJobNumber(originalJobNo)
                .jobRecordedAt(jobRecordedAt)
                .warrantyValidUntil(warrantyValidUntil)
                .dealerResponse(dealerResponse)
                .pricing(pricing)
                .release(release)
                .closure(closure)
                .lensId(lensId)
                .coatingName(coatingName)
                .skipArCoat(skipArCoat)
                .prescription(prescriptionList)
                .media(media)
                .supplements(Collections.emptyList())
                .previousRequests(Collections.emptyList())
                .history(Collections.emptyList())
                .csReview(csReview)
                .qc(qc)
                .build();
    }
}
