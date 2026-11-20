package vn.ipoms.dto.request.production;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaveProductionStepRequest {
    @NotBlank @Size(max = 60)
    private String name;
    @Min(1)
    private Integer seq;
    @Min(1) @Max(600)
    private Integer stdMinutes;
    private Integer version;

    public String getReason() { return "Maintain production step " + name; }
}
