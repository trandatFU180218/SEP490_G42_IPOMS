package vn.ipoms.entity.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.entity.enums.OrderSource;
import vn.ipoms.entity.warranty.WarrantyRequest;
import vn.ipoms.entity.warranty.WarrantyTicket;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * RX order of a dealer or branch, placed by the dealer, the branch or the Sales. Aggregate root:
 * items (with their eyes and services) are saved and removed with the order. The branch must
 * belong to the dealer (composite FK (branch_id, dealer_id) in MySQL).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rx_order",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_rx_order_code", columnNames = "order_code"),
                @UniqueConstraint(name = "uq_rx_order_warranty_request", columnNames = "warranty_request_id")
        },
        indexes = {
                @Index(name = "idx_rx_order_dealer_created", columnList = "dealer_id, created_at"),
                @Index(name = "idx_rx_order_status", columnList = "order_status_id, submitted_at"),
                @Index(name = "idx_rx_order_dealer_delivered", columnList = "dealer_id, delivered_date"),
                @Index(name = "idx_rx_order_sales", columnList = "sales_employee_id, created_at")
        })
public class RxOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** NULL while Draft; set together with submitted_at (GBR-CM-16). */
    @Column(name = "order_code", length = 70)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id", nullable = false)
    private Dealer dealer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    /** id of the user_account that created the order (DR-02). */
    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_source", nullable = false, length = 10)
    private OrderSource orderSource;

    /** Sales in charge at submission (snapshot, DR-02). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sales_employee_id")
    private Employee salesEmployee;

    @Column(name = "store_staff_name", length = 100)
    private String storeStaffName;

    @Column(name = "customer_name", length = 100)
    private String customerName;

    @Column(name = "customer_phone", length = 15)
    private String customerPhone;

    /** Contact / delivery address entered on the order form. */
    @Column(name = "contact_address", length = 255)
    private String contactAddress;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_status_id", nullable = false)
    private OrderStatus orderStatus;

    /** "On Hold - Credit": removed by the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    @Builder.Default
    @Column(name = "hold_credit", nullable = false)
    private boolean holdCredit = false;

    /** "On Hold - Discount": removed by the Director (GBR-CM-19, GBR-CM-20). */
    @Builder.Default
    @Column(name = "hold_discount", nullable = false)
    private boolean holdDiscount = false;

    /** Reason for a discount above the maximum; required when holdDiscount. */
    @Column(name = "hold_reason", length = 500)
    private String holdReason;

    @Builder.Default
    @Column(name = "is_urgent", nullable = false)
    private boolean urgent = false;

    /** Set on a '-BH' chargeable or free warranty order. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warranty_request_id")
    private WarrantyRequest warrantyRequest;

    @OneToOne(mappedBy = "rxOrder", fetch = FetchType.LAZY)
    private WarrantyTicket warrantyTicket;

    @Column(name = "requested_date")
    private LocalDate requestedDate;

    @Column(name = "expected_date")
    private LocalDate expectedDate;

    /** Set while Waiting Blank. */
    @Column(name = "expected_blank_date")
    private LocalDate expectedBlankDate;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "discount_input", nullable = false, length = 10)
    private DiscountInput discountInput = DiscountInput.PERCENT;

    @Builder.Default
    @Column(name = "discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPct = BigDecimal.ZERO;

    /** Snapshot at submission, VAT included (DR-06). */
    @Builder.Default
    @Column(name = "retail_total", nullable = false, precision = 15, scale = 0)
    private BigDecimal retailTotal = BigDecimal.ZERO;

    /** Always retail_total - total_amount. */
    @Builder.Default
    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    /** Counted in the dealer debt from the delivered date (GBR-AC-03). */
    @Builder.Default
    @Column(name = "total_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    /** Frozen at the first delivery (GBR-AC-06). */
    @Column(name = "payment_term_days")
    private Integer paymentTermDays;

    @Builder.Default
    @Column(name = "over_limit_flag", nullable = false)
    private boolean overLimitFlag = false;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** First On Delivering date: the debt starts here. */
    @Column(name = "delivered_date")
    private LocalDateTime deliveredDate;

    /** Cancel / reject reason. */
    @Column(name = "close_reason")
    private String closeReason;

    /** Deleted draft. */
    @Builder.Default
    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    @Column(name = "setup_draft", columnDefinition = "TEXT")
    private String setupDraft;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Builder.Default
    @OneToMany(mappedBy = "rxOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    public void addItem(OrderItem item) {
        items.add(item);
        item.setRxOrder(this);
    }

    public void removeItem(OrderItem item) {
        items.remove(item);
        item.setRxOrder(null);
    }
}
