package vn.ipoms.dto.request.finance;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import vn.ipoms.entity.enums.PaymentRequestStatus;

@Getter
@Setter
public class PaymentRequestFilter {

    /** Matches the request code, transfer content, dealer code or dealer name. */
    @Size(max = 100)
    private String keyword;

    @Positive
    private Long dealerId;

    private PaymentRequestStatus status;

    /** Filters by the payment request creation date. */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    @AssertTrue(message = "The start date cannot be later than the end date.")
    public boolean isDateRangeValid() {
        return fromDate == null || toDate == null || !fromDate.isAfter(toDate);
    }
}
