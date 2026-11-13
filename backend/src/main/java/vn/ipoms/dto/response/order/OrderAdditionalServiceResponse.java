package vn.ipoms.dto.response.order;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Additional service of an order, with the retail price frozen on the order. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderAdditionalServiceResponse {

    private Long additionalServiceId;

    private String serviceCode;

    private String serviceName;

    private BigDecimal unitPrice;
}
