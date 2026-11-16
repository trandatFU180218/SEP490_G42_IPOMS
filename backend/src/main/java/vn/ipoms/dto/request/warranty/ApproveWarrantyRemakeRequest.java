package vn.ipoms.dto.request.warranty;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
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
public class ApproveWarrantyRemakeRequest {

    @JsonProperty("newJobNo")
    @JsonAlias({"lenswareJob", "jobNumber"})
    private String newJobNo;

    private String productionMode;
    private Long blankId;

    public String getEffectiveJobNo() {
        return newJobNo;
    }

    @AssertTrue(message = "Job number is required")
    public boolean isValidJobNo() {
        return newJobNo != null && !newJobNo.isBlank();
    }
}
