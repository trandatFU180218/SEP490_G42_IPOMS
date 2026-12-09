package vn.ipoms.entity.quality;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.User;
import vn.ipoms.entity.enums.DispositionDecision;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;

import java.time.LocalDateTime;

/**
 * Lab Leader's decision on a defect report (Table 2.11, UC-LL-08). REWORK needs returnStage,
 * REJECTED needs reason.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "lab_disposition", uniqueConstraints = {
        @UniqueConstraint(name = "uq_lab_disposition_report", columnNames = "defect_report_id"),
        @UniqueConstraint(name = "uq_lab_disposition_remake_job", columnNames = "remake_job_id")
})
public class LabDisposition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "defect_report_id", nullable = false)
    private DefectReport defectReport;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 10)
    private DispositionDecision decision;

    /** Eye scope chosen by Lab Leader for REWORK / REMAKE / CANCELLED: R, L, or BOTH. */
    @Builder.Default
    @Column(name = "eye", nullable = false, length = 10)
    private String eye = "BOTH";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "return_stage_id")
    private ProductionStage returnStage;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "remake_job_id")
    private ProductionJob remakeJob;

    @Column(name = "reason")
    private String reason;

    /** CS/Lab confirmed the dealer accepts the new delivery date. */
    @Column(name = "dealer_confirmed_at")
    private LocalDateTime dealerConfirmedAt;

    @Column(name = "dealer_confirm_note")
    private String dealerConfirmNote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "decided_by", nullable = false)
    private User decidedBy;

    @CreationTimestamp
    @Column(name = "decided_at", nullable = false, updatable = false)
    private LocalDateTime decidedAt;
}
