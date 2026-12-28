package vn.ipoms.dto.request.production;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelOrderRequest {

    private String reasonCategory;

    @NotBlank(message = "Reason is required.")
    @Size(max = 255, message = "Reason is limited to 255 characters.")
    private String reason;
}
