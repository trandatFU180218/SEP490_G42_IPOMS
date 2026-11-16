package vn.ipoms.entity.quality;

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
import org.hibernate.annotations.CreationTimestamp;
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.enums.DefectSource;
import vn.ipoms.entity.production.ProductionJob;
import vn.ipoms.entity.production.ProductionStage;

import java.time.LocalDateTime;

/**
 * Defect of a job reported by QC or a worker, with the affected eye (R/L/BOTH),
 * responsible stage and worker (UC-QC-02, UC-WK-03, GBR-QC-07).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "defect_report", indexes =
        @Index(name = "idx_defect_report_time", columnList = "reported_at"))
public class DefectReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_job_id", nullable = false)
    private ProductionJob productionJob;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "qc_inspection_id")
    private QcInspection qcInspection;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private DefectSource source;

    @Column(name = "eye", nullable = false, length = 4)
    private String eye;

    @Column(name = "qc_recommendation", length = 20)
    private String qcRecommendation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "defect_code_id", nullable = false)
    private DefectCode defectCode;

    @Column(name = "description", length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsible_stage_id", nullable = false)
    private ProductionStage responsibleStage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_worker_id")
    private Employee responsibleWorker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_by", nullable = false)
    private Employee reportedBy;

    @CreationTimestamp
    @Column(name = "reported_at", nullable = false, updatable = false)
    private LocalDateTime reportedAt;
}
