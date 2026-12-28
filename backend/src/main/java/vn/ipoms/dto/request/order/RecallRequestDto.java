package vn.ipoms.dto.request.order;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.util.AppConstants;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecallRequestDto {

    @NotBlank(message = "The reason field is required.")
    @Size(max = 255, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String reason;
}
