package vn.ipoms.entity.delivery;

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
public class DeliveryItemId implements Serializable {

    @Column(name = "delivery_id")
    private Long deliveryId;

    @Column(name = "order_item_id")
    private Long orderItemId;
}
