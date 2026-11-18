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
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.catalog.LensProduct;
import vn.ipoms.entity.enums.FrameType;
import vn.ipoms.entity.enums.PairType;
import vn.ipoms.entity.enums.TintType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * One lens line of an order (a pair or a single lens of one product), with its eyes and
 * additional services.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "order_item", uniqueConstraints =
        @UniqueConstraint(name = "uq_order_item_line", columnNames = {"rx_order_id", "line_no"}))
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rx_order_id", nullable = false)
    private RxOrder rxOrder;

    @Column(name = "line_no", nullable = false)
    private Integer lineNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lens_product_id", nullable = false)
    private LensProduct lensProduct;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "pair_type", nullable = false, length = 10)
    private PairType pairType = PairType.PAIR;

    @Builder.Default
    @Column(name = "quantity", nullable = false)
    private Integer quantity = 1;

    /** Price snapshot (DR-06). */
    @Builder.Default
    @Column(name = "unit_price", nullable = false, precision = 15, scale = 0)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "line_total", nullable = false, precision = 15, scale = 0)
    private BigDecimal lineTotal = BigDecimal.ZERO;

    @Column(name = "corridor_mm")
    private Integer corridorMm;

    @Enumerated(EnumType.STRING)
    @Column(name = "tint_type", length = 20)
    private TintType tintType;

    @Column(name = "tint_color", length = 50)
    private String tintColor;

    /** Percent, 0..100. */
    @Column(name = "tint_density")
    private Integer tintDensity;

    /** Mirror coating colour; set when the line has the mirror coating service. */
    @Column(name = "mirror_color", length = 50)
    private String mirrorColor;

    @Enumerated(EnumType.STRING)
    @Column(name = "frame_type", length = 20)
    private FrameType frameType;

    @Column(name = "frame_shape", length = 50)
    private String frameShape;

    @Column(name = "frame_a", precision = 4, scale = 1)
    private BigDecimal frameA;

    @Column(name = "frame_b", precision = 4, scale = 1)
    private BigDecimal frameB;

    /** Bridge. */
    @Column(name = "frame_c", precision = 4, scale = 1)
    private BigDecimal frameC;

    /** Max diagonal. */
    @Column(name = "frame_d", precision = 4, scale = 1)
    private BigDecimal frameD;

    @Column(name = "bvd", precision = 4, scale = 1)
    private BigDecimal bvd;

    @Column(name = "pantoscopic_tilt", precision = 4, scale = 1)
    private BigDecimal pantoscopicTilt;

    @Column(name = "z_tilt", precision = 4, scale = 1)
    private BigDecimal zTilt;

    @Column(name = "note")
    private String note;

    @Builder.Default
    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderEye> eyes = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItemService> services = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "orderItem")
    private List<vn.ipoms.entity.production.ProductionJob> productionJobs = new ArrayList<>();

    public void addEye(OrderEye eye) {
        eyes.add(eye);
        eye.setOrderItem(this);
    }

    public void addService(OrderItemService service) {
        services.add(service);
        service.setOrderItem(this);
    }
}
