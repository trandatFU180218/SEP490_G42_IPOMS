package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Production step definition (surfacing, coating, edging...), ordered by seq_no.
 * Master data; ids are seeded manually.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "production_stage")
public class ProductionStage {

    @Id
    @Column(name = "production_stage_id")
    private Long id;

    @Column(name = "stage_code", nullable = false, unique = true)
    private String stageCode;

    @Column(name = "stage_name", nullable = false, length = 100)
    private String stageName;

    @Column(name = "seq_no", nullable = false)
    private Integer seqNo;

    @Column(name = "standard_minutes")
    private Integer standardMinutes;

    @Builder.Default
    @Column(name = "is_qc_point", nullable = false)
    private Boolean qcPoint = false;
}
