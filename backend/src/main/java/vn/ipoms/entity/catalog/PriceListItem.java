package vn.ipoms.entity.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;

import java.math.BigDecimal;

/**
 * Price of one lens product or one service in a version; exactly one target is set.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "price_list_item", uniqueConstraints = {
        @UniqueConstraint(name = "uq_price_list_item_lens", columnNames = {"price_list_id", "lens_product_id"}),
        @UniqueConstraint(name = "uq_price_list_item_service", columnNames = {"price_list_id", "additional_service_id"})
})
public class PriceListItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "price_list_id", nullable = false)
    private PriceList priceList;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lens_product_id")
    private LensProduct lensProduct;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "additional_service_id")
    private AdditionalService additionalService;

    @Column(name = "retail_price_pair", precision = 15, scale = 0)
    private BigDecimal retailPricePair;

    @Column(name = "retail_price_piece", precision = 15, scale = 0)
    private BigDecimal retailPricePiece;
}
