package vn.ipoms.entity.production;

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
import vn.ipoms.entity.catalog.Blank;
import vn.ipoms.entity.enums.LensStatus;
import vn.ipoms.entity.order.OrderEye;

/**
 * One lens (eye) produced in a job, with the blank used and its item status.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "job_lens", uniqueConstraints =
        @UniqueConstraint(name = "uq_job_lens", columnNames = {"production_job_id", "order_eye_id"}))
public class JobLens {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_job_id", nullable = false)
    private ProductionJob productionJob;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_eye_id", nullable = false)
    private OrderEye orderEye;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blank_id", nullable = false)
    private Blank blank;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "lens_status", nullable = false, length = 20)
    private LensStatus lensStatus = LensStatus.IN_PRODUCTION;
}
