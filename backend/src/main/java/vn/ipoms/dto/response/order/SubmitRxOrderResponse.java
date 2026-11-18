package vn.ipoms.dto.response.order;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Result of POST /rx-orders/submit: the assigned code, the frozen amounts and what the order is
 * still waiting for. FE shows MSG-CM-11 when no hold is set, MSG-CM-37 otherwise.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitRxOrderResponse {

    private Long id;
    private String orderCode;

    private Long statusId;
    private String statusName;

    /** Retail total, VAT included, frozen at submission (DR-06). */
    private BigDecimal retailTotal;
    private BigDecimal discountPct;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;

    private LocalDateTime submittedAt;

    /** "On Hold - Discount": waiting for the Director (GBR-CM-19, GBR-CM-20). */
    private boolean holdDiscount;

    /** "On Hold - Credit": waiting for the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    private boolean holdCredit;

    /** Request codes created by this submission, e.g. AR-2611-001, CR-2611-004. */
    private String discountRequestCode;
    private String creditRequestCode;

    /** Message codes to show after submitting, e.g. MSG-CM-29, MSG-CM-33. */
    private List<String> warningCodes;
}
