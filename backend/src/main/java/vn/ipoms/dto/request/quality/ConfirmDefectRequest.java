package vn.ipoms.dto.request.quality;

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
public class ConfirmDefectRequest {

    private String eye;
    private Long defectCodeId;
    private Long originStageId;
    private Long responsibleEmployeeId;
    private String description;
    private String qcRecommendation;
}
