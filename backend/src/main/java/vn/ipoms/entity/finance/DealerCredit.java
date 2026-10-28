package vn.ipoms.entity.finance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;
import vn.ipoms.entity.dealer.Dealer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Current credit balance of a dealer (one row per dealer). Every change must also write a
 * CreditTransaction; version gives optimistic locking against concurrent orders.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "dealer_credit")
public class DealerCredit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "iddealer_credit")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dealer_id", nullable = false, unique = true)
    private Dealer dealer;

    @Column(name = "credit_limit", nullable = false, precision = 15, scale = 0)
    private BigDecimal creditLimit;

    @Builder.Default
    @Column(name = "used_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal usedAmount = BigDecimal.ZERO;

    @Column(name = "available_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal availableAmount;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
