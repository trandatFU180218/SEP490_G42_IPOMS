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
public class ReworkDispositionRequest {

    @NotNull
    private Long defectReportId;

    @NotNull
    private Long returnStageId;

    private String eye;

    private String reason;
}
