package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.WarrantyEye;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitWarrantyClaimRequest {

    @NotNull
    private Long orderItemId;

    @NotNull
    private WarrantyEye eye;

    @NotNull
    private Long defectGroupId;

    private String description;
}
