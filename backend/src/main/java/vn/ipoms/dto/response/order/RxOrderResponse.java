package vn.ipoms.dto.response.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.dto.response.delivery.DeliveryResponse;
import vn.ipoms.entity.enums.DiscountInput;

/**
 * Full RX order. Prices follow the caller's role (GBR-08): discountInput, discountPercent, netAmount and total are
 * null for Dealer / Branch accounts.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RxOrderResponse {

    private Long id;
    private Integer version;

    /** Null while the order is a draft (GBR-18). */
    private String orderCode;


    private String status;

    private String returnReason;
    private String closeReason;

    /** Recall requests for this order, newest first. */
    private List<RecallRequestResponse> recallRequests;

    private Long dealerId;
    private String dealerCode;
    private String dealerName;
    private String dealerTaxCode;

    private Long branchId;
    private String branchName;

    private String salesName;

    private String customerName;
    /** Customer phone entered on the order. */
    private String customerPhone;
    /** Contact / delivery address entered on the order. */
    private String contactAddress;
    private String storeStaffName;

    /** Urgent order (rx_order.is_urgent). */
    private boolean urgent;

    /** Return date requested by the dealer on the form. */
    private LocalDate requestedDate;
    /** Planned return date set by production planning; not computed yet. */
    // PENDING: no flow writes rx_order.expected_date yet, so this stays null.
    private LocalDate expectedDate;

    private CannotProduceReportResponse cannotProduce;
    private LocalDate expectedBlankDate;
    private String waitingBlankNote;
    private String note;

    private List<OrderItemResponse> items;

    @Builder.Default
    private List<DeliveryResponse> deliveries = List.of();

    private Long warrantyTicketId;
    private List<OrderAdditionalServiceResponse> additionalServices;
    /** Product photos of the order (UC-DE-01). */
    private List<OrderPhotoResponse> photos;
    private List<OrderStageResponse> stages;

    /** Retail total, VAT included; visible to every role. */
    private BigDecimal retailTotal;

    /** How the discount was entered: PERCENT = discountPercent, AMOUNT = netAmount. */
    private DiscountInput discountInput;

    /** With AMOUNT this is derived and rounded to 2 decimals: for display only, never to compute the total again. */
    private BigDecimal discountPercent;

    /** AMOUNT only: the exact net amount entered, without order-level fees; sent back as totalAmount on resubmission. */
    private BigDecimal netAmount;

    /** Wholesale total after discount; Sales and internal roles only. */
    private BigDecimal total;

    private LocalDateTime submittedAt;

    /** "On Hold – Discount": waiting for the Director (GBR-CM-19, GBR-CM-20). */
    private boolean holdDiscount;

    /** "On Hold – Credit": waiting for the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    private boolean holdCredit;

}
