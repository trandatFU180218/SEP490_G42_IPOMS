package vn.ipoms.dto.request.quality;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveDefectCodeRequest {
    @NotBlank @Pattern(regexp = "^[A-Za-z0-9-]{1,10}$")
    private String code;
    @NotBlank @Size(max = 150)
    private String name;
    @NotNull
    private Long defectGroupId;
    private Integer version;

    public String getReason() { return "Maintain defect code " + code; }
}
