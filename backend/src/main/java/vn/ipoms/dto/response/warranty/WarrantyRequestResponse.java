package vn.ipoms.dto.response.warranty;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.AttemptType;
import vn.ipoms.entity.enums.OldLensStatus;
import vn.ipoms.entity.enums.WarrantyEye;
import vn.ipoms.entity.enums.WarrantyProcessingStatus;
import vn.ipoms.entity.enums.WarrantyRequestStatus;
import vn.ipoms.entity.enums.WarrantyResult;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.warranty.WarrantyRequest;

import java.time.LocalDateTime;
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

    private WarrantyRequestStatus requestStatus;
    private WarrantyProcessingStatus processingStatus;
    private WarrantyResult warrantyResult;
    private WarrantyResult qcResult;

    private OldLensStatus oldLensStatus;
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
    private ReleaseInfoDto release;
    private ClosureInfoDto closure;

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

    public static WarrantyRequestResponse from(WarrantyRequest request) {
        if (request == null) return null;

        Long ticketId = null;
        String ticketCode = null;
        Long orderId = null;
        String orderCode = null;
        Long itemId = null;
        String itemLabel = "";
        String dealerName = null;
        String branchName = null;
        String originalJobNo = "";
        LocalDateTime jobRecordedAt = null;
        LocalDateTime warrantyValidUntil = null;

        if (request.getOrderItem() != null) {
            itemId = request.getOrderItem().getId();
            if (request.getOrderItem().getLensProduct() != null) {
                itemLabel = request.getOrderItem().getLensProduct().getNameDaisy();
            }

            var rxOrder = request.getOrderItem().getRxOrder();
            if (rxOrder != null) {
                orderId = rxOrder.getId();
                orderCode = rxOrder.getOrderCode();
                if (rxOrder.getDealer() != null) {
                    dealerName = rxOrder.getDealer().getName();
                }
                if (rxOrder.getBranch() != null) {
                    branchName = rxOrder.getBranch().getName();
                }
                if (rxOrder.getDeliveredDate() != null) {
                    warrantyValidUntil = rxOrder.getDeliveredDate().plusMonths(12).atStartOfDay();
                }

                var ticket = rxOrder.getWarrantyTicket();
                if (ticket != null) {
                    ticketId = ticket.getId();
                    ticketCode = ticket.getTicketCode();
                } else if (orderCode != null) {
                    ticketCode = "TK-" + orderCode;
                }
            }

            if (request.getOrderItem().getProductionJobs() != null && !request.getOrderItem().getProductionJobs().isEmpty()) {
                ProductionJob orig = request.getOrderItem().getProductionJobs().stream()
                        .filter(j -> j.getAttemptType() == AttemptType.ORIGINAL)
                        .findFirst()
                        .orElse(request.getOrderItem().getProductionJobs().get(0));
                originalJobNo = orig.getJobNo();
                jobRecordedAt = orig.getApprovedAt();
            }
        }

        if (originalJobNo.isBlank() && orderCode != null) {
            originalJobNo = orderCode;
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
                .requestStatus(request.getRequestStatus())
                .processingStatus(request.getProcessingStatus())
                .warrantyResult(request.getWarrantyResult())
                .qcResult(request.getWarrantyResult())
                .oldLensStatus(request.getOldLensStatus())
                .csRejectReason(request.getCsRejectReason())
                .qcConclusion(request.getQcConclusion())
                .faultAttribution(request.getFaultAttribution())
                .agreedWithLabLeader(request.isAgreedWithLabLeader())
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
                .build();
    }
}
