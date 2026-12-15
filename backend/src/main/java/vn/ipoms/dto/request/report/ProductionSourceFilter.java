package vn.ipoms.dto.request.report;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductionSourceFilter {
    @NotNull private LocalDate from;
    @NotNull private LocalDate to;
    @NotBlank
    @Pattern(regexp = "(?i)output|original|rework|remakes|yield|time|fast|ng|produced")
    private String metric;
    private Long employeeId;
    private Long stageId;

    @AssertTrue(message = "Invalid production source date range")
    public boolean isRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }
}
