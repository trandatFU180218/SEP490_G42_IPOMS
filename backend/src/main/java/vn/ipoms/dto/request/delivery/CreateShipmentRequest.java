package vn.ipoms.dto.request.delivery;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/**
 * UC-CS-08 Record On Delivering: the pairs of one order sent in this delivery (DR-13: whole pairs only).
 * {@code items} carries the pair count per order line; the older {@code orderItemIds} form is still accepted
 * and means "every pair of the line not yet sent".
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateShipmentRequest {

    /** A null element or a null {@code orderItemId} is refused with 400 VALIDATION_FAILED. */
    private List<@NotNull @Valid Item> items;

    /** Legacy form: each line ships all of its remaining pairs. Ignored when {@code items} is sent. */
    private List<@NotNull Long> orderItemIds;

    @NotBlank
    private String deliveryMethod;

    private String shipperName;

    private String waybillNo;

    /** At least one line, in either form (MSG-CM-02). */
    @AssertTrue
    public boolean isLinesPresent() {
        return (items != null && !items.isEmpty()) || (orderItemIds != null && !orderItemIds.isEmpty());
    }

    /** The lines to ship; a null pair count means "all remaining pairs" (legacy form). */
    public List<Item> lines() {
        if (items != null && !items.isEmpty()) {
            return items;
        }
        return orderItemIds == null ? List.of()
                : orderItemIds.stream().map(id -> new Item(id, null)).toList();
    }

    /** One order line and the number of its pairs in this delivery. */
    public record Item(@NotNull Long orderItemId, @Min(1) Integer pairQty) {
    }
}
