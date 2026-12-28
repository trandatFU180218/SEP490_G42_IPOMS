package vn.ipoms.dto.request.quality;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Typed payload for POST /jobs/{id}/qc-pass and the embedded inspection block of a QC defect report.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QcJobPassRequest {

    private String checkpoint;

    @Valid
    @JsonAlias("inspections")
    private List<QcEyeReadingRequest> eyes;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QcEyeReadingRequest {
        private String eye;
        private String result;
        private BigDecimal measuredSph;
        private BigDecimal measuredCyl;
        private Integer measuredAxis;

        @Size(max = 500, message = "Remarks must be at most 500 characters.")
        private String remarks;
    }
}
