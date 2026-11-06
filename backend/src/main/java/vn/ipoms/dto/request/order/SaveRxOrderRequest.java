package vn.ipoms.dto.request.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body of POST /rx-orders and PUT /rx-orders/{id}: saves a draft, so most fields may still be
 * empty. Required fields are checked at submission (GBR-18). dealerId, branchId and the
 * discount fields are only honoured when the caller's role allows them (GBR-11, GBR-15).
 */
@Getter
@Setter
public class SaveRxOrderRequest {

    /** Sales only; dealer and branch accounts use the dealer of their account. */
    private Long dealerId;

    /** Sales and head office; a branch account uses its own branch. */
    private Long branchId;

    @Size(max = 100)
    private String customerName;

    @Size(max = 60)
    private String storeStaffName;

    /** Defaults to Normal when empty. */
    private Long priorityId;

    @FutureOrPresent(message = "The requested date cannot be earlier than today.")
    private LocalDate expectedDate;

    @Size(max = 500)
    private String note;

    @Valid
    private List<OrderItemRequest> items;

    private List<Long> additionalServiceIds;

    /** Sales only: either a discount % or the net amount, not both. */
    @DecimalMin("0")
    @DecimalMax("100")
    private BigDecimal discountPercent;

    /** Sales only: wholesale total entered directly; the discount % is derived from it. */
    @DecimalMin("0")
    private BigDecimal netAmount;

    @AssertTrue(message = "Enter either a discount percent or a net amount, not both.")
    public boolean isDiscountInputValid() {
        return discountPercent == null || netAmount == null;
    }
}
