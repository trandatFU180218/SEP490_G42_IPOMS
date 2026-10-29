package vn.ipoms.dto.request.order;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Query params of GET /rx-orders (UC-DE-04). All fields are optional and combined with AND
 * (GBR-24). dealerId / branchId only narrow the caller's data scope, they never widen it.
 * fromDate/toDate filter on the order creation date; the FE sends the current month by
 * default, and no dates means no date limit (UC-DE-04 step 1.1).
 */
@Getter
@Setter
public class RxOrderFilter {

    /** Order code or customer name, partial and case-insensitive. */
    @Size(max = 100)
    private String keyword;

    private List<Long> statusIds;

    private Long dealerId;

    private Long branchId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    /** MSG39: the "from" date cannot be later than the "to" date. */
    @AssertTrue(message = "The start date cannot be later than the end date.")
    public boolean isDateRangeValid() {
        return fromDate == null || toDate == null || !fromDate.isAfter(toDate);
    }
}
