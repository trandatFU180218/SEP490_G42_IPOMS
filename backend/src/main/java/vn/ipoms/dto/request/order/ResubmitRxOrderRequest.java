package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ResubmitRxOrderRequest extends SubmitRxOrderRequest {

    @NotNull
    @PositiveOrZero
    private Integer version;
}
