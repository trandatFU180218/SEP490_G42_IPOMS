package vn.ipoms.dto.request.report;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductionStatisticsFilter {
    @NotNull private LocalDate from;
    @NotNull private LocalDate to;
    @NotNull private LocalDate compareFrom;
    @NotNull private LocalDate compareTo;
    private Long stageId;
    private Long employeeId;
    /** Export only (UC-AC-12 metadata): period type chosen on the screen. */
    @Pattern(regexp = "DAY|WEEK|MONTH|QUARTER|YEAR|CUSTOM")
    private String periodType;
    /** Export only (UC-AC-12 metadata): previous period or same period last year. */
    @Pattern(regexp = "PREVIOUS|LAST_YEAR")
    private String comparisonType;

    @AssertTrue(message = "Invalid production statistics date range")
    public boolean isRangeValid() {
        return from == null || to == null || compareFrom == null || compareTo == null
                || (!from.isAfter(to) && !compareFrom.isAfter(compareTo));
    }
}
