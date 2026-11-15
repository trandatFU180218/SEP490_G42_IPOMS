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
public class CreateCoatingBatchRequest {

    @NotBlank
    private String stageCode;

    @NotNull
    private Long stageId;

    private Long workerId;
}
