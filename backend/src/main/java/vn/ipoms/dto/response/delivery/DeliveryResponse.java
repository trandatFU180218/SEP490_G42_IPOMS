package vn.ipoms.dto.response.delivery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.delivery.Delivery;
import vn.ipoms.entity.enums.DeliveryStatus;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryResponse {

    private Long id;
    private String shipmentNo;
    private String deliveryMethod;
    private String shipperName;
    private String waybillNo;
    private DeliveryStatus status;
    private Long createdBy;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private String failReason;
    private Long confirmedById;
    private LocalDateTime updatedAt;

    public static DeliveryResponse from(Delivery delivery) {
        if (delivery == null) return null;
        return DeliveryResponse.builder()
                .id(delivery.getId())
                .shipmentNo(delivery.getShipmentNo())
                .deliveryMethod(delivery.getDeliveryMethod())
                .shipperName(delivery.getShipperName())
                .waybillNo(delivery.getWaybillNo())
                .status(delivery.getStatus())
                .createdBy(delivery.getCreatedBy())
                .shippedAt(delivery.getShippedAt())
                .deliveredAt(delivery.getDeliveredAt())
                .failReason(delivery.getFailReason())
                .confirmedById(delivery.getConfirmedBy() != null ? delivery.getConfirmedBy().getId() : null)
                .updatedAt(delivery.getUpdatedAt())
                .build();
    }
}
