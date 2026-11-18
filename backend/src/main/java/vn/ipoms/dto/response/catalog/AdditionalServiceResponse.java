package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.PriceUnit;

/** Additional service the user may pick in the order form, already filtered for the lens. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdditionalServiceResponse {

    private Long id;

    private String name;

    private Long serviceGroupId;

    private String serviceGroupName;

    /** Retail price, VAT included; the server sets the real price when the order is saved. */
    private BigDecimal retailPrice;

    /** PAIR or PIECE: how the price is counted for a line. */
    private PriceUnit priceUnit;

    /** Mirror coating service: the form shows the mirror colour field when it is picked. */
    private boolean mirrorCoating;
}
