package vn.ipoms.dto.response.production;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Lab view of an RX order. Carries no price, discount, debt, tax code or dealer name.
 * Mirrors frontend LabOrderSummaryResponse in production.ts.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabOrderSummaryResponse {

    private Long id;
    private String orderCode;
    private String status;
    private String customerName;
    
    @JsonProperty("isUrgent")
    private boolean isUrgent;
    
    private LocalDate dueDate;
    private int itemCount;
    private boolean onHold;
    private LocalDate expectedBlankDate;
    private String waitingBlankNote; // BE THIEU FIELD
    private CannotProduceInfo cannotProduce;
    private String recallStatus;
    private CancellationInfo cancellation;

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CannotProduceInfo {
        private String reasonCategory;
        private String reason;
        private String reportedBy;
        private LocalDateTime reportedAt;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CancellationInfo {
        private String previousStatus;
        private String reasonCategory;
        private String reason;
        private String cancelledBy;
        private LocalDateTime cancelledAt;
        @Builder.Default
        private boolean restorable = true;
    }
}
