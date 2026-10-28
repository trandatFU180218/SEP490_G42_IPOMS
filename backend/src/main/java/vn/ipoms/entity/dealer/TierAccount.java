package vn.ipoms.entity.dealer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Dealer tier (lookup, ids seeded manually); amount_of_credit is the default credit limit
 * granted to dealers of this tier.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "tier_account")
public class TierAccount {

    @Id
    @Column(name = "idtier_account")
    private Long id;

    @Column(name = "tier_name", nullable = false, unique = true)
    private String tierName;

    @Column(name = "amount_of_credit", nullable = false, precision = 15, scale = 0)
    private BigDecimal amountOfCredit;
}
