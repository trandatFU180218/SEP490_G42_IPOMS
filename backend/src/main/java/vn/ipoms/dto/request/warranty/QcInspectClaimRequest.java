package vn.ipoms.dto.request.warranty;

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

    @NotBlank
    private String qcConclusion;

    private String faultAttribution;

    private boolean agreedWithLabLeader;

    @NotNull
    private WarrantyResult result;

    private Long qcEmployeeId;
}
