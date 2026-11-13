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
import vn.ipoms.entity.enums.QcCheckpoint;
import vn.ipoms.entity.enums.QcResult;
import vn.ipoms.entity.production.JobLens;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One QC1 or QC2 inspection of a lens (UC-QC-01, UC-QC-02); never overwritten.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "qc_inspection", indexes =
        @Index(name = "idx_qc_inspection_inspector", columnList = "inspected_by, inspected_at"))
public class QcInspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_lens_id", nullable = false)
    private JobLens jobLens;

    @Enumerated(EnumType.STRING)
    @Column(name = "checkpoint", nullable = false, length = 3)
    private QcCheckpoint checkpoint;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 10)
    private QcResult result;

    @Column(name = "measured_sph", precision = 5, scale = 2)
    private BigDecimal measuredSph;

    @Column(name = "measured_cyl", precision = 5, scale = 2)
    private BigDecimal measuredCyl;

    @Column(name = "measured_axis")
    private Integer measuredAxis;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspected_by", nullable = false)
    private Employee inspectedBy;

    @CreationTimestamp
    @Column(name = "inspected_at", nullable = false, updatable = false)
    private LocalDateTime inspectedAt;
}
