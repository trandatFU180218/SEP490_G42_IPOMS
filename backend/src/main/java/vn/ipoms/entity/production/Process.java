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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One execution of a production stage. previousProcess (process_id) links to the step it
 * continues from, e.g. the original step of a rework.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "process")
public class Process {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idprocess")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_stage_idproduction_stage", nullable = false)
    private ProductionStage productionStage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "process_status_id", nullable = false)
    private ProcessStatus processStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "process_id")
    private Process previousProcess;

    @Column(name = "description")
    private String description;

    @Column(name = "qty_received")
    private Integer qtyReceived;

    @Column(name = "qty_pass")
    private Integer qtyPass;

    @Column(name = "qty_not_pass")
    private Integer qtyNotPass;

    @Column(name = "machine")
    private String machine;

    @Column(name = "note")
    private String note;

    /** KPI points earned by the workers of this step. */
    @Column(name = "point_value")
    private Integer pointValue;

    @Column(name = "flag_cheating")
    private String flagCheating;
}
