package vn.ipoms.dto.response.production;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobDetailResponse extends JobResponse {

    private String coatingName;
    private boolean skipArCoat;
    private String refractiveIndex;
    private List<JobPrescriptionEyeResponse> prescription;
    private String blankCode;
    private List<Long> routeStageIds;
    private JobLinkResponse replacesJob;
    private JobLinkResponse replacedBy;
    private int reworkCount;
}
