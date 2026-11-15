package vn.ipoms.entity.dealer;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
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
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.DealerCodeStatus;
import vn.ipoms.entity.enums.DealerStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * B2B customer (optical shop or chain). Its head-office account is head_office_user_id.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "dealer", uniqueConstraints = {
        @UniqueConstraint(name = "uq_dealer_code", columnNames = "dealer_code"),
        @UniqueConstraint(name = "uq_dealer_tax_code", columnNames = "tax_code"),
        @UniqueConstraint(name = "uq_dealer_head_office_user", columnNames = "head_office_user_id")
})
public class Dealer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** TMP + digits until verified (DR-23). */
    @Column(name = "dealer_code", nullable = false, length = 20)
    private String dealerCode;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "code_status", nullable = false, length = 15)
    private DealerCodeStatus codeStatus = DealerCodeStatus.TO_VERIFY;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    /** 10 or 13 digits; required before ordering (DR-03). */
    @Column(name = "tax_code", length = 13)
    private String taxCode;

    @Column(name = "address", nullable = false)
    private String address;

    @Column(name = "phone", nullable = false, length = 15)
    private String phone;

    @Column(name = "email", nullable = false, length = 100)
    private String email;

    @Column(name = "contact_person", nullable = false, length = 100)
    private String contactPerson;

    @Builder.Default
    @Column(name = "default_discount_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal defaultDiscountPct = BigDecimal.ZERO;

    /** Between the MIN/MAX_CREDIT_LIMIT parameters (DR-20). */
    @Builder.Default
    @Column(name = "credit_limit", nullable = false, precision = 15, scale = 0)
    private BigDecimal creditLimit = BigDecimal.valueOf(5_000_000);

    /** Submitted, unpaid orders; checked against creditLimit at submission (GBR-CM-17). */
    @Builder.Default
    @Column(name = "credit_used", nullable = false, precision = 15, scale = 0)
    private BigDecimal creditUsed = BigDecimal.ZERO;

    /** NULL = DEFAULT_PAYMENT_TERM_DAYS (GBR-AC-06). */
    @Column(name = "payment_term_days")
    private Integer paymentTermDays;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DealerStatus status = DealerStatus.PENDING_APPROVAL;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "head_office_user_id", nullable = false)
    private User headOfficeUser;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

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
    @OneToMany(mappedBy = "dealer", cascade = CascadeType.ALL)
    private List<Branch> branches = new ArrayList<>();

    public void addBranch(Branch branch) {
        branches.add(branch);
        branch.setDealer(this);
    }
}
