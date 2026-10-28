package vn.ipoms.entity.order;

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

/**
 * Prescription of one eye (side) for an order item.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "order_eye")
public class OrderEye {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idorder_eye")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    /** Left / right eye. */
    @Column(name = "side", nullable = false)
    private String side;

    @Builder.Default
    @Column(name = "sph", nullable = false)
    private Double sph = 0.0;

    @Column(name = "cyl")
    private Double cyl;

    @Column(name = "axis")
    private Double axis;

    /** "add" is a reserved word in MySQL, hence the quoted column name. */
    @Column(name = "`add`")
    private Double addPower;

    @Column(name = "pd_far")
    private Double pdFar;

    @Column(name = "pd_near")
    private Double pdNear;

    @Column(name = "decentration")
    private Double decentration;

    @Column(name = "base")
    private Double base;

    @Column(name = "dia")
    private Double dia;

    @Column(name = "prism")
    private Double prism;

    /** Schema columns B.I / B.O / B.U / B.D (prism base direction) renamed to valid identifiers. */
    @Column(name = "prism_base_in")
    private Double prismBaseIn;

    @Column(name = "prism_base_out")
    private Double prismBaseOut;

    @Column(name = "prism_base_up")
    private Double prismBaseUp;

    @Column(name = "prism_base_down")
    private Double prismBaseDown;

    @Builder.Default
    @Column(name = "quantity", nullable = false)
    private Integer quantity = 1;
}
