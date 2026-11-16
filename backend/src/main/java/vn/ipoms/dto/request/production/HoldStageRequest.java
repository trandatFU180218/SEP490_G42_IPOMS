package vn.ipoms.dto.request.production;

import jakarta.validation.constraints.NotBlank;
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
public class HoldStageRequest {

    @NotNull
    private Long stageExecutionId;

    @NotBlank
    private String stopReason;

    private Long workerId;
}
