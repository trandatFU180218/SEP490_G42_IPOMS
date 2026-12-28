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
 * One row of GET /rx-orders (UC-DE-04). Prices follow the caller's role (GBR-08):
 * total (wholesale, after discount) is null for Dealer / Branch accounts.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RxOrderSummaryResponse {

    private Long id;

    /** Null while the order is a draft (GBR-18). */
    private String orderCode;



    private LocalDateTime submittedAt;

    private String dealerName;

    private String branchName;

    private String customerName;

    /** Lens names of the items, e.g. ["Single vision 1.56 UV Care"]. */
    @Builder.Default
    private List<String> lensNames = new java.util.ArrayList<>();

    /** Retail total, VAT included; visible to every role. */
    private BigDecimal retailTotal;

    /** Wholesale total after discount; Sales and internal roles only. */
    private BigDecimal total;

    private String status;

    private String salesName;

    private String dueDate;
    private Integer itemCount;
    /** Whether the order has a recall request awaiting a CS decision. */
    private boolean recallPending;

    /** Whether the order has a report that it cannot be produced. */
    private boolean cannotProduceReported;
    /** "On Hold – Discount": waiting for the Director (GBR-CM-19, GBR-CM-20). */
    private boolean holdDiscount;
    /** "On Hold – Credit": waiting for the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    private boolean holdCredit;
    /** First delivery date (rx_order.delivered_date); debt starts from it. Null = not delivered yet. */
    private LocalDateTime deliveredDate;
    private String expectedBlankDate;
}
