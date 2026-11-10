package vn.ipoms.dto.request.order;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * One lens line of an order. Prices are never sent by the client: the server takes them from
 * the lens when the order is saved.
 */
@Getter
@Setter
public class OrderItemRequest {

    @NotNull
    private Long lensId;

    /** One entry per eye: R, L, or both. */
    @NotEmpty
    @Size(max = 2)
    @Valid
    private List<OrderEyeRequest> eyes;
}
