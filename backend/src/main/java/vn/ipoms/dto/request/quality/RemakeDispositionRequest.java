package vn.ipoms.dto.request.quality;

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
public class RemakeDispositionRequest {

    @NotNull
    private Long defectReportId;

    @NotBlank
    private String newJobNo;

    private String eye;

    private String reason;
}
