package vn.ipoms.entity.order;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.dealer.Branch;
import vn.ipoms.entity.dealer.Dealer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Order aggregate root: items (with their eyes) and additional services are saved and
 * removed together with the order.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rx_order")
public class RxOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idrx_order")
    private Long id;

    @Column(name = "order_code", unique = true)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id", nullable = false)
    private Dealer dealer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_status_id", nullable = false)
    private OrderStatus orderStatus;

    /** Sales employee in charge. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "priority_order_id", nullable = false)
    private PriorityOrder priorityOrder;

    @Column(name = "total", nullable = false, precision = 15, scale = 2)
    private BigDecimal total;

    @Column(name = "retail_total", precision = 15, scale = 2)
    private BigDecimal retailTotal;

    @Builder.Default
    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @Column(name = "discount_amount", precision = 15, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "store_staff_name")
    private String storeStaffName;

    @Column(name = "expected_date")
    private LocalDate expectedDate;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** "On Hold – Discount": set at submission when the discount is above the maximum, removed by the Director (GBR-CM-19, GBR-CM-20). */
    @Builder.Default
    @Column(name = "hold_discount", nullable = false)
    private boolean holdDiscount = false;

    /** "On Hold – Credit": set at submission by the credit check, removed by the Accountant or the Director (GBR-CM-17, GBR-CM-20). */
    @Builder.Default
    @Column(name = "hold_credit", nullable = false)
    private boolean holdCredit = false;

    /** iduser of the creator. */
    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder.Default
    @OneToMany(mappedBy = "rxOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "rxOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RxOrderHasAdditionalService> additionalServices = new ArrayList<>();

    public void addItem(OrderItem item) {
        items.add(item);
        item.setRxOrder(this);
    }

    public void removeItem(OrderItem item) {
        items.remove(item);
        item.setRxOrder(null);
    }
}
