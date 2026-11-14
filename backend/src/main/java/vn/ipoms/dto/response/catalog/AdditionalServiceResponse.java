package vn.ipoms.dto.response.catalog;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.enums.PriceUnit;

/** Additional service offered in the order form, with its rules; cached by the client. */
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

    /** Picked automatically when an eye exceeds the technical limit. */
    private boolean mandatoryOverLimit;

    /** Empty = no restriction. */
    private List<ServiceRuleResponse> rules;
}
