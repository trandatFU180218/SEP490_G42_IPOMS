package vn.ipoms.dto.response.order;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One lens line of an order. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemResponse {

    private Long id;

    private Long lensId;

    /** Lens.nameDaisy, the name shown to dealers. */
    private String lensName;

    /** Retail amount of the whole line: pairs at the pair price, the rest at the single price. */
    private BigDecimal unitPrice;

    private List<OrderEyeResponse> eyes;
}
