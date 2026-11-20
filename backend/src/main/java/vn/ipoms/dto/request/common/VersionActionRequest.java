package vn.ipoms.dto.request.common;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VersionActionRequest {
    @NotNull
    private Integer version;
    public String getReason() { return "Change active status"; }
}
