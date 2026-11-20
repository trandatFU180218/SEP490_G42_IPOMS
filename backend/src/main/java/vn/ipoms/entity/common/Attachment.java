package vn.ipoms.entity.common;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.finance.PaymentRequest;
import vn.ipoms.entity.approval.CreditRequest;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.order.RxOrder;
import vn.ipoms.entity.quality.DefectReport;
import vn.ipoms.entity.warranty.WarrantyRequest;

import java.time.LocalDateTime;

/**
 * File uploaded as proof or evidence (max 10 MB). Exactly one owner is set: delivery,
 * defectReport, warrantyRequest, paymentRequest, creditRequest, dealer or RX order.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "attachment")
public class Attachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "file_url", nullable = false, length = 500)
    private String fileUrl;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "mime_type", length = 50)
    private String mimeType;

    /** Bytes. */
    @Column(name = "file_size")
    private Integer fileSize;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_id")
    private Delivery delivery;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defect_report_id")
    private DefectReport defectReport;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warranty_request_id")
    private WarrantyRequest warrantyRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_request_id")
    private PaymentRequest paymentRequest;

    /** Sales proposal evidence attached to a credit request (UC-AC-06). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credit_request_id")
    private CreditRequest creditRequest;

    /** Dealer business-license document shown in approval detail (UC-DR-07). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dealer_id")
    private Dealer dealer;

    /** Product photo attached to an RX order (UC-DE-01). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rx_order_id")
    private RxOrder rxOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;
}
