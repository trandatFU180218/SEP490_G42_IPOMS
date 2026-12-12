package vn.ipoms.dto.request.quality;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.QcCheckpoint;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QcFailRequest {

    @NotNull
    private Long jobLensId;

    @NotNull
    private QcCheckpoint checkpoint;

    private BigDecimal sph;
    private BigDecimal cyl;
    private Integer axis;

    @NotNull
    private Long defectCodeId;

    @NotNull
    private Long responsibleStageId;

    private Long responsibleWorkerId;

    private String description;
    private Long qcEmployeeId;
}
