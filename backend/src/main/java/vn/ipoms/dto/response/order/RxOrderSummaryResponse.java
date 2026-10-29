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

    private LocalDateTime createdAt;

    private LocalDateTime submittedAt;

    private Long dealerId;
    private String dealerCode;
    private String dealerName;

    private Long branchId;
    private String branchName;

    private String customerName;

    /** Lens names of the items, e.g. ["Single vision 1.56 UV Care"]. */
    private List<String> lensNames;

    /** Retail total, VAT included; visible to every role. */
    private BigDecimal retailTotal;

    /** Wholesale total after discount; Sales and internal roles only. */
    private BigDecimal total;

    private Long statusId;
    private String statusName;

    /** Sales in charge. */
    private Long salesId;
    private String salesName;
}
