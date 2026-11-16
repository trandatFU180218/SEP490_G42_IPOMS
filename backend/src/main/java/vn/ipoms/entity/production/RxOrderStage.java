package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.order.RxOrder;

import java.time.LocalDateTime;

/**
 * Stage set by the Lab Leader for an order after accepting it (UC-LL-01, GBR-LL-10); every JOB
 * of the order follows these stages in stage_no order. Stages 1, 2, 3 and 5 are required,
 * stage 4 AR Coat is optional (checked by the server).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "rx_order_stage")
public class RxOrderStage {

    @EmbeddedId
    private RxOrderStageId id;

    @MapsId("rxOrderId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rx_order_id")
    private RxOrder rxOrder;

    @MapsId("stageId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id")
    private ProductionStage stage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "set_by", nullable = false)
    private User setBy;

    @CreationTimestamp
    @Column(name = "set_at", nullable = false, updatable = false)
    private LocalDateTime setAt;
}
