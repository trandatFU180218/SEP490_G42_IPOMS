package vn.ipoms.dto.request.order;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import vn.ipoms.entity.enums.OrderStatusCode;
import vn.ipoms.util.AppConstants;

/**
 * Query params of GET /rx-orders (UC-DE-04, GBR-CM-24). All fields are optional and combined
 * with AND. dealerId / branchId only narrow the caller's data scope, they never widen it
 * (GBR-CM-23). fromDate/toDate filter on the order creation date; the FE sends the current
 * month by default, and no dates means no date limit (UC-DE-04 step 1.1).
 */
@Getter
@Setter
public class RxOrderFilter {

    /** Order code or customer name, partial and case-insensitive. */
    @Size(max = 100, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String keyword;

    /** Status codes, e.g. statusCodes=PENDING,RECEIVED (Spring splits the comma list). */
    private List<OrderStatusCode> statusCodes;

    private Long dealerId;

    private Long branchId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    /**
     * true: only orders with a PENDING recall request (UC-DE-03, CS queue UC-CS-02);
     * false: only orders without one; empty: no filter.
     */
    private Boolean recallPending;

    /** MSG-CM-39: the "from" date cannot be later than the "to" date. */
    @AssertTrue(message = "The start date cannot be later than the end date.")
    public boolean isDateRangeValid() {
        return fromDate == null || toDate == null || !fromDate.isAfter(toDate);
    }
}
