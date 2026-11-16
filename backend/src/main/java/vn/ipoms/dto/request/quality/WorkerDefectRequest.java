package vn.ipoms.dto.request.quality;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkerDefectRequest {

    @NotNull
    private Long jobLensId;

    @NotNull
    private Long defectCodeId;

    @NotNull
    private Long responsibleStageId;

    private String description;
    private Long workerEmployeeId;
}
