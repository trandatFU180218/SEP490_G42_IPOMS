package vn.ipoms.dto.request.warranty;

import jakarta.validation.constraints.AssertTrue;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import vn.ipoms.entity.enums.WarrantyTicketSource;

import java.time.LocalDate;

@Getter
@Setter
public class WarrantyTicketFilter {

    private WarrantyTicketSource source;
    private String keyword;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate createdFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate createdTo;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate validFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate validTo;

    private boolean hasNew;
    private boolean hasOngoing;

    @AssertTrue(message = "The start date cannot be later than the end date.")
    public boolean isDateRangeValid() {
        return (createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo))
                && (validFrom == null || validTo == null || !validFrom.isAfter(validTo));
    }
}
