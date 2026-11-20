package vn.ipoms.dto.request.finance;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.PaymentRequestStatus;

@Getter
@Setter
public class PaymentRequestFilter {
    private Long dealerId;
    private Long salesEmployeeId;
    private PaymentRequestStatus status;
    private LocalDate fromDate;
    private LocalDate toDate;
    @Size(max = 100)
    private String keyword;

    @AssertTrue(message = "fromDate must be on or before toDate")
    public boolean isDateRangeValid() {
        return fromDate == null || toDate == null || !fromDate.isAfter(toDate);
    }
}
