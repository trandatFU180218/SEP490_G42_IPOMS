package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotEmpty;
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
public class SetOrderStagesRequest {

    @NotEmpty(message = "stageIds must not be empty")
    private List<Long> stageIds;
}
