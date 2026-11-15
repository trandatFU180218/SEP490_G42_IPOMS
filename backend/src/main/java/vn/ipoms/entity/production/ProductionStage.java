package vn.ipoms.entity.production;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The 5 production stages (A9). Seeded with fixed ids; only steps and flags are edited (GBR-SA-07).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "production_stage", uniqueConstraints =
        @UniqueConstraint(name = "uq_production_stage_no", columnNames = "stage_no"))
public class ProductionStage {

    @Id
    @Column(name = "id")
    private Long id;

    /** 1..5. */
    @Column(name = "stage_no", nullable = false)
    private Integer stageNo;

    @Column(name = "name", nullable = false, length = 60)
    private String name;

    /** Stages 3, 4: one worker starts and completes the batch (GBR-WK-01). */
    @Builder.Default
    @Column(name = "is_batch", nullable = false)
    private boolean batch = false;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public String getStageCode() {
        if (stageNo == null) return "UNKNOWN";
        return switch (stageNo) {
            case 1 -> "PREPARATION";
            case 2 -> "SURFACE";
            case 3 -> "QC1";
            case 4 -> "HARD_COAT";
            case 5 -> "AR_COAT";
            case 6 -> "PRINTING";
            case 7 -> "QC2";
            case 8 -> "PACKING";
            default -> "STAGE_" + stageNo;
        };
    }
}
