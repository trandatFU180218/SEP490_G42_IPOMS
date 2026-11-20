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
public class DashboardSourceFilter {
    @NotBlank
    @Pattern(regexp = "overview|products|blanks|rx-technical")
    private String screen;
    @NotBlank private String metric;
    private String key;
    @NotNull private LocalDate from;
    @NotNull private LocalDate to;
    @Pattern(regexp = "FF_PRO|SV|BF")
    private String lensGroup;
    @Pattern(regexp = "LENS_TYPE|DESIGN|INDEX|MATERIAL|COLOR|FEATURE|COATING")
    private String attribute;
    @Pattern(regexp = "LENS_TYPE|DESIGN|INDEX|MATERIAL|COLOR|FEATURE|COATING")
    private String heatX;
    @Pattern(regexp = "LENS_TYPE|DESIGN|INDEX|MATERIAL|COLOR|FEATURE|COATING")
    private String heatY;

    @AssertTrue(message = "Invalid dashboard source date range")
    public boolean isRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }
}
