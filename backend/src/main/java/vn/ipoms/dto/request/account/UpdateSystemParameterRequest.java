package vn.ipoms.dto.request.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateSystemParameterRequest {

    @NotNull
    @Size(max = 255)
    private String value;

    @NotNull
    private Integer version;

    @NotBlank
    @Size(max = 255)
    private String reason;

    /** Explicit acknowledgement required when a new credit min/max excludes existing dealers. */
    private boolean confirmAffectedDealers;
}
