package vn.ipoms.dto.request.warranty;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.WarrantyResult;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QcInspectClaimRequest {

    @JsonProperty("qcConclusion")
    @JsonAlias({"conclusion"})
    @NotBlank
    private String qcConclusion;

    private String faultAttribution;

    private String inspectionMode;

    private String symptomGroup;

    private boolean agreedWithLabLeader;

    @NotNull
    private WarrantyResult result;

    private String rejectReason;

    private Long qcEmployeeId;

    /** Version of the request the QC form was opened on; a different one → 409 STALE_DATA. */
    @NotNull
    private Integer version;
}
