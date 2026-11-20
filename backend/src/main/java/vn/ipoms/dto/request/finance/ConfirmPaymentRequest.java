package vn.ipoms.dto.request.finance;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConfirmPaymentRequest {
    @NotNull @Positive @Digits(integer = 15, fraction = 0)
    private BigDecimal actualAmount;
    @NotNull @PastOrPresent
    private LocalDate receivedDate;
    @NotBlank @Size(max = 50)
    private String bankRef;
    @NotNull
    private Integer version;

    public String getReason() {
        return "Confirmed bank transfer " + bankRef;
    }
}
