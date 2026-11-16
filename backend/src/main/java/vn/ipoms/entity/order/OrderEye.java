package vn.ipoms.entity.order;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.EyeSide;

import java.math.BigDecimal;

/**
 * Prescription of one eye (R or L) of an order item (DR-04, DR-05). SPH/CYL/ADD in 0.25 steps,
 * PD in 0.5 steps, axis only when CYL is not 0.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "order_eye", uniqueConstraints =
        @UniqueConstraint(name = "uq_order_eye_item_side", columnNames = {"order_item_id", "side"}))
public class OrderEye {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, length = 1)
    private EyeSide side;

    @Builder.Default
    @Column(name = "sph", nullable = false, precision = 5, scale = 2)
    private BigDecimal sph = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "cyl", nullable = false, precision = 5, scale = 2)
    private BigDecimal cyl = BigDecimal.ZERO;

    @Column(name = "axis")
    private Integer axis;

    @Column(name = "add_power", precision = 4, scale = 2)
    private BigDecimal addPower;

    @Column(name = "pd_far", precision = 4, scale = 1)
    private BigDecimal pdFar;

    @Column(name = "pd_near", precision = 4, scale = 1)
    private BigDecimal pdNear;

    @Column(name = "decentration", precision = 4, scale = 1)
    private BigDecimal decentration;

    @Column(name = "fitting_height", precision = 4, scale = 1)
    private BigDecimal fittingHeight;

    /** Prism amount; required when any base column has a value, and vice versa. */
    @Column(name = "prism", precision = 4, scale = 2)
    private BigDecimal prism;

    /** Prism base components (Zenoptic form); one eye may use several directions. 0–999.9. */
    @Column(name = "prism_base_in", precision = 4, scale = 1)
    private BigDecimal prismBaseIn;

    @Column(name = "prism_base_out", precision = 4, scale = 1)
    private BigDecimal prismBaseOut;

    @Column(name = "prism_base_up", precision = 4, scale = 1)
    private BigDecimal prismBaseUp;

    @Column(name = "prism_base_down", precision = 4, scale = 1)
    private BigDecimal prismBaseDown;

    @Column(name = "base", precision = 4, scale = 2)
    private BigDecimal base;

    @Column(name = "dia")
    private Integer dia;

    @Builder.Default
    @Column(name = "over_limit", nullable = false)
    private boolean overLimit = false;
}
