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

/**
 * Full RX order. Prices follow the caller's role (GBR-08): discountPercent, discountAmount and
 * total are null for Dealer / Branch accounts.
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

    /** Snapshot of lensProduct.lwName when order is saved (LensWare code). */
    private String lwCode;

    private Long statusId;
    private String statusName;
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

    /** Sales in charge. */
    private Long salesId;
    private String salesName;

    private String customerName;
    /** Customer phone entered on the order. */
    private String customerPhone;
    /** Contact / delivery address entered on the order. */
    private String contactAddress;
    private String storeStaffName;

    private Long priorityId;
    private String priorityName;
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

    private BigDecimal discountPercent;
    private BigDecimal discountAmount;

    /** Wholesale total after discount; Sales and internal roles only. */
    private BigDecimal total;

    private LocalDateTime createdAt;
    private LocalDateTime submittedAt;

    /** "On Hold – Discount": waiting for the Director (GBR-CM-19, GBR-CM-20). */
    private boolean holdDiscount;

    /** "On Hold – Credit": waiting for the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    private boolean holdCredit;

    /** Message codes to show after saving or submitting, e.g. MSG06 and MSG33. */
    private List<String> warningCodes;
}
