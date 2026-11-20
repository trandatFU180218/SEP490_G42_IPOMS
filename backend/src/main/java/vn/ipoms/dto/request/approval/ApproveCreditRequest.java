package vn.ipoms.dto.request.approval;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApproveCreditRequest {
    @Size(max = 500)
    private String note;
    @Digits(integer = 15, fraction = 0)
    private BigDecimal approvedLimit;
    @NotNull
    private Integer version;

    public String getReason() {
        return note == null || note.isBlank() ? "Approved credit request" : note;
    }
}
