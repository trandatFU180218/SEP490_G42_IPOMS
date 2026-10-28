package vn.ipoms.entity.order;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class RxOrderHasAdditionalServiceId implements Serializable {

    @Column(name = "rx_order_id")
    private Long rxOrderId;

    @Column(name = "additional_service_id")
    private Long additionalServiceId;
}
