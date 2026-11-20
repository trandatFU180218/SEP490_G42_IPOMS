package vn.ipoms.dto.request.report;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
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

    @AssertTrue(message = "Invalid production statistics date range")
    public boolean isRangeValid() {
        return from == null || to == null || compareFrom == null || compareTo == null
                || (!from.isAfter(to) && !compareFrom.isAfter(compareTo));
    }
}
