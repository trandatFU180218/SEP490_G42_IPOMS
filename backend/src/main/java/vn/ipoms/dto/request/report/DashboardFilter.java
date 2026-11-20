package vn.ipoms.dto.request.report;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DashboardFilter {
    @NotNull private LocalDate from;
    @NotNull private LocalDate to;
    @NotNull private LocalDate compareFrom;
    @NotNull private LocalDate compareTo;
    @Pattern(regexp = "FF_PRO|SV|BF")
    private String lensGroup;
    @Pattern(regexp = "LENS_TYPE|DESIGN|INDEX|MATERIAL|COLOR|FEATURE|COATING")
    private String attribute = "LENS_TYPE";
    @Pattern(regexp = "LENS_TYPE|DESIGN|INDEX|MATERIAL|COLOR|FEATURE|COATING")
    private String heatX = "DESIGN";
    @Pattern(regexp = "LENS_TYPE|DESIGN|INDEX|MATERIAL|COLOR|FEATURE|COATING")
    private String heatY = "INDEX";

    @AssertTrue(message = "Invalid dashboard date range")
    public boolean isRangeValid() {
        return from == null || to == null || compareFrom == null || compareTo == null
                || (!from.isAfter(to) && !compareFrom.isAfter(compareTo));
    }
}
