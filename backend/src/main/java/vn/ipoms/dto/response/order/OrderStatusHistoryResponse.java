package vn.ipoms.dto.response.order;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vn.ipoms.entity.order.OrderStatusHistory;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatusHistoryResponse {

    private Long id;
    private Long orderId;
    private Long fromStatusId;
    private String fromStatusCode;
    private Long toStatusId;
    private String toStatusCode;
    private String reason;
    private Long changedById;
    private String changedByName;
    private LocalDateTime changedAt;

    public static OrderStatusHistoryResponse from(OrderStatusHistory history) {
        if (history == null) return null;
        String username = history.getChangedBy() == null ? null : history.getChangedBy().getUsername();
        return from(history, username);
    }

    public static OrderStatusHistoryResponse from(OrderStatusHistory history, String changedByName) {
        if (history == null) return null;
        return OrderStatusHistoryResponse.builder()
                .id(history.getId())
                .orderId(history.getRxOrder() != null ? history.getRxOrder().getId() : null)
                .fromStatusId(history.getFromStatus() != null ? history.getFromStatus().getId() : null)
                .fromStatusCode(history.getFromStatus() != null ? history.getFromStatus().getCode() : null)
                .toStatusId(history.getToStatus() != null ? history.getToStatus().getId() : null)
                .toStatusCode(history.getToStatus() != null ? history.getToStatus().getCode() : null)
                .reason(history.getReason())
                .changedById(history.getChangedBy() != null ? history.getChangedBy().getId() : null)
                .changedByName(changedByName)
                .changedAt(history.getChangedAt())
                .build();
    }
}
