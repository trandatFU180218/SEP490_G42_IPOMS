package vn.ipoms.dto.request.production;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WaitingBlankRequest {

    @NotNull(message = "Expected date is required.")
    @FutureOrPresent(message = "Expected date cannot be in the past.")
    private LocalDate expectedDate;

    @Size(max = 255, message = "Note is limited to 255 characters.")
    private String note;
}
