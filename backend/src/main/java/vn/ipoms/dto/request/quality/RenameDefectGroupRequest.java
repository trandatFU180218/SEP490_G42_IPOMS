package vn.ipoms.dto.request.quality;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RenameDefectGroupRequest {
    @NotBlank @Size(max = 100)
    private String name;
    @NotNull
    private Integer version;
    public String getReason() { return "Rename defect group"; }
}
