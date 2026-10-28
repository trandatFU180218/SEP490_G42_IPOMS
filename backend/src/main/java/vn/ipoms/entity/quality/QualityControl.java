package vn.ipoms.entity.quality;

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
import vn.ipoms.entity.account.Employee;
import vn.ipoms.entity.production.Process;

import java.time.LocalDateTime;

/**
 * QC inspection result of a process step. defectedBy is the worker blamed for the defect.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "quality_control")
public class QualityControl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idquality_control")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "process_id", nullable = false)
    private Process process;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "qc_status_id", nullable = false)
    private QcStatus qcStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defect_code_id")
    private DefectCode defectCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspected_by", nullable = false)
    private Employee inspectedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "defected_by")
    private Employee defectedBy;

    @Column(name = "inspected_at", nullable = false)
    private LocalDateTime inspectedAt;

    @Column(name = "log")
    private String log;

    /** Stored file path / URL of the evidence image. */
    @Column(name = "image")
    private String image;
}
