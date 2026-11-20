package vn.ipoms.dto.request.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SavePriceListRequest {
    @NotBlank @Size(max = 20)
    private String versionCode;
    private LocalDate effectiveFrom;
    private Long copyFromId;
    @Valid
    private List<Item> items;
    private Integer version;

    public String getReason() { return "Maintain price list " + versionCode; }

    @Getter @Setter
    public static class Item {
        private Long lensProductId;
        private Long additionalServiceId;
        @Positive @Digits(integer = 15, fraction = 0)
        private BigDecimal retailPricePair;
        @Positive @Digits(integer = 15, fraction = 0)
        private BigDecimal retailPricePiece;

        @jakarta.validation.constraints.AssertTrue(message = "Exactly one price target is required")
        public boolean isTargetValid() {
            return (lensProductId == null) != (additionalServiceId == null);
        }
    }
}
