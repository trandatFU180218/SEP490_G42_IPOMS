package vn.ipoms.dto.request.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import vn.ipoms.entity.enums.DiscountInput;
import vn.ipoms.util.AppConstants;

/**
 * Content of an RX order, shared by the draft APIs and by POST /rx-orders/submit. A draft may
 * leave most fields empty; the full rules run at submission (GBR-18). dealerId, branchId and the
 * discount fields are only honoured when the caller's role allows them; everything else about
 * who places the order is taken from the signed-in account.
 */
@Getter
@Setter
public class SaveRxOrderRequest {

    /** Sales only; dealer and branch accounts use the dealer of their account. */
    private Long dealerId;

    /** Sales and head office; a branch account uses its own branch. */
    private Long branchId;

    /**
     * Dealer and branch accounts only: employee code of the Sales to attach to the order.
     * Empty = no Sales. A Sales placing the order is attached automatically.
     */
    @Size(max = 20, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String salesEmployeeCode;

    @Size(max = 100, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String storeStaffName;

    @Size(max = 100, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String customerName;

    @Pattern(regexp = "^[0-9+ ]{8,15}$", message = "The phone number is not in a valid format.")
    private String customerPhone;

    /** Contact / delivery address; optional. */
    @Size(max = 255, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String contactAddress;

    /** Optional order-level fallback for mirror colour. */
    @Size(max = 50, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String mirrorColor;
    private boolean urgent;

    @NotNull(message = "The requested date is required.")
    @FutureOrPresent(message = "The requested date cannot be earlier than today.")
    private LocalDate requestedDate;

    @Size(max = 500, message = AppConstants.MAX_LENGTH_MESSAGE)
    private String note;

    /** Prescription lines; the server splits each into PAIR / SINGLE order_items. */
    @Valid
    private List<OrderItemRequest> items;

    /** Sales only: PERCENT uses discountPct, AMOUNT uses totalAmount. Defaults to PERCENT. */
    private DiscountInput discountInput;

    /** Sales only, with PERCENT. Dealer and branch accounts get the dealer's default discount. */
    @DecimalMin("0")
    @DecimalMax("100")
    @Digits(integer = 3, fraction = 2)
    private BigDecimal discountPct;

    /** Sales only, with AMOUNT: the wholesale total; the discount % is derived from it. */
    @DecimalMin("0")
    @Digits(integer = 15, fraction = 0)
    private BigDecimal totalAmount;

    @AssertTrue(message = "Enter the discount percent for PERCENT or the total amount for AMOUNT.")
    public boolean isDiscountInputValid() {
        if (discountInput == DiscountInput.AMOUNT) {
            return discountPct == null;
        }
        return totalAmount == null;
    }
}
