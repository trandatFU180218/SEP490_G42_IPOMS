package vn.ipoms.dto.request.quality;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DispositionRequest {

    @NotBlank(message = "Decision is required.")
    private String decision;
    private String eye;
    private Long reworkStageId;
    private Long blankId;
    private String jobNumber;
    private List<Long> stageIds;
    private String reason;
}
