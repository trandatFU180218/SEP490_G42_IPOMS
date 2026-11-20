package vn.ipoms.dto.request.approval;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.ApprovalRequestType;
import vn.ipoms.entity.enums.ApprovalStatus;

@Getter
@Setter
public class ApprovalRequestFilter {
    private Long dealerId;
    private ApprovalStatus status;
    private ApprovalRequestType type;
    private Long salesEmployeeId;
    private LocalDate fromDate;
    private LocalDate toDate;
    @Size(max = 100)
    private String keyword;

    @AssertTrue(message = "fromDate must be on or before toDate")
    public boolean isDateRangeValid() {
        return fromDate == null || toDate == null || !fromDate.isAfter(toDate);
    }
}
