package vn.ipoms.dto.request.quality;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Typed payload for POST /jobs/{id}/defect-reports (both JSON and multipart "request" part).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDefectRequest {

    private String eye;
    private Long defectCodeId;
    private Long originStageId;

    @JsonAlias("responsibleWorkerId")
    private Long responsibleEmployeeId;

    @Size(max = 500, message = "Description must be at most 500 characters.")
    private String description;

    private String qcRecommendation;

    @Valid
    private QcJobPassRequest inspection;
}
