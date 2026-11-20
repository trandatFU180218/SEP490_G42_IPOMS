package vn.ipoms.entity.production;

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
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;

/**
 * Step of a stage with its standard minutes (UC-SA-15).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Audited
@Table(name = "production_step", uniqueConstraints = {
        @UniqueConstraint(name = "uq_production_step_seq", columnNames = {"stage_id", "seq"}),
        @UniqueConstraint(name = "uq_production_step_name", columnNames = {"stage_id", "name"})
})
public class ProductionStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false)
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private ProductionStage stage;

    @Column(name = "seq", nullable = false)
    private Integer seq;

    @Column(name = "name", nullable = false, length = 60)
    private String name;

    /** 1..600 minutes, NULL = not timed. */
    @Column(name = "std_minutes")
    private Integer stdMinutes;

    @Builder.Default
    @Column(name = "is_qc_step", nullable = false)
    private boolean qcStep = false;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;
}
