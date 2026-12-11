package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.StageExecutionStatus;
import vn.ipoms.entity.quality.LabDisposition;

import java.time.LocalDateTime;

/**
 * One execution of a stage of a job by one worker (DR-11, Table 2.9); a rework is a new row.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "stage_execution", indexes = {
        @Index(name = "idx_stage_execution_job", columnList = "production_job_id, seq"),
        @Index(name = "idx_stage_execution_worker", columnList = "worker_id, completed_at")
})
public class StageExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_job_id", nullable = false)
    private ProductionJob productionJob;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stage_id", nullable = false)
    private ProductionStage stage;

    @Column(name = "seq", nullable = false)
    private Integer seq;

    /** Eye scope processed in this stage execution: R, L, or BOTH. */
    @Builder.Default
    @Column(name = "eye", nullable = false, length = 10)
    private String eye = "BOTH";

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StageExecutionStatus status = StageExecutionStatus.NOT_STARTED;

    @Builder.Default
    @Column(name = "is_rework", nullable = false)
    private boolean rework = false;

    /** Non-null when this row was created by a Lab Leader REWORK disposition. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lab_disposition_id")
    private LabDisposition labDisposition;

    /** Required once started. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "worker_id")
    private Employee worker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coating_batch_id")
    private CoatingBatch coatingBatch;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** 0..2 lenses. */
    @Builder.Default
    @Column(name = "ng_qty", nullable = false)
    private Integer ngQty = 0;

    @Column(name = "stop_reason")
    private String stopReason;

    /** Finished in under half of {@link #stdMinutesApplied}; set once, when the stage is completed (UC-WK-02 step 12.1). */
    @Builder.Default
    @Column(name = "is_flagged", nullable = false)
    private boolean flagged = false;

    /**
     * Standard minutes in force when the stage was completed: the active non-QC steps of the stage (SC-18). Kept with the
     * run so a later change of the configuration changes neither the flag nor the time-against-standard of past periods.
     * Null while the run is not completed.
     */
    @Column(name = "std_minutes_applied")
    private Integer stdMinutesApplied;
}
