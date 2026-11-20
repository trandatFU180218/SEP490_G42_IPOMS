package vn.ipoms.dto.request.finance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RejectPaymentRequest {
    @NotBlank @Size(max = 255)
    private String reason;
    @NotNull
    private Integer version;
}
